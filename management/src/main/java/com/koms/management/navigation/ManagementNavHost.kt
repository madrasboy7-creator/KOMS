package com.koms.management.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.koms.app.core.network.GmOnboardingMasterItemDto
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import com.koms.app.feature.auth.LoginScreen
import com.koms.app.feature.grandmaster.analytics.GrandMasterAnalyticsScreen
import com.koms.app.feature.grandmaster.announcements.GrandMasterAnnouncementsScreen
import com.koms.app.feature.grandmaster.audit.GrandMasterAuditLogsScreen
import com.koms.app.feature.grandmaster.authorisations.GrandMasterAuthorisationsScreen
import com.koms.app.feature.grandmaster.cms.GrandMasterCategoriesStylesScreen
import com.koms.app.feature.grandmaster.cms.GrandMasterCmsScreen
import com.koms.app.feature.grandmaster.cms.GrandMasterPublicDojosScreen
import com.koms.app.feature.grandmaster.dashboard.GrandMasterDashboardScreen
import com.koms.app.feature.grandmaster.dojoapprovals.GrandMasterDojoApprovalsScreen
import com.koms.app.feature.grandmaster.dojos.GrandMasterDojoDetailScreen
import com.koms.app.feature.grandmaster.dojos.GrandMasterDojoRegisterScreen
import com.koms.app.feature.grandmaster.dojos.GrandMasterDojosScreen
import com.koms.app.feature.grandmaster.events.GrandMasterEventsScreen
import com.koms.app.feature.grandmaster.gradings.GrandMasterGradingsScreen
import com.koms.app.feature.grandmaster.masterapprovals.GrandMasterApprovedMastersScreen
import com.koms.app.feature.grandmaster.masterapprovals.GrandMasterMasterApplicationReviewScreen
import com.koms.app.feature.grandmaster.masterapprovals.GrandMasterMasterApprovalsScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterMasterDetailScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterMasterRegisterScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterMastersScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterOnboardingHubScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterOnboardingWizardScreen
import com.koms.app.feature.grandmaster.organisation.GrandMasterOrganisationScreen
import com.koms.app.feature.grandmaster.settings.GrandMasterProfileScreen
import com.koms.app.feature.grandmaster.settings.GrandMasterSettingsScreen
import com.koms.app.feature.grandmaster.tournaments.GrandMasterTournamentsScreen
import com.koms.app.feature.masterportal.MasterAchievementsCertificatesScreen
import com.koms.app.feature.masterportal.MasterAnnouncementsScreen
import com.koms.app.feature.masterportal.MasterApplicationDetailScreen
import com.koms.app.feature.masterportal.MasterApplicationsScreen
import com.koms.app.feature.masterportal.MasterAttendanceScreen
import com.koms.app.feature.masterportal.MasterAttendanceSessionDetailScreen
import com.koms.app.feature.masterportal.MasterDashboardScreen
import com.koms.app.feature.masterportal.MasterEventsScreen
import com.koms.app.feature.masterportal.MasterFeesScreen
import com.koms.app.feature.masterportal.MasterGradingsScreen
import com.koms.app.feature.masterportal.MasterReportsScreen
import com.koms.app.feature.masterportal.MasterSeniorPermissionsScreen
import com.koms.app.feature.masterportal.MasterSeniorsScreen
import com.koms.app.feature.masterportal.MasterSettingsAndAuditScreen
import com.koms.app.feature.masterportal.MasterStudentDetailScreen
import com.koms.app.feature.masterportal.MasterStudentsScreen
import com.koms.app.feature.masterportal.MasterTournamentDetailScreen
import com.koms.app.feature.masterportal.MasterTournamentsScreen
import com.koms.app.ui.components.KomsLoadingState

/**
 * Navigation Compose host for the KOMS Management App (Grand Master & Dojo Master).
 */
@Composable
fun ManagementNavHost(
    viewModel: ManagementRootViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    when (val sessionState = uiState.sessionState) {
        SessionState.Restoring -> {
            Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                KomsLoadingState(
                    message = "Restoring KOMS Management session...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            return
        }
        is SessionState.Authenticated -> {
            LaunchedEffect(sessionState.session.portalRole) {
                val target = ManagementDestinationResolver.resolveStartDestination(
                    sessionState.session.portalRole,
                )
                navController.navigate(target) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
        is SessionState.Unauthenticated -> {
            LaunchedEffect(sessionState.notice) {
                navController.navigate(ManagementRoute.Login) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    val navigateToLoginRoot: () -> Unit = {
        navController.navigate(ManagementRoute.Login) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    val currentSession = (uiState.sessionState as? SessionState.Authenticated)?.session
    if (currentSession?.mustChangePassword == true) {
        var curPwd by remember { mutableStateOf("") }
        var newPwd by remember { mutableStateOf("") }
        var confirmPwd by remember { mutableStateOf("") }
        var localErr by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {},
            title = { Text("Change Temporary Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "First-time login requires setting a new password (min 8 characters).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = curPwd,
                        onValueChange = { curPwd = it; localErr = null },
                        label = { Text("Temporary / Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it; localErr = null },
                        label = { Text("New Password (8+ chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = confirmPwd,
                        onValueChange = { confirmPwd = it; localErr = null },
                        label = { Text("Confirm New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    (localErr ?: uiState.changePasswordError)?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !uiState.isChangingPassword,
                    onClick = {
                        when {
                            curPwd.isBlank() -> localErr = "Enter current temporary password"
                            newPwd.length < 8 -> localErr = "New password must be at least 8 characters"
                            newPwd != confirmPwd -> localErr = "Passwords do not match"
                            else -> viewModel.onEvent(ManagementRootEvent.ChangeTemporaryPassword(curPwd, newPwd))
                        }
                    },
                ) {
                    Text(if (uiState.isChangingPassword) "Updating..." else "Update Password")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.onEvent(ManagementRootEvent.SignOutRequested) }) {
                    Text("Sign Out")
                }
            },
        )
    }

    NavHost(
        navController = navController,
        startDestination = uiState.startDestination,
    ) {
        composable<ManagementRoute.Login> {
            val notice = (uiState.sessionState as? SessionState.Unauthenticated)?.notice
                ?: uiState.roleRejectionNotice
            LoginScreen(
                sessionNotice = notice,
                onNavigateBackToPublic = null,
                onAuthenticated = { session ->
                    viewModel.onEvent(ManagementRootEvent.DismissSessionNotice)
                    val destination = ManagementDestinationResolver.resolveStartDestination(session.portalRole)
                    navController.navigate(destination) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        // --- Dojo Master Portal ---
        composable<ManagementRoute.MasterPortal> {
            ProtectedMasterContent(uiState.sessionState, navController) {
                MasterDashboardScreen(
                    onNavigateToApplications = { dojoId -> navController.navigate(ManagementRoute.MasterApplications(dojoId)) },
                    onNavigateToStudents = { dojoId -> navController.navigate(ManagementRoute.MasterStudents(dojoId)) },
                    onNavigateToSeniors = { dojoId -> navController.navigate(ManagementRoute.MasterSeniors(dojoId)) },
                    onNavigateToAttendance = { dojoId -> navController.navigate(ManagementRoute.MasterAttendance(dojoId)) },
                    onNavigateToGradings = { dojoId -> navController.navigate(ManagementRoute.MasterGradings(dojoId)) },
                    onNavigateToAchievementsCertificates = { dojoId ->
                        navController.navigate(ManagementRoute.MasterAchievementsCertificates(dojoId))
                    },
                    onNavigateToFees = { dojoId -> navController.navigate(ManagementRoute.MasterFees(dojoId)) },
                    onNavigateToEvents = { dojoId -> navController.navigate(ManagementRoute.MasterEvents(dojoId)) },
                    onNavigateToTournaments = { dojoId -> navController.navigate(ManagementRoute.MasterTournaments(dojoId)) },
                    onNavigateToReports = { dojoId -> navController.navigate(ManagementRoute.MasterReports(dojoId)) },
                    onNavigateToAnnouncements = { dojoId -> navController.navigate(ManagementRoute.MasterAnnouncements(dojoId)) },
                    onNavigateToSettingsAndAudit = { dojoId ->
                        navController.navigate(ManagementRoute.MasterSettingsAndAudit(dojoId))
                    },
                    onSignOut = {
                        viewModel.onEvent(ManagementRootEvent.SignOutRequested)
                        navigateToLoginRoot()
                    },
                )
            }
        }

        composable<ManagementRoute.MasterApplications> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterApplications>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterApplicationsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenDetail = { appId -> navController.navigate(ManagementRoute.MasterApplicationDetail(route.dojoId, appId)) },
                )
            }
        }

        composable<ManagementRoute.MasterApplicationDetail> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterApplicationDetail>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterApplicationDetailScreen(
                    dojoId = route.dojoId,
                    applicationId = route.applicationId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterStudents> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterStudents>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterStudentsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenStudentDetail = { memId -> navController.navigate(ManagementRoute.MasterStudentDetail(route.dojoId, memId)) },
                )
            }
        }

        composable<ManagementRoute.MasterStudentDetail> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterStudentDetail>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterStudentDetailScreen(
                    dojoId = route.dojoId,
                    membershipId = route.membershipId,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToAttendance = { navController.navigate(ManagementRoute.MasterAttendance(route.dojoId)) },
                    onNavigateToFees = { navController.navigate(ManagementRoute.MasterFees(route.dojoId)) },
                )
            }
        }

        composable<ManagementRoute.MasterSeniors> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterSeniors>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterSeniorsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenPermissions = { seniorUserId ->
                        navController.navigate(ManagementRoute.MasterSeniorPermissions(route.dojoId, seniorUserId))
                    },
                )
            }
        }

        composable<ManagementRoute.MasterSeniorPermissions> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterSeniorPermissions>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterSeniorPermissionsScreen(
                    dojoId = route.dojoId,
                    seniorUserId = route.seniorUserId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterAttendance> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterAttendance>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterAttendanceScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSessionDetail = { sessId ->
                        navController.navigate(ManagementRoute.MasterAttendanceSessionDetail(route.dojoId, sessId))
                    },
                )
            }
        }

        composable<ManagementRoute.MasterAttendanceSessionDetail> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterAttendanceSessionDetail>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterAttendanceSessionDetailScreen(
                    dojoId = route.dojoId,
                    sessionId = route.sessionId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterGradings> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterGradings>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterGradingsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterAchievementsCertificates> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterAchievementsCertificates>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterAchievementsCertificatesScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterFees> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterFees>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterFeesScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterEvents> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterEvents>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterEventsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterTournaments> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterTournaments>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterTournamentsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenTournamentDetail = { tid ->
                        navController.navigate(ManagementRoute.MasterTournamentDetail(route.dojoId, tid))
                    },
                )
            }
        }

        composable<ManagementRoute.MasterTournamentDetail> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterTournamentDetail>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterTournamentDetailScreen(
                    dojoId = route.dojoId,
                    tournamentId = route.tournamentId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterReports> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterReports>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterReportsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterAnnouncements> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterAnnouncements>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterAnnouncementsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.MasterSettingsAndAudit> { entry ->
            val route = entry.toRoute<ManagementRoute.MasterSettingsAndAudit>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterSettingsAndAuditScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        // --- Grand Master Portal ---
        composable<ManagementRoute.GrandMasterPortal> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDashboardScreen(
                    onNavigateToOrganisation = { navController.navigate(ManagementRoute.GrandMasterOrganisation) },
                    onNavigateToDojos = { navController.navigate(ManagementRoute.GrandMasterDojos) },
                    onNavigateToMasters = { navController.navigate(ManagementRoute.GrandMasterMasters) },
                    onNavigateToAnalytics = { navController.navigate(ManagementRoute.GrandMasterAnalytics) },
                    onNavigateToAnnouncements = { navController.navigate(ManagementRoute.GrandMasterAnnouncements) },
                    onNavigateToAuditLogs = { navController.navigate(ManagementRoute.GrandMasterAuditLogs) },
                    onNavigateToSettings = { navController.navigate(ManagementRoute.GrandMasterSettings) },
                    onNavigateToProfile = { navController.navigate(ManagementRoute.GrandMasterProfile) },
                    onNavigateToCms = { navController.navigate(ManagementRoute.GrandMasterCms) },
                    onNavigateToEvents = { navController.navigate(ManagementRoute.GrandMasterEvents) },
                    onNavigateToTournaments = { navController.navigate(ManagementRoute.GrandMasterTournaments) },
                    onNavigateToGradings = { navController.navigate(ManagementRoute.GrandMasterGradings) },
                    onNavigateToAuthorisations = { navController.navigate(ManagementRoute.GrandMasterAuthorisations) },
                    onNavigateToDojoApprovals = { navController.navigate(ManagementRoute.GrandMasterDojoApprovals) },
                    onNavigateToOnboardingHub = { navController.navigate(ManagementRoute.GrandMasterOnboardingHub) },
                    onNavigateToMasterApprovals = { navController.navigate(ManagementRoute.GrandMasterMasterApprovals) },
                    onNavigateToApprovedMasters = { navController.navigate(ManagementRoute.GrandMasterApprovedMasters) },
                    onNavigateToCategoriesStyles = { navController.navigate(ManagementRoute.GrandMasterCategoriesStyles) },
                    onNavigateToPublicDojos = { navController.navigate(ManagementRoute.GrandMasterPublicDojos) },
                    onSignOut = {
                        viewModel.onEvent(ManagementRootEvent.SignOutRequested)
                        navigateToLoginRoot()
                    },
                )
            }
        }

        composable<ManagementRoute.GrandMasterOrganisation> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterOrganisationScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterAnalytics> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterAnalyticsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterDojos> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDojosScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenDojoDetail = { dojoId ->
                        navController.navigate(ManagementRoute.GrandMasterDojoDetail(dojoId))
                    },
                    onRegisterDojo = { navController.navigate(ManagementRoute.GrandMasterDojoRegister()) },
                )
            }
        }

        composable<ManagementRoute.GrandMasterDojoDetail> { entry ->
            val route = entry.toRoute<ManagementRoute.GrandMasterDojoDetail>()
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDojoDetailScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.GrandMasterMasters> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterMastersScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onRegisterMaster = { navController.navigate(ManagementRoute.GrandMasterMasterRegister) },
                )
            }
        }

        composable<ManagementRoute.GrandMasterMasterRegister> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterMasterRegisterScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onProceedToRegisterDojo = { masterUserId ->
                        navController.navigate(ManagementRoute.GrandMasterDojoRegister(masterUserId = masterUserId))
                    },
                )
            }
        }

        composable<ManagementRoute.GrandMasterDojoRegister> { entry ->
            val route = entry.toRoute<ManagementRoute.GrandMasterDojoRegister>()
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDojoRegisterScreen(
                    preselectedMasterUserId = route.masterUserId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.GrandMasterOnboardingHub> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterOnboardingHubScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onCreateMasterAccount = { navController.navigate(ManagementRoute.GrandMasterOnboardingWizard) },
                    onOpenMasterDetail = { m ->
                        navController.navigate(
                            ManagementRoute.GrandMasterMasterDetail(
                                userId = m.userId,
                                masterCode = m.masterCode,
                                fullName = m.fullName,
                                email = m.email,
                                phone = m.phone,
                                beltRank = m.beltRank,
                                experienceYears = m.experienceYears,
                                age = m.age,
                                professionalWork = m.professionalWork,
                                trainedUnder = m.trainedUnder,
                                achievements = m.achievements,
                                approvalStatus = m.approvalStatus,
                                accountActive = m.accountActive,
                                dojoId = m.dojoId,
                                dojoName = m.dojoName,
                                candidateCount = m.candidateCount,
                            ),
                        )
                    },
                    onOpenDojoDetail = { dojoId ->
                        navController.navigate(ManagementRoute.GrandMasterDojoDetail(dojoId))
                    },
                )
            }
        }

        composable<ManagementRoute.GrandMasterOnboardingWizard> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterOnboardingWizardScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onContinueToMasterDetails = { created ->
                        navController.navigate(
                            ManagementRoute.GrandMasterMasterDetail(
                                userId = created.userId,
                                masterCode = created.masterCode,
                                fullName = created.fullName,
                                email = created.email,
                                phone = created.phone,
                                beltRank = created.beltRank,
                                experienceYears = created.experienceYears,
                                approvalStatus = created.approvalStatus,
                                accountActive = true,
                                dojoId = created.dojoId,
                                dojoName = created.dojoName,
                                candidateCount = 0,
                            ),
                        ) {
                            popUpTo<ManagementRoute.GrandMasterOnboardingHub> { inclusive = false }
                        }
                    },
                )
            }
        }

        composable<ManagementRoute.GrandMasterMasterDetail> { entry ->
            val r = entry.toRoute<ManagementRoute.GrandMasterMasterDetail>()
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterMasterDetailScreen(
                    master = GmOnboardingMasterItemDto(
                        userId = r.userId,
                        masterCode = r.masterCode,
                        fullName = r.fullName,
                        email = r.email,
                        phone = r.phone,
                        beltRank = r.beltRank,
                        experienceYears = r.experienceYears,
                        age = r.age,
                        professionalWork = r.professionalWork,
                        trainedUnder = r.trainedUnder,
                        achievements = r.achievements,
                        approvalStatus = r.approvalStatus,
                        accountActive = r.accountActive,
                        dojoId = r.dojoId,
                        dojoName = r.dojoName,
                        candidateCount = r.candidateCount,
                    ),
                    onNavigateBack = { navController.popBackStack() },
                    onViewDojo = { dId -> navController.navigate(ManagementRoute.GrandMasterDojoDetail(dId)) },
                    onEditProfile = { navController.navigate(ManagementRoute.GrandMasterAuthorisations) },
                )
            }
        }

        composable<ManagementRoute.GrandMasterAnnouncements> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterAnnouncementsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterAuditLogs> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterAuditLogsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterSettings> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterSettingsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterProfile> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) { session ->
                GrandMasterProfileScreen(
                    session = session,
                    onNavigateBack = { navController.popBackStack() },
                    onSignOut = {
                        viewModel.onEvent(ManagementRootEvent.SignOutRequested)
                        navigateToLoginRoot()
                    },
                )
            }
        }

        composable<ManagementRoute.GrandMasterCms> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterCmsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToCategoriesStyles = { navController.navigate(ManagementRoute.GrandMasterCategoriesStyles) },
                    onNavigateToPublicDojos = { navController.navigate(ManagementRoute.GrandMasterPublicDojos) },
                    onNavigateToAnnouncements = { navController.navigate(ManagementRoute.GrandMasterAnnouncements) },
                    onNavigateToEvents = { navController.navigate(ManagementRoute.GrandMasterEvents) },
                )
            }
        }

        composable<ManagementRoute.GrandMasterEvents> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterEventsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterTournaments> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterTournamentsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterGradings> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterGradingsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterAuthorisations> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterAuthorisationsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterDojoApprovals> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDojoApprovalsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterCategoriesStyles> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterCategoriesStylesScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterPublicDojos> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterPublicDojosScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<ManagementRoute.GrandMasterMasterApprovals> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterMasterApprovalsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenReview = { authId ->
                        navController.navigate(ManagementRoute.GrandMasterMasterApplicationReview(authId))
                    },
                )
            }
        }

        composable<ManagementRoute.GrandMasterMasterApplicationReview> { entry ->
            val route = entry.toRoute<ManagementRoute.GrandMasterMasterApplicationReview>()
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterMasterApplicationReviewScreen(
                    authId = route.authId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<ManagementRoute.GrandMasterApprovedMasters> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterApprovedMastersScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onViewApplication = { authId ->
                        navController.navigate(ManagementRoute.GrandMasterMasterApplicationReview(authId))
                    },
                )
            }
        }
    }
}

@Composable
private fun ProtectedGrandMasterContent(
    sessionState: SessionState,
    navController: NavHostController,
    content: @Composable (AuthenticatedSession) -> Unit,
) {
    val authSession = sessionState as? SessionState.Authenticated
    if (!sessionState.isAuthorisedFor(PortalRole.GRAND_MASTER) || authSession == null) {
        LaunchedEffect(sessionState) {
            navController.navigate(ManagementRoute.Login) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }
    content(authSession.session)
}

@Composable
private fun ProtectedMasterContent(
    sessionState: SessionState,
    navController: NavHostController,
    dojoId: String? = null,
    content: @Composable () -> Unit,
) {
    val authSession = sessionState as? SessionState.Authenticated
    val hasRole = sessionState.isAuthorisedFor(PortalRole.MASTER)
    val hasDojoAccess = dojoId == null || (
        authSession != null && (
            authSession.session.dojoId == dojoId ||
                authSession.session.assignments.any { it.portalRole == PortalRole.MASTER && it.dojoId == dojoId }
            )
        )
    if (!hasRole || !hasDojoAccess) {
        LaunchedEffect(sessionState, dojoId) {
            navController.navigate(ManagementRoute.Login) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }
    content()
}
