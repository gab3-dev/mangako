package com.gabedev.mangako.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gabedev.mangako.data.model.ShoppingOffersResponse
import com.gabedev.mangako.data.model.Volume
import com.gabedev.mangako.data.repository.ShoppingRepository
import com.gabedev.mangako.data.repository.ShoppingNotConfiguredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

enum class ShoppingOffersError {
    AUTHENTICATION, NOT_CONFIGURED, UNAVAILABLE, RATE_LIMITED, TIMEOUT, CONNECTION, UNKNOWN,
}

data class VolumeOffersUiState(
    val volume: Volume,
    val response: ShoppingOffersResponse? = null,
    val isLoading: Boolean = true,
    val error: ShoppingOffersError? = null,
)

data class ShoppingOffersUiState(val results: List<VolumeOffersUiState> = emptyList()) {
    val isLoading: Boolean get() = results.any { it.isLoading }
}

class ShoppingOffersViewModel(
    private val repository: ShoppingRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    val state = MutableStateFlow(ShoppingOffersUiState())
    private var requestJob: Job? = null
    private var mangaTitle = ""
    private var mangaReference: String? = null
    private var requestNumber = 0

    fun searchOffers(title: String, volumes: List<Volume>, mangaRef: String? = null) {
        mangaTitle = title
        mangaReference = mangaRef
        requestJob?.cancel()
        val request = ++requestNumber
        val selected = volumes.distinctBy { it.id }
        state.value = ShoppingOffersUiState(selected.map { VolumeOffersUiState(it) })
        loadOffers(request, selected)
    }

    fun retry(volumeId: String) {
        if (state.value.isLoading) return
        val failed = state.value.results.firstOrNull { it.volume.id == volumeId && it.error != null } ?: return
        val request = ++requestNumber
        state.update { current ->
            current.copy(results = current.results.map {
                if (it.volume.id == volumeId) it.copy(isLoading = true, error = null) else it
            })
        }
        loadOffers(request, listOf(failed.volume))
    }

    private fun loadOffers(request: Int, volumes: List<Volume>) {
        val title = mangaTitle
        val reference = mangaReference
        requestJob = viewModelScope.launch(dispatcher) {
            // Keep requests bounded while allowing each selected volume to finish independently.
            val permits = Semaphore(2)
            volumes.forEach { volume ->
                launch {
                    permits.withPermit {
                        val result = try {
                            VolumeOffersUiState(
                                volume = volume,
                                response = repository.searchOffers(title, volume.volume, volume.locale, reference),
                                isLoading = false,
                            )
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            VolumeOffersUiState(volume = volume, isLoading = false, error = error.shoppingError())
                        }
                        if (request == requestNumber) {
                            state.update { current ->
                                current.copy(results = current.results.map {
                                    if (it.volume.id == volume.id) result else it
                                })
                            }
                        }
                    }
                }
            }
        }
    }

    fun clear() {
        requestNumber += 1
        requestJob?.cancel()
        requestJob = null
        state.value = ShoppingOffersUiState()
    }
}

private fun Exception.shoppingError(): ShoppingOffersError = when (this) {
    is ShoppingNotConfiguredException -> ShoppingOffersError.NOT_CONFIGURED
    is HttpException -> when (code()) {
        401, 403 -> ShoppingOffersError.AUTHENTICATION
        404, 503 -> ShoppingOffersError.NOT_CONFIGURED
        429 -> ShoppingOffersError.RATE_LIMITED
        502, 504 -> ShoppingOffersError.UNAVAILABLE
        else -> ShoppingOffersError.UNKNOWN
    }
    is SocketTimeoutException -> ShoppingOffersError.TIMEOUT
    is IOException -> ShoppingOffersError.CONNECTION
    else -> ShoppingOffersError.UNKNOWN
}
