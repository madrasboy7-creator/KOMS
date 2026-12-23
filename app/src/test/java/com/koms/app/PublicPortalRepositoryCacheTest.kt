package com.koms.app

import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.KomsApiService
import com.koms.app.data.local.AppSyncMetadataEntity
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
    private lateinit var syncMetadataDao: InMemorySyncMetadataDao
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

        syncMetadataDao = InMemorySyncMetadataDao()
        repository = PublicPortalRepositoryImpl(
            apiService = apiService,
            publicCatalogDao = InMemoryPublicCatalogDao(),
            syncMetadataDao = syncMetadataDao,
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

    @Test
    fun expiredTtlCacheIsNotServedAndUnpublishedAnnouncementsAreEvictedOnRefresh() = runTest(testDispatcher) {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "items": [
                        {
                          "id": "ann-live",
                          "organisationId": "org-1",
                          "title": "KOMS LIVE SYNC TEST",
                          "shortDescription": "Live summary",
                          "body": "Testing synchronization",
                          "publishedAt": "2026-12-20T00:00:00Z",
                          "expiresAt": null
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
        val first = repository.loadAnnouncements().getOrThrow()
        assertEquals(1, first.data.items.size)

        // When unpublished on server (empty list on page 1), cache replaces previous entries
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"items":[],"page":1,"limit":20,"total":0,"hasMore":false}"""),
        )
        val afterUnpublish = repository.loadAnnouncements().getOrThrow()
        assertTrue(afterUnpublish.data.items.isEmpty())

        // Stale cache beyond 15m TTL must not be served offline
        syncMetadataDao.upsert(AppSyncMetadataEntity("public_dojos", System.currentTimeMillis() - 20 * 60 * 1000L))
        mockWebServer.enqueue(MockResponse().setResponseCode(503))
        val expiredResult = repository.loadDojos()
        assertTrue(expiredResult.isFailure)
    }
}
