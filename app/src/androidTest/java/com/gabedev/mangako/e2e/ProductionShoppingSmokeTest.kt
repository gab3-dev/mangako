package com.gabedev.mangako.e2e

import androidx.test.platform.app.InstrumentationRegistry
import com.gabedev.mangako.AppContainer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class ProductionShoppingSmokeTest {
    @Test
    fun configuredAndroidClientLoadsRealOffers() = runBlocking {
        // Explicit opt-in: routine UI tests must not depend on production or marketplace availability.
        assumeTrue(InstrumentationRegistry.getArguments().getString("productionShoppingSmoke") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val container = AppContainer.create(context)
        for ((title, volume) in listOf("葬送のフリーレン" to 1f, "Sousou no Frieren" to 3f, "Frieren: Beyond Journey’s End" to 15f)) {
            val response = container.shoppingRepository.searchOffers(
                title, volume, "ja", "b0b721ff-c388-4486-aa0f-c2b0bb321512",
            )
            assertTrue(response.volumeSpecific)
            assertTrue("No real offers for $title volume $volume", response.offers.isNotEmpty())
            assertTrue(response.offers.all { it.currencyId == "BRL" && it.price > 0 && it.title.contains("Frieren", ignoreCase = true) })
        }
    }
}
