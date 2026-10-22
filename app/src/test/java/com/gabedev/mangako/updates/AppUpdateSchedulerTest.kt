package com.gabedev.mangako.updates

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AppUpdateSchedulerTest {
    private lateinit var context: Context
    private lateinit var workManager: WorkManager

    @Before fun setup() {
        context = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor(Executors.newSingleThreadExecutor()).build())
        workManager = WorkManager.getInstance(context)
    }

    @After fun cleanup() { WorkManagerTestInitHelper.closeWorkDatabase() }

    @Test fun `schedule uses selected interval and pausing cancels periodic checks`() {
        for (interval in UpdateInterval.entries) {
            AppUpdateScheduler.configure(context, AppUpdatePreferences(interval = interval))
            val pending = workManager.getWorkInfosForUniqueWork(AppUpdateScheduler.PERIODIC_WORK).get(10, TimeUnit.SECONDS)
                .single { it.state == WorkInfo.State.ENQUEUED }
            assertEquals(TimeUnit.DAYS.toMillis(interval.days), pending.periodicityInfo?.repeatIntervalMillis)
        }
        AppUpdateScheduler.configure(context, AppUpdatePreferences(automaticChecks = false))
        val pending = workManager.getWorkInfosForUniqueWork(AppUpdateScheduler.PERIODIC_WORK).get(10, TimeUnit.SECONDS)
        assertTrue(pending.none { it.state == WorkInfo.State.ENQUEUED })
    }
}
