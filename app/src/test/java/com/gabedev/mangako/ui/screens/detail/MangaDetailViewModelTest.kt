package com.gabedev.mangako.ui.screens.detail

import com.gabedev.mangako.data.model.Manga
import com.gabedev.mangako.data.model.MangaWithVolume
import com.gabedev.mangako.data.local.CoverLanguage
import com.gabedev.mangako.data.model.Volume
import com.gabedev.mangako.data.repository.LibraryRepository
import com.gabedev.mangako.data.repository.MangaDexRepository
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MangaDetailViewModelTest {

    private lateinit var apiRepository: MangaDexRepository
    private lateinit var localRepository: LibraryRepository
    private val testDispatcher = StandardTestDispatcher()

    private fun createManga(
        id: String = "manga-1",
        isOnLibrary: Boolean = false
    ) = Manga(
        id = id,
        title = "One Piece",
        coverUrl = "https://example.com/cover.jpg",
        description = "A pirate adventure",
        isOnUserLibrary = isOnLibrary
    )

    private fun createVolume(
        id: String = "vol-1",
        owned: Boolean = false,
        volumeNumber: Float? = 1.0f,
        updatedAt: String? = null,
        locale: String = "ja"
    ) = Volume(
        id = id,
        mangaId = "manga-1",
        title = "One Piece",
        coverUrl = "https://example.com/$id.jpg",
        volume = volumeNumber,
        owned = owned,
        updatedAt = updatedAt,
        locale = locale
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        apiRepository = mockk(relaxed = true)
        localRepository = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        clearAllMocks()
    }

    private fun createViewModel(manga: Manga = createManga(), autoLoad: Boolean = true): MangaDetailViewModel {
        // Mock init calls
        coEvery { localRepository.getManga(any()) } returns null
        coEvery { localRepository.insertManga(any()) } just Runs
        coEvery { localRepository.isMangaInLibrary(any()) } returns false
        coEvery { localRepository.getMangaWithVolume(any()) } returns null
        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returns emptyList()
        coEvery { localRepository.insertVolumeList(any()) } just Runs

        return MangaDetailViewModel(apiRepository, localRepository, manga, autoLoad)
    }

    // --- Selection tests ---

    @Test
    fun `toggleSelection adds id to selection`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.toggleSelection("vol-1")

        assertTrue(vm.selectedIds.value.contains("vol-1"))
        assertTrue(vm.isMultiSelectActive.value)
    }

    @Test
    fun `toggleSelection removes already selected id`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.toggleSelection("vol-1")
        vm.toggleSelection("vol-1")

        assertFalse(vm.selectedIds.value.contains("vol-1"))
        assertFalse(vm.isMultiSelectActive.value)
    }

    @Test
    fun `clearSelection empties selected ids`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.toggleSelection("vol-1")
        vm.toggleSelection("vol-2")
        vm.clearSelection()

        assertTrue(vm.selectedIds.value.isEmpty())
    }

    @Test
    fun `finishMultiSelect disables multi-select and clears selection`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.toggleSelection("vol-1")
        vm.finishMultiSelect()

        assertFalse(vm.isMultiSelectActive.value)
        assertTrue(vm.selectedIds.value.isEmpty())
    }

    @Test
    fun `selectAllVolumes selects all volume ids`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        // Manually set volume list
        vm.volumeList.value = listOf(
            createVolume("v1"),
            createVolume("v2"),
            createVolume("v3")
        )

        vm.selectAllVolumes(setOf("v1", "v2", "v3"))

        assertEquals(3, vm.selectedIds.value.size)
        assertTrue(vm.selectedIds.value.containsAll(setOf("v1", "v2", "v3")))
    }

    @Test
    fun `selectAllVolumes selects only visible ids when filtered`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.volumeList.value = listOf(
            createVolume("v1", volumeNumber = 1.0f),
            createVolume("v2", volumeNumber = 1.5f),
            createVolume("v3", volumeNumber = 2.0f)
        )

        // Simulate filter: only regular volumes (v1, v3)
        vm.selectAllVolumes(setOf("v1", "v3"))

        assertEquals(2, vm.selectedIds.value.size)
        assertTrue(vm.selectedIds.value.containsAll(setOf("v1", "v3")))
        assertFalse(vm.selectedIds.value.contains("v2"))
    }

    // --- addMangaToLibrary tests ---

    @Test
    fun `setCoverLanguageOverride stores the selected language on the manga`() = runTest {
        val vm = createViewModel(autoLoad = false)

        vm.setCoverLanguageOverride(CoverLanguage.PORTUGUESE, CoverLanguage.JAPANESE)
        advanceUntilIdle()

        assertEquals(CoverLanguage.PORTUGUESE.name, vm.mangaState.value.coverLanguage)
        coVerify { localRepository.updateMangaCoverLanguage("manga-1", CoverLanguage.PORTUGUESE.name) }
    }

    @Test
    fun `addMangaToLibrary sets isMangaInLibrary to true on success`() = runTest {
        val manga = createManga()
        coEvery { localRepository.addMangaToLibrary(any()) } just Runs
        val vm = createViewModel(manga)
        advanceUntilIdle()

        vm.addMangaToLibrary(manga)
        advanceUntilIdle()

        assertTrue(vm.isMangaInLibrary.value)
        assertTrue(vm.addResult.value?.isSuccess == true)
    }

    @Test
    fun `addMangaToLibrary sets failure result on exception`() = runTest {
        val manga = createManga()
        coEvery { localRepository.addMangaToLibrary(any()) } throws RuntimeException("error")
        val vm = createViewModel(manga)
        advanceUntilIdle()

        vm.addMangaToLibrary(manga)
        advanceUntilIdle()

        assertTrue(vm.addResult.value?.isFailure == true)
    }

    // --- removeMangaFromLibrary tests ---

    @Test
    fun `removeMangaFromLibrary sets isMangaInLibrary to false on success`() = runTest {
        val manga = createManga(isOnLibrary = true)
        coEvery { localRepository.removeMangaFromLibrary(manga.id) } just Runs
        val vm = createViewModel(manga)
        advanceUntilIdle()

        vm.removeMangaFromLibrary()
        advanceUntilIdle()

        assertFalse(vm.isMangaInLibrary.value)
        assertTrue(vm.removeResult.value?.isSuccess == true)
    }

    @Test
    fun `removeMangaFromLibrary sets failure result on exception`() = runTest {
        val manga = createManga(isOnLibrary = true)
        coEvery { localRepository.removeMangaFromLibrary(manga.id) } throws RuntimeException("error")
        val vm = createViewModel(manga)
        advanceUntilIdle()

        vm.removeMangaFromLibrary()
        advanceUntilIdle()

        assertTrue(vm.removeResult.value?.isFailure == true)
    }

    // --- toggleVolumeOwned tests ---

    @Test
    fun `toggleVolumeOwned flips owned status in volume list`() = runTest {
        val volume = createVolume("v1", owned = false)
        coEvery { localRepository.updateVolume(any()) } just Runs
        val vm = createViewModel()
        advanceUntilIdle()
        vm.volumeList.value = listOf(volume)

        vm.toggleVolumeOwned(volume)
        advanceUntilIdle()

        val updated = vm.volumeList.value.find { it.id == "v1" }
        assertTrue(updated!!.owned)
    }

    @Test
    fun `marking a volume owned emits a manga moment event`() = runTest {
        val volume = createVolume("v1", owned = false)
        val vm = createViewModel(autoLoad = false)
        vm.volumeList.value = listOf(volume)
        val moment = async(start = CoroutineStart.UNDISPATCHED) { vm.mangaMoments.first() }

        vm.toggleVolumeOwned(volume)
        advanceUntilIdle()

        moment.await()
        assertTrue(vm.volumeList.value.single().owned)
    }

    // --- markSelectedListAsOwned tests ---

    @Test
    fun `markSelectedListAsOwned marks selected volumes`() = runTest {
        val v1 = createVolume("v1", owned = false)
        val v2 = createVolume("v2", owned = false)
        coEvery { localRepository.updateVolumeList(any()) } just Runs
        val vm = createViewModel()
        advanceUntilIdle()
        vm.volumeList.value = listOf(v1, v2)
        vm.toggleSelection("v1")

        vm.markSelectedListAsOwned(true)
        advanceUntilIdle()

        val updatedV1 = vm.volumeList.value.find { it.id == "v1" }
        val updatedV2 = vm.volumeList.value.find { it.id == "v2" }
        assertTrue(updatedV1!!.owned)
        assertFalse(updatedV2!!.owned)
        assertTrue(vm.selectedIds.value.isEmpty()) // selection cleared
    }

    // --- clearAddResult / clearRemoveResult tests ---

    @Test
    fun `clearAddResult sets addResult to null`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.addMangaToLibrary(createManga())
        advanceUntilIdle()
        vm.clearAddResult()

        assertNull(vm.addResult.value)
    }

    @Test
    fun `clearRemoveResult sets removeResult to null`() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.removeMangaFromLibrary()
        advanceUntilIdle()
        vm.clearRemoveResult()

        assertNull(vm.removeResult.value)
    }

    // --- init behavior tests ---

    @Test
    fun `detail restores a known cached total when navigation count is zero`() = runTest {
        val manga = createManga()
        val vm = createViewModel(manga)
        coEvery { localRepository.getMangaWithVolume(manga.id) } returns
            MangaWithVolume(manga.copy(volumeCount = 43), emptyList())

        advanceUntilIdle()

        assertEquals(43, vm.mangaState.value.volumeCount)
    }

    @Test
    fun `detail recovers zero count from regular volumes and persists it`() = runTest {
        val manga = createManga().copy(originalLanguage = "ja")
        val vm = createViewModel(manga)
        val volumes = listOf(
            createVolume("ja-15", volumeNumber = 15f),
            createVolume("en-99", volumeNumber = 99f, locale = "en"),
            createVolume("special", volumeNumber = 100f).copy(isSpecialEdition = true),
        )
        coEvery { localRepository.getMangaWithVolume(manga.id) } returns MangaWithVolume(manga, volumes)

        advanceUntilIdle()

        assertEquals(15, vm.mangaState.value.volumeCount)
        coVerify { localRepository.updateManga(match { it.volumeCount == 15 }) }
    }

    @Test
    fun `partial volume page never lowers known catalog total`() = runTest {
        val manga = createManga().copy(volumeCount = 43)
        val vm = createViewModel(manga)
        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returns
            listOf(createVolume("first-page", volumeNumber = 10f))

        advanceUntilIdle()

        assertEquals(43, vm.mangaState.value.volumeCount)
    }

    @Test
    fun `init inserts manga if not in local database`() = runTest {

        coEvery { localRepository.getManga("manga-1") } returns null

        createViewModel()
        advanceUntilIdle()

        coVerify(exactly = 1) { localRepository.getManga("manga-1") }
        coVerify(exactly = 1) { localRepository.insertManga(any()) }
    }

    @Test
    fun `init does not insert manga if already in local database`() = runTest {
        createViewModel()

        // Override the default mock (which returns null) before init coroutines run
        coEvery { localRepository.getManga("manga-1") } returns createManga()
        advanceUntilIdle()

        coVerify { localRepository.getManga("manga-1") }
        coVerify(exactly = 0) { localRepository.insertManga(any()) }
    }

    // --- Deduplication tests ---

    @Test
    fun `loadCoverList keeps only one volume per volume number`() = runTest {
        val manga = createManga()
        val duplicateVolumes = listOf(
            createVolume(id = "v1", volumeNumber = 1.0f, updatedAt = "2024-01-01T00:00:00Z"),
            createVolume(id = "v2", volumeNumber = 1.0f, updatedAt = "2024-01-02T00:00:00Z"),
            createVolume(id = "v3", volumeNumber = 2.0f, updatedAt = "2024-01-01T00:00:00Z")
        )

        val vm = createViewModel(manga)

        // Set up mocks after createViewModel (which overrides them with emptyList),
        // but before advanceUntilIdle (which actually runs the init coroutines)
        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returns duplicateVolumes
        coEvery { localRepository.insertVolumeList(any()) } just Runs

        advanceUntilIdle()

        // Should only have 2 volumes (volume 1 and volume 2)
        assertEquals(2, vm.volumeList.value.size)
    }

    @Test
    fun `loadCoverList keeps most recently updated volume when duplicates exist`() = runTest {
        val manga = createManga()
        val duplicateVolumes = listOf(
            createVolume(id = "v1", volumeNumber = 1.0f, updatedAt = "2024-01-01T00:00:00Z"),
            createVolume(id = "v2", volumeNumber = 1.0f, updatedAt = "2024-01-03T00:00:00Z"),
            createVolume(id = "v3", volumeNumber = 1.0f, updatedAt = "2024-01-02T00:00:00Z")
        )

        val vm = createViewModel(manga)

        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returns duplicateVolumes
        coEvery { localRepository.insertVolumeList(any()) } just Runs

        advanceUntilIdle()

        // Should only have 1 volume
        assertEquals(1, vm.volumeList.value.size)

        // Should keep the most recently updated volume (v2 with 2024-01-03)
        val volume = vm.volumeList.value.first()
        assertEquals("v2", volume.id)
        assertEquals("2024-01-03T00:00:00Z", volume.updatedAt)
    }

    @Test
    fun `loadMoreVolumes maintains deduplication across pages`() = runTest {
        val manga = createManga()
        val initialVolumes = listOf(
            createVolume(id = "v1", volumeNumber = 1.0f, updatedAt = "2024-01-01T00:00:00Z")
        )
        val moreVolumes = listOf(
            createVolume(id = "v2", volumeNumber = 1.0f, updatedAt = "2024-01-02T00:00:00Z"),
            createVolume(id = "v3", volumeNumber = 2.0f, updatedAt = "2024-01-01T00:00:00Z")
        )

        val vm = createViewModel(manga)

        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returnsMany listOf(
            initialVolumes,
            moreVolumes
        )
        coEvery { localRepository.insertVolumeList(any()) } just Runs
        coEvery { localRepository.getMangaWithVolume(any()) } returns null
        advanceUntilIdle()

        // Initial load should have 1 volume
        assertEquals(1, vm.volumeList.value.size)

        vm.loadMoreVolumes()
        advanceUntilIdle()

        // After loading more, should have 2 unique volumes (1 and 2)
        assertEquals(2, vm.volumeList.value.size)

        // Volume 1 should be the most recently updated (v2)
        val volume1 = vm.volumeList.value.find { it.volume == 1.0f }
        assertEquals("v2", volume1?.id)
        assertEquals("2024-01-02T00:00:00Z", volume1?.updatedAt)
    }

    @Test
    fun `loadCoverList keeps same volume number for different locales`() = runTest {
        val manga = createManga()
        val regionalVolumes = listOf(
            createVolume(id = "v1-ja", volumeNumber = 1.0f, locale = "ja"),
            createVolume(id = "v1-en", volumeNumber = 1.0f, locale = "en")
        )

        val vm = createViewModel(manga)

        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returns regionalVolumes
        coEvery { localRepository.insertVolumeList(any()) } just Runs

        advanceUntilIdle()

        assertEquals(2, vm.volumeList.value.size)
        assertTrue(vm.volumeList.value.any { it.volume == 1.0f && it.locale == "ja" })
        assertTrue(vm.volumeList.value.any { it.volume == 1.0f && it.locale == "en" })
    }

    @Test
    fun `no duplicated covers are inserted into local database`() = runTest {
        val manga = createManga()
        val duplicateVolumes = listOf(
            createVolume(id = "v1", volumeNumber = 1.0f, updatedAt = "2024-01-01T00:00:00Z"),
            createVolume(id = "v2", volumeNumber = 1.0f, updatedAt = "2024-01-02T00:00:00Z"),
            createVolume(id = "v3", volumeNumber = 1.0f, updatedAt = "2024-01-03T00:00:00Z"),
            createVolume(id = "v4", volumeNumber = 2.0f, updatedAt = "2024-01-01T00:00:00Z")
        )

        val vm = createViewModel(manga)

        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returns duplicateVolumes
        coEvery { localRepository.insertVolumeList(any()) } just Runs

        advanceUntilIdle()

        // Verify that only unique volumes by volume number are inserted
        assertEquals(2, vm.volumeList.value.size)

        // Verify no duplicate volume numbers in inserted list
        val volumeNumbers = vm.volumeList.value.mapNotNull { it.volume }.toSet()
        assertEquals(2, volumeNumbers.size)
        assertTrue(volumeNumbers.contains(1.0f))
        assertTrue(volumeNumbers.contains(2.0f))

        // Verify the most recently updated volume 1 is inserted (v3)
        val insertedVolume1 = vm.volumeList.value.find { it.volume == 1.0f }
        assertEquals("v3", insertedVolume1?.id)
        assertEquals("2024-01-03T00:00:00Z", insertedVolume1?.updatedAt)
    }

    @Test
    fun `refreshManga deduplicates volumes by volume number`() = runTest {
        val manga = createManga()
        val duplicateVolumes = listOf(
            createVolume(id = "v1", volumeNumber = 15.0f, updatedAt = "2024-01-01T00:00:00Z"),
            createVolume(id = "v2", volumeNumber = 15.0f, updatedAt = "2024-01-02T00:00:00Z"),
            createVolume(id = "v3", volumeNumber = 16.0f, updatedAt = "2024-01-01T00:00:00Z")
        )

        val vm = createViewModel(manga)
        advanceUntilIdle()

        // Setup mock for refresh
        coEvery { apiRepository.getManga(any(), refresh = true) } returns manga
        coEvery { localRepository.updateManga(any()) } returns manga
        coEvery { apiRepository.getCoverListByManga(any(), any(), any(), refresh = true) } returns duplicateVolumes
        coEvery { localRepository.updateOrInsertVolumeList(any()) } just Runs
        coEvery { localRepository.getMangaWithVolume(any()) } returns null

        vm.refreshManga()
        advanceUntilIdle()

        // Verify that updateOrInsertVolumeList was called with deduplicated list
        coVerify {
            localRepository.updateOrInsertVolumeList(match { volumeList ->
                // Should have only 2 unique volumes (15 and 16)
                volumeList.size == 2 &&
                volumeList.mapNotNull { it.volume }.toSet().size == 2 &&
                // Volume 15 should be the most recent one (v2)
                volumeList.find { it.volume == 15.0f }?.id == "v2"
            })
        }
    }

    @Test
    fun `deduplication preserves all null-volume entries`() = runTest {
        val manga = createManga()
        val volumesWithNulls = listOf(
            createVolume(id = "v1", volumeNumber = 1.0f, updatedAt = "2024-01-01T00:00:00Z"),
            createVolume(id = "v2", volumeNumber = 1.0f, updatedAt = "2024-01-02T00:00:00Z"),
            createVolume(id = "special1", volumeNumber = null, updatedAt = "2024-01-01T00:00:00Z"),
            createVolume(id = "special2", volumeNumber = null, updatedAt = "2024-01-02T00:00:00Z"),
            createVolume(id = "special3", volumeNumber = null, updatedAt = "2024-01-03T00:00:00Z")
        )

        val vm = createViewModel(manga)

        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returns volumesWithNulls
        coEvery { localRepository.insertVolumeList(any()) } just Runs

        advanceUntilIdle()

        // Verify that all null-volume entries are preserved (3 specials + 1 numbered volume)
        assertEquals(4, vm.volumeList.value.size)

        // Verify the numbered volume was deduplicated (only v2 kept)
        val numberedVolumes = vm.volumeList.value.filter { it.volume != null }
        assertEquals(1, numberedVolumes.size)
        assertEquals("v2", numberedVolumes.first().id)

        // Verify all 3 null-volume entries are preserved
        val unnumberedVolumes = vm.volumeList.value.filter { it.volume == null }
        assertEquals(3, unnumberedVolumes.size)
        assertTrue(unnumberedVolumes.any { it.id == "special1" })
        assertTrue(unnumberedVolumes.any { it.id == "special2" })
        assertTrue(unnumberedVolumes.any { it.id == "special3" })
    }

    @Test
    fun `loadMoreVolumes sets noMoreVolume when API returns empty list`() = runTest {
        val manga = createManga()
        val initialVolumes = listOf(
            createVolume(id = "v1", volumeNumber = 1.0f)
        )

        val vm = createViewModel(manga)

        // Setup initial volumes
        coEvery { apiRepository.getCoverListByManga(any(), any(), any()) } returns initialVolumes
        coEvery { localRepository.insertVolumeList(any()) } just Runs

        advanceUntilIdle()

        // Setup for loadMore returning empty list
        coEvery { apiRepository.getCoverListByManga(any(), offset = any(), any()) } returns emptyList()

        vm.loadMoreVolumes()
        advanceUntilIdle()

        // Verify noMoreVolume is set to true
        assertTrue(vm.noMoreVolume.value)
    }

    @Test
    fun `refreshManga resets pagination state`() = runTest {
        val manga = createManga()
        val volumes = listOf(
            createVolume(id = "v1", volumeNumber = 1.0f)
        )

        val vm = createViewModel(manga)
        advanceUntilIdle()

        // Manually set noMoreVolume to true
        vm.noMoreVolume.value = true

        // Setup mock for refresh
        coEvery { apiRepository.getManga(any(), refresh = true) } returns manga
        coEvery { localRepository.updateManga(any()) } returns manga
        coEvery { apiRepository.getCoverListByManga(any(), any(), any(), refresh = true) } returns volumes
        coEvery { localRepository.updateOrInsertVolumeList(any()) } just Runs
        coEvery { localRepository.getMangaWithVolume(any()) } returns null

        vm.refreshManga()
        advanceUntilIdle()

        // Verify noMoreVolume is reset to false
        assertFalse(vm.noMoreVolume.value)
    }

    @Test
    fun `refreshManga updates mangaState volumeCount`() = runTest {
        val manga = createManga()
        val updatedManga = manga.copy(volumeCount = 27)

        val vm = createViewModel(manga)
        advanceUntilIdle()

        assertEquals(0, vm.mangaState.value.volumeCount)

        coEvery { apiRepository.getManga(any(), refresh = true) } returns updatedManga
        coEvery { localRepository.updateManga(any()) } returns updatedManga
        coEvery { apiRepository.getCoverListByManga(any(), any(), any(), refresh = true) } returns emptyList()
        coEvery { localRepository.updateOrInsertVolumeList(any()) } just Runs
        coEvery { localRepository.getMangaWithVolume(any()) } returns null

        vm.refreshManga()
        advanceUntilIdle()

        assertEquals(27, vm.mangaState.value.volumeCount)
    }

    @Test
    fun `refreshManga exposes refreshing state only for a manual refresh`() = runTest {
        val manga = createManga()
        val vm = createViewModel(manga)
        advanceUntilIdle()
        val refreshStarted = CompletableDeferred<Unit>()
        val finishRefresh = CompletableDeferred<Unit>()
        coEvery { apiRepository.getManga(any(), refresh = true) } coAnswers {
            refreshStarted.complete(Unit)
            finishRefresh.await()
            manga
        }

        vm.refreshManga()
        runCurrent()

        assertTrue(refreshStarted.isCompleted)
        assertTrue(vm.isRefreshing.value)

        finishRefresh.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.isRefreshing.value)
    }

    @Test
    fun `loadMoreVolumes does not call API when noMoreVolume is true`() = runTest {
        val manga = createManga()
        val vm = createViewModel(manga, false) // disable auto-load in init
        advanceUntilIdle()

        // Set noMoreVolume to true
        vm.noMoreVolume.value = true

        // Try to load more volumes
        vm.loadMoreVolumes()
        advanceUntilIdle()

        // Verify API was not called with offset
        coVerify(exactly = 0) {
            apiRepository.getCoverListByManga(any(), offset = any(), any())
        }
    }

    @Test
    fun `setCollectionEdition updates state, clears selection and persists normalized value`() = runTest {
        val manga = createManga()
        val vm = createViewModel(manga, autoLoad = false)
        coEvery { localRepository.updateMangaCollectionEdition(manga.id, "1") } just Runs
        coEvery { localRepository.updateMangaCollectionEdition(manga.id, null) } just Runs

        vm.toggleSelection("v1")
        assertTrue(vm.isMultiSelectActive.value)

        vm.setCollectionEdition(".10")
        advanceUntilIdle()

        assertEquals("1", vm.mangaState.value.collectionEdition)
        assertFalse(vm.isMultiSelectActive.value)
        coVerify { localRepository.updateMangaCollectionEdition(manga.id, "1") }

        vm.setCollectionEdition("0")
        advanceUntilIdle()

        assertEquals(null, vm.mangaState.value.collectionEdition)
        coVerify { localRepository.updateMangaCollectionEdition(manga.id, null) }
    }
}
