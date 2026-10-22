package com.gabedev.mangako.updates

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppUpdateStoreTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun `weekly default and paused frequency survive store recreation`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("updates.preferences_pb") }
        try {
            val first = AppUpdateStore(dataStore)
            assertTrue(first.preferences.first().automaticChecks)
            assertEquals(UpdateInterval.WEEKLY, first.preferences.first().interval)
            first.configure(false, UpdateInterval.FORTNIGHTLY)
            val restored = AppUpdateStore(dataStore).preferences.first()
            assertFalse(restored.automaticChecks)
            assertEquals(UpdateInterval.FORTNIGHTLY, restored.interval)
        } finally { scope.cancel() }
    }

    @Test fun `approval dismissal and ready installer state are persisted independently`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { folder.root.resolve("consent.preferences_pb") }
        try {
            val store = AppUpdateStore(dataStore)
            val release = AppRelease("v0.2.0", "Release", "Changes", "page", "apk", 1)
            store.checked(release, 1234, manual = false)
            assertNull(store.preferences.first().pendingRelease)
            store.dismiss(release.tag)
            assertEquals(release.tag, store.preferences.first().dismissedTag)
            store.approve(release)
            store.downloaded(release.tag)
            store.installerLaunched(release.tag)
            assertEquals(release, store.preferences.first().pendingRelease)
            store.review()
            assertNull(store.preferences.first().installerLaunchedTag)
            store.approve(release, keepDownloaded = true)
            assertEquals(release.tag, store.preferences.first().readyTag)
            store.approve(release, keepDownloaded = false)
            assertNull(store.preferences.first().readyTag)
            store.clearPending()
            assertNull(store.preferences.first().readyTag)
            assertEquals(release, store.preferences.first().latestRelease)
        } finally { scope.cancel() }
    }
}
