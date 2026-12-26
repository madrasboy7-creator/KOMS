package com.koms.app

import com.koms.app.core.common.AsyncResource
import com.koms.app.core.network.KomsApiService
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.feature.masterportal.MasterAttendanceViewModel
import com.koms.app.feature.masterportal.MasterFeesViewModel
import com.koms.app.feature.masterportal.MasterStudentsViewModel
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
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class StudentManagementModulesTest {

    private val testDispatcher = StandardTestDispatcher()

    private val stubApiService: KomsApiService = Proxy.newProxyInstance(
        KomsApiService::class.java.classLoader,
        arrayOf(KomsApiService::class.java),
    ) { _, _, _ -> error("Direct ApiService call not expected in ViewModel unit test") } as KomsApiService

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `MasterStudentsViewModel validates fullName, registers student with generated ID, and updates status`() = runTest {
        val repo = FakeMasterPortalRepository()
        val vm = MasterStudentsViewModel(repo, stubApiService)

        vm.loadStudents("dojo-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.studentsResource is AsyncResource.Success)

        vm.createStudent("dojo-1", StudentBiodataInput(fullName = "  "))
        assertNotNull(vm.uiState.value.actionError)

        vm.createStudent("dojo-1", StudentBiodataInput(fullName = "Aarav Sharma", gender = "MALE", bloodGroup = "B+"))
        advanceUntilIdle()
        assertEquals("KOMS-CHN-9999", vm.uiState.value.createdStudentResult?.membershipNumber)

        vm.updateStudentStatus("dojo-1", "mem-1", "INACTIVE", "Break for exams")
        advanceUntilIdle()
        val updated = (vm.uiState.value.detailResource as AsyncResource.Success).data
        assertEquals("INACTIVE", updated.status)
    }

    @Test
    fun `MasterAttendanceViewModel loads dashboard, tracks pending sync count, creates batch, and marks all present`() = runTest {
        val repo = FakeMasterPortalRepository()
        val vm = MasterAttendanceViewModel(repo)

        vm.loadAttendanceWorkspace("dojo-1")
        advanceUntilIdle()
        assertEquals(18, vm.uiState.value.dashboardData?.totalStudents)
        assertEquals(1, vm.uiState.value.batches.size)

        repo.setPendingQueueCount(3)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.pendingOfflineSyncCount)

        vm.createBatch("dojo-1", "Evening Kumite", "EVE-K1", "Tue/Thu", "18:30", "20:00", "Sensei Arun", "25")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.actionMessage?.contains("batch", ignoreCase = true) == true)

        vm.loadSessionDetail("dojo-1", "sess-1")
        advanceUntilIdle()
        vm.markAllPresent("dojo-1", "sess-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.actionMessage?.contains("PRESENT") == true)
    }

    @Test
    fun `MasterFeesViewModel records manual INR BANK_TRANSFER payment and loads permanent receipt & monthly report`() = runTest {
        val repo = FakeMasterPortalRepository()
        val vm = MasterFeesViewModel(repo)

        vm.loadFeesWorkspace("dojo-1")
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.feeTypes.size)
        assertEquals(1, vm.uiState.value.paymentHistory.size)

        vm.recordManualPayment(
            dojoId = "dojo-1",
            assessmentId = "fee-1",
            amountReceivedInr = "1000.00",
            paymentMethod = "BANK_TRANSFER",
            paymentDate = "2026-12-26",
            referenceNote = "NEFT-987654",
            notes = "Cleared remaining balance",
            waiveRemaining = false,
        )
        advanceUntilIdle()
        val outcome = vm.uiState.value.lastPaymentOutcome
        assertNotNull(outcome)
        assertEquals("BANK_TRANSFER", outcome?.paymentMethod)
        assertEquals("RCPT-2026-0001", outcome?.receiptNumber)

        vm.loadMonthlyReport("dojo-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.monthlyReportResource is AsyncResource.Success)
    }
}
