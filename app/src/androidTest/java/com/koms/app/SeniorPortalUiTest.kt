package com.koms.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.koms.app.domain.model.MasterDojoSummary
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.RoleAssignmentSummary
import com.koms.app.domain.model.SeniorDashboardData
import com.koms.app.domain.model.SeniorDashboardStats
import com.koms.app.domain.model.SeniorIdentity
import com.koms.app.domain.model.SeniorPermission
import com.koms.app.feature.seniorportal.SeniorDashboardContent
import com.koms.app.feature.seniorportal.SeniorDashboardUiState
import com.koms.app.ui.theme.KomsTheme
import org.junit.Rule
import org.junit.Test

class SeniorPortalUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dojo = MasterDojoSummary(
        id = "dojo-1",
        organisationId = "org-1",
        organisationName = "KOMS India",
        name = "Chennai Honbu",
        code = "CHN-01",
        city = "Chennai",
        state = "Tamil Nadu",
        country = "India",
    )

    @Test
    fun seniorDashboard_withZeroPermissions_showsZeroAutomaticPrivilegesBanner() {
        val data = SeniorDashboardData(
            senior = SeniorIdentity("sen-1", "Senpai Vikram", "senior@koms.org"),
            dojo = dojo,
            grantedPermissions = emptySet(),
            statistics = SeniorDashboardStats(0, 0, 0, 0),
        )
        val uiState = SeniorDashboardUiState(
            seniorName = "Senpai Vikram",
            selectedDojoId = "dojo-1",
            authorizedAssignments = listOf(
                RoleAssignmentSummary("a-s1", PortalRole.SENIOR, "org-1", "KOMS India", "dojo-1", "Chennai Honbu", 3),
            ),
        )

        composeRule.setContent {
            KomsTheme {
                SeniorDashboardContent(
                    data = data,
                    uiState = uiState,
                    onSelectDojo = {},
                    onNavigateToApplications = { _, _ -> },
                    onNavigateToStudents = {},
                    onNavigateToAttendance = { _, _ -> },
                    onNavigateToFees = { _, _ -> },
                    onNavigateToGradings = { _, _ -> },
                    onNavigateToEvents = {},
                    onNavigateToTournaments = {},
                    onNavigateToAnnouncements = {},
                    onNavigateToSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("Zero Automatic Privileges Active").assertIsDisplayed()
        composeRule.onNodeWithText("Your Master has not assigned any operational permissions yet.").assertIsDisplayed()
        composeRule.onNodeWithText("Manual Fee Management (INR)").assertDoesNotExist()
    }

    @Test
    fun seniorDashboard_withGrantedPermissions_showsOnlyPermittedModules() {
        val data = SeniorDashboardData(
            senior = SeniorIdentity("sen-1", "Senpai Vikram", "senior@koms.org"),
            dojo = dojo,
            grantedPermissions = setOf(SeniorPermission.ATTENDANCE_MARK, SeniorPermission.FEE_RECORD),
            statistics = SeniorDashboardStats(0, 0, 2, 4),
        )
        val uiState = SeniorDashboardUiState(
            seniorName = "Senpai Vikram",
            selectedDojoId = "dojo-1",
            authorizedAssignments = listOf(
                RoleAssignmentSummary("a-s1", PortalRole.SENIOR, "org-1", "KOMS India", "dojo-1", "Chennai Honbu", 3),
            ),
        )

        composeRule.setContent {
            KomsTheme {
                SeniorDashboardContent(
                    data = data,
                    uiState = uiState,
                    onSelectDojo = {},
                    onNavigateToApplications = { _, _ -> },
                    onNavigateToStudents = {},
                    onNavigateToAttendance = { _, _ -> },
                    onNavigateToFees = { _, _ -> },
                    onNavigateToGradings = { _, _ -> },
                    onNavigateToEvents = {},
                    onNavigateToTournaments = {},
                    onNavigateToAnnouncements = {},
                    onNavigateToSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("Attendance & QR Check-In").assertIsDisplayed()
        composeRule.onNodeWithText("Manual Fee Management (INR)").assertIsDisplayed()
        composeRule.onNodeWithText("Registration Applications").assertDoesNotExist()
    }
}
