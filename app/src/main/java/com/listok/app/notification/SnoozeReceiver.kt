package com.listok.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** «Отложить на час»: убираем уведомление и ставим будильник на час позже. */
class SnoozeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        val isSnoozeAll = intent.action == NotificationHelper.ACTION_SNOOZE_ALL
        val plantId = intent.getStringExtra(NotificationHelper.EXTRA_PLANT_ID)
            ?: intent.data?.lastPathSegment

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val scheduler = ReminderScheduler(appContext)
                val ids = if (isSnoozeAll) {
                    NotificationHelper.duePlants(appContext).map { it.id }
                } else {
                    listOfNotNull(plantId)
                }
                if (ids.isNotEmpty()) {
                    NotificationHelper.snooze(appContext, ids)
                    ids.forEach { scheduler.snooze(it, ReminderScheduler.SNOOZE_DELAY_MS) }
                }
                NotificationHelper.cancelSummary(appContext)
            } finally {
                pending.finish()
            }
        }
    }
}
