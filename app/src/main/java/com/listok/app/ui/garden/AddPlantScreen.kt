package com.listok.app.ui.garden

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.listok.app.ui.common.LocalPhoto
import com.listok.app.ui.common.importPlantPhoto
import com.listok.app.ui.common.pluralRu
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

private enum class LastWateredMode { TODAY, DATE, UNKNOWN }

private val TimePresets = listOf(15 to 0)

/** Быстрый выбор периодичности; 7 дней намеренно нет — только через «Свой интервал». */
private val IntervalPresets = listOf(5, 6)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddPlantScreen(
    plant: PlantUi? = null,
    /** Добавление сразу в продажи: без напоминаний, с ценой и датой продажи. */
    saleMode: Boolean = false,
    onBack: () -> Unit,
    onSave: (PlantUi) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by rememberSaveable { mutableStateOf(plant?.name ?: "") }
    var species by rememberSaveable { mutableStateOf(plant?.species ?: "") }
    var note by rememberSaveable { mutableStateOf(plant?.note ?: "") }
    var photoPath by rememberSaveable { mutableStateOf(plant?.photoPath) }
    var salePrice by rememberSaveable { mutableStateOf(plant?.salePrice ?: "") }
    var saleDateEpochDay by rememberSaveable {
        mutableLongStateOf(
            plant?.soldAt?.let { saleDateFromTimestamp(it).toEpochDay() }
                ?: LocalDate.now().toEpochDay(),
        )
    }

    var remindersEnabled by rememberSaveable {
        mutableStateOf(plant?.remindersEnabled ?: true)
    }
    var intervalDays by rememberSaveable { mutableIntStateOf(plant?.intervalDays ?: 5) }
    var timeHour by rememberSaveable { mutableIntStateOf(plant?.reminderHour ?: 15) }
    var timeMinute by rememberSaveable { mutableIntStateOf(plant?.reminderMinute ?: 0) }
    val initialLastWatered = plant?.lastWatered
    var lastWateredEpochDay by rememberSaveable {
        mutableLongStateOf(initialLastWatered?.toEpochDay() ?: LocalDate.now().toEpochDay())
    }
    var lastWateredMode by rememberSaveable {
        mutableStateOf(
            when {
                plant == null -> LastWateredMode.TODAY
                initialLastWatered == null -> LastWateredMode.UNKNOWN
                initialLastWatered == LocalDate.now() -> LastWateredMode.TODAY
                else -> LastWateredMode.DATE
            },
        )
    }

    var showIntervalDialog by remember { mutableStateOf(false) }
    var intervalInput by remember { mutableStateOf(intervalDays.toString()) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showSaleDatePicker by remember { mutableStateOf(false) }

    var cameraFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                importPlantPhoto(context, uri)?.let { photoPath = it }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = cameraFile
        if (success && file != null) {
            scope.launch {
                importPlantPhoto(context, file)?.let { photoPath = it }
                file.delete()
            }
        } else {
            file?.delete()
        }
    }

    fun launchCamera() {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File.createTempFile("shot_", ".jpg", dir)
        cameraFile = file
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        cameraLauncher.launch(uri)
    }

    val lastWatered = LocalDate.ofEpochDay(lastWateredEpochDay)
    val nextWatering = lastWatered.plusDays(intervalDays.toLong())
    val daysUntil = ChronoUnit.DAYS.between(LocalDate.now(), nextWatering)
    val timeText = String.format(Locale.ROOT, "%02d:%02d", timeHour, timeMinute)
    val ruLocale = Locale.forLanguageTag("ru")
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM", ruLocale) }
    val saleDateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM yyyy", ruLocale) }
    val saleDate = LocalDate.ofEpochDay(saleDateEpochDay)
    val saleDateText = if (saleDate == LocalDate.now()) {
        "Сегодня, ${saleDate.format(saleDateFormatter)}"
    } else {
        saleDate.format(saleDateFormatter)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            saleMode -> "Новая продажа"
                            plant == null -> "Новое растение"
                            else -> "Редактировать"
                        },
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp)
                        .navigationBarsPadding(),
                ) {
                    Button(
                        onClick = {
                            val resolved = buildPlant(
                                name = name,
                                species = species,
                                location = plant?.location ?: "",
                                note = note,
                                photoPath = photoPath,
                                remindersEnabled = remindersEnabled,
                                intervalDays = intervalDays,
                                hour = timeHour,
                                minute = timeMinute,
                                lastWatered = if (lastWateredMode == LastWateredMode.UNKNOWN) null else lastWatered,
                                existing = plant,
                            ).let { built ->
                                if (saleMode) {
                                    built.copy(
                                        sold = true,
                                        salePrice = salePrice.trim().ifBlank { null },
                                        soldAt = saleTimestampFor(saleDate),
                                    )
                                } else {
                                    built
                                }
                            }
                            onSave(resolved)
                        },
                        enabled = name.isNotBlank() && (!saleMode || salePrice.isNotBlank()),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Text(
                            text = when {
                                saleMode -> "Добавить в продажи"
                                plant == null -> "Добавить растение"
                                else -> "Сохранить"
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                PhotoBlock(
                    photoPath = photoPath,
                    onGallery = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onCamera = ::launchCamera,
                    onRemove = { photoPath = null },
                )
            }

            item { SectionLabel("ОСНОВНОЕ") }

            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Имя растения") },
                    placeholder = { Text("Например, Монстера") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = species,
                        onValueChange = { species = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Вид") },
                        placeholder = { Text("Monstera deliciosa") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Заметка") },
                    placeholder = { Text("Необязательно") },
                    minLines = 2,
                    shape = RoundedCornerShape(16.dp),
                )
            }

            if (saleMode) {
                item { SectionLabel("ПРОДАЖА") }

                item {
                    OutlinedTextField(
                        value = salePrice,
                        onValueChange = { salePrice = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Стоимость") },
                        placeholder = { Text("Например, 1500") },
                        suffix = { Text("₽") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(16.dp),
                    )
                }

                item {
                    Surface(
                        onClick = { showSaleDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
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
                                    text = saleDateText,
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
            } else {

                item {
                    Spacer(Modifier.height(2.dp))
                    ReminderSwitch(
                        enabled = remindersEnabled,
                        onEnabledChange = { remindersEnabled = it },
                    )
                }

                if (remindersEnabled) {
                    item { SectionLabel("КАК ЧАСТО ПОЛИВАТЬ") }

                    item {
                        IntervalChips(
                            intervalDays = intervalDays,
                            onSelect = { intervalDays = it },
                            onCustomClick = {
                                intervalInput = intervalDays.toString()
                                showIntervalDialog = true
                            },
                        )
                    }

                    item { SectionLabel("ВРЕМЯ НАПОМИНАНИЯ") }

                    item {
                        TimeChips(
                            hour = timeHour,
                            minute = timeMinute,
                            onSelect = { h, m ->
                                timeHour = h
                                timeMinute = m
                            },
                            onCustomClick = { showTimePicker = true },
                        )
                    }

                    item { SectionLabel("ПОСЛЕДНИЙ ПОЛИВ") }

                    item {
                        LastWateredChips(
                            mode = lastWateredMode,
                            onToday = {
                                lastWateredMode = LastWateredMode.TODAY
                                lastWateredEpochDay = LocalDate.now().toEpochDay()
                            },
                            onPickDate = { showDatePicker = true },
                            onUnknown = {
                                lastWateredMode = LastWateredMode.UNKNOWN
                                lastWateredEpochDay = LocalDate.now().toEpochDay()
                            },
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = when (lastWateredMode) {
                                LastWateredMode.TODAY -> "Полито сегодня"
                                LastWateredMode.DATE -> "Полито ${lastWatered.format(dateFormatter)}"
                                LastWateredMode.UNKNOWN -> "Не помню — отсчёт начинается с сегодня"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    item {
                        NextWateringCard(
                            nextDate = nextWatering,
                            timeText = timeText,
                            daysUntil = daysUntil,
                            dateFormatter = dateFormatter,
                        )
                    }
                } else {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                            ),
                        ) {
                            Text(
                                text = "Напоминания выключены — можно включить позже на странице растения.",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showIntervalDialog) {
        val parsed = intervalInput.toIntOrNull()
        val valid = parsed != null && parsed in 1..365
        AlertDialog(
            onDismissRequest = { showIntervalDialog = false },
            title = { Text("Свой интервал") },
            text = {
                Column {
                    Text(
                        text = "Сколько дней между поливами?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = intervalInput,
                        onValueChange = { input ->
                            if (input.length <= 3 && input.all { it.isDigit() }) {
                                intervalInput = input
                            }
                        },
                        label = { Text("Дней (1–365)") },
                        singleLine = true,
                        isError = intervalInput.isNotEmpty() && !valid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        intervalDays = parsed!!
                        showIntervalDialog = false
                    },
                    enabled = valid,
                ) { Text("Готово") }
            },
            dismissButton = {
                TextButton(onClick = { showIntervalDialog = false }) { Text("Отмена") }
            },
        )
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = timeHour,
            initialMinute = timeMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Время напоминания") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        timeHour = timeState.hour
                        timeMinute = timeState.minute
                        showTimePicker = false
                    },
                ) { Text("Готово") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Отмена") }
            },
        )
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = lastWatered
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            lastWateredEpochDay = date.toEpochDay()
                            lastWateredMode = LastWateredMode.DATE
                        }
                        showDatePicker = false
                    },
                ) { Text("Готово") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
            },
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showSaleDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = saleDate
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
}

@Composable
private fun PhotoBlock(
    photoPath: String?,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
    onRemove: () -> Unit,
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.45f)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF21301C), Color(0xFF111A0F)),
                    ),
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(28.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (photoPath != null) {
                LocalPhoto(
                    path = photoPath,
                    contentDescription = "Фото растения",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFlorist,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Добавьте фото",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Необязательно, но с ним приятнее",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallAction(
                icon = Icons.Rounded.PhotoLibrary,
                label = "Галерея",
                onClick = onGallery,
            )
            SmallAction(
                icon = Icons.Rounded.PhotoCamera,
                label = "Камера",
                onClick = onCamera,
            )
            if (photoPath != null) {
                SmallAction(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Удалить",
                    onClick = onRemove,
                )
            }
        }
    }
}

@Composable
private fun SmallAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        letterSpacing = 1.4.sp,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun ReminderSwitch(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Напоминать о поливе",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Индивидуальный график",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = enabled, onCheckedChange = onEnabledChange)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntervalChips(
    intervalDays: Int,
    onSelect: (Int) -> Unit,
    onCustomClick: () -> Unit,
) {
    val isPreset = intervalDays in IntervalPresets
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IntervalPresets.forEach { days ->
            ChoiceChip(
                label = "$days ${pluralRu(days, "день", "дня", "дней")}",
                selected = intervalDays == days,
                onClick = { onSelect(days) },
            )
        }
        ChoiceChip(
            label = if (isPreset) {
                "Свой интервал"
            } else {
                "$intervalDays ${pluralRu(intervalDays, "день", "дня", "дней")}"
            },
            selected = !isPreset,
            onClick = onCustomClick,
            leadingIcon = Icons.Rounded.Edit,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeChips(
    hour: Int,
    minute: Int,
    onSelect: (Int, Int) -> Unit,
    onCustomClick: () -> Unit,
) {
    val isPreset = (hour to minute) in TimePresets
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TimePresets.forEach { preset ->
            ChoiceChip(
                label = "День · ${String.format(Locale.ROOT, "%02d:%02d", preset.first, preset.second)}",
                selected = hour == preset.first && minute == preset.second,
                onClick = { onSelect(preset.first, preset.second) },
            )
        }
        ChoiceChip(
            label = if (isPreset) {
                "Своё время"
            } else {
                String.format(Locale.ROOT, "%02d:%02d", hour, minute)
            },
            selected = !isPreset,
            onClick = onCustomClick,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LastWateredChips(
    mode: LastWateredMode,
    onToday: () -> Unit,
    onPickDate: () -> Unit,
    onUnknown: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceChip(
            label = "Сегодня",
            selected = mode == LastWateredMode.TODAY,
            onClick = onToday,
        )
        ChoiceChip(
            label = "Выбрать дату",
            selected = mode == LastWateredMode.DATE,
            onClick = onPickDate,
            leadingIcon = Icons.Rounded.CalendarMonth,
        )
        ChoiceChip(
            label = "Не помню",
            selected = mode == LastWateredMode.UNKNOWN,
            onClick = onUnknown,
        )
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        },
        leadingIcon = if (leadingIcon != null) {
            {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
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
private fun NextWateringCard(
    nextDate: LocalDate,
    timeText: String,
    daysUntil: Long,
    dateFormatter: DateTimeFormatter,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Первое напоминание",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 0.8.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${nextDate.format(dateFormatter)}, $timeText",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        daysUntil < 0 -> "Уже просрочено на ${-daysUntil} ${pluralRu((-daysUntil).toInt(), "день", "дня", "дней")}"
                        daysUntil == 0L -> "Сегодня"
                        else -> "Через $daysUntil ${pluralRu(daysUntil.toInt(), "день", "дня", "дней")}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun buildPlant(
    name: String,
    species: String,
    location: String,
    note: String,
    photoPath: String?,
    remindersEnabled: Boolean,
    intervalDays: Int,
    hour: Int,
    minute: Int,
    lastWatered: LocalDate?,
    existing: PlantUi? = null,
): PlantUi {
    val today = LocalDate.now()
    val start = lastWatered ?: today

    return PlantUi(
        id = existing?.id ?: UUID.randomUUID().toString(),
        name = name.trim(),
        species = species.trim().ifBlank { null },
        photoRes = null,
        photoPath = photoPath,
        location = location.trim().ifBlank { null },
        note = note.trim().ifBlank { null },
        placeholderColors = existing?.placeholderColors
            ?: listOf(Color(0xFF24351D), Color(0xFF111A0F)),
        intervalDays = intervalDays,
        reminderHour = hour,
        reminderMinute = minute,
        nextWatering = start.plusDays(intervalDays.toLong()),
        lastWatered = lastWatered,
        remindersEnabled = remindersEnabled,
    )
}
