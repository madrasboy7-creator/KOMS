package com.koms.app

import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.RoleAssignmentSummary
import com.koms.app.domain.model.SessionState
import com.koms.app.feature.masterportal.MasterApplicationsViewModel
import com.koms.app.feature.masterportal.MasterDashboardViewModel
import com.koms.app.feature.masterportal.MasterEventsTournamentsViewModel
import com.koms.app.feature.masterportal.MasterFeesViewModel
import com.koms.app.feature.masterportal.MasterSeniorsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MasterPortalViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()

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
            RoleAssignmentSummary("a-1", PortalRole.MASTER, "org-1", "KOMS India", "dojo-1", "Chennai Honbu", 2),
        ),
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
    fun `MasterDashboardViewModel rejects switching to unauthorized dojoId`() = runTest {
        val authRepo = FakeAuthRepository(SessionState.Authenticated(masterSession))
        val masterRepo = FakeMasterPortalRepository()
        val vm = MasterDashboardViewModel(authRepo, masterRepo)

        advanceUntilIdle()
        assertEquals("dojo-1", vm.uiState.value.selectedDojoId)
        assertTrue(vm.uiState.value.resource is AsyncResource.Success)

        vm.selectDojo("dojo-unassigned")
        advanceUntilIdle()
        assertEquals("dojo-1", vm.uiState.value.selectedDojoId)
    }

    @Test
    fun `MasterApplicationsViewModel requires rejection reason and approves cleanly`() = runTest {
        val masterRepo = FakeMasterPortalRepository()
        val vm = MasterApplicationsViewModel(masterRepo)

        vm.rejectApplication("dojo-1", "app-1", "   ")
        assertNotNull(vm.uiState.value.decisionError)

        vm.approveApplication("dojo-1", "app-1", "Verified birth certificate")
        advanceUntilIdle()
        assertNull(vm.uiState.value.decisionError)
        assertEquals("APPROVED", vm.uiState.value.decisionBanner?.status)
        assertEquals("KOMS-CHN-0043", vm.uiState.value.decisionBanner?.membershipNumber)
    }

    @Test
    fun `MasterSeniorsViewModel toggles explicit permissions cleanly`() = runTest {
        val masterRepo = FakeMasterPortalRepository()
        val vm = MasterSeniorsViewModel(masterRepo)

        vm.preparePermissionEditor("dojo-1", "user-senior-1")
        advanceUntilIdle()
        assertEquals(setOf("ATTENDANCE_VIEW", "ATTENDANCE_MARK"), vm.uiState.value.draftPermissions)

        vm.togglePermission("APPLICATION_VIEW", true)
        vm.savePermissions("dojo-1", "user-senior-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.draftPermissions.contains("APPLICATION_VIEW"))
        assertNotNull(vm.uiState.value.actionMessage)
    }

    @Test
    fun `MasterFeesViewModel validates and records manual INR payments`() = runTest {
        val masterRepo = FakeMasterPortalRepository()
        val vm = MasterFeesViewModel(masterRepo)

        vm.recordPayment("dojo-1", "fee-1", "", "Cash", false)
        assertNotNull(vm.uiState.value.actionError)

        vm.recordPayment("dojo-1", "fee-1", "1000.00", "Cash receipt #15", false)
        advanceUntilIdle()
        assertNull(vm.uiState.value.actionError)
        assertNotNull(vm.uiState.value.actionMessage)
    }

    @Test
    fun `MasterEventsTournamentsViewModel validates 5-judge score bounds 1 to 10`() = runTest {
        val masterRepo = FakeMasterPortalRepository()
        val vm = MasterEventsTournamentsViewModel(masterRepo)

        vm.submitScore("dojo-1", "tour-1", "cat-1", "part-1", "10.50")
        assertNotNull(vm.uiState.value.actionError)

        vm.submitScore("dojo-1", "tour-1", "cat-1", "part-1", "8.60")
        advanceUntilIdle()
        assertNull(vm.uiState.value.actionError)
        assertTrue(vm.uiState.value.actionMessage.orEmpty().contains("Final: 25.40"))
    }

    @Test
    fun `MasterApplicationsViewModel requests correction cleanly and MasterEvents loads participants`() = runTest {
        val masterRepo = FakeMasterPortalRepository()
        val appVm = MasterApplicationsViewModel(masterRepo)

        appVm.requestCorrection("dojo-1", "app-1", "   ")
        assertNotNull(appVm.uiState.value.decisionError)

        appVm.requestCorrection("dojo-1", "app-1", "Attach clearer ID proof")
        advanceUntilIdle()
        assertNull(appVm.uiState.value.decisionError)
        assertEquals("NEEDS_CORRECTION", appVm.uiState.value.decisionBanner?.status)

        val eventVm = MasterEventsTournamentsViewModel(masterRepo)
        eventVm.loadEventRegistrations("dojo-1", "ev-1")
        advanceUntilIdle()
        assertEquals(1, eventVm.uiState.value.eventRegistrations.size)
        assertEquals("Karthik Subramanian", eventVm.uiState.value.eventRegistrations.first().studentName)
    }
}
