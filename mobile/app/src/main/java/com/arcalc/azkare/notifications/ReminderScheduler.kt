package com.arcalc.azkare.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.arcalc.azkare.data.preferences.AzkareSettings
import java.util.Calendar

object ReminderScheduler {

    const val CHANNEL_ID = "azkare_reminders_channel"

    const val REQ_MORNING = 1001
    const val REQ_EVENING = 1002
    const val REQ_SLEEP = 1003
    const val REQ_WAKING = 1004
    const val REQ_PERIODIC = 1005
    const val REQ_SNOOZE = 1006

    const val EXTRA_CATEGORY_ID = "extra_category_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REQ_CODE = "extra_req_code"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "تذكيرات الأذكار",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات أذكار الصباح والمساء والنوم والتذكير الدوري"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun isInsideQuietHours(settings: AzkareSettings, nowMinutesOfDay: Int? = null): Boolean {
        if (!settings.quietHoursEnabled) return false
        val cal = Calendar.getInstance()
        val nowMin = nowMinutesOfDay ?: (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))
        val start = settings.quietStartMinutes
        val end = settings.quietEndMinutes
        return if (start <= end) {
            nowMin in start until end
        } else {
            nowMin >= start || nowMin < end
        }
    }

    fun rescheduleAll(context: Context, settings: AzkareSettings) {
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        scheduleDailyOrCancel(
            context, alarmManager, REQ_MORNING,
            enabled = settings.morningReminderEnabled,
            minutesOfDay = settings.morningTimeMinutes,
            categoryId = "morning",
            title = "حان وقت أذكار الصباح"
        )
        scheduleDailyOrCancel(
            context, alarmManager, REQ_EVENING,
            enabled = settings.eveningReminderEnabled,
            minutesOfDay = settings.eveningTimeMinutes,
            categoryId = "evening",
            title = "حان وقت أذكار المساء"
        )
        scheduleDailyOrCancel(
            context, alarmManager, REQ_SLEEP,
            enabled = settings.sleepReminderEnabled,
            minutesOfDay = settings.sleepTimeMinutes,
            categoryId = "sleep",
            title = "أذكار النوم"
        )
        scheduleDailyOrCancel(
            context, alarmManager, REQ_WAKING,
            enabled = settings.wakingReminderEnabled,
            minutesOfDay = settings.wakingTimeMinutes,
            categoryId = "waking",
            title = "أذكار الاستيقاظ"
        )

        if (settings.periodicReminderEnabled && settings.periodicIntervalMinutes >= 5) {
            val triggerAt = System.currentTimeMillis() + settings.periodicIntervalMinutes * 60_000L
            scheduleSingleAlarm(
                context = context,
                alarmManager = alarmManager,
                requestCode = REQ_PERIODIC,
                triggerAtMillis = triggerAt,
                categoryId = "tasbih",
                title = "اذكر الله يذكرك"
            )
        } else {
            cancelAlarm(context, alarmManager, REQ_PERIODIC)
        }
    }

    fun scheduleSnooze(context: Context, categoryId: String, title: String, minutes: Int = 15) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        scheduleSingleAlarm(
            context = context,
            alarmManager = alarmManager,
            requestCode = REQ_SNOOZE,
            triggerAtMillis = System.currentTimeMillis() + minutes * 60_000L,
            categoryId = categoryId,
            title = title
        )
    }

    private fun scheduleDailyOrCancel(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        enabled: Boolean,
        minutesOfDay: Int,
        categoryId: String,
        title: String
    ) {
        if (!enabled) {
            cancelAlarm(context, alarmManager, requestCode)
            return
        }
        val hour = (minutesOfDay / 60).coerceIn(0, 23)
        val minute = (minutesOfDay % 60).coerceIn(0, 59)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        scheduleSingleAlarm(
            context = context,
            alarmManager = alarmManager,
            requestCode = requestCode,
            triggerAtMillis = cal.timeInMillis,
            categoryId = categoryId,
            title = title
        )
    }

    private fun scheduleSingleAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        triggerAtMillis: Long,
        categoryId: String,
        title: String
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
            putExtra(EXTRA_CATEGORY_ID, categoryId)
            putExtra(EXTRA_REMINDER_TITLE, title)
            putExtra(EXTRA_REQ_CODE, requestCode)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun cancelAlarm(context: Context, alarmManager: AlarmManager, requestCode: Int) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TRIGGER_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }
}
