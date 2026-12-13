package com.listok.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.listok.app.MainActivity
import com.listok.app.R
import com.listok.app.data.PlantEntity
import com.listok.app.ui.common.pluralRu
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Канал, тексты и действия системного напоминания о поливе. */
object NotificationHelper {

    const val CHANNEL_ID = "watering"
    const val EXTRA_PLANT_ID = "plant_id"
    const val ACTION_SHOW = "com.listok.app.action.SHOW_REMINDER"
    const val ACTION_WATER = "com.listok.app.action.WATER"
    const val ACTION_SNOOZE = "com.listok.app.action.SNOOZE"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Напоминания о поливе",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Мягкие напоминания полить растение"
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

    fun showReminder(context: Context, plant: PlantEntity) {
        ensureChannel(context)
        if (!canPost(context)) return

        val today = LocalDate.now()
        val next = LocalDate.ofEpochDay(plant.nextWateringEpochDay)
        val days = ChronoUnit.DAYS.between(today, next).toInt()
        val ruLocale = Locale.forLanguageTag("ru")
        val dateFormatter = DateTimeFormatter.ofPattern("d MMMM", ruLocale)
        val timeText = String.format(Locale.ROOT, "%02d:%02d", plant.reminderHour, plant.reminderMinute)

        val statusText = when {
            days < 0 -> "Просрочено на ${-days} ${pluralRu(-days, "день", "дня", "дней")}"
            days == 0 -> "Пора полить сегодня, к $timeText"
            else -> "Пора полить — следующий раз ${next.format(dateFormatter)}"
        }
        val lastText = plant.lastWateredEpochDay?.let { day ->
            "Последний полив: ${LocalDate.ofEpochDay(day).format(dateFormatter)}"
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            requestCode(plant.id),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val waterIntent = PendingIntent.getBroadcast(
            context,
            requestCode(plant.id) + 1,
            Intent(context, WaterActionReceiver::class.java).apply {
                action = ACTION_WATER
                data = android.net.Uri.parse("listok://water/${plant.id}")
                putExtra(EXTRA_PLANT_ID, plant.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = PendingIntent.getBroadcast(
            context,
            requestCode(plant.id) + 2,
            Intent(context, SnoozeReceiver::class.java).apply {
                action = ACTION_SNOOZE
                data = android.net.Uri.parse("listok://snooze/${plant.id}")
                putExtra(EXTRA_PLANT_ID, plant.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_water)
            .setContentTitle(plant.name)
            .setContentText(statusText)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    listOfNotNull(statusText, lastText).joinToString("\n"),
                ),
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .addAction(R.drawable.ic_notification_water, "Полито", waterIntent)
            .addAction(0, "Отложить на час", snoozeIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId(plant.id), notification)
    }

    fun cancel(context: Context, plantId: String) {
        NotificationManagerCompat.from(context).cancel(notificationId(plantId))
    }

    fun notificationId(plantId: String): Int = requestCode(plantId)

    private fun requestCode(plantId: String): Int =
        (plantId.hashCode() and 0x7fffffff).let { if (it == 0) 1 else it }
}
