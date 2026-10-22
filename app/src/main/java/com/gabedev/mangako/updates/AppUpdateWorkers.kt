package com.gabedev.mangako.updates

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.gabedev.mangako.MangaKoApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class CheckAppUpdateWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        return try {
            (applicationContext as MangaKoApplication).updateManager.check()
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}

class DownloadAppUpdateWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val manager = (applicationContext as MangaKoApplication).updateManager
        val release = manager.preferences.first().pendingRelease ?: return@withContext Result.failure()
        val file = manager.apkFile(release)
        try {
            setForeground(AppUpdateNotifications.downloading(applicationContext, 0))
            manager.repository.download(release, file) { progress ->
                setProgress(workDataOf(AppUpdateScheduler.DOWNLOAD_PROGRESS to progress))
                setForeground(AppUpdateNotifications.downloading(applicationContext, progress))
            }
            manager.verifyApk(file)
            manager.store.downloaded(release.tag)
            AppUpdateNotifications.ready(applicationContext, release)
            Result.success()
        } catch (cancelled: CancellationException) {
            file.delete()
            throw cancelled
        } catch (error: Exception) {
            file.delete()
            manager.store.downloadFailed(error.asUpdateError())
            Result.failure()
        }
    }
}
