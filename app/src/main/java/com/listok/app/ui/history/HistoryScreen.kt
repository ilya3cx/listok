package com.listok.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listok.app.data.HistoryEntry
import com.listok.app.data.HistoryType
import com.listok.app.ui.common.LocalPhoto
import com.listok.app.ui.garden.formatSalePrice
import com.listok.app.ui.garden.placeholderColorsFor
import com.listok.app.ui.garden.postponedHistoryLabel
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(
    entries: List<HistoryEntry>,
    modifier: Modifier = Modifier,
) {
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM", ruLocale) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", ruLocale) }

    val grouped = remember(entries) {
        entries.groupBy { entry ->
            entry.moment.atZone(ZoneId.systemDefault()).toLocalDate()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
    ) {
        item {
            Text(
                text = buildAnnotatedString {
                    append("История ")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                        append("ухода")
                    }
                },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Поливы и события по всем растениям",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
        }

        if (entries.isEmpty()) {
            item { EmptyHistory() }
        }

        grouped.forEach { (date, dayEntries) ->
            item(key = "day-$date") {
                Text(
                    text = dayTitle(date, dateFormatter),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
                )
            }
            items(dayEntries, key = { it.id }) { entry ->
                HistoryRow(
                    entry = entry,
                    timeText = entry.moment
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime()
                        .format(timeFormatter),
                    dateFormatter = dateFormatter,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    timeText: String,
    dateFormatter: DateTimeFormatter,
) {
    val (icon, label, lime) = when (entry.type) {
        HistoryType.WATERED -> Triple(Icons.Rounded.WaterDrop, "Полито", true)
        HistoryType.ADDED -> Triple(Icons.Rounded.Add, "Добавлено растение", false)
        HistoryType.NOTE -> Triple(Icons.Rounded.EditNote, entry.note ?: "Заметка", false)
        HistoryType.SCHEDULE -> Triple(Icons.Rounded.Schedule, "Изменён график", false)
        HistoryType.ARCHIVED -> Triple(Icons.Rounded.Archive, "Убрано в архив", false)
        HistoryType.SOLD -> Triple(
            Icons.Rounded.Sell,
            formatSalePrice(entry.note)?.let { "Продано за $it" } ?: "Продано",
            true,
        )
        HistoryType.POSTPONED -> Triple(
            Icons.Rounded.Schedule,
            postponedHistoryLabel(entry.note, dateFormatter),
            false,
        )
        HistoryType.RESTORED -> Triple(Icons.Rounded.Restore, "Возвращено в сад", false)
        HistoryType.UNKNOWN -> Triple(Icons.Rounded.History, "Событие", false)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HistoryAvatar(entry = entry, icon = icon, lime = lime)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.plantName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryAvatar(entry: HistoryEntry, icon: ImageVector, lime: Boolean) {
    Box(modifier = Modifier.size(42.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(placeholderColorsFor(entry.plantId)),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (entry.photoPath != null) {
                LocalPhoto(
                    path = entry.photoPath,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                androidx.compose.material3.Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(7.dp),
            color = if (lime) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            border = androidx.compose.foundation.BorderStroke(
                2.dp,
                MaterialTheme.colorScheme.background,
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 3.dp, y = 3.dp)
                .size(19.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (lime) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyHistory() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Пока пусто",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Здесь появятся поливы и другие события.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun dayTitle(date: LocalDate, formatter: DateTimeFormatter): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "СЕГОДНЯ"
        today.minusDays(1) -> "ВЧЕРА"
        else -> date.format(formatter).uppercase(Locale.forLanguageTag("ru"))
    }
}
