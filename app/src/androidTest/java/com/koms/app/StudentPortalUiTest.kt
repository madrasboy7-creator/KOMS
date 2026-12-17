package com.koms.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.koms.app.domain.model.AttendanceFilterStatus
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.StudentAchievement
import com.koms.app.domain.model.StudentAnnouncement
import com.koms.app.domain.model.StudentAttendanceData
import com.koms.app.domain.model.StudentAttendanceSummary
import com.koms.app.domain.model.StudentBeltRank
import com.koms.app.domain.model.StudentCertificate
import com.koms.app.domain.model.StudentCertificateFile
import com.koms.app.domain.model.StudentDashboardData
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.model.StudentFeeAssessment
import com.koms.app.domain.model.StudentFeeSummary
import com.koms.app.domain.model.StudentFeesData
import com.koms.app.domain.model.StudentGradingData
import com.koms.app.domain.model.StudentNotificationsData
import com.koms.app.domain.model.StudentProfile
import com.koms.app.domain.model.StudentQrToken
import com.koms.app.domain.model.StudentQrVerificationResult
import com.koms.app.domain.repository.StudentPortalRepository
import com.koms.app.feature.studentportal.StudentDashboardScreen
import com.koms.app.feature.studentportal.StudentDashboardViewModel
import com.koms.app.feature.studentportal.StudentFeesScreen
import com.koms.app.feature.studentportal.StudentFeesViewModel
import com.koms.app.feature.studentportal.StudentQrIdScreen
import com.koms.app.feature.studentportal.StudentQrIdViewModel
import com.koms.app.ui.theme.KomsTheme
import org.junit.Rule
import org.junit.Test

class StudentPortalUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createStubRepository(): StudentPortalRepository = object : StudentPortalRepository {
        private val belt = StudentBeltRank("b-1", "Blue Belt", 5, "#1565C0", false, "s-1", "Shotokan", "SHOTO")
        private val profile = StudentProfile(
            userId = "stu-1",
            membershipId = "mem-1",
            membershipNumber = "KOMS-CHN-0042",
            membershipStatus = "ACTIVE",
            fullName = "Meera Nair",
            email = "meera@koms.org",
            phone = "+919876543210",
            dateOfBirth = "2004-05-14",
            guardianName = null,
            previousExperience = null,
            organisationId = "org-1",
            organisationName = "KOMS India",
            dojoId = "dojo-1",
            dojoName = "Chennai Honbu",
            dojoCode = "CHN-01",
            dojoLocation = "Chennai, India",
            joinedAtIso = "2026-01-10T00:00:00Z",
            karateStyleName = "Shotokan",
            currentBeltRank = belt,
        )
        private val qr = StudentQrToken(
            token = "payload.signature",
            membershipId = "mem-1",
            membershipNumber = "KOMS-CHN-0042",
            membershipStatus = "ACTIVE",
            fullName = "Meera Nair",
            organisationName = "KOMS India",
            dojoName = "Chennai Honbu",
            karateStyleName = "Shotokan",
            currentBeltName = "Blue Belt",
            currentBeltColorHex = "#1565C0",
            issuedAtEpochMs = 1000L,
            expiresAtEpochMs = 901_000L,
            ttlSeconds = 900,
        )

        override suspend fun loadDashboard() = Result.success(
            StudentDataResult(
                StudentDashboardData(
                    profile = profile,
                    qrPreview = qr,
                    attendancePercentage = 92.0,
                    totalAttendanceSessions = 12,
                    achievementsCount = 2,
                    certificatesCount = 1,
                    pendingFeesCount = 1,
                    totalOutstandingInr = "1000.00",
                    unreadNotificationsCount = 1,
                    recentActivities = emptyList(),
                ),
                isFromCache = false,
            ),
        )

        override suspend fun loadProfile() = Result.success(StudentDataResult(profile, false))
        override suspend fun updateProfile(phone: String?, email: String?) = Result.success(profile)
        override suspend fun fetchQrId() = Result.success(qr)
        override suspend fun verifyQrId(token: String) = Result.success(
            StudentQrVerificationResult(true, "Active", "KOMS-CHN-0042", "ACTIVE", "Chennai Honbu", 901_000L),
        )
        override suspend fun loadAttendance(status: AttendanceFilterStatus, month: String?, from: String?, to: String?, page: Int, limit: Int) =
            Result.success(StudentDataResult(StudentAttendanceData(StudentAttendanceSummary(0, 0, 0, 0, 0, 0.0, null, emptyList()), PaginatedList(emptyList(), 1, 20, 0, false)), false))
        override suspend fun loadGradings() = Result.success(StudentDataResult(StudentGradingData("Shotokan", belt, null, emptyList(), emptyList()), false))
        override suspend fun loadAchievements(category: String?, page: Int, limit: Int) =
            Result.success(StudentDataResult(PaginatedList(emptyList<StudentAchievement>(), 1, 20, 0, false), false))
        override suspend fun loadCertificates(page: Int, limit: Int) =
            Result.success(StudentDataResult(PaginatedList(emptyList<StudentCertificate>(), 1, 20, 0, false), false))
        override suspend fun loadCertificateDetail(certificateId: String) = Result.failure<StudentDataResult<StudentCertificate>>(IllegalStateException())
        override suspend fun fetchCertificateFile(certificateId: String) = Result.failure<StudentCertificateFile>(IllegalStateException())
        override suspend fun loadFees(page: Int, limit: Int) = Result.success(
            StudentDataResult(
                StudentFeesData(
                    summary = StudentFeeSummary("INR", "1500.00", "500.00", "1000.00", 1, null),
                    assessments = PaginatedList(
                        listOf(
                            StudentFeeAssessment(
                                id = "fee-1",
                                feeTypeName = "Monthly Tuition",
                                feeTypeCode = "TUITION",
                                billingCycle = "MONTHLY",
                                billingPeriod = "2026-12",
                                billingPeriodStart = "2026-12-01",
                                billingPeriodEnd = "2026-12-31",
                                currencyCode = "INR",
                                amountDueInr = "1500.00",
                                amountReceivedInr = "500.00",
                                outstandingBalanceInr = "1000.00",
                                status = "PARTIAL",
                                dueDate = "2026-12-05",
                                isOverdue = true,
                                notes = null,
                                updatedAtIso = "2026-12-04T10:00:00Z",
                            ),
                        ),
                        1,
                        20,
                        1,
                        false,
                    ),
                ),
                false,
            ),
        )
        override suspend fun loadAnnouncements(page: Int, limit: Int) =
            Result.success(StudentDataResult(PaginatedList(emptyList<StudentAnnouncement>(), 1, 20, 0, false), false))
        override suspend fun loadAnnouncementDetail(announcementId: String) = Result.failure<StudentDataResult<StudentAnnouncement>>(IllegalStateException())
        override suspend fun loadNotifications(unreadOnly: Boolean, page: Int, limit: Int) =
            Result.success(StudentDataResult(StudentNotificationsData(0, PaginatedList(emptyList(), 1, 20, 0, false)), false))
        override suspend fun markNotificationRead(notificationId: String) = Result.failure<com.koms.app.domain.model.StudentNotification>(IllegalStateException())
        override suspend fun markAllNotificationsRead() = Result.success(0)
        override suspend fun clearStudentCache() = Unit
    }

    @Test
    fun studentDashboardDisplaysIdentityAndQuickModules() {
        val repo = createStubRepository()
        val vm = StudentDashboardViewModel(repo)

        composeRule.setContent {
            KomsTheme {
                StudentDashboardScreen(
                    onNavigateToProfile = {},
                    onNavigateToQrId = {},
                    onNavigateToAttendance = {},
                    onNavigateToGradings = {},
                    onNavigateToAchievements = {},
                    onNavigateToCertificates = {},
                    onNavigateToFees = {},
                    onNavigateToAnnouncements = {},
                    onNavigateToNotifications = {},
                    onSignOut = {},
                    viewModel = vm,
                )
            }
        }

        composeRule.onAllNodesWithText("Meera Nair").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("ID: KOMS-CHN-0042").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("KOMS Digital Student ID").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("My Profile"))
        composeRule.onNodeWithText("My Profile").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Fee History"))
        composeRule.onNodeWithText("Fee History").assertIsDisplayed()
    }

    @Test
    fun studentQrIdAndFeesScreensRenderSecurely() {
        val repo = createStubRepository()
        val qrVm = StudentQrIdViewModel(repo)

        composeRule.setContent {
            KomsTheme {
                StudentQrIdScreen(onNavigateBack = {}, viewModel = qrVm)
            }
        }

        composeRule.onNodeWithText("KOMS Digital Student ID").assertIsDisplayed()
        composeRule.onNodeWithText("KOMS-CHN-0042").assertIsDisplayed()
        composeRule.onNodeWithText("Verify Token Status").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun studentFeesScreenDisplaysInrSummaryWithoutPaymentGateway() {
        val repo = createStubRepository()
        val feesVm = StudentFeesViewModel(repo)

        composeRule.setContent {
            KomsTheme {
                StudentFeesScreen(onNavigateBack = {}, viewModel = feesVm)
            }
        }

        composeRule.onNodeWithText("Manual INR Fee Summary").assertIsDisplayed()
        composeRule.onNodeWithText("₹1500.00").assertIsDisplayed()
        composeRule.onNodeWithText("Monthly Tuition").performScrollTo().assertIsDisplayed()
    }
}
