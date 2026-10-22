package com.gabedev.mangako.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.gabedev.mangako.E2ETestApplication
import com.gabedev.mangako.R
import com.gabedev.mangako.backup.BackupManager
import com.gabedev.mangako.ui.screens.settings.IntegrationSettingsScreen
import com.gabedev.mangako.ui.theme.MangaKōTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsSearchTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun searchStaysFixedWhileCategoriesScrollAndClearingRestoresResults() {
        val app = ApplicationProvider.getApplicationContext<E2ETestApplication>()
        val backup = BackupManager(app, app.appContainer.database)
        composeRule.setContent {
            MangaKōTheme { IntegrationSettingsScreen(backupManager = backup) }
        }
        val initialTop = composeRule.onNodeWithTag("settings-search").fetchSemanticsNode().boundsInRoot.top
        composeRule.onNodeWithTag("settings-category-credits").performScrollTo()
        composeRule.onNodeWithTag("settings-search").assertIsDisplayed()
        assertEquals(initialTop, composeRule.onNodeWithTag("settings-search").fetchSemanticsNode().boundsInRoot.top, 0.5f)

        composeRule.onNodeWithTag("settings-search").performTextInput("NoMatchingCategory123")
        composeRule.onNodeWithTag("settings-search").performImeAction()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText(app.getString(R.string.settings_no_results)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings-search").performTextClearance()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings-category-appearance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings-search").assertIsDisplayed()
    }
}
