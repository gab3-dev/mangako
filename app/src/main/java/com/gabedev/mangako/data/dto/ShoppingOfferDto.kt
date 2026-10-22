package com.gabedev.mangako.data.dto

import com.gabedev.mangako.data.model.ShoppingOffer
import com.gabedev.mangako.data.model.ShoppingOffersResponse
import com.google.gson.annotations.SerializedName

data class ShoppingOffersResponseDto(
    val query: String,
    @SerializedName("fetchedAt") val fetchedAt: String,
    @SerializedName("volumeSpecific") val volumeSpecific: Boolean,
    val offers: List<ShoppingOfferDto>,
) {
    fun toModel() = ShoppingOffersResponse(
        query = query,
        fetchedAt = fetchedAt,
        volumeSpecific = volumeSpecific,
        offers = offers.map(ShoppingOfferDto::toModel),
    )
}

data class ShoppingOfferDto(
    val id: String,
    val title: String,
    val price: Double,
    @SerializedName("originalPrice") val originalPrice: Double?,
    @SerializedName("discountPercent") val discountPercent: Int?,
    @SerializedName("currencyId") val currencyId: String,
    val permalink: String,
    val thumbnail: String?,
    @SerializedName("sellerName") val sellerName: String?,
    val condition: String?,
) {
    fun toModel() = ShoppingOffer(
        id = id,
        title = title,
        price = price,
        originalPrice = originalPrice,
        discountPercent = discountPercent,
        currencyId = currencyId,
        permalink = permalink,
        thumbnail = thumbnail,
        sellerName = sellerName,
        condition = condition,
    )
}
