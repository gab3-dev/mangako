package com.gabedev.mangako.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.gabedev.mangako.E2ETestApplication
import com.gabedev.mangako.MainAppNavHost
import com.gabedev.mangako.backup.BackupManager
import com.gabedev.mangako.ui.TestTags
import com.gabedev.mangako.ui.theme.MangaKōTheme
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ShoppingJourneyTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectedVolumesAreSearchedWithoutChangingOwnership() {
        val app = ApplicationProvider.getApplicationContext<E2ETestApplication>()
        app.shoppingVolumeQueries.clear()
        composeRule.setContent {
            MangaKōTheme {
                MainAppNavHost(
                    navController = rememberNavController(),
                    mangaRepository = app.appContainer.mangaRepository,
                    localRepository = app.appContainer.localRepository,
                    shoppingRepository = app.appContainer.shoppingRepository,
                    backupManager = BackupManager(app, app.appContainer.database),
                    startupSyncRefreshVersion = 0,
                    modifier = Modifier,
                )
            }
        }
        composeRule.onNodeWithTag(TestTags.ExploreNavigation).performClick()
        composeRule.onNodeWithTag(TestTags.ExploreSearch).performTextInput("One Piece")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag(TestTags.mangaSearchResult("manga-1")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(TestTags.mangaSearchResult("manga-1")).performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("shopping-select-volumes").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("shopping-select-volumes").performScrollTo().performClick()
        composeRule.onNodeWithTag("shopping-cart").assertDoesNotExist()
        composeRule.onNodeWithTag(TestTags.volumeCard("volume-1")).performScrollTo().performClick()
        composeRule.onNodeWithTag(TestTags.volumeCard("volume-2")).performScrollTo().performClick()
        composeRule.onNodeWithTag("shopping-cart").assertIsDisplayed().performClick()
        composeRule.waitUntil(5_000) { app.shoppingVolumeQueries.size == 2 }
        assertEquals(setOf("1.0", "2.0"), app.shoppingVolumeQueries.toSet())
        composeRule.onNodeWithTag("shopping-results").assertIsDisplayed()
        val stored = runBlocking { app.appContainer.localRepository.getMangaWithVolume("manga-1") }
        assertTrue(stored != null && stored.volumes.none { it.owned })
    }
}
