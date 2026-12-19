package com.listok.app.ui.garden

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.listok.app.ui.common.pluralRu
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Состояние полива — от него зависят цвет и формулировка в карточке. */
enum class WateringStatus {
    OVERDUE,
    TODAY,
    SOON,
    LATER,
}

/** Как показывать растения: плитка, крупный список или компактный список. */
enum class GardenView {
    GRID,
    LIST,
    COMPACT,
}

/** Порядок растений в саду. */
enum class GardenSort(val title: String) {
    ALPHABETICAL("По алфавиту"),
    WATERING_DATE("По дате полива"),
    STATUS("По статусу"),
}

/** Нейтральный градиент для растений без фотографии. */
fun placeholderColorsFor(id: String): List<Color> = when ((id.hashCode() and 0x7fffffff) % 5) {
    0 -> listOf(Color(0xFF24351D), Color(0xFF111A0F))
    1 -> listOf(Color(0xFF2A3A24), Color(0xFF141D12))
    2 -> listOf(Color(0xFF2C3322), Color(0xFF151A11))
    3 -> listOf(Color(0xFF22301F), Color(0xFF10170E))
    else -> listOf(Color(0xFF26331F), Color(0xFF121A0F))
}

data class PlantUi(
    val id: String,
    val name: String,
    val species: String?,
    /** Фото из photos/ после подключения; пока null — рисуем аккуратную заглушку. */
    @DrawableRes val photoRes: Int?,
    /** Фото, добавленное пользователем: путь к файлу во внутреннем хранилище. */
    val photoPath: String? = null,
    /** Местоположение, например «Гостиная, подоконник». */
    val location: String? = null,
    /** Свободная заметка о растении. */
    val note: String? = null,
    /** Градиент заглушки, пока нет фотографии. */
    val placeholderColors: List<Color>,
    /** Индивидуальный интервал полива в днях. */
    val intervalDays: Int,
    val reminderHour: Int,
    val reminderMinute: Int,
    /** Планируемая дата следующего полива. */
    val nextWatering: LocalDate,
    /** Когда растение полили в последний раз (null — неизвестно). */
    val lastWatered: LocalDate?,
    val remindersEnabled: Boolean = true,
    /** Растение находится в архиве. */
    val archived: Boolean = false,
    /** Растение отправлено в продажу. */
    val sold: Boolean = false,
    /** Стоимость, указанная при отправке в продажу. */
    val salePrice: String? = null,
    /** Дата отправки в продажу (epoch millis). */
    val soldAt: Long? = null,
)

/** Вычисленное состояние карточки на конкретный день. */
data class WateringState(
    val status: WateringStatus,
    val text: String,
    val wateredToday: Boolean,
)

fun PlantUi.wateringState(today: LocalDate = LocalDate.now()): WateringState {
    val wateredToday = lastWatered != null && lastWatered == today
    if (!remindersEnabled) {
        return WateringState(WateringStatus.LATER, "Без напоминаний", wateredToday)
    }

    val days = ChronoUnit.DAYS.between(today, nextWatering).toInt()
    val time = String.format(Locale.ROOT, "%02d:%02d", reminderHour, reminderMinute)
    fun daysWord(value: Int) = pluralRu(value, "день", "дня", "дней")

    if (wateredToday) {
        return WateringState(
            status = WateringStatus.TODAY,
            text = if (days <= 0) "Полито сегодня" else "Полито · через $days ${daysWord(days)}",
            wateredToday = true,
        )
    }

    return when {
        days < 0 -> WateringState(
            WateringStatus.OVERDUE,
            "Просрочено на ${-days} ${daysWord(-days)}",
            false,
        )
        days == 0 -> WateringState(WateringStatus.TODAY, "Сегодня в $time", false)
        days <= 3 -> WateringState(WateringStatus.SOON, "Через $days ${daysWord(days)}", false)
        else -> WateringState(WateringStatus.LATER, "Через $days ${daysWord(days)}", false)
    }
}

enum class GardenFilter(val title: String) {
    ALL("Все"),
    DUE("Пора полить"),
    SOON("Скоро"),
}

/** Показывает стоимость в рублях, если валюта не указана явно. */
fun formatSalePrice(price: String?): String? {
    val trimmed = price?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val hasCurrency = trimmed.any { it == '₽' || it == '$' || it == '€' || it.isLetter() }
    return if (hasCurrency) trimmed else "$trimmed ₽"
}

/** Числовая часть стоимости для подсчёта общей суммы продаж. */
fun salePriceValue(price: String?): Long =
    price.orEmpty().filter(Char::isDigit).toLongOrNull() ?: 0L

/** Дата продажи из сохранённой метки времени. */
fun saleDateFromTimestamp(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

/** Метка времени для выбранной даты продажи (с текущим временем суток). */
fun saleTimestampFor(date: LocalDate): Long =
    date.atTime(LocalTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Общая сумма продаж с пробелами между разрядами. */
fun formatSaleTotal(total: Long): String {
    val grouped = String.format(Locale.ROOT, "%,d", total).replace(',', ' ')
    return "$grouped ₽"
}
