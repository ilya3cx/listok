package com.listok.app.ui.garden

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listok.app.ui.common.LocalPhoto
import com.listok.app.ui.common.pluralRu
import com.listok.app.ui.theme.Peach
import com.listok.app.ui.theme.PeachInk
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun GardenScreen(
    plants: List<PlantUi>,
    snackbarHostState: SnackbarHostState,
    onAddPlant: () -> Unit,
    onOpenPlant: (PlantUi) -> Unit,
    onWater: (PlantUi) -> Unit,
    onUndoWater: (PlantUi) -> Unit,
    onPostpone: (PlantUi) -> Unit,
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf(GardenFilter.ALL) }
    var view by rememberSaveable { mutableStateOf(GardenView.GRID) }
    var sort by rememberSaveable { mutableStateOf(GardenSort.NONE) }
    val scope = rememberCoroutineScope()

    val today = LocalDate.now()
    val states = plants.associate { it.id to it.wateringState(today) }

    val isDue = { plant: PlantUi ->
        val state = states.getValue(plant.id)
        state.status == WateringStatus.OVERDUE ||
            (state.status == WateringStatus.TODAY && !state.wateredToday)
    }

    val dueCount = plants.count { isDue(it) }
    val overdueCount = plants.count { states.getValue(it.id).status == WateringStatus.OVERDUE }
    val soonCount = plants.size - dueCount

    val filteredPlants = when (filter) {
        GardenFilter.ALL -> plants
        GardenFilter.DUE -> plants.filter(isDue)
        GardenFilter.SOON -> plants.filter {
            val state = states.getValue(it.id)
            state.status == WateringStatus.SOON || state.status == WateringStatus.LATER
        }
    }

    val sortedPlants = when (sort) {
        GardenSort.NONE -> filteredPlants
        GardenSort.WATERING_DATE -> filteredPlants.sortedWith(
            compareBy<PlantUi> { it.nextWatering }
                .thenBy { it.reminderHour * 60 + it.reminderMinute },
        )
        GardenSort.STATUS -> filteredPlants.sortedWith(
            compareBy<PlantUi> { statusRank(it, today) }
                .thenBy { it.nextWatering }
                .thenBy { it.reminderHour * 60 + it.reminderMinute },
        )
    }
    val visiblePlants = sortedPlants

    val water: (PlantUi) -> Unit = { plant ->
        onWater(plant)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "«${plant.name}» полита",
                actionLabel = "Отменить",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndoWater(plant)
            }
        }
    }

    val topSection: @Composable () -> Unit = {
        GardenTop(
            plants = plants,
            dueCount = dueCount,
            overdueCount = overdueCount,
            soonCount = soonCount,
            filter = filter,
            onFilterSelect = { filter = it },
            view = view,
            onViewSelect = { view = it },
            sort = sort,
            onSortSelect = { sort = it },
            onAddPlant = onAddPlant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }

    when (view) {
        GardenView.GRID -> LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { topSection() }

            items(visiblePlants, key = { it.id }) { plant ->
                PlantGridCard(
                    plant = plant,
                    state = states.getValue(plant.id),
                    onEdit = { onOpenPlant(plant) },
                    onWater = { water(plant) },
                    onUndo = { onUndoWater(plant) },
                    onPostpone = { onPostpone(plant) },
                    modifier = if (sort == GardenSort.NONE) Modifier else Modifier.animateItem(),
                )
            }

            if (visiblePlants.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { EmptyState() }
            }
        }

        GardenView.LIST -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { topSection() }

            listItems(visiblePlants, key = { it.id }) { plant ->
                PlantListCard(
                    plant = plant,
                    state = states.getValue(plant.id),
                    onEdit = { onOpenPlant(plant) },
                    onWater = { water(plant) },
                    onUndo = { onUndoWater(plant) },
                    onPostpone = { onPostpone(plant) },
                    modifier = if (sort == GardenSort.NONE) Modifier else Modifier.animateItem(),
                )
            }

            if (visiblePlants.isEmpty()) {
                item { EmptyState() }
            }
        }

        GardenView.COMPACT -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { topSection() }

            listItems(visiblePlants, key = { it.id }) { plant ->
                PlantCompactRow(
                    plant = plant,
                    state = states.getValue(plant.id),
                    onEdit = { onOpenPlant(plant) },
                    onWater = { water(plant) },
                    onUndo = { onUndoWater(plant) },
                    onPostpone = { onPostpone(plant) },
                    modifier = if (sort == GardenSort.NONE) Modifier else Modifier.animateItem(),
                )
            }

            if (visiblePlants.isEmpty()) {
                item { EmptyState() }
            }
        }
    }
}

/* ---------- Верхняя часть экрана ---------- */

@Composable
private fun GardenTop(
    plants: List<PlantUi>,
    dueCount: Int,
    overdueCount: Int,
    soonCount: Int,
    filter: GardenFilter,
    onFilterSelect: (GardenFilter) -> Unit,
    view: GardenView,
    onViewSelect: (GardenView) -> Unit,
    sort: GardenSort,
    onSortSelect: (GardenSort) -> Unit,
    onAddPlant: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SummaryCard(
            dueCount = dueCount,
            overdueCount = overdueCount,
            totalCount = plants.size,
        )

        Spacer(Modifier.height(16.dp))

        FilterRow(
            selected = filter,
            allCount = plants.size,
            dueCount = dueCount,
            soonCount = soonCount,
            onSelect = onFilterSelect,
        )

        Spacer(Modifier.height(18.dp))

        SectionHeader(
            count = plants.size,
            view = view,
            onViewSelect = onViewSelect,
            sort = sort,
            onSortSelect = onSortSelect,
            onAddPlant = onAddPlant,
        )
    }
}

@Composable
private fun SummaryCard(
    dueCount: Int,
    overdueCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "СЕГОДНЯ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (dueCount > 0) {
                        "Пора полить $dueCount ${pluralRu(dueCount, "растение", "растения", "растений")}"
                    } else {
                        "Все растения политы"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (overdueCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = Peach,
                        ) {
                            Text(
                                text = "$overdueCount просрочено",
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = PeachInk,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "всего $totalCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterRow(
    selected: GardenFilter,
    allCount: Int,
    dueCount: Int,
    soonCount: Int,
    onSelect: (GardenFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        item {
            GardenFilterChip(
                label = GardenFilter.ALL.title,
                count = allCount,
                selected = selected == GardenFilter.ALL,
                onClick = { onSelect(GardenFilter.ALL) },
            )
        }
        item {
            GardenFilterChip(
                label = GardenFilter.DUE.title,
                count = dueCount,
                selected = selected == GardenFilter.DUE,
                onClick = { onSelect(GardenFilter.DUE) },
            )
        }
        item {
            GardenFilterChip(
                label = GardenFilter.SOON.title,
                count = soonCount,
                selected = selected == GardenFilter.SOON,
                onClick = { onSelect(GardenFilter.SOON) },
            )
        }
    }
}

@Composable
private fun GardenFilterChip(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun SectionHeader(
    count: Int,
    view: GardenView,
    onViewSelect: (GardenView) -> Unit,
    sort: GardenSort,
    onSortSelect: (GardenSort) -> Unit,
    onAddPlant: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Растения",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                text = "$count",
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.width(10.dp))

        Surface(
            onClick = onAddPlant,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Добавить растение",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(Modifier.weight(1f))

        ViewModeToggle(view = view, onSelect = onViewSelect)

        Spacer(Modifier.width(8.dp))

        SortMenu(sort = sort, onSelect = onSortSelect)
    }
}

private fun statusRank(plant: PlantUi, today: LocalDate): Int = when {
    !plant.remindersEnabled -> 3
    plant.nextWatering.isBefore(today) -> 0
    plant.nextWatering == today -> 1
    else -> 2
}

@Composable
private fun SortMenu(
    sort: GardenSort,
    onSelect: (GardenSort) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val active = sort != GardenSort.NONE

    Box {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = "Сортировка",
                    tint = if (active) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            GardenSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                    trailingIcon = if (option == sort) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun ViewModeToggle(
    view: GardenView,
    onSelect: (GardenView) -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            ViewModeItem(
                icon = Icons.Rounded.GridView,
                description = "Плитка",
                selected = view == GardenView.GRID,
                onClick = { onSelect(GardenView.GRID) },
            )
            ViewModeItem(
                icon = Icons.Rounded.ViewAgenda,
                description = "Список",
                selected = view == GardenView.LIST,
                onClick = { onSelect(GardenView.LIST) },
            )
            ViewModeItem(
                icon = Icons.Rounded.ViewHeadline,
                description = "Компактный список",
                selected = view == GardenView.COMPACT,
                onClick = { onSelect(GardenView.COMPACT) },
            )
        }
    }
}

@Composable
private fun ViewModeItem(
    icon: ImageVector,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(17.dp),
        )
    }
}

/* ---------- Карточки растений ---------- */

@Composable
private fun PlantGridCard(
    plant: PlantUi,
    state: WateringState,
    onEdit: () -> Unit,
    onWater: () -> Unit,
    onUndo: () -> Unit,
    onPostpone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val watered = state.wateredToday

    Card(
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column {
            PlantPhotoBox(
                plant = plant,
                watered = watered,
                status = state.status,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )

            Column(
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
            ) {
                Text(
                    text = plant.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = plant.species.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(8.dp))
                StatusText(status = state.status, text = state.text)

                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WaterControl(
                        watered = watered,
                        onWater = onWater,
                        onUndo = onUndo,
                        modifier = Modifier.weight(1f),
                        expanded = true,
                    )
                    if (plant.remindersEnabled) {
                        Spacer(Modifier.width(8.dp))
                        PostponeCircleButton(onClick = onPostpone, buttonSize = 40.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlantListCard(
    plant: PlantUi,
    state: WateringState,
    onEdit: () -> Unit,
    onWater: () -> Unit,
    onUndo: () -> Unit,
    onPostpone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val watered = state.wateredToday

    Card(
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column {
            PlantPhotoBox(
                plant = plant,
                watered = watered,
                status = state.status,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.7f),
            )

            Row(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plant.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (plant.species != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = plant.species,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    StatusText(status = state.status, text = state.text)
                }

                Spacer(Modifier.width(10.dp))

                if (plant.remindersEnabled) {
                    PostponeCircleButton(onClick = onPostpone, buttonSize = 40.dp)
                    Spacer(Modifier.width(8.dp))
                }

                WaterControl(
                    watered = watered,
                    onWater = onWater,
                    onUndo = onUndo,
                    expanded = false,
                )
            }
        }
    }
}

@Composable
private fun PlantCompactRow(
    plant: PlantUi,
    state: WateringState,
    onEdit: () -> Unit,
    onWater: () -> Unit,
    onUndo: () -> Unit,
    onPostpone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val watered = state.wateredToday

    Surface(
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                PlantPhoto(plant = plant)
                if (watered) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF000000).copy(alpha = 0.45f)),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plant.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                StatusText(status = state.status, text = state.text)
            }

            Spacer(Modifier.width(8.dp))

            if (plant.remindersEnabled) {
                PostponeCircleButton(onClick = onPostpone, buttonSize = 42.dp)
                Spacer(Modifier.width(6.dp))
            }

            CompactWaterControl(
                watered = watered,
                onWater = onWater,
                onUndo = onUndo,
            )
        }
    }
}

/* ---------- Общие элементы карточек ---------- */

@Composable
private fun PlantPhotoBox(
    plant: PlantUi,
    watered: Boolean,
    status: WateringStatus,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        PlantPhoto(plant = plant)

        // Лёгкое затемнение: светлые фото не выбиваются из тёмной темы.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF000000).copy(alpha = 0.15f)),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.5f to Color.Transparent,
                        1f to MaterialTheme.colorScheme.surface,
                    ),
                ),
        )

        if (!watered) {
            StatusBadge(
                status = status,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            )
        } else {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(26.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Кнопка действия полива. Пока не полито — лаймовая «Полить».
 * После полива — спокойная отметка «Полито», нажатие на неё возвращает всё обратно.
 */
@Composable
private fun WaterControl(
    watered: Boolean,
    onWater: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean,
) {
    val shape = CircleShape

    if (!watered) {
        Button(
            onClick = onWater,
            modifier = modifier.height(40.dp),
            shape = shape,
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Полить", style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    } else {
        Surface(
            onClick = onUndo,
            modifier = modifier.height(40.dp),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = if (expanded) 0.dp else 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Полито",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun PostponeCircleButton(
    onClick: () -> Unit,
    buttonSize: Dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(buttonSize),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = "Отложить полив",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CompactWaterControl(
    watered: Boolean,
    onWater: () -> Unit,
    onUndo: () -> Unit,
) {
    if (!watered) {
        Surface(
            onClick = onWater,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.WaterDrop,
                    contentDescription = "Полить",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    } else {
        Surface(
            onClick = onUndo,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Полито, нажмите чтобы отменить",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PlantPhoto(plant: PlantUi) {
    when {
        plant.photoPath != null -> {
            LocalPhoto(
                path = plant.photoPath,
                contentDescription = plant.name,
                modifier = Modifier.fillMaxSize(),
            )
        }

        plant.photoRes != null -> {
            Image(
                painter = painterResource(plant.photoRes),
                contentDescription = plant.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        else -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(plant.placeholderColors)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFlorist,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    modifier = Modifier.size(52.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(status: WateringStatus, modifier: Modifier = Modifier) {
    val (container, content, label) = when (status) {
        WateringStatus.OVERDUE -> Triple(Peach, PeachInk, "Просрочено")
        WateringStatus.TODAY -> Triple(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.onPrimary,
            "Сегодня",
        )
        WateringStatus.SOON -> return
        WateringStatus.LATER -> return
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = container,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = content,
        )
    }
}

@Composable
private fun StatusText(status: WateringStatus, text: String) {
    val color = when (status) {
        WateringStatus.OVERDUE -> MaterialTheme.colorScheme.tertiary
        WateringStatus.TODAY -> MaterialTheme.colorScheme.primary
        WateringStatus.SOON -> MaterialTheme.colorScheme.onSurfaceVariant
        WateringStatus.LATER -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyState() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFlorist,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Здесь пока пусто",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "В этой подборке нет растений",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

