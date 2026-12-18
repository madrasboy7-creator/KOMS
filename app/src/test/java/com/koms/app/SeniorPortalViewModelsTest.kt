package com.koms.app

import com.koms.app.core.common.AsyncResource
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.RoleAssignmentSummary
import com.koms.app.domain.model.SeniorPermission
import com.koms.app.domain.model.SessionState
import com.koms.app.feature.seniorportal.SeniorDashboardViewModel
import com.koms.app.feature.seniorportal.SeniorOperationsViewModel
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
class SeniorPortalViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()

    private val seniorSession = AuthenticatedSession(
        userId = "sen-1",
        fullName = "Senpai Vikram",
        email = "senior@koms.org",
        phone = "+919876540000",
        portalRole = PortalRole.SENIOR,
        organisationId = "org-1",
        organisationName = "KOMS India",
        dojoId = "dojo-1",
        dojoName = "Chennai Honbu",
        permissions = emptyList(),
        assignments = listOf(
            RoleAssignmentSummary("a-s1", PortalRole.SENIOR, "org-1", "KOMS India", "dojo-1", "Chennai Honbu", 3),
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
    fun `SeniorDashboardViewModel starts with zero automatic privileges and rejects unauthorized dojo switch`() = runTest {
        val authRepo = FakeAuthRepository(SessionState.Authenticated(seniorSession))
        val seniorRepo = FakeSeniorPortalRepository().apply { grantedPermissions = emptySet() }
        val vm = SeniorDashboardViewModel(authRepo, seniorRepo)

        advanceUntilIdle()
        val success = vm.uiState.value.resource as AsyncResource.Success
        assertTrue(success.data.grantedPermissions.isEmpty())

        vm.selectDojo("dojo-other")
        advanceUntilIdle()
        assertEquals("dojo-1", vm.uiState.value.selectedDojoId)
    }

    @Test
    fun `SeniorOperationsViewModel flags immediate 403 permission revocation`() = runTest {
        val seniorRepo = FakeSeniorPortalRepository().apply {
            studentsResult = Result.failure(ApiException(ApiError(403, "Missing required Senior permission: STUDENT_VIEW")))
        }
        val vm = SeniorOperationsViewModel(seniorRepo)

        vm.loadStudents("dojo-1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.students is AsyncResource.Error)
        assertTrue(vm.uiState.value.permissionRevoked)
    }

    @Test
    fun `SeniorOperationsViewModel validates manual INR payment and 5-judge score bounds`() = runTest {
        val seniorRepo = FakeSeniorPortalRepository().apply {
            grantedPermissions = setOf(SeniorPermission.FEE_RECORD, SeniorPermission.TOURNAMENT_SCORE)
        }
        val vm = SeniorOperationsViewModel(seniorRepo)

        vm.recordManualPayment("dojo-1", "fee-1", "-50", "Invalid", false)
        assertNotNull(vm.uiState.value.errorMessage)

        vm.clearFeedback()
        vm.submitJudgeScore("dojo-1", "tour-1", "cat-1", "part-1", "11.0")
        assertNotNull(vm.uiState.value.errorMessage)

        vm.clearFeedback()
        vm.submitJudgeScore("dojo-1", "tour-1", "cat-1", "part-1", "8.6")
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorMessage)
        assertTrue(vm.uiState.value.actionMessage.orEmpty().contains("25.40"))
    }

    @Test
    fun `SeniorOperationsViewModel validates rejection reason and dojo event creation`() = runTest {
        val seniorRepo = FakeSeniorPortalRepository()
        val vm = SeniorOperationsViewModel(seniorRepo)

        vm.rejectApplication("dojo-1", "app-1", "  ")
        assertNotNull(vm.uiState.value.errorMessage)

        vm.clearFeedback()
        vm.rejectApplication("dojo-1", "app-1", "Incomplete medical form")
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorMessage)
        assertEquals("Application rejected.", vm.uiState.value.actionMessage)

        vm.clearFeedback()
        vm.createEvent("dojo-1", "", "SEMINAR", "Honbu", "2026-12-26T09:00:00Z", "2026-12-26T12:00:00Z", true)
        assertNotNull(vm.uiState.value.errorMessage)

        vm.clearFeedback()
        vm.createEvent("dojo-1", "Winter Clinic", "SEMINAR", "Honbu", "2026-12-26T09:00:00Z", "2026-12-26T12:00:00Z", true)
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorMessage)
        assertEquals("Dojo event created.", vm.uiState.value.actionMessage)
    }
}
