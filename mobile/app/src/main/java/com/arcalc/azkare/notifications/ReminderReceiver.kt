package com.arcalc.azkare.notifications

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.arcalc.azkare.AzkareApp
import com.arcalc.azkare.MainActivity
import com.arcalc.azkare.R
import com.arcalc.azkare.data.sync.RepoSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.arcalc.azkare.ACTION_TRIGGER_REMINDER"
        const val ACTION_NEXT_DHIKR = "com.arcalc.azkare.ACTION_NEXT_DHIKR"
        const val ACTION_MARK_DONE = "com.arcalc.azkare.ACTION_MARK_DONE"
        const val ACTION_SNOOZE = "com.arcalc.azkare.ACTION_SNOOZE"

        private const val EXTRA_DHIKR_ID = "extra_dhikr_id"
        private const val EXTRA_NOTIF_ID = "extra_notif_id"
        private const val EXTRA_INDEX = "extra_index"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as AzkareApp
        val dao = app.container.dao
        val settingsStore = app.container.settingsStore

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = settingsStore.getCurrent()
                val categoryId = intent.getStringExtra(ReminderScheduler.EXTRA_CATEGORY_ID) ?: "morning"
                val title = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TITLE) ?: "تذكير الأذكار"
                val reqCode = intent.getIntExtra(ReminderScheduler.EXTRA_REQ_CODE, ReminderScheduler.REQ_PERIODIC)
                val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, reqCode)

                when (intent.action) {
                    ACTION_TRIGGER_REMINDER -> {
                        // Reschedule next occurrence (daily or periodic)
                        ReminderScheduler.rescheduleAll(context, settings)

                        if (ReminderScheduler.isInsideQuietHours(settings)) {
                            return@launch
                        }

                        val items = dao.getDhikrByCategoryOnce(categoryId).ifEmpty { dao.getAllDhikrOnce() }
                        val item = items.firstOrNull { !it.completedToday } ?: items.firstOrNull()
                        if (item != null) {
                            postNotification(context, notifId, categoryId, title, item.id, item.arabicText, 0)
                        }
                    }
                    ACTION_NEXT_DHIKR -> {
                        val items = dao.getDhikrByCategoryOnce(categoryId).ifEmpty { dao.getAllDhikrOnce() }
                        if (items.isNotEmpty()) {
                            val nextIdx = (intent.getIntExtra(EXTRA_INDEX, 0) + 1) % items.size
                            val item = items[nextIdx]
                            postNotification(context, notifId, categoryId, title, item.id, item.arabicText, nextIdx)
                        }
                    }
                    ACTION_MARK_DONE -> {
                        val dhikrId = intent.getStringExtra(EXTRA_DHIKR_ID)
                        if (dhikrId != null) {
                            dao.updateCounter(
                                categoryId = categoryId,
                                id = dhikrId,
                                newCount = 0,
                                completedToday = true,
                                date = RepoSyncManager.todayDateKey()
                            )
                        }
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.cancel(notifId)
                    }
                    ACTION_SNOOZE -> {
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.cancel(notifId)
                        ReminderScheduler.scheduleSnooze(context, categoryId, title, minutes = 15)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postNotification(
        context: Context,
        notifId: Int,
        categoryId: String,
        title: String,
        dhikrId: String,
        dhikrText: String,
        index: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ReminderScheduler.ensureNotificationChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderScheduler.EXTRA_CATEGORY_ID, categoryId)
        }
        val openPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextPi = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 1,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_NEXT_DHIKR
                putExtra(ReminderScheduler.EXTRA_CATEGORY_ID, categoryId)
                putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, title)
                putExtra(EXTRA_NOTIF_ID, notifId)
                putExtra(EXTRA_INDEX, index)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val donePi = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 2,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_MARK_DONE
                putExtra(ReminderScheduler.EXTRA_CATEGORY_ID, categoryId)
                putExtra(EXTRA_DHIKR_ID, dhikrId)
                putExtra(EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozePi = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 3,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE
                putExtra(ReminderScheduler.EXTRA_CATEGORY_ID, categoryId)
                putExtra(ReminderScheduler.EXTRA_REMINDER_TITLE, title)
                putExtra(EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_azkare_launcher)
            .setContentTitle(title)
            .setContentText(dhikrText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(dhikrText))
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "التالي", nextPi)
            .addAction(0, "تم", donePi)
            .addAction(0, "غفوة ١٥د", snoozePi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, notification)
    }
}
