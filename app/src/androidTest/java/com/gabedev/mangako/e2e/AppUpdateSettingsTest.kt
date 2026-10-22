package com.gabedev.mangako.e2e

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.gabedev.mangako.E2ETestApplication
import com.gabedev.mangako.ui.screens.settings.AppUpdateSettingsSection
import com.gabedev.mangako.ui.theme.MangaKōTheme
import com.gabedev.mangako.updates.AppUpdateScheduler
import com.gabedev.mangako.updates.UpdateInterval
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class AppUpdateSettingsTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun pausedChecksAllowChangingIntervalWithoutResumingAutomation() {
        val app = ApplicationProvider.getApplicationContext<E2ETestApplication>()
        val manager = app.updateManager
        val original = runBlocking { manager.preferences.first() }
        try {
            runBlocking { manager.store.configure(false, UpdateInterval.WEEKLY) }
            composeRule.setContent { MangaKōTheme { AppUpdateSettingsSection() } }
            composeRule.onNodeWithTag("updates-interval").performClick()
            composeRule.onNodeWithTag("updates-interval-monthly").performClick()
            composeRule.waitUntil(5_000) { runBlocking { manager.preferences.first().interval == UpdateInterval.MONTHLY } }
            assertFalse(runBlocking { manager.preferences.first().automaticChecks })
        } finally {
            runBlocking { manager.store.configure(original.automaticChecks, original.interval) }
            AppUpdateScheduler.configure(app, original)
        }
    }
}
