package com.koms.app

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
        val viewModel = KomsRootViewModel(authRepo, prefsRepo)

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
            val viewModel = KomsRootViewModel(authRepo, prefsRepo)

            advanceUntilIdle()
            assertEquals(PortalRole.PUBLIC, viewModel.uiState.value.activePortal)

            val masterSession = AuthenticatedSession(
                userId = "user-1",
                fullName = "Sensei Arjun",
                email = "master@koms.org",
                phone = null,
                portalRole = PortalRole.MASTER,
                organisationId = "org-1",
                organisationName = "KOMS India",
                dojoId = "dojo-1",
                dojoName = "Honbu",
                permissions = listOf("STUDENT_APPROVE"),
                assignments = emptyList(),
            )
            authRepo.emitState(SessionState.Authenticated(masterSession))
            advanceUntilIdle()

            assertEquals(PortalRole.MASTER, viewModel.uiState.value.activePortal)
            assertEquals(KomsRoute.MasterPortal, viewModel.uiState.value.startDestination)
            assertTrue(viewModel.uiState.value.sessionState.isAuthorisedFor(PortalRole.MASTER))
            assertFalse(viewModel.uiState.value.sessionState.isAuthorisedFor(PortalRole.GRAND_MASTER))

            viewModel.onEvent(KomsRootEvent.SignOutRequested)
            advanceUntilIdle()

            assertEquals(1, authRepo.logoutCalls)
            assertEquals(PortalRole.PUBLIC, viewModel.uiState.value.activePortal)
            assertEquals(KomsRoute.PublicPortal, viewModel.uiState.value.startDestination)
        }
}
