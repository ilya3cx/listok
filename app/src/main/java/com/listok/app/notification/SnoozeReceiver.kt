package com.listok.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** «Отложить на час»: убираем уведомление и ставим будильник на час позже. */
class SnoozeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val plantId = intent.getStringExtra(NotificationHelper.EXTRA_PLANT_ID)
            ?: intent.data?.lastPathSegment
            ?: return
        ReminderScheduler(context).snooze(plantId)
        NotificationHelper.cancel(context, plantId)
    }
}
