package com.listok.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.listok.app.MainActivity
import com.listok.app.R
import com.listok.app.data.ListokDatabase
import com.listok.app.data.PlantEntity
import com.listok.app.ui.common.pluralRu
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Канал, тексты и действия системного напоминания о поливе. */
object NotificationHelper {

    const val CHANNEL_ID = "watering"
    const val EXTRA_PLANT_ID = "plant_id"
    const val ACTION_SHOW = "com.listok.app.action.SHOW_REMINDER"
    const val ACTION_WATER = "com.listok.app.action.WATER"
    const val ACTION_WATER_ALL = "com.listok.app.action.WATER_ALL"
    const val ACTION_SNOOZE = "com.listok.app.action.SNOOZE"
    const val ACTION_SNOOZE_ALL = "com.listok.app.action.SNOOZE_ALL"

    /** Идентификатор единственного сводного уведомления. */
    const val SUMMARY_NOTIFICATION_ID = -1001

    private const val PREFS = "listok_notifications"
    private const val SNOOZE_PREFIX = "snooze_"
    private const val SUMMARY_REQUEST_CODE = -2000

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Напоминания о поливе",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Мягкие напоминания полить растения"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Пересобирает сводное уведомление по актуальному состоянию базы:
     * одно уведомление со всеми растениями, которым пора полить.
     */
    suspend fun refresh(context: Context) {
        ensureChannel(context)
        val plants = ListokDatabase.get(context).plants().all()
        // Убираем одиночные уведомления, оставшиеся от старых версий.
        plants.forEach { cancelLegacy(context, it.id) }
        if (!canPost(context)) return

        val due = duePlants(context, plants)
        if (due.isEmpty()) {
            cancelSummary(context)
        } else {
            showSummary(context, due)
        }
    }

    /** Растения, которым пора полить прямо сейчас, без отложенных на час. */
    suspend fun duePlants(context: Context): List<PlantEntity> {
        val plants = ListokDatabase.get(context).plants().all()
        return duePlants(context, plants)
    }

    fun duePlants(context: Context, plants: List<PlantEntity>): List<PlantEntity> {
        val now = System.currentTimeMillis()
        val nowDateTime = LocalDateTime.now()
        val today = nowDateTime.toLocalDate().toEpochDay()
        val minuteOfDay = nowDateTime.hour * 60 + nowDateTime.minute
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return plants
            .filter { plant ->
                if (!plant.remindersEnabled || plant.archived || plant.sold) return@filter false
                if ((plant.lastWateredEpochDay ?: Long.MIN_VALUE) >= today) return@filter false
                if (prefs.getLong(SNOOZE_PREFIX + plant.id, 0L) > now) return@filter false
                val next = plant.nextWateringEpochDay
                next < today || (next == today &&
                    plant.reminderHour * 60 + plant.reminderMinute <= minuteOfDay)
            }
            .sortedWith(
                compareBy(
                    { it.nextWateringEpochDay },
                    { it.reminderHour * 60 + it.reminderMinute },
                    { it.name.lowercase() },
                ),
            )
    }

    fun snooze(context: Context, plantIds: Collection<String>) {
        if (plantIds.isEmpty()) return
        val until = System.currentTimeMillis() + ReminderScheduler.SNOOZE_DELAY_MS
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        plantIds.forEach { editor.putLong(SNOOZE_PREFIX + it, until) }
        editor.apply()
    }

    private fun showSummary(context: Context, plants: List<PlantEntity>) {
        val today = LocalDate.now()
        val ruLocale = Locale.forLanguageTag("ru")
        val dateFormatter = DateTimeFormatter.ofPattern("d MMMM", ruLocale)
        val lines = plants.map { plant ->
            val next = LocalDate.ofEpochDay(plant.nextWateringEpochDay)
            val days = ChronoUnit.DAYS.between(today, next).toInt()
            val timeText = String.format(
                Locale.ROOT,
                "%02d:%02d",
                plant.reminderHour,
                plant.reminderMinute,
            )
            when {
                days < 0 -> "${plant.name} — просрочено на " +
                    "${-days} ${pluralRu(-days, "день", "дня", "дней")}"

                days == 0 -> "${plant.name} — сегодня, к $timeText"
                else -> "${plant.name} — ${next.format(dateFormatter)}"
            }
        }
        val allToday = plants.all { it.nextWateringEpochDay >= today.toEpochDay() }
        val title = if (allToday) "Сегодня полить растения" else "Пора полить растения"
        val contentText = if (plants.size == 1) {
            lines.first()
        } else {
            plants.joinToString(", ") { it.name }
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            SUMMARY_REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_water)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")),
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)

        if (plants.size == 1) {
            val plant = plants.first()
            builder
                .addAction(
                    R.drawable.ic_notification_water,
                    "Полито",
                    actionIntent(
                        context = context,
                        plantId = plant.id,
                        action = ACTION_WATER,
                        receiver = WaterActionReceiver::class.java,
                        offset = 1,
                    ),
                )
                .addAction(
                    0,
                    "Отложить на час",
                    actionIntent(
                        context = context,
                        plantId = plant.id,
                        action = ACTION_SNOOZE,
                        receiver = SnoozeReceiver::class.java,
                        offset = 2,
                    ),
                )
        } else {
            builder
                .addAction(
                    R.drawable.ic_notification_water,
                    "Полить все",
                    summaryActionIntent(
                        context = context,
                        action = ACTION_WATER_ALL,
                        receiver = WaterActionReceiver::class.java,
                        offset = 1,
                    ),
                )
                .addAction(
                    0,
                    "Отложить на час",
                    summaryActionIntent(
                        context = context,
                        action = ACTION_SNOOZE_ALL,
                        receiver = SnoozeReceiver::class.java,
                        offset = 2,
                    ),
                )
        }

        NotificationManagerCompat.from(context)
            .notify(SUMMARY_NOTIFICATION_ID, builder.build())
    }

    private fun actionIntent(
        context: Context,
        plantId: String,
        action: String,
        receiver: Class<*>,
        offset: Int,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode(plantId) + offset,
        Intent(context, receiver).apply {
            this.action = action
            data = Uri.parse("listok://${action.substringAfterLast('.')}/${plantId}")
            putExtra(EXTRA_PLANT_ID, plantId)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun summaryActionIntent(
        context: Context,
        action: String,
        receiver: Class<*>,
        offset: Int,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        SUMMARY_REQUEST_CODE - offset,
        Intent(context, receiver).apply {
            this.action = action
            data = Uri.parse("listok://${action.substringAfterLast('.')}")
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun cancelSummary(context: Context) {
        NotificationManagerCompat.from(context).cancel(SUMMARY_NOTIFICATION_ID)
    }

    fun cancelLegacy(context: Context, plantId: String) {
        NotificationManagerCompat.from(context).cancel(notificationId(plantId))
    }

    fun notificationId(plantId: String): Int = requestCode(plantId)

    private fun requestCode(plantId: String): Int =
        (plantId.hashCode() and 0x7fffffff).let { if (it == 0) 1 else it }
}
