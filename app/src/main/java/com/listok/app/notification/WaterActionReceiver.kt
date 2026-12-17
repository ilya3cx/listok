package com.listok.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.listok.app.data.PlantRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Действия «Полито» и «Полить все» прямо из уведомления. */
class WaterActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        val isWaterAll = intent.action == NotificationHelper.ACTION_WATER_ALL
        val plantId = intent.getStringExtra(NotificationHelper.EXTRA_PLANT_ID)
            ?: intent.data?.lastPathSegment

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = PlantRepository(appContext)
                if (isWaterAll) {
                    NotificationHelper.duePlants(appContext).forEach { plant ->
                        repository.water(plant.id)
                    }
                } else if (plantId != null) {
                    repository.water(plantId)
                }
                NotificationHelper.refresh(appContext)
            } finally {
                pending.finish()
            }
        }
    }
}
