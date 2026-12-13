package com.arcalc.azkare.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.arcalc.azkare.AzkareApp
import com.arcalc.azkare.data.sync.HourlyAdhkarSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootAndTimezoneReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            val pendingResult = goAsync()
            val app = context.applicationContext as AzkareApp
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = app.container.settingsStore.getCurrent()
                    ReminderScheduler.rescheduleAll(context, settings)
                    HourlyAdhkarSyncWorker.schedule(
                        context = context,
                        intervalMinutes = settings.syncIntervalMinutes,
                        wifiOnly = settings.wifiOnlySync
                    )
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
