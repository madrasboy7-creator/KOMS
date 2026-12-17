package com.koms.app

import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.KomsApiService
import com.koms.app.data.repository.StudentPortalRepositoryImpl
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
class StudentPortalRepositoryTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockWebServer: MockWebServer
    private lateinit var authRepo: FakeAuthRepository
    private lateinit var studentCacheDao: InMemoryStudentCacheDao
    private lateinit var repository: StudentPortalRepositoryImpl

    private val studentSession = AuthenticatedSession(
        userId = "stu-1",
        fullName = "Meera Nair",
        email = "meera@koms.org",
        phone = "+919876543210",
        portalRole = PortalRole.STUDENT,
        organisationId = "org-1",
        organisationName = "KOMS India",
        dojoId = "dojo-1",
        dojoName = "Chennai Honbu",
        permissions = emptyList(),
        assignments = emptyList(),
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

        authRepo = FakeAuthRepository(SessionState.Authenticated(studentSession))
        studentCacheDao = InMemoryStudentCacheDao()

        repository = StudentPortalRepositoryImpl(
            apiService = apiService,
            studentCacheDao = studentCacheDao,
            authRepository = authRepo,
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
    fun rejectsStudentPortalRequestsWhenRoleIsNotStudent() = runTest(testDispatcher) {
        authRepo.emitState(
            SessionState.Authenticated(studentSession.copy(portalRole = PortalRole.MASTER)),
        )

        val result = repository.loadDashboard()
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as ApiException
        assertEquals(403, ex.apiError.statusCode)
    }

    @Test
    fun cachesDashboardWithoutStoringSignedQrTokenAndServesOfflineFallback() = runTest(testDispatcher) {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "profile": {
                        "userId": "stu-1",
                        "membershipId": "mem-1",
                        "membershipNumber": "KOMS-CHN-0042",
                        "membershipStatus": "ACTIVE",
                        "fullName": "Meera Nair",
                        "email": "meera@koms.org",
                        "phone": "+919876543210",
                        "organisationId": "org-1",
                        "organisationName": "KOMS India",
                        "dojoId": "dojo-1",
                        "dojoName": "Chennai Honbu",
                        "dojoCode": "CHN-01",
                        "dojoLocation": "Chennai, India",
                        "joinedAt": "2026-01-10T00:00:00Z"
                      },
                      "qrPreview": {
                        "token": "signed-secret-qr-token",
                        "membershipId": "mem-1",
                        "membershipNumber": "KOMS-CHN-0042",
                        "membershipStatus": "ACTIVE",
                        "fullName": "Meera Nair",
                        "organisationName": "KOMS India",
                        "dojoName": "Chennai Honbu",
                        "issuedAtEpochMs": 1000,
                        "expiresAtEpochMs": 901000,
                        "ttlSeconds": 900
                      },
                      "attendancePercentage": 88.5,
                      "totalAttendanceSessions": 12,
                      "achievementsCount": 2,
                      "certificatesCount": 1,
                      "pendingFeesCount": 1,
                      "totalOutstandingInr": "1000.00",
                      "unreadNotificationsCount": 3,
                      "recentActivities": []
                    }
                    """.trimIndent(),
                ),
        )

        val live = repository.loadDashboard().getOrThrow()
        assertFalse(live.isFromCache)
        assertEquals("signed-secret-qr-token", live.data.qrPreview?.token)
        assertEquals(1, studentCacheDao.snapshotCount())

        // Offline fallback should serve cached stats, with QR token stripped from Room cache.
        mockWebServer.enqueue(MockResponse().setResponseCode(503))
        val cached = repository.loadDashboard().getOrThrow()
        assertTrue(cached.isFromCache)
        assertEquals(88.5, cached.data.attendancePercentage, 0.01)
        assertNull(cached.data.qrPreview)
    }
}
