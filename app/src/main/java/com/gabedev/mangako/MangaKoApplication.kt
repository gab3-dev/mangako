package com.gabedev.mangako

import android.app.Application
import com.gabedev.mangako.background.LibraryVolumeRefreshScheduler
import com.gabedev.mangako.backup.BackupScheduler
import com.gabedev.mangako.data.local.getBackupPreferences
import com.gabedev.mangako.core.CrashHandler
import com.gabedev.mangako.data.local.migrateCatalogIntegrationDefaultToMangaKo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.gabedev.mangako.updates.AppUpdateManager
import com.gabedev.mangako.updates.AppUpdateScheduler

open class MangaKoApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    open val enableStartupWork = true
    val updateManager by lazy { AppUpdateManager(this) }
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler(CrashHandler(this))
        appContainer = createAppContainer()
        if (!enableStartupWork) return
        applicationScope.launch {
            migrateCatalogIntegrationDefaultToMangaKo()
            LibraryVolumeRefreshScheduler.enqueuePeriodic(this@MangaKoApplication)
            BackupScheduler.configure(
                this@MangaKoApplication,
                getBackupPreferences().first().frequency,
            )
            AppUpdateScheduler.configure(this@MangaKoApplication, updateManager.preferences.first())
            AppUpdateScheduler.checkIfDue(this@MangaKoApplication)
        }
    }

    open fun createAppContainer(): AppContainer = AppContainer.create(this)

    fun replaceAppContainer(container: AppContainer) {
        appContainer = container
    }
}
