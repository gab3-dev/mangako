package com.gabedev.mangako.data.repository

import com.gabedev.mangako.data.model.ShoppingOffersResponse

interface ShoppingRepository {
    suspend fun searchOffers(title: String, volume: Float?, locale: String, mangaRef: String? = null): ShoppingOffersResponse
}
