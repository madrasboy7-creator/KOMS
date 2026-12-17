package com.koms.app

import androidx.lifecycle.SavedStateHandle
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.AttendanceFilterStatus
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.StudentAttendanceData
import com.koms.app.domain.model.StudentAttendanceSummary
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.feature.studentportal.CertificatePreviewEvent
import com.koms.app.feature.studentportal.CertificatePreviewViewModel
import com.koms.app.feature.studentportal.StudentAchievementsViewModel
import com.koms.app.feature.studentportal.StudentAnnouncementsViewModel
import com.koms.app.feature.studentportal.StudentAttendanceEvent
import com.koms.app.feature.studentportal.StudentAttendanceViewModel
import com.koms.app.feature.studentportal.StudentCertificatesViewModel
import com.koms.app.feature.studentportal.StudentDashboardEvent
import com.koms.app.feature.studentportal.StudentDashboardViewModel
import com.koms.app.feature.studentportal.StudentFeesViewModel
import com.koms.app.feature.studentportal.StudentGradingsViewModel
import com.koms.app.feature.studentportal.StudentNotificationsEvent
import com.koms.app.feature.studentportal.StudentNotificationsViewModel
import com.koms.app.feature.studentportal.StudentProfileEvent
import com.koms.app.feature.studentportal.StudentProfileViewModel
import com.koms.app.feature.studentportal.StudentQrIdEvent
import com.koms.app.feature.studentportal.StudentQrIdViewModel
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StudentPortalViewModelsTest {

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
    fun dashboardLoadsStatsAndSupportsRetryOnError() = runTest(testDispatcher) {
        val repo = FakeStudentPortalRepository()
        repo.dashboardResult = Result.failure(ApiException(ApiError(503, "Unavailable")))

        val vm = StudentDashboardViewModel(repo)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.resource is AsyncResource.Error)

        repo.dashboardResult = FakeStudentPortalRepository().dashboardResult
        vm.onEvent(StudentDashboardEvent.Refresh)
        advanceUntilIdle()
        val success = vm.uiState.value.resource as AsyncResource.Success
        assertEquals("KOMS-CHN-0042", success.data.data.profile.membershipNumber)
        assertEquals(90.0, success.data.data.attendancePercentage, 0.01)
    }

    @Test
    fun profileValidatesInputsAndUpdatesOnlyPermittedContactFields() = runTest(testDispatcher) {
        val repo = FakeStudentPortalRepository()
        val vm = StudentProfileViewModel(repo)
        advanceUntilIdle()

        vm.onEvent(StudentProfileEvent.StartEditing)
        vm.onEvent(StudentProfileEvent.EmailChanged("not-an-email"))
        vm.onEvent(StudentProfileEvent.PhoneChanged("12"))
        vm.onEvent(StudentProfileEvent.SaveChanges)
        advanceUntilIdle()

        assertNotNull(vm.uiState.value.emailError)
        assertNotNull(vm.uiState.value.phoneError)

        vm.onEvent(StudentProfileEvent.EmailChanged("meera@koms.org"))
        vm.onEvent(StudentProfileEvent.PhoneChanged("+919999988888"))
        vm.onEvent(StudentProfileEvent.SaveChanges)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isEditing)
        assertNotNull(vm.uiState.value.saveSuccessMessage)
        val profile = (vm.uiState.value.resource as AsyncResource.Success).data.data
        assertEquals("+919999988888", profile.phone)
    }

    @Test
    fun qrIdLoadsTokenAndHandlesVerificationResult() = runTest(testDispatcher) {
        val repo = FakeStudentPortalRepository()
        val vm = StudentQrIdViewModel(repo)
        advanceUntilIdle()

        val qrSuccess = vm.uiState.value.resource as AsyncResource.Success
        assertEquals("KOMS-CHN-0042", qrSuccess.data.membershipNumber)

        vm.onEvent(StudentQrIdEvent.VerifyCurrentQr)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.verificationResult?.valid == true)
    }

    @Test
    fun attendanceHandlesEmptyHistoryAndValidatesDateFilters() = runTest(testDispatcher) {
        val repo = FakeStudentPortalRepository()
        repo.attendanceResult = Result.success(
            StudentDataResult(
                StudentAttendanceData(
                    summary = StudentAttendanceSummary(0, 0, 0, 0, 0, 0.0, null, emptyList()),
                    records = PaginatedList(emptyList(), 1, 20, 0, false),
                ),
                isFromCache = false,
            ),
        )
        val vm = StudentAttendanceViewModel(repo)
        advanceUntilIdle()

        val empty = vm.uiState.value.resource as AsyncResource.Success
        assertTrue(empty.data.data.records.items.isEmpty())

        vm.onEvent(StudentAttendanceEvent.FromDateChanged("bad-date"))
        vm.onEvent(StudentAttendanceEvent.ApplyDateFilter)
        assertNotNull(vm.uiState.value.dateFilterError)

        vm.onEvent(StudentAttendanceEvent.SelectStatus(AttendanceFilterStatus.PRESENT))
        advanceUntilIdle()
        assertEquals(AttendanceFilterStatus.PRESENT, vm.uiState.value.selectedStatus)
    }

    @Test
    fun gradingsAchievementsCertificatesAndFeesLoadAuthoritativeData() = runTest(testDispatcher) {
        val repo = FakeStudentPortalRepository()
        val gradingsVm = StudentGradingsViewModel(repo)
        val achievementsVm = StudentAchievementsViewModel(repo)
        val certsVm = StudentCertificatesViewModel(repo)
        val previewVm = CertificatePreviewViewModel(SavedStateHandle(mapOf("certificateId" to "cert-1")), repo)
        val feesVm = StudentFeesViewModel(repo)
        val announcementsVm = StudentAnnouncementsViewModel(repo)

        advanceUntilIdle()

        val gradings = (gradingsVm.uiState.value.resource as AsyncResource.Success).data.data
        assertEquals("Blue Belt", gradings.currentBeltRank?.name)
        assertEquals(1, gradings.history.size)

        val achievements = (achievementsVm.uiState.value.resource as AsyncResource.Success).data.data
        assertEquals("Best Kata Performer", achievements.items.first().title)

        val certs = (certsVm.uiState.value.resource as AsyncResource.Success).data.data
        assertEquals("CERT-2026-042", certs.items.first().certificateNumber)

        previewVm.onEvent(CertificatePreviewEvent.RequestAuthorisedFile)
        advanceUntilIdle()
        assertNotNull(previewVm.uiState.value.fileError)

        val fees = (feesVm.uiState.value.resource as AsyncResource.Success).data.data
        assertEquals("INR", fees.summary.currencyCode)
        assertEquals("1000.00", fees.summary.totalOutstandingInr)

        val announcements = (announcementsVm.uiState.value.resource as AsyncResource.Success).data.data
        assertEquals("Winter Grading Schedule", announcements.items.first().title)
    }

    @Test
    fun notificationsMarkReadUpdatesUnreadCountAndState() = runTest(testDispatcher) {
        val repo = FakeStudentPortalRepository()
        val vm = StudentNotificationsViewModel(repo)
        advanceUntilIdle()

        val initial = (vm.uiState.value.resource as AsyncResource.Success).data.data
        assertEquals(1, initial.unreadCount)

        vm.onEvent(StudentNotificationsEvent.OpenNotification(initial.notifications.items.first()))
        advanceUntilIdle()

        val updated = (vm.uiState.value.resource as AsyncResource.Success).data.data
        assertEquals(0, updated.unreadCount)
        assertTrue(updated.notifications.items.first().isRead)
    }
}
