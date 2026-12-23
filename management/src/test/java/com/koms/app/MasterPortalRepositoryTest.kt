package com.koms.app

import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.KomsApiService
import com.koms.app.data.repository.MasterPortalRepositoryImpl
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.RoleAssignmentSummary
import com.koms.app.domain.model.SessionState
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
class MasterPortalRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockWebServer: MockWebServer
    private lateinit var authRepo: FakeAuthRepository
    private lateinit var masterCacheDao: InMemoryMasterCacheDao
    private lateinit var repository: MasterPortalRepositoryImpl

    private val masterSession = AuthenticatedSession(
        userId = "master-1",
        fullName = "Arun Kumar",
        email = "arun@koms.org",
        phone = "+919876540000",
        portalRole = PortalRole.MASTER,
        organisationId = "org-1",
        organisationName = "KOMS India",
        dojoId = "dojo-1",
        dojoName = "Chennai Honbu",
        permissions = emptyList(),
        assignments = listOf(
            RoleAssignmentSummary(
                assignmentId = "a-1",
                portalRole = PortalRole.MASTER,
                organisationId = "org-1",
                organisationName = "KOMS India",
                dojoId = "dojo-1",
                dojoName = "Chennai Honbu",
                hierarchyRank = 2,
            ),
        ),
    )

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

        authRepo = FakeAuthRepository(SessionState.Authenticated(masterSession))
        masterCacheDao = InMemoryMasterCacheDao()
        repository = MasterPortalRepositoryImpl(
            apiService = apiService,
            authRepository = authRepo,
            masterCacheDao = masterCacheDao,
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
    fun `loadDashboard caches per user and dojoId without cross-dojo leakage`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "dojo": {
                        "id": "dojo-1",
                        "organisationId": "org-1",
                        "organisationName": "KOMS India",
                        "name": "Chennai Honbu",
                        "code": "CHN-01",
                        "city": "Chennai",
                        "state": "Tamil Nadu",
                        "country": "India"
                      },
                      "statistics": {
                        "totalStudents": 18,
                        "activeStudents": 16,
                        "pendingApplications": 3,
                        "rejectedApplications": 1,
                        "totalSeniors": 2,
                        "todayAttendanceSessions": 1,
                        "attendancePercentage": 91.5,
                        "totalGradingRecords": 24,
                        "upcomingEvents": 2,
                        "pendingFeeAssessments": 4,
                        "outstandingFeeBalanceInr": "6500.00",
                        "upcomingTournaments": 1
                      },
                      "recentActivities": []
                    }
                    """.trimIndent(),
                ),
        )

        val live = repository.loadDashboard("dojo-1")
        assertTrue(live.isSuccess)
        assertFalse(live.getOrThrow().isFromCache)
        assertEquals("Chennai Honbu", live.getOrThrow().data.dojo.name)

        // Simulate offline for dojo-1 -> reads dojo-1 cache
        mockWebServer.enqueue(MockResponse().setResponseCode(503).setBody("""{"message":"Service Unavailable"}"""))
        val cached = repository.loadDashboard("dojo-1")
        assertTrue(cached.isSuccess)
        assertTrue(cached.getOrThrow().isFromCache)
        assertEquals(18, cached.getOrThrow().data.statistics.totalStudents)

        // Querying unauthorized dojo-2 while offline/403 must NOT return dojo-1 cache
        mockWebServer.enqueue(MockResponse().setResponseCode(403).setBody("""{"message":"Forbidden dojo assignment"}"""))
        val forbidden = repository.loadDashboard("dojo-2")
        assertTrue(forbidden.isFailure)
        val exception = forbidden.exceptionOrNull() as ApiException
        assertEquals(403, exception.apiError.statusCode)
    }
}
