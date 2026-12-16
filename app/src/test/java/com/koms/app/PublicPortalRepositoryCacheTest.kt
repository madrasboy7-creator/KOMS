package com.koms.app

import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.KomsApiService
import com.koms.app.data.repository.PublicPortalRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
class PublicPortalRepositoryCacheTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockWebServer: MockWebServer
    private lateinit var repository: PublicPortalRepositoryImpl

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockWebServer = MockWebServer()
        mockWebServer.start()

        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
        val apiService = Retrofit.Builder()
            .baseUrl(mockWebServer.url("/api/v1/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(KomsApiService::class.java)

        repository = PublicPortalRepositoryImpl(
            apiService = apiService,
            publicCatalogDao = InMemoryPublicCatalogDao(),
            syncMetadataDao = InMemorySyncMetadataDao(),
            errorParser = ApiErrorParser(json),
            json = json,
            dispatchers = TestDispatcherProvider(testDispatcher),
        )
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
        Dispatchers.resetMain()
    }

    @Test
    fun offlineLoadFallsBackToCachedDojosAfterInitialSync() = runTest(testDispatcher) {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "items": [
                        {
                          "id": "dojo-1",
                          "organisationId": "org-1",
                          "organisationName": "KOMS India",
                          "name": "Honbu Dojo",
                          "code": "CHN-01",
                          "address": "12 Anna Salai",
                          "city": "Chennai",
                          "state": "Tamil Nadu",
                          "country": "India",
                          "karateStyles": []
                        }
                      ],
                      "page": 1,
                      "limit": 20,
                      "total": 1,
                      "hasMore": false
                    }
                    """.trimIndent(),
                ),
        )

        val liveResult = repository.loadDojos().getOrThrow()
        assertFalse(liveResult.isFromCache)
        assertEquals("Honbu Dojo", liveResult.data.items.first().name)

        // Simulate server outage / offline
        mockWebServer.enqueue(MockResponse().setResponseCode(503))

        val cachedResult = repository.loadDojos(query = "Honbu").getOrThrow()
        assertTrue(cachedResult.isFromCache)
        assertEquals(1, cachedResult.data.items.size)
        assertEquals("Honbu Dojo", cachedResult.data.items.first().name)
    }
}
