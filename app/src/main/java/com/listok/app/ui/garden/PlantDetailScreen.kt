package com.listok.app.ui.garden

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listok.app.data.HistoryEntry
import com.listok.app.data.HistoryType
import com.listok.app.ui.common.LocalPhoto
import com.listok.app.ui.common.pluralRu
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Страница одного растения: большое фото, состояние полива, расписание
 * и история именно этого растения. Редактирование и удаление — отсюда же.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PlantDetailScreen(
    plant: PlantUi,
    history: List<HistoryEntry>,
    snackbarHostState: SnackbarHostState,
    canUndoWater: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit = {},
    onWater: () -> Unit = {},
    onUndoWater: () -> Unit = {},
    onPostpone: () -> Unit = {},
    onArchive: () -> Unit = {},
    onSell: (String, Long) -> Unit = { _, _ -> },
    onDelete: () -> Unit = {},
    readOnly: Boolean = false,
) {
    BackHandler(onBack = onBack)

    var menuExpanded by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
    var confirmSell by remember { mutableStateOf(false) }
    var salePriceInput by remember { mutableStateOf("") }
    var saleDateEpochDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var showSaleDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val state = plant.wateringState()
    // У проданного растения поливы из истории не показываем — оно уже не в саду.
    val visibleHistory = if (plant.sold) {
        history.filterNot { it.type == HistoryType.WATERED }
    } else {
        history
    }
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM", ruLocale) }
    val saleDateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM yyyy", ruLocale) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = MaterialTheme.shapes.medium,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionContentColor = MaterialTheme.colorScheme.primary,
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (readOnly) "Просмотр" else "Растение",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                },
                actions = {
                    if (!readOnly) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Редактировать",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Ещё",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("В продажу") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Sell, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        salePriceInput = ""
                                        saleDateEpochDay = LocalDate.now().toEpochDay()
                                        confirmSell = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("В архив") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Archive, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        confirmArchive = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Удалить растение") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        confirmDelete = true
                                    },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { HeroPhoto(plant) }
            item { PlantHeader(plant) }
            if (plant.sold) {
                item { SoldCard(plant = plant, dateFormatter = saleDateFormatter) }
            } else {
                item {
                    WateringCard(
                        plant = plant,
                        state = state,
                        dateFormatter = dateFormatter,
                    )
                }
            }
            if (!readOnly) {
                item {
                    WaterButton(
                        watered = state.wateredToday,
                        canUndo = canUndoWater,
                        onWater = onWater,
                        onUndoWater = onUndoWater,
                    )
                }
                if (plant.remindersEnabled) {
                    item {
                        OutlinedButton(
                            onClick = onPostpone,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Отложить полив", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "ИСТОРИЯ РАСТЕНИЯ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            if (visibleHistory.isEmpty()) {
                item { EmptyHistory() }
            } else {
                items(visibleHistory, key = { it.id }) { entry ->
                    HistoryItem(
                        entry = entry,
                        dateFormatter = dateFormatter,
                        timeFormatter = timeFormatter,
                    )
                }
            }
        }
    }

    if (confirmArchive) {
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            title = { Text("Убрать в архив?") },
            text = {
                Text(
                    "«${plant.name}» исчезнет из сада, напоминания отключатся. " +
                        "История сохранится, растение можно вернуть из «Настройки → Архив».",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmArchive = false
                        onArchive()
                    },
                ) { Text("В архив") }
            },
            dismissButton = {
                TextButton(onClick = { confirmArchive = false }) { Text("Отмена") }
            },
        )
    }

    if (confirmSell) {
        AlertDialog(
            onDismissRequest = { confirmSell = false },
            title = { Text("Выставить на продажу?") },
            text = {
                Column {
                    Text(
                        "«${plant.name}» исчезнет из сада, напоминания отключатся. " +
                            "История сохранится, растение можно вернуть из «Настройки → Продажи».",
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = salePriceInput,
                        onValueChange = { if (it.length <= 40) salePriceInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Стоимость") },
                        placeholder = { Text("Например, 1500") },
                        suffix = { Text("₽") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(16.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    val selectedSaleDate = LocalDate.ofEpochDay(saleDateEpochDay)
                    val selectedSaleDateText = if (selectedSaleDate == LocalDate.now()) {
                        "Сегодня, ${selectedSaleDate.format(saleDateFormatter)}"
                    } else {
                        selectedSaleDate.format(saleDateFormatter)
                    }
                    Surface(
                        onClick = { showSaleDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Дата продажи",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = selectedSaleDateText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Изменить дату",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = salePriceInput.isNotBlank(),
                    onClick = {
                        confirmSell = false
                        onSell(
                            salePriceInput.trim(),
                            saleTimestampFor(LocalDate.ofEpochDay(saleDateEpochDay)),
                        )
                    },
                ) { Text("В продажу") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSell = false }) { Text("Отмена") }
            },
        )
    }

    if (showSaleDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(saleDateEpochDay)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showSaleDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            saleDateEpochDay = date.toEpochDay()
                        }
                        showSaleDatePicker = false
                    },
                ) { Text("Готово") }
            },
            dismissButton = {
                TextButton(onClick = { showSaleDatePicker = false }) { Text("Отмена") }
            },
        ) {
            DatePicker(state = dateState)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить растение?") },
            text = {
                Text(
                    "«${plant.name}» и вся история ухода будут удалены без возможности " +
                        "восстановления. Фотография тоже удалится.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun HeroPhoto(plant: PlantUi) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(330.dp)
            .clip(shape)
            .background(Brush.linearGradient(plant.placeholderColors))
            .border(1.dp, MaterialTheme.colorScheme.outline, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (plant.photoPath != null) {
            LocalPhoto(
                path = plant.photoPath,
                contentDescription = "Фото ${plant.name}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.LocalFlorist,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Фото не добавлено",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlantHeader(plant: PlantUi) {
    Column {
        Text(
            text = plant.name,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (!plant.species.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = plant.species,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!plant.location.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Place,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = plant.location,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SoldCard(
    plant: PlantUi,
    dateFormatter: DateTimeFormatter,
) {
    val price = formatSalePrice(plant.salePrice)
    val soldDate = plant.soldAt?.let {
        Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Продано",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(14.dp))

            if (price != null) {
                DetailRow(
                    icon = Icons.Rounded.Sell,
                    label = "Стоимость",
                    value = price,
                )
                Spacer(Modifier.height(12.dp))
            }
            DetailRow(
                icon = Icons.Rounded.CalendarMonth,
                label = "Дата продажи",
                value = soldDate?.format(dateFormatter) ?: "Не указана",
            )

            if (!plant.note.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = plant.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WateringCard(
    plant: PlantUi,
    state: WateringState,
    dateFormatter: DateTimeFormatter,
) {
    val statusColor = when {
        plant.sold || plant.archived -> MaterialTheme.colorScheme.onSurfaceVariant
        state.status == WateringStatus.OVERDUE -> MaterialTheme.colorScheme.tertiary
        state.status == WateringStatus.TODAY -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusText = when {
        plant.sold -> "В продаже"
        plant.archived -> "В архиве"
        else -> state.text
    }
    val timeText = String.format(Locale.ROOT, "%02d:%02d", plant.reminderHour, plant.reminderMinute)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleMedium,
                    color = statusColor,
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(14.dp))

            DetailRow(
                icon = Icons.Rounded.CalendarMonth,
                label = "Следующий полив",
                value = "${plant.nextWatering.format(dateFormatter)}, $timeText",
            )
            Spacer(Modifier.height(12.dp))
            DetailRow(
                icon = Icons.Rounded.Repeat,
                label = "Периодичность",
                value = intervalText(plant.intervalDays),
            )
            Spacer(Modifier.height(12.dp))
            DetailRow(
                icon = Icons.Rounded.WaterDrop,
                label = "Последний полив",
                value = plant.lastWatered?.format(dateFormatter) ?: "Не отмечен",
            )

            if (!plant.remindersEnabled || plant.archived || plant.sold) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Напоминания отключены",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!plant.note.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = plant.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun WaterButton(
    watered: Boolean,
    canUndo: Boolean,
    onWater: () -> Unit,
    onUndoWater: () -> Unit,
) {
    if (!watered) {
        Button(
            onClick = onWater,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Полить сейчас", style = MaterialTheme.typography.labelLarge)
        }
    } else if (canUndo) {
        Surface(
            onClick = onUndoWater,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Полито · нажми, чтобы отменить",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    } else {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Полито сегодня",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun HistoryItem(
    entry: HistoryEntry,
    dateFormatter: DateTimeFormatter,
    timeFormatter: DateTimeFormatter,
) {
    val (icon, label) = when (entry.type) {
        HistoryType.WATERED -> Icons.Rounded.WaterDrop to "Полив"
        HistoryType.ADDED -> Icons.Rounded.Add to "Добавлено растение"
        HistoryType.NOTE -> Icons.Rounded.EditNote to (entry.note ?: "Заметка")
        HistoryType.SCHEDULE -> Icons.Rounded.Schedule to "Изменён график"
        HistoryType.ARCHIVED -> Icons.Rounded.Archive to "Убрано в архив"
        HistoryType.SOLD -> Icons.Rounded.Sell to (
            formatSalePrice(entry.note)?.let { "Продано за $it" } ?: "Продано"
        )
        HistoryType.POSTPONED -> Icons.Rounded.Schedule to
            postponedHistoryLabel(entry.note, dateFormatter)
        HistoryType.RESTORED -> Icons.Rounded.Restore to "Возвращено в сад"
        HistoryType.UNKNOWN -> Icons.Rounded.History to "Событие"
    }
    val moment = entry.moment.atZone(ZoneId.systemDefault()).toLocalDateTime()
    val dateText = if (moment.toLocalDate() == LocalDate.now()) {
        "Сегодня, ${moment.format(timeFormatter)}"
    } else {
        "${moment.format(dateFormatter)}, ${moment.format(timeFormatter)}"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (entry.type == HistoryType.WATERED) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyHistory() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Пока нет событий",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun intervalText(days: Int): String = when {
    days == 1 -> "Каждый день"
    days % 10 == 1 && days % 100 != 11 -> "Каждые $days день"
    else -> "Каждые $days ${pluralRu(days, "день", "дня", "дней")}"
}
