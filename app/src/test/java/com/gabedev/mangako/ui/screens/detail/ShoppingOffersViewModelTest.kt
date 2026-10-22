package com.gabedev.mangako.ui.screens.detail

import androidx.lifecycle.viewModelScope
import com.gabedev.mangako.data.model.ShoppingOffer
import com.gabedev.mangako.data.model.ShoppingOffersResponse
import com.gabedev.mangako.data.model.Volume
import com.gabedev.mangako.data.repository.ShoppingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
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
class ShoppingOffersViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private fun volume(number: Float? = 2f) = Volume(
        id = "volume-id",
        mangaId = "manga-id",
        title = "Manga title",
        coverUrl = "https://example.com/cover.jpg",
        volume = number,
        locale = "pt-br",
    )

    private fun response() = ShoppingOffersResponse(
        query = "Manga title mangá volume 2",
        fetchedAt = "2026-09-29T12:00:00Z",
        volumeSpecific = true,
        offers = listOf(
            ShoppingOffer(
                id = "offer-id",
                title = "Volume 2",
                price = 20.0,
                originalPrice = 25.0,
                discountPercent = 20,
                currencyId = "BRL",
                permalink = "https://produto.mercadolivre.com.br/MLB-1",
                thumbnail = null,
                sellerName = "Seller",
                condition = "new",
            ),
        ),
    )

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `search loads offers for the selected volume`() = runTest {
        var requested: Triple<String, Float?, String>? = null
        val repository = object : ShoppingRepository {
            override suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String?): ShoppingOffersResponse {
                requested = Triple(title, volume, locale)
                return response()
            }
        }
        val viewModel = ShoppingOffersViewModel(repository, dispatcher)
        try {
            viewModel.searchOffers("Manga title", listOf(volume()))
            advanceUntilIdle()

            assertEquals(Triple("Manga title", 2f, "pt-br"), requested)
            assertEquals("offer-id", viewModel.state.value.results.single().response?.offers?.single()?.id)
            assertFalse(viewModel.state.value.isLoading)
            assertNull(viewModel.state.value.results.single().error)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `failed search can be retried and preserves volume selection`() = runTest {
        var calls = 0
        val repository = object : ShoppingRepository {
            override suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String?): ShoppingOffersResponse {
                calls++
                if (calls == 1) error("API unavailable")
                return response()
            }
        }
        val viewModel = ShoppingOffersViewModel(repository, dispatcher)
        try {
            viewModel.searchOffers("Manga title", listOf(volume()))
            advanceUntilIdle()
            assertEquals(ShoppingOffersError.UNKNOWN, viewModel.state.value.results.single().error)
            assertEquals("volume-id", viewModel.state.value.results.single().volume.id)

            viewModel.retry("volume-id")
            advanceUntilIdle()

            assertEquals(2, calls)
            assertNull(viewModel.state.value.results.single().error)
            assertEquals("offer-id", viewModel.state.value.results.single().response?.offers?.single()?.id)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `unnumbered volume passes no number to repository`() = runTest {
        var requestedVolume: Float? = 1f
        val repository = object : ShoppingRepository {
            override suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String?): ShoppingOffersResponse {
                requestedVolume = volume
                return response().copy(volumeSpecific = volume != null)
            }
        }
        val viewModel = ShoppingOffersViewModel(repository, dispatcher)
        try {
            viewModel.searchOffers("Manga title", listOf(volume(number = null)))
            advanceUntilIdle()

            assertEquals(null, requestedVolume)
            assertFalse(viewModel.state.value.results.single().response?.volumeSpecific ?: true)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `retry does nothing before a volume is selected`() = runTest {
        var calls = 0
        val repository = object : ShoppingRepository {
            override suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String?): ShoppingOffersResponse {
                calls++
                return response()
            }
        }
        val viewModel = ShoppingOffersViewModel(repository, dispatcher)
        try {
            viewModel.retry("volume-id")
            advanceUntilIdle()

            assertEquals(0, calls)
            assertTrue(viewModel.state.value.results.isEmpty())
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `clear resets an active offer search`() = runTest {
        val repository = object : ShoppingRepository {
            override suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String?): ShoppingOffersResponse = response()
        }
        val viewModel = ShoppingOffersViewModel(repository, dispatcher)
        try {
            viewModel.searchOffers("Manga title", listOf(volume()))
            assertTrue(viewModel.state.value.isLoading)

            viewModel.clear()
            advanceUntilIdle()

            assertTrue(viewModel.state.value.results.isEmpty())
            assertFalse(viewModel.state.value.isLoading)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `multiple volumes keep successful offers when another volume fails and retry only failed volume`() = runTest {
        val calls = mutableListOf<Float?>()
        var failSecond = true
        val repository = object : ShoppingRepository {
            override suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String?): ShoppingOffersResponse {
                calls += volume
                if (volume == 2f && failSecond) throw java.net.SocketTimeoutException()
                return response()
            }
        }
        val vm = ShoppingOffersViewModel(repository, dispatcher)
        try {
            vm.searchOffers("Frieren", listOf(volume(1f).copy(id = "first"), volume(2f).copy(id = "second")))
            advanceUntilIdle()

            assertEquals(2, vm.state.value.results.size)
            assertNull(vm.state.value.results[0].error)
            assertEquals(ShoppingOffersError.TIMEOUT, vm.state.value.results[1].error)
            assertEquals("offer-id", vm.state.value.results[0].response?.offers?.single()?.id)

            failSecond = false
            vm.retry("second")
            advanceUntilIdle()

            assertEquals(listOf(1f, 2f, 2f), calls)
            assertTrue(vm.state.value.results.all { it.response != null && it.error == null })
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun `multi volume search limits concurrent requests to two`() = runTest {
        var active = 0
        var maxActive = 0
        val repository = object : ShoppingRepository {
            override suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String?): ShoppingOffersResponse {
                active++
                maxActive = maxOf(maxActive, active)
                try {
                    delay(100)
                    return response()
                } finally {
                    active--
                }
            }
        }
        val vm = ShoppingOffersViewModel(repository, dispatcher)
        try {
            vm.searchOffers("Frieren", (1..6).map { volume(it.toFloat()).copy(id = "v$it") })
            advanceUntilIdle()
            assertEquals(2, maxActive)
            assertEquals(6, vm.state.value.results.count { it.response != null })
            assertFalse(vm.state.value.isLoading)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun `clear cancels pending requests and leaves no late results`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repository = object : ShoppingRepository {
            override suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String?): ShoppingOffersResponse {
                gate.await()
                return response()
            }
        }
        val vm = ShoppingOffersViewModel(repository, dispatcher)
        try {
            vm.searchOffers("Frieren", listOf(volume()))
            runCurrent()
            vm.clear()
            gate.complete(Unit)
            advanceUntilIdle()
            assertTrue(vm.state.value.results.isEmpty())
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}
