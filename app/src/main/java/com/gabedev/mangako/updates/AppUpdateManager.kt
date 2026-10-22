package com.gabedev.mangako.updates

import android.content.Context
import androidx.core.content.FileProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.gabedev.mangako.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class AppUpdateManager(
    context: Context,
    val repository: GitHubReleaseRepository = GitHubReleaseRepository(),
    val store: AppUpdateStore = AppUpdateStore(context),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checkingMutex = Mutex()
    val checking = MutableStateFlow(false)
    val preferences = store.preferences
    val downloadWork = WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(AppUpdateScheduler.DOWNLOAD_WORK)

    suspend fun configure(automatic: Boolean, interval: UpdateInterval) {
        store.configure(automatic, interval)
        AppUpdateScheduler.configure(context, store.preferences.first())
        if (automatic) AppUpdateScheduler.checkIfDue(context)
    }

    fun checkNow() {
        scope.launch {
            try {
                check(manual = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // The persisted check error is displayed in the update settings.
            }
        }
    }

    suspend fun check(manual: Boolean = false) = checkingMutex.withLock {
        val previous = preferences.first()
        if (!manual && (!previous.automaticChecks ||
                (previous.lastCheckedAt > 0 && now() >= previous.lastCheckedAt &&
                    now() - previous.lastCheckedAt < TimeUnit.DAYS.toMillis(previous.interval.days)))) {
            return@withLock
        }
        checking.value = true
        try {
            val release = repository.latest()
            store.checked(release, now(), manual)
            if (release.isNewerThan(BuildConfig.VERSION_NAME)) {
                if (previous.latestRelease?.tag != release.tag) AppUpdateNotifications.available(context, release)
            } else {
                WorkManager.getInstance(context).cancelUniqueWork(AppUpdateScheduler.DOWNLOAD_WORK)
                store.clearPending()
                File(context.filesDir, "updates").listFiles()?.forEach { it.delete() }
                AppUpdateNotifications.dismissAvailable(context)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            store.checkFailed(error.asUpdateError())
            throw error
        } finally {
            checking.value = false
        }
    }

    suspend fun beginDownload(release: AppRelease) {
        if (!release.isNewerThan(BuildConfig.VERSION_NAME)) return
        val work = downloadWork.first().firstOrNull { !it.state.isFinished }
        if (work != null) return
        val alreadyDownloaded = preferences.first().readyTag == release.tag && apkFile(release).exists()
        store.approve(release, keepDownloaded = alreadyDownloaded)
        if (alreadyDownloaded) return
        AppUpdateScheduler.download(context)
    }

    suspend fun cancelDownload() {
        WorkManager.getInstance(context).cancelUniqueWork(AppUpdateScheduler.DOWNLOAD_WORK)
        store.clearPending()
    }

    fun reviewAvailable() { scope.launch { store.review() } }

    fun apkFile(release: AppRelease): File {
        if (AppVersion.parse(release.tag) == null) throw AppUpdateException(UpdateError.INVALID_RELEASE)
        return File(context.filesDir, "updates/MangaKo-${release.tag}.apk")
    }

    fun installationIntent(release: AppRelease): android.content.Intent {
        val file = apkFile(release)
        verifyApk(file)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        return android.content.Intent(android.content.Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    internal fun verifyApk(file: File) {
        verifyUpdateApk(context.packageManager, context.packageName, file)
    }
}

internal fun Exception.asUpdateError(): UpdateError = when (this) {
    is AppUpdateException -> reason
    is HttpException -> if (code() == 403 || code() == 429) UpdateError.RATE_LIMIT else UpdateError.NETWORK
    is IOException -> UpdateError.NETWORK
    else -> UpdateError.UNKNOWN
}

internal fun List<WorkInfo>.activeDownload(): WorkInfo? = firstOrNull { !it.state.isFinished }
