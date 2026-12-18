package com.listok.app.ui.sales

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.runtime.Composable
import com.listok.app.ui.common.PlantCollectionScreen
import com.listok.app.ui.garden.PlantUi
import com.listok.app.ui.garden.salePriceValue

/** Продажи: растения выставлены на продажу, напоминания выключены. */
@Composable
fun SalesScreen(
    plants: List<PlantUi>,
    onBack: () -> Unit,
    onOpenPlant: (PlantUi) -> Unit,
    onRestore: (PlantUi) -> Unit,
    onDelete: (PlantUi) -> Unit,
    onAddSale: () -> Unit,
) {
    val totalSales = plants.sumOf { salePriceValue(it.salePrice) }
    PlantCollectionScreen(
        title = "Продажи",
        plants = plants,
        summary = "в продаже · напоминания отключены",
        emptyTitle = "Продаж пока нет",
        emptySubtitle = "Нажмите +, чтобы добавить проданное растение",
        emptyIcon = Icons.Rounded.Sell,
        placeholderIcon = Icons.Rounded.Sell,
        onBack = onBack,
        onOpenPlant = onOpenPlant,
        onRestore = onRestore,
        onDelete = onDelete,
        onAdd = onAddSale,
        totalSales = totalSales,
    )
}
