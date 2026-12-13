package com.arcalc.azkare.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arcalc.azkare.AzkareApp
import java.util.concurrent.TimeUnit

class HourlyAdhkarSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as AzkareApp).container
        return when (container.repoSyncManager.syncNow()) {
            is SyncResult.Success, is SyncResult.UpToDate, is SyncResult.Deferred -> Result.success()
            is SyncResult.Error -> Result.retry()
        }
    }

    companion object {
        const val MANDATORY_24H_WORK_NAME = "azkare_mandatory_24h_repo_sync"

        fun scheduleMandatory24h(context: Context) {
            val wm = WorkManager.getInstance(context)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<HourlyAdhkarSyncWorker>(
                24, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            wm.enqueueUniquePeriodicWork(
                MANDATORY_24H_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
