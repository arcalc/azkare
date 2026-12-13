package com.arcalc.azkare

import android.app.Application
import android.content.Context
import com.arcalc.azkare.data.local.AzkareDao
import com.arcalc.azkare.data.local.AzkareDatabase
import com.arcalc.azkare.data.preferences.SettingsDataStore
import com.arcalc.azkare.data.sync.HourlyAdhkarSyncWorker
import com.arcalc.azkare.data.sync.RepoSyncManager
import com.arcalc.azkare.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val database: AzkareDatabase = AzkareDatabase.getInstance(context)
    val dao: AzkareDao = database.azkareDao()
    val settingsStore: SettingsDataStore = SettingsDataStore(context)
    val repoSyncManager: RepoSyncManager = RepoSyncManager(context, dao, settingsStore)
}

class AzkareApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderScheduler.ensureNotificationChannel(this)

        appScope.launch {
            container.repoSyncManager.seedFromAssetsIfEmpty()
            val settings = container.settingsStore.getCurrent()
            HourlyAdhkarSyncWorker.schedule(
                context = this@AzkareApp,
                intervalMinutes = settings.syncIntervalMinutes,
                wifiOnly = settings.wifiOnlySync
            )
            ReminderScheduler.rescheduleAll(this@AzkareApp, settings)
        }
    }
}
