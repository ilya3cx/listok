package com.listok.app.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.listok.app.data.PlantEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Планирует одноразовые системные будильники на дату следующего полива.
 * Точность не критична: допустимо неточное срабатывание (ТЗ, раздел 9).
 */
class ReminderScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun schedule(plant: PlantEntity) {
        cancel(plant.id)
        if (!plant.remindersEnabled || plant.archived || plant.sold) return

        val trigger = ZonedDateTime.of(
            LocalDate.ofEpochDay(plant.nextWateringEpochDay),
            LocalTime.of(plant.reminderHour, plant.reminderMinute),
            ZoneId.systemDefault(),
        ).toInstant().toEpochMilli()

        val now = System.currentTimeMillis()
        // Если момент уже прошёл (например, приложение открыли позже), напомним вскоре.
        val fireAt = if (trigger > now) trigger else now + OVERDUE_DELAY_MS
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            fireAt,
            pendingIntent(plant.id),
        )
    }

    fun snooze(plantId: String, delayMs: Long = SNOOZE_DELAY_MS) {
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + delayMs,
            pendingIntent(plantId),
        )
    }

    fun cancel(plantId: String) {
        alarmManager.cancel(pendingIntent(plantId))
    }

    private fun pendingIntent(plantId: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = NotificationHelper.ACTION_SHOW
            data = Uri.parse("listok://reminder/$plantId")
            putExtra(NotificationHelper.EXTRA_PLANT_ID, plantId)
        }
        val requestCode = (plantId.hashCode() and 0x7fffffff).let { if (it == 0) 1 else it }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val OVERDUE_DELAY_MS = 60_000L
        const val SNOOZE_DELAY_MS = 60L * 60L * 1000L
    }
}
