package com.gabedev.mangako.updates

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object AppUpdateScheduler {
    const val PERIODIC_WORK = "app-update-check-periodic"
    const val STARTUP_WORK = "app-update-check-startup"
    const val DOWNLOAD_WORK = "app-update-download"
    const val DOWNLOAD_PROGRESS = "download-progress"

    fun configure(context: Context, preferences: AppUpdatePreferences) {
        val work = WorkManager.getInstance(context)
        if (!preferences.automaticChecks) {
            work.cancelUniqueWork(PERIODIC_WORK)
            work.cancelUniqueWork(STARTUP_WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<CheckAppUpdateWorker>(preferences.interval.days, TimeUnit.DAYS)
            .setInitialDelay(preferences.interval.days, TimeUnit.DAYS)
            .setConstraints(networkConstraints())
            .build()
        work.enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun checkIfDue(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            STARTUP_WORK, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<CheckAppUpdateWorker>().setConstraints(networkConstraints()).build(),
        )
    }

    fun download(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            DOWNLOAD_WORK, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<DownloadAppUpdateWorker>().setConstraints(networkConstraints()).build(),
        )
    }

    private fun networkConstraints() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
}
