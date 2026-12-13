package com.arcalc.azkare.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.arcalc.azkare.AzkareApp
import com.arcalc.azkare.MainActivity
import com.arcalc.azkare.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AzkareWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_NEXT_DHIKR = "com.arcalc.azkare.WIDGET_NEXT_DHIKR"
        private const val PREFS_NAME = "azkare_widget_prefs"
        private const val KEY_INDEX = "current_index"
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds, advance = false)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_NEXT_DHIKR) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AzkareWidgetProvider::class.java))
            updateAllWidgets(context, manager, ids, advance = true)
        }
    }

    private fun updateAllWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        advance: Boolean
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val app = context.applicationContext as AzkareApp

        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.repoSyncManager.seedFromAssetsIfEmpty()
                val items = app.container.dao.getAllDhikrOnce()
                val categories = app.container.dao.getAllCategoriesOnce().associateBy { it.id }

                if (items.isNotEmpty()) {
                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    var idx = prefs.getInt(KEY_INDEX, 0)
                    if (advance) {
                        idx = (idx + 1) % items.size
                        prefs.edit().putInt(KEY_INDEX, idx).apply()
                    } else {
                        idx = idx % items.size
                    }
                    val item = items[idx]
                    val catTitle = categories[item.categoryId]?.titleAr ?: "أذكاري"

                    for (widgetId in appWidgetIds) {
                        val views = RemoteViews(context.packageName, R.layout.widget_azkare)
                        views.setTextViewText(R.id.widget_category, catTitle)
                        views.setTextViewText(R.id.widget_dhikr_text, item.arabicText)
                        val sourceSummary = buildString {
                            append("التكرار: ${item.repeatCount}")
                            if (item.virtueOrSource.isNotBlank()) {
                                append(" • ${item.virtueOrSource}")
                            }
                        }
                        views.setTextViewText(R.id.widget_source_text, sourceSummary)

                        val openAppIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        val openPi = PendingIntent.getActivity(
                            context, 0, openAppIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.widget_root, openPi)

                        val nextIntent = Intent(context, AzkareWidgetProvider::class.java).apply {
                            action = ACTION_NEXT_DHIKR
                        }
                        val nextPi = PendingIntent.getBroadcast(
                            context, 1, nextIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        views.setOnClickPendingIntent(R.id.widget_next_btn, nextPi)

                        appWidgetManager.updateAppWidget(widgetId, views)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
