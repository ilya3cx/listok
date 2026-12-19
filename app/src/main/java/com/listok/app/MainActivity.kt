package com.listok.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.listok.app.data.PlantRepository
import com.listok.app.ui.garden.AddPlantScreen
import com.listok.app.ui.garden.GardenFilter
import com.listok.app.ui.garden.GardenScreen
import com.listok.app.ui.garden.PlantDetailScreen
import com.listok.app.ui.garden.PlantUi
import com.listok.app.ui.garden.PostponeDialog
import com.listok.app.ui.common.pluralRu
import com.listok.app.notification.NotificationHelper
import com.listok.app.ui.archive.ArchiveScreen
import com.listok.app.ui.history.HistoryScreen
import com.listok.app.ui.sales.SalesScreen
import com.listok.app.ui.settings.SettingsScreen
import com.listok.app.ui.theme.AccentOption
import com.listok.app.ui.theme.ListokTheme
import com.listok.app.ui.theme.accentOption
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var postponeLaunch by mutableStateOf<PostponeLaunch?>(null)
    private var openDueLaunch by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        postponeLaunch = parsePostponeLaunch(intent)
        openDueLaunch = parseOpenDue(intent)
        setContent {
            ListokApp(
                postponeLaunch = postponeLaunch,
                onPostponeLaunchConsumed = { postponeLaunch = null },
                openDueLaunch = openDueLaunch,
                onOpenDueLaunchConsumed = { openDueLaunch = false },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parsePostponeLaunch(intent)?.let { postponeLaunch = it }
        if (parseOpenDue(intent)) openDueLaunch = true
    }
}

private data class PostponeLaunch(
    val plantId: String? = null,
    val allDue: Boolean = false,
)

private fun parsePostponeLaunch(intent: Intent?): PostponeLaunch? {
    if (intent == null) return null
    val allDue = intent.getBooleanExtra(NotificationHelper.EXTRA_POSTPONE_ALL_DUE, false)
    val plantId = intent.getStringExtra(NotificationHelper.EXTRA_POSTPONE_PLANT_ID)
    if (!allDue && plantId == null) return null
    intent.removeExtra(NotificationHelper.EXTRA_POSTPONE_ALL_DUE)
    intent.removeExtra(NotificationHelper.EXTRA_POSTPONE_PLANT_ID)
    return PostponeLaunch(
        plantId = if (allDue) null else plantId,
        allDue = allDue,
    )
}

private fun parseOpenDue(intent: Intent?): Boolean {
    if (intent == null) return false
    val openDue = intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_DUE, false)
    intent.removeExtra(NotificationHelper.EXTRA_OPEN_DUE)
    return openDue
}

private enum class Tab(val label: String, val icon: ImageVector) {
    GARDEN("Сад", Icons.Rounded.LocalFlorist),
    HISTORY("История", Icons.Rounded.History),
    SETTINGS("Настройки", Icons.Rounded.Settings),
}

@Composable
private fun ListokApp(
    postponeLaunch: PostponeLaunch?,
    onPostponeLaunchConsumed: () -> Unit,
    openDueLaunch: Boolean,
    onOpenDueLaunchConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val settingsPrefs = remember {
        context.getSharedPreferences("listok_settings", Context.MODE_PRIVATE)
    }
    var accentKey by rememberSaveable {
        mutableStateOf(settingsPrefs.getString(KEY_ACCENT, "lime") ?: "lime")
    }
    val accent = remember(accentKey) { accentOption(accentKey) }
    val scope = rememberCoroutineScope()
    val repository = remember { PlantRepository(context) }
    val plants by repository.plants.collectAsState(initial = emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    var postponePlantId by rememberSaveable { mutableStateOf<String?>(null) }
    var postponeAllDue by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(postponeLaunch) {
        val launch = postponeLaunch ?: return@LaunchedEffect
        postponeAllDue = launch.allDue
        postponePlantId = if (launch.allDue) null else launch.plantId
        onPostponeLaunchConsumed()
    }

    val postponedPlant = postponePlantId?.let { id -> plants.firstOrNull { it.id == id } }
    val showPostponeDialog = postponeAllDue || postponedPlant != null
    val today = LocalDate.now()
    val postponeBaseDate = if (postponeAllDue) {
        today
    } else {
        postponedPlant?.let { plant ->
            if (plant.nextWatering.isBefore(today)) today else plant.nextWatering
        }
    }
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    val snackbarDateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM", ruLocale) }

    ListokTheme(accent = accent) {
        ListokContent(
            accent = accent,
            onAccentSelect = { option ->
                accentKey = option.key
                settingsPrefs.edit().putString(KEY_ACCENT, option.key).apply()
            },
            snackbarHostState = snackbarHostState,
            onPostponePlant = { plant ->
                postponeAllDue = false
                postponePlantId = plant.id
            },
            openDue = openDueLaunch,
            onOpenDueConsumed = onOpenDueLaunchConsumed,
        )

        if (showPostponeDialog && postponeBaseDate != null) {
            PostponeDialog(
                plantName = postponedPlant?.name,
                allDue = postponeAllDue,
                baseDate = postponeBaseDate,
                onDismiss = {
                    postponeAllDue = false
                    postponePlantId = null
                },
                onConfirm = { days ->
                    val allDue = postponeAllDue
                    val plantId = postponePlantId
                    val plantName = postponedPlant?.name
                    postponeAllDue = false
                    postponePlantId = null
                    scope.launch {
                        val ids = if (allDue) {
                            NotificationHelper.duePlants(context).map { it.id }
                        } else {
                            listOfNotNull(plantId)
                        }
                        if (ids.isEmpty()) return@launch
                        val shifted = repository.postponePlants(ids, days)
                        val message = when {
                            shifted.isEmpty() -> "Не удалось отложить полив"
                            allDue -> {
                                val until = shifted.values.maxOrNull()
                                "Полив отложен: ${shifted.size} ${
                                    pluralRu(shifted.size, "растение", "растения", "растений")
                                } · до ${until?.format(snackbarDateFormatter)}"
                            }
                            else -> {
                                val until = shifted[plantId]?.format(snackbarDateFormatter)
                                "«${plantName ?: "Растение"}»: полив отложен до $until"
                            }
                        }
                        snackbarHostState.showSnackbar(
                            message = message,
                            duration = SnackbarDuration.Short,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun ListokContent(
    accent: AccentOption,
    onAccentSelect: (AccentOption) -> Unit,
    snackbarHostState: SnackbarHostState,
    onPostponePlant: (PlantUi) -> Unit,
    openDue: Boolean,
    onOpenDueConsumed: () -> Unit,
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showAddPlant by rememberSaveable { mutableStateOf(false) }
    var editingPlantId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailPlantId by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    var showSales by rememberSaveable { mutableStateOf(false) }
    var showAddSale by rememberSaveable { mutableStateOf(false) }
    var previewPlantId by rememberSaveable { mutableStateOf<String?>(null) }
    var gardenFilter by rememberSaveable { mutableStateOf(GardenFilter.ALL) }
    val tabs = remember { listOf(Tab.GARDEN, Tab.HISTORY, Tab.SETTINGS) }
    val currentTab = tabs[tabIndex]
    val scope = rememberCoroutineScope()

    val context = LocalContext.current
    val repository = remember { PlantRepository(context) }
    val plants by repository.plants.collectAsState(initial = emptyList())
    val history by repository.history.collectAsState(initial = emptyList())
    val archivedPlants by repository.archivedPlants.collectAsState(initial = emptyList())
    val soldPlants by repository.soldPlants.collectAsState(initial = emptyList())

    LaunchedEffect(openDue) {
        if (!openDue) return@LaunchedEffect
        tabIndex = 0
        gardenFilter = GardenFilter.DUE
        showAddPlant = false
        editingPlantId = null
        showAddSale = false
        previewPlantId = null
        showArchive = false
        showSales = false
        detailPlantId = null
        onOpenDueConsumed()
    }

    val notificationPrefs = remember {
        context.getSharedPreferences("listok_notifications", Context.MODE_PRIVATE)
    }
    val tabStateHolder = rememberSaveableStateHolder()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    repository.writeBackup(stream)
                } ?: error("Не удалось открыть файл для записи")
            }
            snackbarHostState.showSnackbar(
                message = result.fold(
                    onSuccess = { count -> "Копия сохранена: растений — $count" },
                    onFailure = { "Не удалось сохранить копию" },
                ),
                duration = SnackbarDuration.Short,
            )
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    repository.restoreBackup(stream)
                } ?: error("Не удалось открыть файл")
            }
            snackbarHostState.showSnackbar(
                message = result.fold(
                    onSuccess = { count -> "Восстановлено растений: $count" },
                    onFailure = { "Не удалось восстановить копию" },
                ),
                duration = SnackbarDuration.Long,
            )
        }
    }

    LaunchedEffect(Unit) {
        repository.rescheduleAllReminders()
        NotificationHelper.refresh(context)

        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED

        if (needsPermission && !notificationPrefs.getBoolean("asked", false)) {
            notificationPrefs.edit().putBoolean("asked", true).apply()
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val editingPlant = editingPlantId?.let { id -> plants.firstOrNull { it.id == id } }

    if (showAddPlant || editingPlant != null) {
        AddPlantScreen(
            plant = editingPlant,
            onBack = {
                showAddPlant = false
                editingPlantId = null
            },
            onSave = { plant ->
                val isNew = showAddPlant
                showAddPlant = false
                editingPlantId = null
                scope.launch {
                    if (isNew) {
                        repository.addPlant(plant)
                    } else {
                        repository.updatePlant(plant)
                    }
                    snackbarHostState.showSnackbar(
                        message = if (isNew) {
                            "«${plant.name}» добавлено"
                        } else {
                            "«${plant.name}» сохранено"
                        },
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
        return
    }

    if (showAddSale) {
        AddPlantScreen(
            saleMode = true,
            onBack = { showAddSale = false },
            onSave = { plant ->
                showAddSale = false
                scope.launch {
                    repository.addSoldPlant(plant)
                    snackbarHostState.showSnackbar(
                        message = "«${plant.name}» добавлено в продажи",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
        return
    }

    val waterPlant: (PlantUi) -> Unit = { plant ->
        scope.launch {
            repository.water(plant.id)
        }
    }

    val undoWaterPlant: (PlantUi) -> Unit = { plant ->
        scope.launch {
            repository.undoLastWatering(plant.id)
        }
    }

    val previewPlant = previewPlantId?.let { id ->
        archivedPlants.firstOrNull { it.id == id } ?: soldPlants.firstOrNull { it.id == id }
    }

    if ((showArchive || showSales) && previewPlant != null) {
        val previewHistory by remember(previewPlant.id) {
            repository.historyForPlant(previewPlant.id)
        }.collectAsState(initial = emptyList())

        PlantDetailScreen(
            plant = previewPlant,
            history = previewHistory,
            snackbarHostState = snackbarHostState,
            canUndoWater = false,
            onBack = { previewPlantId = null },
            readOnly = true,
        )
        return
    }

    if (showArchive) {
        ArchiveScreen(
            plants = archivedPlants,
            onBack = {
                previewPlantId = null
                showArchive = false
            },
            onOpenPlant = { previewPlantId = it.id },
            onRestore = { plant ->
                scope.launch {
                    repository.restorePlant(plant.id)
                    snackbarHostState.showSnackbar(
                        message = "«${plant.name}» вернулось в сад",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDelete = { plant ->
                scope.launch {
                    repository.deletePlant(plant.id)
                    snackbarHostState.showSnackbar(
                        message = "«${plant.name}» удалено",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
        return
    }

    if (showSales) {
        SalesScreen(
            plants = soldPlants,
            onBack = {
                previewPlantId = null
                showSales = false
            },
            onOpenPlant = { previewPlantId = it.id },
            onRestore = { plant ->
                scope.launch {
                    repository.restorePlant(plant.id)
                    snackbarHostState.showSnackbar(
                        message = "«${plant.name}» вернулось в сад",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDelete = { plant ->
                scope.launch {
                    repository.deletePlant(plant.id)
                    snackbarHostState.showSnackbar(
                        message = "«${plant.name}» удалено",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onAddSale = { showAddSale = true },
        )
        return
    }

    val detailPlant = detailPlantId?.let { id -> plants.firstOrNull { it.id == id } }

    if (detailPlant != null) {
        val detailHistory by remember(detailPlant.id) {
            repository.historyForPlant(detailPlant.id)
        }.collectAsState(initial = emptyList())
        var canUndoWater by remember(detailPlant.id) { mutableStateOf(false) }

        LaunchedEffect(detailPlant.id, detailPlant.lastWatered, detailHistory.size) {
            canUndoWater = repository.canUndoWatering(detailPlant.id)
        }

        PlantDetailScreen(
            plant = detailPlant,
            history = detailHistory,
            snackbarHostState = snackbarHostState,
            canUndoWater = canUndoWater,
            onBack = { detailPlantId = null },
            onEdit = { editingPlantId = detailPlant.id },
            onWater = { waterPlant(detailPlant) },
            onUndoWater = { undoWaterPlant(detailPlant) },
            onPostpone = { onPostponePlant(detailPlant) },
            onArchive = {
                scope.launch {
                    repository.archivePlant(detailPlant.id)
                    detailPlantId = null
                    snackbarHostState.showSnackbar(
                        message = "«${detailPlant.name}» в архиве",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onSell = { price, soldAt ->
                scope.launch {
                    repository.sellPlant(detailPlant.id, price, soldAt)
                    detailPlantId = null
                    snackbarHostState.showSnackbar(
                        message = "«${detailPlant.name}» в продаже",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
            onDelete = {
                scope.launch {
                    repository.deletePlant(detailPlant.id)
                    detailPlantId = null
                    snackbarHostState.showSnackbar(
                        message = "«${detailPlant.name}» удалено",
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
        return
    }

    // Системный «назад» с вкладок «История» и «Настройки» возвращает в сад.
    BackHandler(enabled = tabIndex != 0) { tabIndex = 0 }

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
        bottomBar = {
            Column {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline,
                    thickness = 0.5.dp,
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = index == tabIndex,
                            onClick = { tabIndex = index },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Сохраняем состояние вкладок: вид списка, сортировку, фильтр и прокрутку.
            tabStateHolder.SaveableStateProvider(currentTab.name) {
                when (currentTab) {
                    Tab.GARDEN -> GardenScreen(
                        plants = plants,
                        snackbarHostState = snackbarHostState,
                        filter = gardenFilter,
                        onFilterSelect = { gardenFilter = it },
                        onOpenDue = { gardenFilter = GardenFilter.DUE },
                        onAddPlant = { showAddPlant = true },
                        onOpenPlant = { detailPlantId = it.id },
                        onWater = waterPlant,
                        onUndoWater = undoWaterPlant,
                        onPostpone = onPostponePlant,
                    )

                    Tab.HISTORY -> HistoryScreen(entries = history)

                    Tab.SETTINGS -> SettingsScreen(
                        accent = accent,
                        onAccentSelect = onAccentSelect,
                        archivedCount = archivedPlants.size,
                        onOpenArchive = { showArchive = true },
                        soldCount = soldPlants.size,
                        onOpenSales = { showSales = true },
                        onExportBackup = {
                            exportBackupLauncher.launch("listok-backup-${LocalDate.now()}.zip")
                        },
                        onImportBackup = { importBackupLauncher.launch(arrayOf("*/*")) },
                    )
                }
            }
        }
    }
}

private const val KEY_ACCENT = "accent"
