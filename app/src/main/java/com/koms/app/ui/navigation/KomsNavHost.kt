package com.koms.app.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import com.koms.app.feature.auth.LoginScreen
import com.koms.app.feature.grandmaster.analytics.GrandMasterAnalyticsScreen
import com.koms.app.feature.grandmaster.announcements.GrandMasterAnnouncementsScreen
import com.koms.app.feature.grandmaster.audit.GrandMasterAuditLogsScreen
import com.koms.app.feature.grandmaster.authorisations.GrandMasterAuthorisationsScreen
import com.koms.app.feature.grandmaster.cms.GrandMasterCmsScreen
import com.koms.app.feature.grandmaster.dashboard.GrandMasterDashboardScreen
import com.koms.app.feature.grandmaster.dojoapprovals.GrandMasterDojoApprovalsScreen
import com.koms.app.feature.grandmaster.dojos.GrandMasterDojoDetailScreen
import com.koms.app.feature.grandmaster.dojos.GrandMasterDojoRegisterScreen
import com.koms.app.feature.grandmaster.dojos.GrandMasterDojosScreen
import com.koms.app.feature.grandmaster.events.GrandMasterEventsScreen
import com.koms.app.core.network.GmOnboardingMasterItemDto
import com.koms.app.feature.grandmaster.masters.GrandMasterMasterDetailScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterMasterRegisterScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterMastersScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterOnboardingHubScreen
import com.koms.app.feature.grandmaster.masters.GrandMasterOnboardingWizardScreen
import com.koms.app.feature.grandmaster.organisation.GrandMasterOrganisationScreen
import com.koms.app.feature.grandmaster.settings.GrandMasterProfileScreen
import com.koms.app.feature.grandmaster.settings.GrandMasterSettingsScreen
import com.koms.app.feature.grandmaster.gradings.GrandMasterGradingsScreen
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
import com.koms.app.feature.seniorportal.SeniorAnnouncementsScreen
import com.koms.app.feature.seniorportal.SeniorApplicationsScreen
import com.koms.app.feature.seniorportal.SeniorAttendanceScreen
import com.koms.app.feature.seniorportal.SeniorAttendanceSessionDetailScreen
import com.koms.app.feature.seniorportal.SeniorDashboardScreen
import com.koms.app.feature.seniorportal.SeniorEventsScreen
import com.koms.app.feature.seniorportal.SeniorFeesScreen
import com.koms.app.feature.seniorportal.SeniorGradingsScreen
import com.koms.app.feature.seniorportal.SeniorSettingsScreen
import com.koms.app.feature.seniorportal.SeniorStudentsScreen
import com.koms.app.feature.seniorportal.SeniorTournamentDetailScreen
import com.koms.app.feature.seniorportal.SeniorTournamentsScreen
import com.koms.app.feature.publicportal.DojoDetailsScreen
import com.koms.app.feature.publicportal.DojoDirectoryScreen
import com.koms.app.feature.publicportal.EventDetailsScreen
import com.koms.app.feature.publicportal.PublicEventsScreen
import com.koms.app.feature.publicportal.PublicGalleryScreen
import com.koms.app.feature.publicportal.PublicHomeScreen
import com.koms.app.feature.publicportal.PublicMoreScreen
import com.koms.app.feature.publicportal.PublicTournamentsScreen
import com.koms.app.feature.publicportal.RegistrationConfirmationScreen
import com.koms.app.feature.publicportal.StudentRegistrationScreen
import com.koms.app.feature.publicportal.TournamentDetailsScreen
import com.koms.app.feature.studentportal.CertificatePreviewScreen
import com.koms.app.feature.studentportal.StudentAchievementsScreen
import com.koms.app.feature.studentportal.StudentAnnouncementsScreen
import com.koms.app.feature.studentportal.StudentAttendanceScreen
import com.koms.app.feature.studentportal.StudentCertificatesScreen
import com.koms.app.feature.studentportal.StudentDashboardScreen
import com.koms.app.feature.studentportal.StudentEventsTournamentsScreen
import com.koms.app.feature.studentportal.StudentFeesScreen
import com.koms.app.feature.studentportal.StudentGradingsScreen
import com.koms.app.feature.studentportal.StudentNotificationsScreen
import com.koms.app.feature.studentportal.StudentProfileScreen
import com.koms.app.feature.studentportal.StudentQrIdScreen
import com.koms.app.feature.studentportal.StudentSettingsScreen
import com.koms.app.ui.components.StudentBottomTab
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PublicBottomTab

/**
 * Single role-based Navigation Compose host for KOMS.
 * Enforces backend-authoritative portal routing and guards privileged routes.
 */
@Composable
fun KomsNavHost(
    viewModel: KomsRootViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    when (val sessionState = uiState.sessionState) {
        SessionState.Restoring -> {
            Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                KomsLoadingState(
                    message = "Restoring KOMS session...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            return
        }
        is SessionState.Authenticated -> {
            LaunchedEffect(sessionState.session.portalRole) {
                val target = PortalDestinationResolver.resolveStartDestination(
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
                if (!sessionState.notice.isNullOrBlank()) {
                    navController.navigate(KomsRoute.Login) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    val onPublicTabSelected: (PublicBottomTab) -> Unit = { tab ->
        val route = when (tab) {
            PublicBottomTab.HOME -> KomsRoute.PublicPortal
            PublicBottomTab.DOJOS -> KomsRoute.DojoDirectory
            PublicBottomTab.EVENTS -> KomsRoute.PublicEvents
            PublicBottomTab.GALLERY -> KomsRoute.PublicGallery
            PublicBottomTab.MORE -> KomsRoute.PublicMore
        }
        navController.navigate(route) {
            popUpTo<KomsRoute.PublicPortal> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val onStudentTabSelected: (StudentBottomTab) -> Unit = { tab ->
        val route = when (tab) {
            StudentBottomTab.HOME -> KomsRoute.StudentPortal
            StudentBottomTab.ATTENDANCE -> KomsRoute.StudentAttendance
            StudentBottomTab.FEES -> KomsRoute.StudentFees
            StudentBottomTab.PROGRESS -> KomsRoute.StudentGradings
            StudentBottomTab.PROFILE -> KomsRoute.StudentProfile
        }
        navController.navigate(route) {
            popUpTo<KomsRoute.StudentPortal> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val navigateToPublicRoot: () -> Unit = {
        navController.navigate(KomsRoute.PublicPortal) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    val currentSession = (uiState.sessionState as? SessionState.Authenticated)?.session
    if (currentSession?.mustChangePassword == true) {
        var curPwd by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
        var newPwd by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
        var confirmPwd by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
        var localErr by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }

        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text("Change Temporary Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "First-time login requires setting a new password (min 8 characters).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = curPwd,
                        onValueChange = { curPwd = it; localErr = null },
                        label = { Text("Temporary / Current Password") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it; localErr = null },
                        label = { Text("New Password (8+ chars)") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = confirmPwd,
                        onValueChange = { confirmPwd = it; localErr = null },
                        label = { Text("Confirm New Password") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    (localErr ?: uiState.changePasswordError)?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    enabled = !uiState.isChangingPassword,
                    onClick = {
                        when {
                            curPwd.isBlank() -> localErr = "Enter current temporary password"
                            newPwd.length < 8 -> localErr = "New password must be at least 8 characters"
                            newPwd != confirmPwd -> localErr = "Passwords do not match"
                            else -> viewModel.onEvent(KomsRootEvent.ChangeTemporaryPassword(curPwd, newPwd))
                        }
                    },
                ) {
                    Text(if (uiState.isChangingPassword) "Updating..." else "Update Password")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    enabled = !uiState.isChangingPassword,
                    onClick = {
                        viewModel.onEvent(KomsRootEvent.SignOutRequested)
                        navigateToPublicRoot()
                    },
                ) {
                    Text("Sign Out")
                }
            },
        )
    }

    NavHost(
        navController = navController,
        startDestination = uiState.startDestination,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable<KomsRoute.PublicPortal> {
            PublicHomeScreen(
                onTabSelected = onPublicTabSelected,
                onNavigateToDojos = { navController.navigate(KomsRoute.DojoDirectory) },
                onNavigateToDojoDetail = { dojoId ->
                    navController.navigate(KomsRoute.DojoDetails(dojoId))
                },
                onNavigateToEvents = { navController.navigate(KomsRoute.PublicEvents) },
                onNavigateToEventDetail = { eventId ->
                    navController.navigate(KomsRoute.EventDetails(eventId))
                },
                onNavigateToTournaments = { navController.navigate(KomsRoute.PublicTournaments) },
                onNavigateToTournamentDetail = { tournamentId ->
                    navController.navigate(KomsRoute.TournamentDetails(tournamentId))
                },
                onNavigateToRegistration = {
                    navController.navigate(KomsRoute.StudentRegistration(dojoId = null))
                },
                onNavigateToLogin = { navController.navigate(KomsRoute.Login) },
            )
        }

        composable<KomsRoute.DojoDirectory> {
            DojoDirectoryScreen(
                onTabSelected = onPublicTabSelected,
                onDojoSelected = { dojoId ->
                    navController.navigate(KomsRoute.DojoDetails(dojoId))
                },
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable<KomsRoute.DojoDetails> {
            DojoDetailsScreen(
                onNavigateBack = { navController.popBackStack() },
                onApplyForRegistration = { dojoId ->
                    navController.navigate(KomsRoute.StudentRegistration(dojoId = dojoId))
                },
                onEventSelected = { eventId ->
                    navController.navigate(KomsRoute.EventDetails(eventId))
                },
            )
        }

        composable<KomsRoute.PublicEvents> {
            PublicEventsScreen(
                onTabSelected = onPublicTabSelected,
                onEventSelected = { eventId ->
                    navController.navigate(KomsRoute.EventDetails(eventId))
                },
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable<KomsRoute.EventDetails> {
            EventDetailsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDojo = { dojoId ->
                    navController.navigate(KomsRoute.DojoDetails(dojoId))
                },
            )
        }

        composable<KomsRoute.PublicTournaments> {
            PublicTournamentsScreen(
                onTabSelected = onPublicTabSelected,
                onTournamentSelected = { tournamentId ->
                    navController.navigate(KomsRoute.TournamentDetails(tournamentId))
                },
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable<KomsRoute.TournamentDetails> {
            TournamentDetailsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToHostDojo = { dojoId ->
                    navController.navigate(KomsRoute.DojoDetails(dojoId))
                },
            )
        }

        composable<KomsRoute.PublicGallery> {
            PublicGalleryScreen(
                onTabSelected = onPublicTabSelected,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable<KomsRoute.PublicMore> {
            PublicMoreScreen(
                onTabSelected = onPublicTabSelected,
                onNavigateToTournaments = { navController.navigate(KomsRoute.PublicTournaments) },
                onNavigateToLogin = { navController.navigate(KomsRoute.Login) },
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable<KomsRoute.StudentRegistration> {
            StudentRegistrationScreen(
                onNavigateBack = { navController.popBackStack() },
                onSubmitted = { confirmation ->
                    navController.navigate(
                        KomsRoute.RegistrationConfirmation(
                            referenceCode = confirmation.referenceCode,
                            dojoName = confirmation.dojoName,
                            applicantName = confirmation.applicantName,
                            applicantEmail = confirmation.applicantEmail,
                            status = confirmation.status,
                            submittedAtIso = confirmation.submittedAtIso,
                            message = confirmation.message,
                        ),
                    ) {
                        popUpTo<KomsRoute.StudentRegistration> { inclusive = true }
                    }
                },
            )
        }

        composable<KomsRoute.RegistrationConfirmation> { backStackEntry ->
            val args = backStackEntry.toRoute<KomsRoute.RegistrationConfirmation>()
            RegistrationConfirmationScreen(
                referenceCode = args.referenceCode,
                dojoName = args.dojoName,
                applicantName = args.applicantName,
                applicantEmail = args.applicantEmail,
                status = args.status,
                submittedAtIso = args.submittedAtIso,
                message = args.message,
                onDoneToPublicHome = navigateToPublicRoot,
                onBrowseDojos = {
                    navController.navigate(KomsRoute.DojoDirectory) {
                        popUpTo<KomsRoute.PublicPortal> { inclusive = false }
                    }
                },
            )
        }

        composable<KomsRoute.Login> {
            val notice = (uiState.sessionState as? SessionState.Unauthenticated)?.notice
            LoginScreen(
                sessionNotice = notice,
                onNavigateBackToPublic = {
                    viewModel.onEvent(KomsRootEvent.DismissSessionNotice)
                    if (!navController.popBackStack()) {
                        navigateToPublicRoot()
                    }
                },
                onAuthenticated = { session ->
                    val target = PortalDestinationResolver.resolveStartDestination(session.portalRole)
                    navController.navigate(target) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<KomsRoute.StudentPortal> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentDashboardScreen(
                    onNavigateToProfile = { navController.navigate(KomsRoute.StudentProfile) },
                    onNavigateToQrId = { navController.navigate(KomsRoute.StudentQrId) },
                    onNavigateToAttendance = { navController.navigate(KomsRoute.StudentAttendance) },
                    onNavigateToGradings = { navController.navigate(KomsRoute.StudentGradings) },
                    onNavigateToAchievements = { navController.navigate(KomsRoute.StudentAchievements) },
                    onNavigateToCertificates = { navController.navigate(KomsRoute.StudentCertificates) },
                    onNavigateToFees = { navController.navigate(KomsRoute.StudentFees) },
                    onNavigateToAnnouncements = { navController.navigate(KomsRoute.StudentAnnouncements) },
                    onNavigateToNotifications = { navController.navigate(KomsRoute.StudentNotifications) },
                    onNavigateToEventsTournaments = { navController.navigate(KomsRoute.StudentEventsTournaments) },
                    onNavigateToSettings = { navController.navigate(KomsRoute.StudentSettings) },
                    onTabSelected = onStudentTabSelected,
                    onSignOut = {
                        viewModel.onEvent(KomsRootEvent.SignOutRequested)
                        navigateToPublicRoot()
                    },
                )
            }
        }

        composable<KomsRoute.StudentProfile> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentProfileScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onTabSelected = onStudentTabSelected,
                    onNavigateToEventsTournaments = { navController.navigate(KomsRoute.StudentEventsTournaments) },
                    onNavigateToCertificates = { navController.navigate(KomsRoute.StudentCertificates) },
                    onNavigateToAnnouncements = { navController.navigate(KomsRoute.StudentAnnouncements) },
                    onNavigateToNotifications = { navController.navigate(KomsRoute.StudentNotifications) },
                    onNavigateToSettings = { navController.navigate(KomsRoute.StudentSettings) },
                    onSignOut = {
                        viewModel.onEvent(KomsRootEvent.SignOutRequested)
                        navigateToPublicRoot()
                    },
                )
            }
        }

        composable<KomsRoute.StudentQrId> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentQrIdScreen(
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.StudentAttendance> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentAttendanceScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onTabSelected = onStudentTabSelected,
                )
            }
        }

        composable<KomsRoute.StudentGradings> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentGradingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onTabSelected = onStudentTabSelected,
                )
            }
        }

        composable<KomsRoute.StudentAchievements> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentAchievementsScreen(
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.StudentCertificates> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentCertificatesScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onCertificateSelected = { certId ->
                        navController.navigate(KomsRoute.StudentCertificatePreview(certId))
                    },
                )
            }
        }

        composable<KomsRoute.StudentCertificatePreview> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                CertificatePreviewScreen(
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.StudentFees> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentFeesScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onTabSelected = onStudentTabSelected,
                )
            }
        }

        composable<KomsRoute.StudentEventsTournaments> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentEventsTournamentsScreen(
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.StudentSettings> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentSettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onSignOut = {
                        viewModel.onEvent(KomsRootEvent.SignOutRequested)
                        navigateToPublicRoot()
                    },
                )
            }
        }

        composable<KomsRoute.StudentAnnouncements> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentAnnouncementsScreen(
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.StudentNotifications> {
            ProtectedStudentContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                StudentNotificationsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToReference = { refType, refId ->
                        when (refType?.uppercase()) {
                            "ATTENDANCE" -> navController.navigate(KomsRoute.StudentAttendance)
                            "GRADING" -> navController.navigate(KomsRoute.StudentGradings)
                            "ACHIEVEMENT" -> navController.navigate(KomsRoute.StudentAchievements)
                            "CERTIFICATE" -> {
                                if (!refId.isNullOrBlank()) {
                                    navController.navigate(KomsRoute.StudentCertificatePreview(refId))
                                } else {
                                    navController.navigate(KomsRoute.StudentCertificates)
                                }
                            }
                            "FEE", "FEE_ASSESSMENT" -> navController.navigate(KomsRoute.StudentFees)
                            "ANNOUNCEMENT" -> navController.navigate(KomsRoute.StudentAnnouncements)
                            else -> navController.navigate(KomsRoute.StudentPortal)
                        }
                    },
                )
            }
        }

        composable<KomsRoute.SeniorPortal> {
            ProtectedSeniorContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                SeniorDashboardScreen(
                    onNavigateToApplications = { dojoId, canApprove ->
                        navController.navigate(KomsRoute.SeniorApplications(dojoId, canApprove))
                    },
                    onNavigateToStudents = { dojoId ->
                        navController.navigate(KomsRoute.SeniorStudents(dojoId))
                    },
                    onNavigateToAttendance = { dojoId, canMark ->
                        navController.navigate(KomsRoute.SeniorAttendance(dojoId, canMark))
                    },
                    onNavigateToFees = { dojoId, canRecord ->
                        navController.navigate(KomsRoute.SeniorFees(dojoId, canRecord))
                    },
                    onNavigateToGradings = { dojoId, canRecord ->
                        navController.navigate(KomsRoute.SeniorGradings(dojoId, canRecord))
                    },
                    onNavigateToEvents = { dojoId ->
                        navController.navigate(KomsRoute.SeniorEvents(dojoId))
                    },
                    onNavigateToTournaments = { dojoId ->
                        navController.navigate(KomsRoute.SeniorTournaments(dojoId))
                    },
                    onNavigateToAnnouncements = { dojoId ->
                        navController.navigate(KomsRoute.SeniorAnnouncements(dojoId))
                    },
                    onNavigateToSettings = { dojoId ->
                        navController.navigate(KomsRoute.SeniorSettings(dojoId))
                    },
                    onSignOut = {
                        viewModel.onEvent(KomsRootEvent.SignOutRequested)
                        navigateToPublicRoot()
                    },
                )
            }
        }

        composable<KomsRoute.SeniorApplications> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorApplications>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorApplicationsScreen(
                    dojoId = route.dojoId,
                    canApprove = route.canApprove,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorStudents> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorStudents>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorStudentsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorAttendance> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorAttendance>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorAttendanceScreen(
                    dojoId = route.dojoId,
                    canMark = route.canMark,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSession = { sessionId ->
                        navController.navigate(KomsRoute.SeniorAttendanceSessionDetail(route.dojoId, sessionId, route.canMark))
                    },
                )
            }
        }

        composable<KomsRoute.SeniorAttendanceSessionDetail> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorAttendanceSessionDetail>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorAttendanceSessionDetailScreen(
                    dojoId = route.dojoId,
                    sessionId = route.sessionId,
                    canMark = route.canMark,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorFees> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorFees>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorFeesScreen(
                    dojoId = route.dojoId,
                    canRecord = route.canRecord,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorGradings> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorGradings>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorGradingsScreen(
                    dojoId = route.dojoId,
                    canRecord = route.canRecord,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorEvents> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorEvents>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorEventsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorTournaments> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorTournaments>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorTournamentsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenTournament = { tId ->
                        navController.navigate(KomsRoute.SeniorTournamentDetail(route.dojoId, tId))
                    },
                )
            }
        }

        composable<KomsRoute.SeniorTournamentDetail> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorTournamentDetail>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorTournamentDetailScreen(
                    dojoId = route.dojoId,
                    tournamentId = route.tournamentId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorAnnouncements> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorAnnouncements>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorAnnouncementsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorSettings> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorSettings>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorSettingsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterPortal> {
            ProtectedMasterContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                MasterDashboardScreen(
                    onNavigateToApplications = { dojoId -> navController.navigate(KomsRoute.MasterApplications(dojoId)) },
                    onNavigateToStudents = { dojoId -> navController.navigate(KomsRoute.MasterStudents(dojoId)) },
                    onNavigateToSeniors = { dojoId -> navController.navigate(KomsRoute.MasterSeniors(dojoId)) },
                    onNavigateToAttendance = { dojoId -> navController.navigate(KomsRoute.MasterAttendance(dojoId)) },
                    onNavigateToGradings = { dojoId -> navController.navigate(KomsRoute.MasterGradings(dojoId)) },
                    onNavigateToAchievementsCertificates = { dojoId ->
                        navController.navigate(KomsRoute.MasterAchievementsCertificates(dojoId))
                    },
                    onNavigateToFees = { dojoId -> navController.navigate(KomsRoute.MasterFees(dojoId)) },
                    onNavigateToEvents = { dojoId -> navController.navigate(KomsRoute.MasterEvents(dojoId)) },
                    onNavigateToTournaments = { dojoId -> navController.navigate(KomsRoute.MasterTournaments(dojoId)) },
                    onNavigateToReports = { dojoId -> navController.navigate(KomsRoute.MasterReports(dojoId)) },
                    onNavigateToAnnouncements = { dojoId -> navController.navigate(KomsRoute.MasterAnnouncements(dojoId)) },
                    onNavigateToSettingsAndAudit = { dojoId ->
                        navController.navigate(KomsRoute.MasterSettingsAndAudit(dojoId))
                    },
                    onSignOut = {
                        viewModel.onEvent(KomsRootEvent.SignOutRequested)
                        navigateToPublicRoot()
                    },
                )
            }
        }

        composable<KomsRoute.MasterApplications> { entry ->
            val route = entry.toRoute<KomsRoute.MasterApplications>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterApplicationsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenDetail = { appId -> navController.navigate(KomsRoute.MasterApplicationDetail(route.dojoId, appId)) },
                )
            }
        }

        composable<KomsRoute.MasterApplicationDetail> { entry ->
            val route = entry.toRoute<KomsRoute.MasterApplicationDetail>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterApplicationDetailScreen(
                    dojoId = route.dojoId,
                    applicationId = route.applicationId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterStudents> { entry ->
            val route = entry.toRoute<KomsRoute.MasterStudents>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterStudentsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenStudentDetail = { memId -> navController.navigate(KomsRoute.MasterStudentDetail(route.dojoId, memId)) },
                )
            }
        }

        composable<KomsRoute.MasterStudentDetail> { entry ->
            val route = entry.toRoute<KomsRoute.MasterStudentDetail>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterStudentDetailScreen(
                    dojoId = route.dojoId,
                    membershipId = route.membershipId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterSeniors> { entry ->
            val route = entry.toRoute<KomsRoute.MasterSeniors>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterSeniorsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenPermissions = { seniorUserId ->
                        navController.navigate(KomsRoute.MasterSeniorPermissions(route.dojoId, seniorUserId))
                    },
                )
            }
        }

        composable<KomsRoute.MasterSeniorPermissions> { entry ->
            val route = entry.toRoute<KomsRoute.MasterSeniorPermissions>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterSeniorPermissionsScreen(
                    dojoId = route.dojoId,
                    seniorUserId = route.seniorUserId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterAttendance> { entry ->
            val route = entry.toRoute<KomsRoute.MasterAttendance>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterAttendanceScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSessionDetail = { sessId ->
                        navController.navigate(KomsRoute.MasterAttendanceSessionDetail(route.dojoId, sessId))
                    },
                )
            }
        }

        composable<KomsRoute.MasterAttendanceSessionDetail> { entry ->
            val route = entry.toRoute<KomsRoute.MasterAttendanceSessionDetail>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterAttendanceSessionDetailScreen(
                    dojoId = route.dojoId,
                    sessionId = route.sessionId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterGradings> { entry ->
            val route = entry.toRoute<KomsRoute.MasterGradings>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterGradingsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterAchievementsCertificates> { entry ->
            val route = entry.toRoute<KomsRoute.MasterAchievementsCertificates>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterAchievementsCertificatesScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterFees> { entry ->
            val route = entry.toRoute<KomsRoute.MasterFees>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterFeesScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterEvents> { entry ->
            val route = entry.toRoute<KomsRoute.MasterEvents>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterEventsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterTournaments> { entry ->
            val route = entry.toRoute<KomsRoute.MasterTournaments>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterTournamentsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenTournamentDetail = { tid ->
                        navController.navigate(KomsRoute.MasterTournamentDetail(route.dojoId, tid))
                    },
                )
            }
        }

        composable<KomsRoute.MasterTournamentDetail> { entry ->
            val route = entry.toRoute<KomsRoute.MasterTournamentDetail>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterTournamentDetailScreen(
                    dojoId = route.dojoId,
                    tournamentId = route.tournamentId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterReports> { entry ->
            val route = entry.toRoute<KomsRoute.MasterReports>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterReportsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterAnnouncements> { entry ->
            val route = entry.toRoute<KomsRoute.MasterAnnouncements>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterAnnouncementsScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.MasterSettingsAndAudit> { entry ->
            val route = entry.toRoute<KomsRoute.MasterSettingsAndAudit>()
            ProtectedMasterContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                MasterSettingsAndAuditScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.GrandMasterPortal> {
            ProtectedGrandMasterContent(
                sessionState = uiState.sessionState,
                navController = navController,
            ) {
                GrandMasterDashboardScreen(
                    onNavigateToOrganisation = { navController.navigate(KomsRoute.GrandMasterOrganisation) },
                    onNavigateToDojos = { navController.navigate(KomsRoute.GrandMasterDojos) },
                    onNavigateToMasters = { navController.navigate(KomsRoute.GrandMasterMasters) },
                    onNavigateToAnalytics = { navController.navigate(KomsRoute.GrandMasterAnalytics) },
                    onNavigateToAnnouncements = { navController.navigate(KomsRoute.GrandMasterAnnouncements) },
                    onNavigateToAuditLogs = { navController.navigate(KomsRoute.GrandMasterAuditLogs) },
                    onNavigateToSettings = { navController.navigate(KomsRoute.GrandMasterSettings) },
                    onNavigateToProfile = { navController.navigate(KomsRoute.GrandMasterProfile) },
                    onNavigateToCms = { navController.navigate(KomsRoute.GrandMasterCms) },
                    onNavigateToEvents = { navController.navigate(KomsRoute.GrandMasterEvents) },
                    onNavigateToTournaments = { navController.navigate(KomsRoute.GrandMasterTournaments) },
                    onNavigateToGradings = { navController.navigate(KomsRoute.GrandMasterGradings) },
                    onNavigateToAuthorisations = { navController.navigate(KomsRoute.GrandMasterAuthorisations) },
                    onNavigateToDojoApprovals = { navController.navigate(KomsRoute.GrandMasterDojoApprovals) },
                    onNavigateToOnboardingHub = { navController.navigate(KomsRoute.GrandMasterOnboardingHub) },
                    onSignOut = {
                        viewModel.onEvent(KomsRootEvent.SignOutRequested)
                        navigateToPublicRoot()
                    },
                )
            }
        }

        composable<KomsRoute.GrandMasterOrganisation> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterOrganisationScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterDojos> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDojosScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenDojoDetail = { dojoId ->
                        navController.navigate(KomsRoute.GrandMasterDojoDetail(dojoId))
                    },
                    onRegisterDojo = { navController.navigate(KomsRoute.GrandMasterDojoRegister()) },
                )
            }
        }

        composable<KomsRoute.GrandMasterDojoDetail> { entry ->
            val route = entry.toRoute<KomsRoute.GrandMasterDojoDetail>()
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDojoDetailScreen(
                    dojoId = route.dojoId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.GrandMasterMasters> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterMastersScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onRegisterMaster = { navController.navigate(KomsRoute.GrandMasterMasterRegister) },
                )
            }
        }

        composable<KomsRoute.GrandMasterMasterRegister> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterMasterRegisterScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onProceedToRegisterDojo = { masterUserId ->
                        navController.navigate(KomsRoute.GrandMasterDojoRegister(masterUserId = masterUserId))
                    },
                )
            }
        }

        composable<KomsRoute.GrandMasterDojoRegister> { entry ->
            val route = entry.toRoute<KomsRoute.GrandMasterDojoRegister>()
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDojoRegisterScreen(
                    preselectedMasterUserId = route.masterUserId,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.GrandMasterOnboardingHub> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterOnboardingHubScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onCreateMasterAccount = { navController.navigate(KomsRoute.GrandMasterOnboardingWizard) },
                    onOpenMasterDetail = { m ->
                        navController.navigate(
                            KomsRoute.GrandMasterMasterDetail(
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
                        navController.navigate(KomsRoute.GrandMasterDojoDetail(dojoId))
                    },
                )
            }
        }

        composable<KomsRoute.GrandMasterOnboardingWizard> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterOnboardingWizardScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onContinueToMasterDetails = { created ->
                        navController.navigate(
                            KomsRoute.GrandMasterMasterDetail(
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
                            popUpTo<KomsRoute.GrandMasterOnboardingHub> { inclusive = false }
                        }
                    },
                )
            }
        }

        composable<KomsRoute.GrandMasterMasterDetail> { entry ->
            val r = entry.toRoute<KomsRoute.GrandMasterMasterDetail>()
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
                    onViewDojo = { dId -> navController.navigate(KomsRoute.GrandMasterDojoDetail(dId)) },
                    onEditProfile = { navController.navigate(KomsRoute.GrandMasterAuthorisations) },
                )
            }
        }

        composable<KomsRoute.GrandMasterAnalytics> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterAnalyticsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterAnnouncements> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterAnnouncementsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterAuditLogs> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterAuditLogsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterSettings> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterSettingsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterProfile> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) { session ->
                GrandMasterProfileScreen(
                    session = session,
                    onNavigateBack = { navController.popBackStack() },
                    onSignOut = {
                        viewModel.onEvent(KomsRootEvent.SignOutRequested)
                        navigateToPublicRoot()
                    },
                )
            }
        }

        composable<KomsRoute.GrandMasterCms> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterCmsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterEvents> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterEventsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterTournaments> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterTournamentsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterGradings> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterGradingsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterAuthorisations> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterAuthorisationsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }

        composable<KomsRoute.GrandMasterDojoApprovals> {
            ProtectedGrandMasterContent(uiState.sessionState, navController) {
                GrandMasterDojoApprovalsScreen(onNavigateBack = { navController.popBackStack() })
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
            navController.navigate(KomsRoute.PublicPortal) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }
    content(authSession.session)
}

@Composable
private fun ProtectedStudentContent(
    sessionState: SessionState,
    navController: NavHostController,
    content: @Composable () -> Unit,
) {
    if (!sessionState.isAuthorisedFor(PortalRole.STUDENT)) {
        LaunchedEffect(sessionState) {
            navController.navigate(KomsRoute.PublicPortal) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }
    content()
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
            navController.navigate(KomsRoute.PublicPortal) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }
    content()
}

@Composable
private fun ProtectedSeniorContent(
    sessionState: SessionState,
    navController: NavHostController,
    dojoId: String? = null,
    content: @Composable () -> Unit,
) {
    val authSession = sessionState as? SessionState.Authenticated
    val hasRole = sessionState.isAuthorisedFor(PortalRole.SENIOR)
    val hasDojoAccess = dojoId == null || (
        authSession != null && (
            authSession.session.dojoId == dojoId ||
                authSession.session.assignments.any { it.portalRole == PortalRole.SENIOR && it.dojoId == dojoId }
            )
        )
    if (!hasRole || !hasDojoAccess) {
        LaunchedEffect(sessionState, dojoId) {
            navController.navigate(KomsRoute.PublicPortal) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }
    content()
}

@Composable
private fun ProtectedPortalGate(
    requiredRole: PortalRole,
    sessionState: SessionState,
    navController: NavHostController,
    onSignOut: () -> Unit,
) {
    if (!sessionState.isAuthorisedFor(requiredRole)) {
        LaunchedEffect(requiredRole, sessionState) {
            navController.navigate(KomsRoute.PublicPortal) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
        return
    }

    val session = (sessionState as SessionState.Authenticated).session
    AuthenticatedPortalPlaceholder(
        portalRole = requiredRole,
        session = session,
        onSignOut = onSignOut,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthenticatedPortalPlaceholder(
    portalRole: PortalRole,
    session: AuthenticatedSession,
    onSignOut: () -> Unit,
) {
    val portalTitle = when (portalRole) {
        PortalRole.GRAND_MASTER -> "Grand Master Portal"
        PortalRole.MASTER -> "Master Portal"
        PortalRole.SENIOR -> "Senior Portal"
        PortalRole.STUDENT -> "Student Portal"
        PortalRole.PUBLIC -> "Public Portal"
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = portalTitle,
                subtitle = session.organisationName,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "Authenticated Session Verified",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = session.fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = session.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Authorised Scope", style = MaterialTheme.typography.titleMedium)
                    Text("Portal Role: ${portalRole.name}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Organisation: ${session.organisationName}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!session.dojoName.isNullOrBlank()) {
                        Text("Assigned Dojo: ${session.dojoName}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (session.permissions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (portalRole == PortalRole.SENIOR) {
                                "Explicitly Granted Senior Permissions:"
                            } else {
                                "Backend-Verified Permissions:"
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            session.permissions.forEach { perm ->
                                AssistChip(onClick = {}, label = { Text(perm) })
                            }
                        }
                    } else if (portalRole == PortalRole.SENIOR) {
                        Text(
                            text = "No delegated permissions have been granted by your Dojo Master yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Full $portalTitle operational modules are scheduled for upcoming KOMS phases.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }

            KomsPrimaryButton(
                text = "Sign Out",
                onClick = onSignOut,
            )
        }
    }
}
