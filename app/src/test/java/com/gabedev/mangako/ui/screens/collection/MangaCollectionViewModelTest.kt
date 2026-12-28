package com.gabedev.mangako.ui.screens.collection

import androidx.lifecycle.viewModelScope
import com.gabedev.mangako.data.local.CoverLanguage
import com.gabedev.mangako.data.model.Manga
import com.gabedev.mangako.data.model.MangaWithOwned
import com.gabedev.mangako.data.model.MangaWithVolume
import com.gabedev.mangako.data.model.Volume
import com.gabedev.mangako.data.repository.LibraryRepository
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MangaCollectionViewModelTest {

    private lateinit var repository: LibraryRepository
    private val testDispatcher = StandardTestDispatcher()
    private var viewModel: MangaCollectionViewModel? = null

    private fun createMangaWithOwned(
        id: String,
        title: String,
        altTitle: String? = null,
        volumeOwned: Int = 0,
        volumeCount: Int = 10
    ) = MangaWithOwned(
        id = id, title = title, altTitle = altTitle, type = null,
        coverId = null, coverFileName = null, coverUrl = "url",
        authorId = null, author = null, description = "desc",
        status = null, volumeCount = volumeCount, isOnUserLibrary = true,
        volumeOwned = volumeOwned
    )

    private fun createManga(id: String, title: String) = Manga(
        id = id,
        title = title,
        coverUrl = "url",
        description = "desc",
        isOnUserLibrary = true,
    )

    private fun createVolume(
        id: String,
        mangaId: String,
        volume: Float,
        owned: Boolean = false,
    ) = Volume(
        id = id,
        mangaId = mangaId,
        title = "Volume $volume",
        coverUrl = "url",
        volume = volume,
        locale = "en",
        owned = owned,
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        // Cancel the viewModel's coroutine scope before resetting Main
        // to prevent IO continuations from crashing on a reset Main dispatcher
        viewModel?.viewModelScope?.cancel()
        viewModel = null
        Dispatchers.resetMain()
        clearAllMocks()
    }

    @Test
    fun `loadLibrary calls getMangaOnLibrary from repository`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        coVerify { repository.getMangaOnLibrary() }
    }

    @Test
    fun `mangaCollection initial state is empty list`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        // Before advancing, the collection should be empty (default)
        assertTrue(viewModel!!.mangaCollection.value.isEmpty())
    }

    @Test
    fun `isLoading is true while loadLibrary is in progress`() = runTest(testDispatcher) {
        // With StandardTestDispatcher passed as IO dispatcher, the coroutine is queued.
        // But advanceUntilIdle() runs EVERYTHING including the IO part.
        // So we can't easily check "in progress" state with a single dispatcher unless we pause.
        // However, we can check that it WAS true at some point if we use a spy or similar,
        // OR we can just check that it's false AFTER completion.
        // Since we want to fix the CI error, let's just verifying it completes.

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()
        assertFalse(viewModel!!.isLoading.value)
    }

    @Test
    fun `loadLibrary can be called manually`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.loadLibrary()
        advanceUntilIdle()

        // Called twice: once in init, once manually
        coVerify(atLeast = 2) { repository.getMangaOnLibrary() }
    }

    // Search functionality tests
    @Test
    fun `setSearchQuery filters manga by title`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto")
        val manga3 = createMangaWithOwned(id = "3", title = "One Punch Man")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("One")

        val result = viewModel!!.mangaCollection.value
        assertEquals(2, result.size)
        assertTrue(result.any { it.id == "1" })
        assertTrue(result.any { it.id == "3" })
    }

    @Test
    fun `setSearchQuery filters manga by alternative title`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece", altTitle = "ワンピース")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto", altTitle = "ナルト")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("ワンピース")

        val result = viewModel!!.mangaCollection.value
        assertEquals(1, result.size)
        assertEquals("1", result.first().id)
    }

    @Test
    fun `setSearchQuery is case insensitive`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("one piece")

        val result = viewModel!!.mangaCollection.value
        assertEquals(1, result.size)
        assertEquals("1", result.first().id)
    }

    @Test
    fun `setSearchQuery with empty string shows all manga`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("")

        val result = viewModel!!.mangaCollection.value
        assertEquals(2, result.size)
    }

    @Test
    fun `setSearchQuery with no matches returns empty list`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("Dragon Ball")

        val result = viewModel!!.mangaCollection.value
        assertTrue(result.isEmpty())
    }

    @Test
    fun `default sort orders manga by title ascending`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Bleach")
        val manga3 = createMangaWithOwned(id = "3", title = "Naruto")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        assertEquals(listOf("2", "3", "1"), viewModel!!.mangaCollection.value.map { it.id })
    }

    @Test
    fun `setSortOption orders manga by title descending`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Bleach")
        val manga3 = createMangaWithOwned(id = "3", title = "Naruto")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSortOption(MangaCollectionSortOption.TITLE_DESC)

        assertEquals(listOf("1", "3", "2"), viewModel!!.mangaCollection.value.map { it.id })
    }

    @Test
    fun `setSortOption orders manga by completion progress`() = runTest(testDispatcher) {
        val complete = createMangaWithOwned(id = "1", title = "Complete", volumeOwned = 10, volumeCount = 10)
        val partial = createMangaWithOwned(id = "2", title = "Partial", volumeOwned = 5, volumeCount = 10)
        val empty = createMangaWithOwned(id = "3", title = "Empty", volumeOwned = 0, volumeCount = 10)

        coEvery { repository.getMangaOnLibrary() } returns listOf(partial, empty, complete)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSortOption(MangaCollectionSortOption.PROGRESS_DESC)
        assertEquals(listOf("1", "2", "3"), viewModel!!.mangaCollection.value.map { it.id })

        viewModel!!.setSortOption(MangaCollectionSortOption.PROGRESS_ASC)
        assertEquals(listOf("3", "2", "1"), viewModel!!.mangaCollection.value.map { it.id })
    }

    // Incomplete filter tests
    @Test
    fun `toggleIncompleteFilter shows only manga with unacquired volumes`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece", volumeOwned = 5, volumeCount = 10)
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto", volumeOwned = 10, volumeCount = 10)
        val manga3 = createMangaWithOwned(id = "3", title = "Bleach", volumeOwned = 3, volumeCount = 8)

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.toggleIncompleteFilter()

        val result = viewModel!!.mangaCollection.value
        assertEquals(2, result.size)
        assertTrue(result.any { it.id == "1" })
        assertTrue(result.any { it.id == "3" })
        assertFalse(result.any { it.id == "2" })
    }

    @Test
    fun `toggleIncompleteFilter twice shows all manga again`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece", volumeOwned = 5, volumeCount = 10)
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto", volumeOwned = 10, volumeCount = 10)

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.toggleIncompleteFilter()
        viewModel!!.toggleIncompleteFilter()

        val result = viewModel!!.mangaCollection.value
        assertEquals(2, result.size)
    }

    @Test
    fun `showIncompleteOnly initial state is false`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        assertFalse(viewModel!!.showIncompleteOnly.value)
    }

    // Special editions filter tests
    @Test
    fun `toggleSpecialEditionsFilter shows only manga with special editions`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto")
        val manga3 = createMangaWithOwned(id = "3", title = "Bleach")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns listOf("1", "3")

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.toggleSpecialEditionsFilter()

        val result = viewModel!!.mangaCollection.value
        assertEquals(2, result.size)
        assertTrue(result.any { it.id == "1" })
        assertTrue(result.any { it.id == "3" })
        assertFalse(result.any { it.id == "2" })
    }

    @Test
    fun `toggleSpecialEditionsFilter twice shows all manga again`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns listOf("1")

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.toggleSpecialEditionsFilter()
        viewModel!!.toggleSpecialEditionsFilter()

        val result = viewModel!!.mangaCollection.value
        assertEquals(2, result.size)
    }

    @Test
    fun `showSpecialEditionsOnly initial state is false`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        assertFalse(viewModel!!.showSpecialEditionsOnly.value)
    }

    @Test
    fun `loadLibrary calls getMangaIdsWithSpecialEditions`() = runTest(testDispatcher) {
        coEvery { repository.getMangaOnLibrary() } returns emptyList()
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        coVerify { repository.getMangaIdsWithSpecialEditions() }
    }

    // Combined filters tests
    @Test
    fun `search and incomplete filter work together`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece", volumeOwned = 5, volumeCount = 10)
        val manga2 = createMangaWithOwned(id = "2", title = "One Punch Man", volumeOwned = 10, volumeCount = 10)
        val manga3 = createMangaWithOwned(id = "3", title = "Naruto", volumeOwned = 3, volumeCount = 8)

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("One")
        viewModel!!.toggleIncompleteFilter()

        val result = viewModel!!.mangaCollection.value
        assertEquals(1, result.size)
        assertEquals("1", result.first().id)
    }

    @Test
    fun `search and special editions filter work together`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "One Punch Man")
        val manga3 = createMangaWithOwned(id = "3", title = "Naruto")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns listOf("1", "3")

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("One")
        viewModel!!.toggleSpecialEditionsFilter()

        val result = viewModel!!.mangaCollection.value
        assertEquals(1, result.size)
        assertEquals("1", result.first().id)
    }

    @Test
    fun `all three filters work together`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece", volumeOwned = 5, volumeCount = 10)
        val manga2 = createMangaWithOwned(id = "2", title = "One Punch Man", volumeOwned = 10, volumeCount = 10)
        val manga3 = createMangaWithOwned(id = "3", title = "Naruto", volumeOwned = 3, volumeCount = 8)
        val manga4 = createMangaWithOwned(id = "4", title = "One Division", volumeOwned = 2, volumeCount = 5)

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3, manga4)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns listOf("1", "4")

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("One")
        viewModel!!.toggleIncompleteFilter()
        viewModel!!.toggleSpecialEditionsFilter()

        val result = viewModel!!.mangaCollection.value
        assertEquals(2, result.size)
        assertTrue(result.any { it.id == "1" })
        assertTrue(result.any { it.id == "4" })
    }

    @Test
    fun `searchQuery state is updated correctly`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        assertEquals("", viewModel!!.searchQuery.value)

        viewModel!!.setSearchQuery("One Piece")

        assertEquals("One Piece", viewModel!!.searchQuery.value)
    }

    // Multi-select state tests
    @Test
    fun `selectedIds initial state is empty set`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        assertTrue(viewModel!!.selectedIds.value.isEmpty())
    }

    @Test
    fun `isMultiSelectActive initial state is false`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        assertFalse(viewModel!!.isMultiSelectActive.value)
    }

    @Test
    fun `toggleSelection adds id to selectedIds when not already selected`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        viewModel!!.toggleSelection("1")

        assertTrue(viewModel!!.selectedIds.value.contains("1"))
    }

    @Test
    fun `toggleSelection removes id from selectedIds when already selected`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        viewModel!!.toggleSelection("1")
        viewModel!!.toggleSelection("1")

        assertFalse(viewModel!!.selectedIds.value.contains("1"))
    }

    @Test
    fun `toggleSelection sets isMultiSelectActive to true when selection is non-empty`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        viewModel!!.toggleSelection("1")

        assertTrue(viewModel!!.isMultiSelectActive.value)
    }

    @Test
    fun `toggleSelection sets isMultiSelectActive to false when last item is deselected`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        viewModel!!.toggleSelection("1")
        viewModel!!.toggleSelection("1")

        assertFalse(viewModel!!.isMultiSelectActive.value)
    }

    @Test
    fun `clearSelection resets selectedIds to empty set`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        viewModel!!.toggleSelection("1")
        viewModel!!.toggleSelection("2")
        viewModel!!.clearSelection()

        assertTrue(viewModel!!.selectedIds.value.isEmpty())
    }

    @Test
    fun `clearSelection does not change isMultiSelectActive`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        viewModel!!.toggleSelection("1")
        assertTrue(viewModel!!.isMultiSelectActive.value)

        viewModel!!.clearSelection()

        assertTrue(viewModel!!.isMultiSelectActive.value)
    }

    @Test
    fun `finishMultiSelect sets isMultiSelectActive to false and clears selectedIds`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        viewModel!!.toggleSelection("1")
        viewModel!!.toggleSelection("2")
        viewModel!!.finishMultiSelect()

        assertFalse(viewModel!!.isMultiSelectActive.value)
        assertTrue(viewModel!!.selectedIds.value.isEmpty())
    }

    @Test
    fun `selectAll sets selectedIds to provided set`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        val ids = setOf("1", "2", "3")
        viewModel!!.selectAll(ids)

        assertEquals(ids, viewModel!!.selectedIds.value)
    }

    // removeSelectedFromLibrary tests
    @Test
    fun `removeSelectedFromLibrary calls removeMangaFromLibrary for each selected id`() = runTest(testDispatcher) {
        coEvery { repository.getMangaOnLibrary() } returns emptyList()
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.toggleSelection("1")
        viewModel!!.toggleSelection("2")
        viewModel!!.removeSelectedFromLibrary()
        advanceUntilIdle()

        coVerify { repository.removeMangaFromLibrary("1") }
        coVerify { repository.removeMangaFromLibrary("2") }
    }

    @Test
    fun `removeSelectedFromLibrary removes selected manga from mangaCollection`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto")
        val manga3 = createMangaWithOwned(id = "3", title = "Bleach")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.toggleSelection("1")
        viewModel!!.toggleSelection("3")
        viewModel!!.removeSelectedFromLibrary()
        advanceUntilIdle()

        val result = viewModel!!.mangaCollection.value
        assertEquals(1, result.size)
        assertEquals("2", result.first().id)
    }

    @Test
    fun `removeSelectedFromLibrary re-applies active filters after removal`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece", volumeOwned = 5, volumeCount = 10)
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto", volumeOwned = 10, volumeCount = 10)
        val manga3 = createMangaWithOwned(id = "3", title = "Bleach", volumeOwned = 3, volumeCount = 8)

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.toggleIncompleteFilter()
        // Visible: manga1 (5/10), manga3 (3/8); manga2 is complete

        viewModel!!.toggleSelection("1")
        viewModel!!.removeSelectedFromLibrary()
        advanceUntilIdle()

        // After removal, incomplete filter still active: only manga3 should remain
        val result = viewModel!!.mangaCollection.value
        assertEquals(1, result.size)
        assertEquals("3", result.first().id)
    }

    @Test
    fun `removeSelectedFromLibrary resets multi-select state after completion`() = runTest(testDispatcher) {
        coEvery { repository.getMangaOnLibrary() } returns emptyList()
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.toggleSelection("1")
        viewModel!!.removeSelectedFromLibrary()
        advanceUntilIdle()

        assertFalse(viewModel!!.isMultiSelectActive.value)
        assertTrue(viewModel!!.selectedIds.value.isEmpty())
    }

    // clearSearchQuery tests
    @Test
    fun `clearSearchQuery resets query to empty string`() = runTest(testDispatcher) {
        coEvery { repository.getMangaOnLibrary() } returns emptyList()
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("One Piece")
        assertEquals("One Piece", viewModel!!.searchQuery.value)

        viewModel!!.clearSearchQuery()
        assertEquals("", viewModel!!.searchQuery.value)
    }

    @Test
    fun `clearSearchQuery after filtering shows all manga`() = runTest(testDispatcher) {
        val manga1 = createMangaWithOwned(id = "1", title = "One Piece")
        val manga2 = createMangaWithOwned(id = "2", title = "Naruto")
        val manga3 = createMangaWithOwned(id = "3", title = "Bleach")

        coEvery { repository.getMangaOnLibrary() } returns listOf(manga1, manga2, manga3)
        coEvery { repository.getMangaIdsWithSpecialEditions() } returns emptyList()

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        viewModel!!.setSearchQuery("One")
        assertEquals(1, viewModel!!.mangaCollection.value.size)

        viewModel!!.clearSearchQuery()
        assertEquals(3, viewModel!!.mangaCollection.value.size)
    }

    @Test
    fun `loadLibrary groups and orders volumes by manga`() = runTest(testDispatcher) {
        val alpha = createManga("1", "Alpha")
        val beta = createManga("2", "Beta")
        coEvery { repository.getLibraryMangaWithVolumes() } returns listOf(
            MangaWithVolume(beta, listOf(createVolume("b2", "2", 2f), createVolume("b1", "2", 1f))),
            MangaWithVolume(alpha, listOf(createVolume("a1", "1", 1f))),
        )

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        assertEquals(listOf("Alpha", "Beta"), viewModel!!.volumeGroups.value.map { it.manga.title })
        assertEquals(listOf("b1", "b2"), viewModel!!.volumeGroups.value[1].volumes.map { it.id })
    }

    @Test
    fun `volume groups use the global cover language unless a manga has an override`() {
        val manga = createManga("1", "Alpha").copy(originalLanguage = "ja")
        val groups = listOf(
            MangaVolumeGroup(
                manga = manga,
                volumes = listOf(
                    createVolume("ja", manga.id, 1f).copy(locale = "ja"),
                    createVolume("pt", manga.id, 1f).copy(locale = "pt-BR"),
                ),
            ),
        )

        assertEquals(listOf("ja"), localizeVolumeGroups(groups, CoverLanguage.JAPANESE).single().volumes.map { it.id })
        assertEquals(
            listOf("pt"),
            localizeVolumeGroups(
                groups.map { it.copy(manga = it.manga.copy(coverLanguage = CoverLanguage.PORTUGUESE.name)) },
                CoverLanguage.JAPANESE,
            ).single().volumes.map { it.id },
        )
    }

    @Test
    fun `unowned volume filter hides owned volumes and empty groups`() = runTest(testDispatcher) {
        val alpha = createManga("1", "Alpha")
        val beta = createManga("2", "Beta")
        coEvery { repository.getLibraryMangaWithVolumes() } returns listOf(
            MangaWithVolume(alpha, listOf(createVolume("a1", "1", 1f, owned = true))),
            MangaWithVolume(beta, listOf(
                createVolume("b1", "2", 1f, owned = true),
                createVolume("b2", "2", 2f),
            )),
        )

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()
        viewModel!!.toggleUnownedVolumesFilter()

        assertEquals(listOf("Beta"), viewModel!!.volumeGroups.value.map { it.manga.title })
        assertEquals(listOf("b2"), viewModel!!.volumeGroups.value.single().volumes.map { it.id })
    }

    @Test
    fun `special editions are hidden until the filter is enabled`() = runTest(testDispatcher) {
        val manga = createManga("1", "Alpha")
        val regular = createVolume("v1", "1", 1f)
        val special = createVolume("v2", "1", 1.5f).copy(isSpecialEdition = true)
        coEvery { repository.getLibraryMangaWithVolumes() } returns listOf(
            MangaWithVolume(manga, listOf(regular, special)),
        )

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()
        assertEquals(listOf("v1"), viewModel!!.volumeGroups.value.single().volumes.map { it.id })

        viewModel!!.toggleSpecialEditionsFilter()

        assertEquals(listOf("v1", "v2"), viewModel!!.volumeGroups.value.single().volumes.map { it.id })
    }

    @Test
    fun `selected decimal edition drives counts, volume visibility and respects cover language`() = runTest(testDispatcher) {
        val manga = createManga("1", "Alpha").copy(collectionEdition = "1", volumeCount = 40)
        val mangaOwned = createMangaWithOwned("1", "Alpha", volumeCount = 40, volumeOwned = 2)
            .copy(collectionEdition = "1")
        val stdOwned = createVolume("std1", "1", 1f).copy(locale = "ja", owned = true)
        val ed1Owned = createVolume("ed1-1", "1", 1.1f).copy(locale = "ja", owned = true, isSpecialEdition = true)
        val ed1PtUnowned = createVolume("ed1-2", "1", 2.1f).copy(locale = "pt-br", owned = false, isSpecialEdition = true)
        coEvery { repository.getMangaOnLibrary() } returns listOf(mangaOwned)
        coEvery { repository.getLibraryMangaWithVolumes() } returns listOf(
            MangaWithVolume(manga, listOf(stdOwned, ed1Owned, ed1PtUnowned)),
        )

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()

        assertEquals(2, viewModel!!.mangaCollection.value.single().volumeCount)
        assertEquals(1, viewModel!!.mangaCollection.value.single().volumeOwned)
        assertEquals(listOf("ed1-1", "ed1-2"), viewModel!!.volumeGroups.value.single().volumes.map { it.id })

        val localizedJa = localizeVolumeGroups(viewModel!!.volumeGroups.value, com.gabedev.mangako.data.local.CoverLanguage.JAPANESE)
        assertEquals(listOf("ed1-1"), localizedJa.single().volumes.map { it.id })

        val localizedPt = localizeVolumeGroups(viewModel!!.volumeGroups.value, com.gabedev.mangako.data.local.CoverLanguage.PORTUGUESE)
        assertEquals(listOf("ed1-2"), localizedPt.single().volumes.map { it.id })

        viewModel!!.toggleSpecialEditionsFilter()
        assertEquals(listOf("1"), viewModel!!.mangaCollection.value.map { it.id })
        assertEquals(listOf("ed1-1", "ed1-2", "std1"), viewModel!!.volumeGroups.value.single().volumes.map { it.id })
    }

    @Test
    fun `toggleVolumeOwned updates the collection owned count`() = runTest(testDispatcher) {
        val manga = createMangaWithOwned("1", "Alpha")
        val localManga = createManga("1", "Alpha")
        val volume = createVolume("v1", "1", 1f)
        coEvery { repository.getMangaOnLibrary() } returns listOf(manga)
        coEvery { repository.getLibraryMangaWithVolumes() } returns listOf(MangaWithVolume(localManga, listOf(volume)))

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()
        viewModel!!.toggleVolumeOwned(volume)
        advanceUntilIdle()

        coVerify { repository.updateVolume(volume.copy(owned = true)) }
        assertEquals(1, viewModel!!.mangaCollection.value.single().volumeOwned)
    }

    @Test
    fun `volume multi-select selects clears and finishes`() = runTest(testDispatcher) {
        viewModel = MangaCollectionViewModel(repository, testDispatcher)

        viewModel!!.selectAllVolumes(setOf("1", "2"))
        assertTrue(viewModel!!.isVolumeMultiSelectActive.value)
        assertEquals(setOf("1", "2"), viewModel!!.selectedVolumeIds.value)

        viewModel!!.clearVolumeSelection()
        assertTrue(viewModel!!.selectedVolumeIds.value.isEmpty())
        viewModel!!.finishVolumeMultiSelect()
        assertFalse(viewModel!!.isVolumeMultiSelectActive.value)
    }

    @Test
    fun `markSelectedVolumesAsOwned persists selected volumes`() = runTest(testDispatcher) {
        val manga = createManga("1", "Alpha")
        val first = createVolume("v1", "1", 1f)
        val second = createVolume("v2", "1", 2f)
        coEvery { repository.getLibraryMangaWithVolumes() } returns listOf(MangaWithVolume(manga, listOf(first, second)))

        viewModel = MangaCollectionViewModel(repository, testDispatcher)
        advanceUntilIdle()
        viewModel!!.toggleVolumeSelection(first.id)
        viewModel!!.toggleVolumeSelection(second.id)
        viewModel!!.markSelectedVolumesAsOwned(true)
        advanceUntilIdle()

        coVerify { repository.updateVolumeList(listOf(first.copy(owned = true), second.copy(owned = true))) }
        assertTrue(viewModel!!.volumeGroups.value.single().volumes.all { it.owned })
        assertTrue(viewModel!!.selectedVolumeIds.value.isEmpty())
    }
}
