package com.listok.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.listok.app.data.PlantRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Действие «Полито» прямо из уведомления. */
class WaterActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val plantId = intent.getStringExtra(NotificationHelper.EXTRA_PLANT_ID)
            ?: intent.data?.lastPathSegment
            ?: return
        val pending = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                PlantRepository(appContext).water(plantId)
                NotificationHelper.cancel(appContext, plantId)
            } finally {
                pending.finish()
            }
        }
    }
}
