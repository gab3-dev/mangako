package com.gabedev.mangako.data.repository

import com.gabedev.mangako.data.model.ShoppingOffersResponse
import com.gabedev.mangako.data.remote.api.MangaKoAPI
import kotlinx.coroutines.CancellationException

class MangaKoShoppingRepositoryImpl(
    private val api: MangaKoAPI,
    private val onError: (Exception) -> Unit = {},
) : ShoppingRepository {
    override suspend fun searchOffers(
        title: String,
        volume: Float?,
        locale: String,
        mangaRef: String?,
    ): ShoppingOffersResponse {
        try {
            return api.searchMercadoLivreOffers(title, volume, locale, mangaRef).toModel()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onError(error)
            throw error
        }
    }
}

class UnavailableShoppingRepository : ShoppingRepository {
    override suspend fun searchOffers(
        title: String,
        volume: Float?,
        locale: String,
        mangaRef: String?,
    ): ShoppingOffersResponse {
        throw ShoppingNotConfiguredException()
    }
}

class ShoppingNotConfiguredException : IllegalStateException("Shopping API is not configured")
