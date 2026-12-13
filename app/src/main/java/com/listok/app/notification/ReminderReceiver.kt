package com.listok.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.listok.app.data.ListokDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Системный будильник сработал — показываем напоминание о поливе. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val plantId = intent.getStringExtra(NotificationHelper.EXTRA_PLANT_ID)
            ?: intent.data?.lastPathSegment
            ?: return
        val pending = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val plant = ListokDatabase.get(appContext).plants().byId(plantId)
                if (plant == null || plant.archived || !plant.remindersEnabled) {
                    NotificationHelper.cancel(appContext, plantId)
                    return@launch
                }
                // Растение уже полили — уведомление неактуально.
                if (plant.lastWateredEpochDay == LocalDate.now().toEpochDay()) {
                    return@launch
                }
                NotificationHelper.showReminder(appContext, plant)
            } finally {
                pending.finish()
            }
        }
    }
}
