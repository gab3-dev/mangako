package com.gabedev.mangako.data.model

data class ShoppingOffer(
    val id: String,
    val title: String,
    val price: Double,
    val originalPrice: Double?,
    val discountPercent: Int?,
    val currencyId: String,
    val permalink: String,
    val thumbnail: String?,
    val sellerName: String?,
    val condition: String?,
)

data class ShoppingOffersResponse(
    val query: String,
    val fetchedAt: String,
    val volumeSpecific: Boolean,
    val offers: List<ShoppingOffer>,
)
