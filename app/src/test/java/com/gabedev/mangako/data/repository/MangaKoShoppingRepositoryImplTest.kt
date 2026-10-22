package com.gabedev.mangako.data.repository

import com.gabedev.mangako.data.remote.api.MangaKoAPI
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlinx.coroutines.runBlocking
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class MangaKoShoppingRepositoryImplTest {
    @Test
    fun `search offers sends volume query and maps offer fields`() = runBlocking {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{
                        "query":"Dorohedoro mangá volume 3",
                        "fetchedAt":"2026-09-29T12:00:00Z",
                        "volumeSpecific":true,
                        "offers":[{
                            "id":"MLB123","title":"Dorohedoro vol. 3","price":30.0,
                            "originalPrice":40.0,"discountPercent":25,"currencyId":"BRL",
                            "permalink":"https://produto.mercadolivre.com.br/MLB-123",
                            "thumbnail":null,"sellerName":"Loja","condition":"new"
                        }]
                    }""".trimIndent(),
                ),
        )
        server.start()
        try {
            val api = Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(MangaKoAPI::class.java)
            val repository = MangaKoShoppingRepositoryImpl(api)

            val response = repository.searchOffers("Dorohedoro", 3f, "pt-br", "manga-id")
            val request = server.takeRequest()

            assertEquals("GET", request.method)
            assertEquals("/shopping/mercado-livre/offers", request.requestUrl?.encodedPath)
            assertEquals("Dorohedoro", request.requestUrl?.queryParameter("title"))
            assertEquals("3.0", request.requestUrl?.queryParameter("volume"))
            assertEquals("pt-br", request.requestUrl?.queryParameter("locale"))
            assertEquals("manga-id", request.requestUrl?.queryParameter("mangaRef"))
            assertEquals(true, response.volumeSpecific)
            assertEquals("MLB123", response.offers.single().id)
            assertEquals(30.0, response.offers.single().price, 0.0)
            assertEquals(25, response.offers.single().discountPercent)
        } finally {
            server.shutdown()
        }
    }
}
