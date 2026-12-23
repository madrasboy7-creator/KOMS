package com.koms.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterDashboardData
import com.koms.app.domain.model.MasterDashboardStats
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.MasterDojoSummary
import com.koms.app.domain.model.MasterFeeAssessment
import com.koms.app.domain.model.MasterFeeSummary
import com.koms.app.domain.model.MasterFeesOverview
import com.koms.app.domain.model.MasterRecentActivity
import com.koms.app.domain.model.MasterSenior
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PermissionCatalogItem
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.RoleAssignmentSummary
import com.koms.app.feature.masterportal.MasterApplicationsContent
import com.koms.app.feature.masterportal.MasterApplicationsUiState
import com.koms.app.feature.masterportal.MasterDashboardContent
import com.koms.app.feature.masterportal.MasterDashboardUiState
import com.koms.app.feature.masterportal.MasterFeesContent
import com.koms.app.feature.masterportal.MasterFeesUiState
import com.koms.app.feature.masterportal.MasterSeniorPermissionsContent
import com.koms.app.feature.masterportal.MasterSeniorsUiState
import com.koms.app.ui.theme.KomsTheme
import org.junit.Rule
import org.junit.Test

class MasterPortalUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun masterDashboard_rendersStatsDojoSelectorAndModules() {
        val state = MasterDashboardUiState(
            masterName = "Arun Kumar",
            selectedDojoId = "dojo-1",
            authorizedAssignments = listOf(
                RoleAssignmentSummary("a-1", PortalRole.MASTER, "org-1", "KOMS India", "dojo-1", "Chennai Honbu", 2),
                RoleAssignmentSummary("a-2", PortalRole.MASTER, "org-1", "KOMS India", "dojo-2", "Madurai Branch", 2),
            ),
            resource = AsyncResource.Success(
                MasterDataResult(
                    data = MasterDashboardData(
                        dojo = MasterDojoSummary("dojo-1", "org-1", "KOMS India", "Chennai Honbu", "CHN-01", "Chennai", "TN", "India"),
                        statistics = MasterDashboardStats(18, 16, 3, 1, 2, 1, 91.5, 24, 2, 4, "6500.00", 1),
                        recentActivities = listOf(
                            MasterRecentActivity("act-1", "APPROVE_APPLICATION", "MEMBERSHIP_APPLICATION", "app-1", "2026-12-16T09:00:00Z"),
                        ),
                    ),
                    isFromCache = false,
                ),
            ),
        )

        composeRule.setContent {
            KomsTheme {
                MasterDashboardContent(
                    state = state,
                    onSelectDojo = {},
                    onRefresh = {},
                    onNavigateToApplications = {},
                    onNavigateToStudents = {},
                    onNavigateToSeniors = {},
                    onNavigateToAttendance = {},
                    onNavigateToGradings = {},
                    onNavigateToAchievementsCertificates = {},
                    onNavigateToFees = {},
                    onNavigateToEvents = {},
                    onNavigateToTournaments = {},
                    onNavigateToReports = {},
                    onNavigateToAnnouncements = {},
                    onNavigateToSettingsAndAudit = {},
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithText("Sensei Arun Kumar").assertIsDisplayed()
        composeRule.onNodeWithText("Managed Dojo: Chennai Honbu").assertIsDisplayed()
        composeRule.onNodeWithText("₹6500.00").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Tournaments & 5-Judge Scoring"))
        composeRule.onNodeWithText("Tournaments & 5-Judge Scoring").assertIsDisplayed()
    }

    @Test
    fun masterApplications_rendersPendingApplicantAndFilters() {
        val state = MasterApplicationsUiState(
            dojoId = "dojo-1",
            selectedStatus = "PENDING",
            resource = AsyncResource.Success(
                MasterDataResult(
                    data = PaginatedList(
                        items = listOf(
                            MasterApplication(
                                id = "app-1",
                                referenceCode = "APP-2026-0001",
                                dojoId = "dojo-1",
                                applicantUserId = null,
                                applicantName = "Aarav Sharma",
                                applicantEmail = "aarav@example.com",
                                applicantPhone = "+919876543210",
                                dateOfBirth = "2010-05-14",
                                guardianName = "Ramesh Sharma",
                                previousExperience = null,
                                status = "PENDING",
                                reviewNotes = null,
                                reviewedAtIso = null,
                                submittedAtIso = "2026-12-10T09:00:00Z",
                            ),
                        ),
                        page = 1,
                        limit = 20,
                        total = 1,
                        hasMore = false,
                    ),
                    isFromCache = false,
                ),
            ),
        )

        composeRule.setContent {
            KomsTheme {
                MasterApplicationsContent(
                    state = state,
                    onNavigateBack = {},
                    onFilterSelected = {},
                    onRetry = {},
                    onOpenDetail = {},
                )
            }
        }

        composeRule.onNodeWithText("Registration Applications").assertIsDisplayed()
        composeRule.onNodeWithText("Aarav Sharma").assertIsDisplayed()
        composeRule.onAllNodesWithText("PENDING").onFirst().assertIsDisplayed()
    }

    @Test
    fun masterSeniorPermissions_displaysZeroPrivilegeRuleAndToggles() {
        val state = MasterSeniorsUiState(
            dojoId = "dojo-1",
            selectedSenior = MasterSenior("as-1", "sen-1", "Sempai Vikram", "vikram@koms.org", null, "2026-01-01", listOf("ATTENDANCE_MARK")),
            permissionCatalog = listOf(
                PermissionCatalogItem("p-1", "ATTENDANCE_MARK", "Mark Attendance", "Mark dojo attendance", "DOJO"),
                PermissionCatalogItem("p-2", "TOURNAMENT_SCORE", "Tournament Score", "Submit 5-judge score", "DOJO"),
            ),
            draftPermissions = setOf("ATTENDANCE_MARK"),
        )

        composeRule.setContent {
            KomsTheme {
                MasterSeniorPermissionsContent(
                    state = state,
                    onNavigateBack = {},
                    onTogglePermission = { _, _ -> },
                    onSavePermissions = {},
                    onRevokeSenior = {},
                )
            }
        }

        composeRule.onNodeWithText("New Senior assignments start with ZERO automatic privileges. Only explicitly toggled permissions below are granted and audited.").assertIsDisplayed()
        composeRule.onNodeWithText("Mark Attendance").assertIsDisplayed()
        composeRule.onNodeWithText("Save Permission Grants (1)").assertIsDisplayed()
    }

    @Test
    fun masterFees_displaysInrLedgerAndManualNotice() {
        val state = MasterFeesUiState(
            dojoId = "dojo-1",
            overviewResource = AsyncResource.Success(
                MasterFeesOverview(
                    summary = MasterFeeSummary("INR", "1500.00", "500.00", "1000.00", 1),
                    assessments = PaginatedList(
                        items = listOf(
                            MasterFeeAssessment(
                                id = "fee-1",
                                membershipId = "mem-1",
                                studentName = "Karthik Subramanian",
                                membershipNumber = "KOMS-CHN-0042",
                                feeTypeName = "Monthly Training",
                                billingPeriod = "2026-12",
                                amountDueInr = "1500.00",
                                amountReceivedInr = "500.00",
                                outstandingBalanceInr = "1000.00",
                                status = "PARTIAL",
                                dueDate = "2026-12-10",
                                notes = null,
                            ),
                        ),
                        page = 1,
                        limit = 20,
                        total = 1,
                        hasMore = false,
                    ),
                ),
            ),
        )

        composeRule.setContent {
            KomsTheme {
                MasterFeesContent(
                    state = state,
                    onNavigateBack = {},
                    onRefresh = {},
                    onCreateAssessment = { _, _, _, _, _, _ -> },
                    onRecordPayment = { _, _, _, _ -> },
                    onOpenHistory = {},
                )
            }
        }

        composeRule.onNodeWithText("Total Assessed: ₹1500.00").assertIsDisplayed()
        composeRule.onNodeWithText("Offline/manual records only — no online payment gateway.").assertIsDisplayed()
        composeRule.onNodeWithText("Record Payment").assertIsDisplayed()
    }
}
