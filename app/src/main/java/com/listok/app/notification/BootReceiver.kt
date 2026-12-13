package com.listok.app.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.listok.app.data.PlantRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** После перезагрузки телефона и обновления приложения возвращаем будильники. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PlantRepository(appContext).rescheduleAllReminders()
            } finally {
                pending.finish()
            }
        }
    }
}
