package com.listok.app.ui.archive

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.runtime.Composable
import com.listok.app.ui.common.PlantCollectionScreen
import com.listok.app.ui.garden.PlantUi

/** Архив: растения скрыты из сада, история сохранена, напоминания выключены. */
@Composable
fun ArchiveScreen(
    plants: List<PlantUi>,
    onBack: () -> Unit,
    onOpenPlant: (PlantUi) -> Unit,
    onRestore: (PlantUi) -> Unit,
    onDelete: (PlantUi) -> Unit,
) {
    PlantCollectionScreen(
        title = "Архив",
        plants = plants,
        summary = "в архиве · напоминания отключены",
        emptyTitle = "Архив пуст",
        emptySubtitle = "Сюда попадают растения, убранные со страницы растения",
        emptyIcon = Icons.Rounded.Archive,
        placeholderIcon = Icons.Rounded.Archive,
        onBack = onBack,
        onOpenPlant = onOpenPlant,
        onRestore = onRestore,
        onDelete = onDelete,
    )
}
