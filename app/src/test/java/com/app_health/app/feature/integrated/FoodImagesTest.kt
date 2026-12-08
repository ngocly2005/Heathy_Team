package com.app_health.app.feature.integrated

import com.app_health.app.core.network.SessionRequestTag
import com.google.gson.Gson
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class FoodImagesTest {
    private fun log(extra: String = ""): FoodLogDto = Gson().fromJson("""{
        "id":91,"food_id":null,"log_date":"2026-12-08","meal_type":"lunch","meal_time":null,
        "grams":100,"food_name":"Apple","calories_kcal":52,"protein_g":0.3,"carb_g":13.8,"fat_g":0.2 $extra
    }""", FoodLogDto::class.java)

    @Test fun diaryResolvesItsLogIdentityAndSupportsExistingCatalogEntries() {
        val old = log().copy(food_id = 7)
        assertNull(old.custom_food_id)
        assertEquals(FoodImageSource.Diary(91), foodImageSource(old))
        val personal = log(",\"custom_food_id\":7")
        assertEquals(7L, personal.custom_food_id)
        assertEquals(FoodImageSource.Diary(91), foodImageSource(personal))
        // An AI/manual/legacy snapshot named Apple is not sufficient to select a catalog photo.
        assertNull(foodImageSource(log()))
    }

    @Test fun catalogAndPersonalIdsCannotSelectEachOthersImage() {
        val catalog = FoodDto(1, "Apple", 52.0, 0.3, 13.8, 0.2, has_image = true)
        assertEquals(FoodImageSource.Catalog(1), foodImageSource(catalog))
        assertEquals(FoodImageSource.Personal(1), foodImageSource(catalog.copy(is_custom = true)))
        assertNull(foodImageSource(catalog.copy(has_image = false)))
    }

    private fun api(server: MockWebServer, client: OkHttpClient): AppApi = Retrofit.Builder()
        .baseUrl(server.url("/")).client(client)
        .addConverterFactory(GsonConverterFactory.create()).build().create(AppApi::class.java)

    @Test fun sharedLoaderUsesAuthenticatedOwnerTagsAndTheCorrectImageEndpoint() = runBlocking {
        MockWebServer().use { server ->
            val owners = mutableListOf<Long?>()
            val client = OkHttpClient.Builder().addInterceptor { chain ->
                owners += chain.request().tag(SessionRequestTag::class.java)?.userId
                chain.proceed(chain.request())
            }.build()
            try {
                val api = api(server, client)
                val loader = FoodImageLoader()
                for (source in listOf(FoodImageSource.Catalog(7), FoodImageSource.Personal(7), FoodImageSource.Diary(91))) {
                    server.enqueue(MockResponse().setBody("image-bytes"))
                    assertEquals("image-bytes", loader.read(api, SessionRequestTag(4), source).decodeToString())
                }
                assertEquals(listOf("/api/v1/foods/7/image", "/api/v1/custom-foods/7/image",
                    "/api/v1/food-logs/91/image"), List(3) { server.takeRequest().path })
                assertEquals(listOf(4L, 4L, 4L), owners)
            } finally { client.connectionPool.evictAll(); client.dispatcher.executorService.shutdown() }
        }
    }

    @Test fun imageBurstKeepsAtMostThreeRequestsInFlightAcrossScreens() = runBlocking {
        MockWebServer().use { server ->
            val firstThree = CountDownLatch(3)
            val fourth = CountDownLatch(1)
            val release = CountDownLatch(1)
            val seen = AtomicInteger()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    if (seen.incrementAndGet() <= 3) firstThree.countDown() else fourth.countDown()
                    release.await(5, TimeUnit.SECONDS)
                    return MockResponse().setBody("image")
                }
            }
            val client = OkHttpClient()
            try {
                val api = api(server, client)
                val loader = FoodImageLoader()
                val jobs = (1L..6L).map { id -> async {
                    val source = if (id % 2L == 0L) FoodImageSource.Diary(id) else FoodImageSource.Catalog(id)
                    loader.read(api, SessionRequestTag(4), source)
                } }
                withContext(Dispatchers.IO) {
                    assertTrue(firstThree.await(5, TimeUnit.SECONDS))
                    assertFalse(fourth.await(300, TimeUnit.MILLISECONDS))
                }
                release.countDown()
                assertEquals(6, jobs.awaitAll().size)
                assertEquals(6, seen.get())
            } finally {
                release.countDown()
                client.connectionPool.evictAll(); client.dispatcher.executorService.shutdown()
            }
        }
    }
}
