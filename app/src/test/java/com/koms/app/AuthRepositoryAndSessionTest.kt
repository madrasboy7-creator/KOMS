package com.koms.app

import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.AuthInterceptor
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.SessionExpiryNotifier
import com.koms.app.core.network.TokenRefreshDelegate
import com.koms.app.core.security.StoredAuthTokens
import com.koms.app.data.repository.AuthRepositoryImpl
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepositoryAndSessionTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockWebServer: MockWebServer
    private lateinit var json: Json
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var prefsRepo: InMemorySessionPreferencesRepository
    private lateinit var studentCacheDao: InMemoryStudentCacheDao
    private lateinit var masterCacheDao: InMemoryMasterCacheDao
    private lateinit var expiryNotifier: SessionExpiryNotifier
    private lateinit var apiService: KomsApiService

    private var delegateRefreshResult: StoredAuthTokens? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockWebServer = MockWebServer()
        mockWebServer.start()

        json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }
        tokenStorage = InMemoryTokenStorage()
        prefsRepo = InMemorySessionPreferencesRepository()
        studentCacheDao = InMemoryStudentCacheDao()
        masterCacheDao = InMemoryMasterCacheDao()
        expiryNotifier = SessionExpiryNotifier()

        val refreshDelegate = object : TokenRefreshDelegate {
            override fun refreshBlocking(
                refreshToken: String,
                rememberSession: Boolean,
            ): StoredAuthTokens? = delegateRefreshResult
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenStorage, refreshDelegate, expiryNotifier))
            .build()

        apiService = Retrofit.Builder()
            .baseUrl(mockWebServer.url("/api/v1/"))
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(KomsApiService::class.java)
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
        Dispatchers.resetMain()
    }

    private fun createRepo() = AuthRepositoryImpl(
        apiService = apiService,
        tokenStorage = tokenStorage,
        sessionPreferences = prefsRepo,
        studentCacheDao = studentCacheDao,
        masterCacheDao = masterCacheDao,
        sessionExpiryNotifier = expiryNotifier,
        errorParser = ApiErrorParser(json),
        dispatchers = TestDispatcherProvider(testDispatcher),
    )

    @Test
    fun validLoginPersistsTokensAndResolvesAuthorisedRole() = runTest(testDispatcher) {
        val futureExp = System.currentTimeMillis() + 3600_000L
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "accessToken": "access-123",
                      "refreshToken": "refresh-123",
                      "tokenType": "bearer",
                      "expiresInSeconds": 3600,
                      "expiresAtEpochMs": $futureExp,
                      "session": {
                        "userId": "user-1",
                        "fullName": "Senior Riya",
                        "email": "riya@koms.org",
                        "portalRole": "SENIOR",
                        "organisationId": "org-1",
                        "organisationName": "KOMS India",
                        "dojoId": "dojo-1",
                        "dojoName": "Honbu",
                        "permissions": ["ATTENDANCE_MARK"],
                        "assignments": []
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val repo = createRepo()
        val result = repo.login("riya@koms.org", "Secret123!", rememberMe = true)

        assertTrue(result.isSuccess)
        val session = result.getOrThrow()
        assertEquals(PortalRole.SENIOR, session.portalRole)
        assertEquals(listOf("ATTENDANCE_MARK"), session.permissions)
        assertEquals("access-123", tokenStorage.getTokens()?.accessToken)
        assertEquals(PortalRole.SENIOR, prefsRepo.currentRole())
        assertTrue(repo.sessionState.value is SessionState.Authenticated)
    }

    @Test
    fun invalidCredentialsReturnsErrorAndLeavesSessionUnauthenticated() = runTest(testDispatcher) {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"success":false,"statusCode":401,"message":"Invalid email or password"}"""),
        )

        val repo = createRepo()
        val result = repo.login("bad@koms.org", "WrongPass", rememberMe = true)

        assertTrue(result.isFailure)
        assertEquals("Invalid email or password", result.exceptionOrNull()?.message)
        assertNull(tokenStorage.getTokens())
        assertEquals(PortalRole.PUBLIC, prefsRepo.currentRole())
    }

    @Test
    fun restoreSessionWithValidTokenCallsBackendMeEndpoint() = runTest(testDispatcher) {
        tokenStorage.saveTokens(
            StoredAuthTokens(
                accessToken = "valid-access",
                refreshToken = "valid-refresh",
                expiresAtEpochMs = System.currentTimeMillis() + 3600_000L,
                rememberSession = true,
            ),
        )
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "userId": "gm-1",
                      "fullName": "Grand Master Kenji",
                      "email": "gm@koms.org",
                      "portalRole": "GRAND_MASTER",
                      "organisationId": "org-1",
                      "organisationName": "KOMS India",
                      "dojoId": null,
                      "dojoName": null,
                      "permissions": ["ORG_MANAGE"],
                      "assignments": []
                    }
                    """.trimIndent(),
                ),
        )

        val repo = createRepo()
        repo.restoreSession()
        advanceUntilIdle()

        val recorded = mockWebServer.takeRequest()
        assertEquals("Bearer valid-access", recorded.getHeader("Authorization"))
        val state = repo.sessionState.value
        assertTrue(state is SessionState.Authenticated)
        assertEquals(PortalRole.GRAND_MASTER, (state as SessionState.Authenticated).session.portalRole)
    }

    @Test
    fun expiredTokenTriggersRefreshDuringRestore() = runTest(testDispatcher) {
        tokenStorage.saveTokens(
            StoredAuthTokens(
                accessToken = "old-access",
                refreshToken = "refresh-token-1",
                expiresAtEpochMs = System.currentTimeMillis() - 10_000L,
                rememberSession = true,
            ),
        )
        val nextExp = System.currentTimeMillis() + 3600_000L
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "accessToken": "new-access",
                      "refreshToken": "refresh-token-2",
                      "tokenType": "bearer",
                      "expiresInSeconds": 3600,
                      "expiresAtEpochMs": $nextExp,
                      "session": {
                        "userId": "student-1",
                        "fullName": "Student Meera",
                        "email": "meera@koms.org",
                        "portalRole": "STUDENT",
                        "organisationId": "org-1",
                        "organisationName": "KOMS India",
                        "dojoId": "dojo-1",
                        "dojoName": "Honbu",
                        "permissions": [],
                        "assignments": []
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val repo = createRepo()
        repo.restoreSession()
        advanceUntilIdle()

        assertEquals("new-access", tokenStorage.getTokens()?.accessToken)
        assertEquals(PortalRole.STUDENT, repo.sessionState.value.activeRole)
    }

    @Test
    fun unauthorizedResponseWhenRefreshFailsClearsTokensAndNotifiesExpiry() = runTest(testDispatcher) {
        tokenStorage.saveTokens(
            StoredAuthTokens(
                accessToken = "stale-access",
                refreshToken = "stale-refresh",
                expiresAtEpochMs = System.currentTimeMillis() + 3600_000L,
                rememberSession = true,
            ),
        )
        delegateRefreshResult = null
        mockWebServer.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Token expired"}"""))

        val repo = createRepo()
        repo.restoreSession()
        advanceUntilIdle()

        assertNull(tokenStorage.getTokens())
        assertEquals(PortalRole.PUBLIC, prefsRepo.currentRole())
        assertTrue(repo.sessionState.value is SessionState.Unauthenticated)
    }

    @Test
    fun logoutClearsStoredTokensAndSessionPreferences() = runTest(testDispatcher) {
        tokenStorage.saveTokens(
            StoredAuthTokens(
                accessToken = "access-1",
                refreshToken = "refresh-1",
                expiresAtEpochMs = System.currentTimeMillis() + 3600_000L,
                rememberSession = true,
            ),
        )
        prefsRepo.setActivePortal(PortalRole.MASTER)
        mockWebServer.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"success":true,"message":"Logged out"}"""),
        )

        val repo = createRepo()
        repo.logout()
        advanceUntilIdle()

        assertNull(tokenStorage.getTokens())
        assertEquals(PortalRole.PUBLIC, prefsRepo.currentRole())
        assertTrue(repo.sessionState.value is SessionState.Unauthenticated)
    }
}
