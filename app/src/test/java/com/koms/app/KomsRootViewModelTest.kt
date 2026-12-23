package com.koms.app

import com.koms.app.core.common.KomsAppConfig
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import com.koms.app.ui.navigation.KomsRootEvent
import com.koms.app.ui.navigation.KomsRootViewModel
import com.koms.app.ui.navigation.KomsRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KomsRootViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val studentPublicConfig = KomsAppConfig(
        apiBaseUrl = "http://localhost/",
        isDebug = true,
        appTitle = "Welcome to KOMS",
        appSubtitle = "Student & Public",
        allowedRoles = setOf(PortalRole.STUDENT, PortalRole.SENIOR, PortalRole.PUBLIC),
        rejectedRoleMessage = "Management accounts must use KOMS Management.",
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun locallyStoredActivePortalPreferenceNeverGrantsPrivilegedPortalAccess() = runTest(testDispatcher) {
        val prefsRepo = InMemorySessionPreferencesRepository(initialRole = PortalRole.MASTER)
        val authRepo = FakeAuthRepository(initialState = SessionState.Unauthenticated())
        val viewModel = KomsRootViewModel(authRepo, prefsRepo, studentPublicConfig)

        advanceUntilIdle()

        assertEquals(1, authRepo.restoreCalls)
        assertEquals(PortalRole.MASTER, viewModel.uiState.value.lastPreferredPortalHint)
        assertEquals(PortalRole.PUBLIC, viewModel.uiState.value.activePortal)
        assertEquals(KomsRoute.PublicPortal, viewModel.uiState.value.startDestination)
        assertFalse(viewModel.uiState.value.sessionState.isAuthorisedFor(PortalRole.MASTER))
    }

    @Test
    fun authenticatedSessionRoutesToBackendAuthorisedPortalAndSignOutResetsToPublic() =
        runTest(testDispatcher) {
            val prefsRepo = InMemorySessionPreferencesRepository(initialRole = PortalRole.PUBLIC)
            val authRepo = FakeAuthRepository(initialState = SessionState.Restoring)
            val viewModel = KomsRootViewModel(authRepo, prefsRepo, studentPublicConfig)

            advanceUntilIdle()
            assertEquals(PortalRole.PUBLIC, viewModel.uiState.value.activePortal)

            val studentSession = AuthenticatedSession(
                userId = "user-1",
                fullName = "Student Maya",
                email = "student@koms.org",
                phone = null,
                portalRole = PortalRole.STUDENT,
                organisationId = "org-1",
                organisationName = "KOMS India",
                dojoId = "dojo-1",
                dojoName = "Honbu",
                permissions = emptyList(),
                assignments = emptyList(),
            )
            authRepo.emitState(SessionState.Authenticated(studentSession))
            advanceUntilIdle()

            assertEquals(PortalRole.STUDENT, viewModel.uiState.value.activePortal)
            assertEquals(KomsRoute.StudentPortal, viewModel.uiState.value.startDestination)
            assertTrue(viewModel.uiState.value.sessionState.isAuthorisedFor(PortalRole.STUDENT))
            assertFalse(viewModel.uiState.value.sessionState.isAuthorisedFor(PortalRole.MASTER))

            viewModel.onEvent(KomsRootEvent.SignOutRequested)
            advanceUntilIdle()

            assertEquals(1, authRepo.logoutCalls)
            assertEquals(PortalRole.PUBLIC, viewModel.uiState.value.activePortal)
            assertEquals(KomsRoute.PublicPortal, viewModel.uiState.value.startDestination)
        }

    @Test
    fun masterSessionIsRejectedInStudentPublicApp() = runTest(testDispatcher) {
        val prefsRepo = InMemorySessionPreferencesRepository(initialRole = PortalRole.PUBLIC)
        val authRepo = FakeAuthRepository(initialState = SessionState.Restoring)
        val viewModel = KomsRootViewModel(authRepo, prefsRepo, studentPublicConfig)
        advanceUntilIdle()

        val masterSession = AuthenticatedSession(
            userId = "user-m",
            fullName = "Sensei Arjun",
            email = "master@koms.org",
            phone = null,
            portalRole = PortalRole.MASTER,
            organisationId = "org-1",
            organisationName = "KOMS India",
            dojoId = "dojo-1",
            dojoName = "Honbu",
            permissions = emptyList(),
            assignments = emptyList(),
        )
        authRepo.emitState(SessionState.Authenticated(masterSession))
        advanceUntilIdle()

        assertEquals(1, authRepo.logoutCalls)
        assertEquals(PortalRole.PUBLIC, viewModel.uiState.value.activePortal)
        assertEquals(KomsRoute.PublicPortal, viewModel.uiState.value.startDestination)
    }
}
