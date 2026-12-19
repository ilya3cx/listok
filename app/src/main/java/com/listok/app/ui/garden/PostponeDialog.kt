package com.listok.app.ui.garden

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listok.app.ui.common.pluralRu
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PostponePresets = listOf(1, 2, 3, 5, 7)

/**
 * Диалог переноса полива: можно выбрать готовый срок или ввести своё число
 * дней от 1 до 365. Показывает дату, на которую придёт напоминание.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostponeDialog(
    plantName: String?,
    allDue: Boolean,
    baseDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var daysText by rememberSaveable(plantName, allDue) { mutableStateOf("1") }
    val days = daysText.toIntOrNull()
    val valid = days != null && days in 1..365
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM yyyy", ruLocale) }
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM", ruLocale) }
    val targetDate = if (valid) baseDate.plusDays(days!!.toLong()) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (allDue) "Отложить полив всем?" else "Отложить полив?",
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = when {
                        allDue -> "Растения, которым пора полить, не будут напоминать до выбранного дня."
                        plantName != null -> "«$plantName» не будет напоминать до выбранного дня."
                        else -> "Напоминание придёт в выбранный день."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "НА СКОЛЬКО ДНЕЙ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PostponePresets.forEach { option ->
                        PostponeChip(
                            label = "$option ${pluralRu(option, "день", "дня", "дней")}",
                            selected = days == option,
                            onClick = { daysText = option.toString() },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { input ->
                        if (input.length <= 3 && input.all { it.isDigit() }) {
                            daysText = input
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Своё количество дней") },
                    placeholder = { Text("От 1 до 365") },
                    singleLine = true,
                    isError = daysText.isNotEmpty() && !valid,
                    supportingText = if (daysText.isNotEmpty() && !valid) {
                        { Text("Введите число от 1 до 365") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                )
                if (targetDate != null) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp),
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "НАПОМИНАНИЕ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = 0.8.sp,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = targetDate.format(dateFormatter),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Дальше — обычный интервал полива",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    if (days != null && valid) onConfirm(days)
                },
            ) {
                Text(
                    text = if (targetDate != null) {
                        "Отложить до ${targetDate.format(shortDateFormatter)}"
                    } else {
                        "Отложить"
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

@Composable
private fun PostponeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = CircleShape,
        label = { Text(text = label, style = MaterialTheme.typography.labelLarge) },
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

/** Подпись события «Полив отложен» в истории растения и общей истории. */
fun postponedHistoryLabel(note: String?, formatter: DateTimeFormatter): String {
    val epochDay = note?.toLongOrNull() ?: return "Полив отложен"
    val date = runCatching { LocalDate.ofEpochDay(epochDay) }.getOrNull()
        ?: return "Полив отложен"
    return "Полив отложен до ${date.format(formatter)}"
}
