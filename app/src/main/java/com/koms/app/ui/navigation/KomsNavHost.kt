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
import com.koms.app.feature.seniorportal.SeniorAnnouncementsScreen
import com.koms.app.feature.seniorportal.SeniorApplicationsScreen
import com.koms.app.feature.seniorportal.SeniorAttendanceOpsScreen
import com.koms.app.feature.seniorportal.SeniorAttendanceSessionDetailOpsScreen
import com.koms.app.feature.seniorportal.SeniorDashboardScreen
import com.koms.app.feature.seniorportal.SeniorEventsScreen
import com.koms.app.feature.seniorportal.SeniorFeesOpsScreen
import com.koms.app.feature.seniorportal.SeniorGradingsScreen
import com.koms.app.feature.seniorportal.SeniorReportsScreen
import com.koms.app.feature.seniorportal.SeniorSettingsScreen
import com.koms.app.feature.seniorportal.SeniorStudentsOpsScreen
import com.koms.app.feature.seniorportal.SeniorTournamentDetailScreen
import com.koms.app.feature.seniorportal.SeniorTournamentsScreen
import com.koms.app.feature.publicportal.DojoDetailsScreen
import com.koms.app.feature.publicportal.DojoDirectoryScreen
import com.koms.app.feature.publicportal.EventDetailsScreen
import com.koms.app.feature.publicportal.PublicAnnouncementsScreen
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
                onNavigateToAnnouncements = { selectedId ->
                    navController.navigate(KomsRoute.PublicAnnouncements(selectedId))
                },
                onNavigateToMore = { navController.navigate(KomsRoute.PublicMore) },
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

        composable<KomsRoute.PublicAnnouncements> { backStackEntry ->
            val route = backStackEntry.toRoute<KomsRoute.PublicAnnouncements>()
            PublicAnnouncementsScreen(
                selectedAnnouncementId = route.selectedId,
                onTabSelected = onPublicTabSelected,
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
                onNavigateToAnnouncements = { navController.navigate(KomsRoute.PublicAnnouncements()) },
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
                    onNavigateToStudents = { dojoId, canEdit ->
                        navController.navigate(KomsRoute.SeniorStudents(dojoId, canEdit))
                    },
                    onNavigateToAttendance = { dojoId, canMark, canEdit, canViewReports ->
                        navController.navigate(KomsRoute.SeniorAttendance(dojoId, canMark, canEdit, canViewReports))
                    },
                    onNavigateToFees = { dojoId, canRecord, canConfigure ->
                        navController.navigate(KomsRoute.SeniorFees(dojoId, canRecord, canConfigure))
                    },
                    onNavigateToGradings = { dojoId, canRecord ->
                        navController.navigate(KomsRoute.SeniorGradings(dojoId, canRecord))
                    },
                    onNavigateToReports = { dojoId ->
                        navController.navigate(KomsRoute.SeniorReports(dojoId))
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
                SeniorStudentsOpsScreen(
                    dojoId = route.dojoId,
                    canEdit = route.canEdit,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorAttendance> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorAttendance>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorAttendanceOpsScreen(
                    dojoId = route.dojoId,
                    canMark = route.canMark,
                    canEdit = route.canEdit,
                    canViewReports = route.canViewReports,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSession = { sessionId ->
                        navController.navigate(KomsRoute.SeniorAttendanceSessionDetail(route.dojoId, sessionId, route.canMark, route.canEdit))
                    },
                )
            }
        }

        composable<KomsRoute.SeniorAttendanceSessionDetail> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorAttendanceSessionDetail>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorAttendanceSessionDetailOpsScreen(
                    dojoId = route.dojoId,
                    sessionId = route.sessionId,
                    canMark = route.canMark,
                    canEdit = route.canEdit,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorFees> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorFees>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorFeesOpsScreen(
                    dojoId = route.dojoId,
                    canRecord = route.canRecord,
                    canConfigure = route.canConfigure,
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<KomsRoute.SeniorReports> { entry ->
            val route = entry.toRoute<KomsRoute.SeniorReports>()
            ProtectedSeniorContent(uiState.sessionState, navController, dojoId = route.dojoId) {
                SeniorReportsScreen(
                    dojoId = route.dojoId,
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
    }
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
