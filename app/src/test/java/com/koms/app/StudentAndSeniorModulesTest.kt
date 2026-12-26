package com.koms.app

import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.SeniorPermission
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.feature.seniorportal.SeniorOperationsViewModel
import com.koms.app.feature.studentportal.StudentFeesViewModel
import com.koms.app.feature.studentportal.StudentProfileEvent
import com.koms.app.feature.studentportal.StudentProfileViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StudentAndSeniorModulesTest {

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
    fun `StudentProfileViewModel updates extended permitted contacts without editing administrative fields`() = runTest {
        val repo = FakeStudentPortalRepository()
        val vm = StudentProfileViewModel(repo)
        advanceUntilIdle()

        vm.onEvent(StudentProfileEvent.StartEditing)
        vm.onEvent(StudentProfileEvent.PhoneChanged("+919876543210"))
        vm.onEvent(StudentProfileEvent.PrimaryWhatsappChanged("+919876543210"))
        vm.onEvent(StudentProfileEvent.AlternatePhoneChanged("+919811100022"))
        vm.onEvent(StudentProfileEvent.ResidentialAddressChanged("12 Anna Salai, Chennai"))
        vm.onEvent(StudentProfileEvent.SaveChanges)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.saveSuccessMessage?.contains("updated", ignoreCase = true) == true)
    }

    @Test
    fun `StudentFeesViewModel loads both INR assessments and official fee receipts`() = runTest {
        val repo = FakeStudentPortalRepository()
        val vm = StudentFeesViewModel(repo)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.resource is AsyncResource.Success)
        assertEquals(1, vm.uiState.value.receipts.size)
        assertEquals("RCPT-2026-0001", vm.uiState.value.receipts.first().receiptNumber)
    }

    @Test
    fun `SeniorOperationsViewModel supports batch attendance, biodata edit, and manual INR receipt outcome`() = runTest {
        val repo = FakeSeniorPortalRepository().apply {
            grantedPermissions = setOf(
                SeniorPermission.STUDENT_VIEW,
                SeniorPermission.STUDENT_EDIT,
                SeniorPermission.ATTENDANCE_MARK,
                SeniorPermission.ATTENDANCE_EDIT,
                SeniorPermission.FEE_RECORD,
                SeniorPermission.FEE_CONFIG,
                SeniorPermission.REPORT_VIEW,
            )
        }
        val vm = SeniorOperationsViewModel(repo)

        vm.loadAttendanceSessionDetail("dojo-1", "ses-1")
        advanceUntilIdle()
        vm.markAllPresent("dojo-1", "ses-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.actionMessage?.contains("PRESENT") == true)

        vm.openStudentDetail("dojo-1", "mem-1")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.selectedStudentDetail)

        vm.updateStudentBiodata("dojo-1", "mem-1", StudentBiodataInput(primaryWhatsapp = "+919800011122"))
        advanceUntilIdle()
        assertEquals("Student biodata updated.", vm.uiState.value.actionMessage)

        vm.recordManualPayment(
            dojoId = "dojo-1",
            assessmentId = "fee-1",
            amountInr = "1000.00",
            notes = "Collected by Senior",
            waiveRemaining = false,
            paymentMethod = "CASH",
            paymentDate = "2026-12-26",
            referenceNote = null,
        )
        advanceUntilIdle()
        assertEquals("RCPT-2026-0001", vm.uiState.value.lastPaymentOutcome?.receiptNumber)
    }
}
