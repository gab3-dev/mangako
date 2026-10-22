package com.gabedev.mangako.updates

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.test.assertFailsWith

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AppUpdateManagerTest {
    @get:Rule val folder = TemporaryFolder()
    private lateinit var scope: CoroutineScope
    private lateinit var store: AppUpdateStore
    private lateinit var repository: GitHubReleaseRepository
    private lateinit var manager: AppUpdateManager
    private var time = TimeUnit.DAYS.toMillis(100)
    private val release = AppRelease("v999.0.0", "Release", "Changes", "page", "apk", 4)

    @Before fun setup() {
        val context = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        store = AppUpdateStore(PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("manager.preferences_pb") })
        repository = mockk()
        coEvery { repository.latest() } returns release
        manager = AppUpdateManager(context, repository, store) { time }
    }

    @After fun cleanup() {
        scope.cancel()
        WorkManagerTestInitHelper.closeWorkDatabase()
    }

    @Test fun `automatic startup checks respect weekly frequency`() = runBlocking {
        manager.check()
        time += TimeUnit.DAYS.toMillis(6)
        manager.check()
        coVerify(exactly = 1) { repository.latest() }
        time += TimeUnit.DAYS.toMillis(1)
        manager.check()
        coVerify(exactly = 2) { repository.latest() }
    }

    @Test fun `paused automation skips checks but manual request still works`() = runBlocking {
        store.configure(false, UpdateInterval.MONTHLY)
        manager.check()
        coVerify(exactly = 0) { repository.latest() }
        manager.check(manual = true)
        coVerify(exactly = 1) { repository.latest() }
        assertEquals(release, store.preferences.first().latestRelease)
        assertFalse(store.preferences.first().automaticChecks)
    }

    @Test fun `failed check preserves changelog and last successful date`() = runBlocking {
        manager.check()
        val checkedAt = store.preferences.first().lastCheckedAt
        time += TimeUnit.DAYS.toMillis(8)
        coEvery { repository.latest() } throws IOException("offline")
        assertFailsWith<IOException> { manager.check() }
        val preferences = store.preferences.first()
        assertEquals(checkedAt, preferences.lastCheckedAt)
        assertEquals(release, preferences.latestRelease)
        assertEquals(UpdateError.NETWORK, preferences.lastCheckError)
        assertFalse(manager.checking.value)
    }
}
