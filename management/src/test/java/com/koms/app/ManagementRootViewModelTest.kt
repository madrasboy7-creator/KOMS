package com.koms.app

import com.koms.app.core.common.KomsAppConfig
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import com.koms.management.navigation.ManagementRootEvent
import com.koms.management.navigation.ManagementRootViewModel
import com.koms.management.navigation.ManagementRoute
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
class ManagementRootViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val managementConfig = KomsAppConfig(
        apiBaseUrl = "http://localhost/",
        isDebug = true,
        appTitle = "KOMS Management",
        appSubtitle = "Grand Master & Dojo Master",
        allowedRoles = setOf(PortalRole.GRAND_MASTER, PortalRole.MASTER),
        rejectedRoleMessage = "This account does not have Management access.",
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
    fun masterSessionRoutesToMasterPortalAndSignOutResetsToLogin() = runTest(testDispatcher) {
        val authRepo = FakeAuthRepository(initialState = SessionState.Restoring)
        val viewModel = ManagementRootViewModel(authRepo, managementConfig)
        advanceUntilIdle()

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
        assertEquals(ManagementRoute.MasterPortal, viewModel.uiState.value.startDestination)
        assertTrue(viewModel.uiState.value.sessionState.isAuthorisedFor(PortalRole.MASTER))
        assertFalse(viewModel.uiState.value.sessionState.isAuthorisedFor(PortalRole.GRAND_MASTER))

        viewModel.onEvent(ManagementRootEvent.SignOutRequested)
        advanceUntilIdle()

        assertEquals(1, authRepo.logoutCalls)
        assertEquals(ManagementRoute.Login, viewModel.uiState.value.startDestination)
    }

    @Test
    fun studentSessionIsRejectedInManagementApp() = runTest(testDispatcher) {
        val authRepo = FakeAuthRepository(initialState = SessionState.Restoring)
        val viewModel = ManagementRootViewModel(authRepo, managementConfig)
        advanceUntilIdle()

        val studentSession = AuthenticatedSession(
            userId = "user-s",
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

        assertEquals(1, authRepo.logoutCalls)
        assertEquals(ManagementRoute.Login, viewModel.uiState.value.startDestination)
        assertEquals(managementConfig.rejectedRoleMessage, viewModel.uiState.value.roleRejectionNotice)
    }
}
