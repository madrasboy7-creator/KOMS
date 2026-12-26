package com.koms.app.feature.seniorportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.SeniorDashboardData
import com.koms.app.domain.model.SeniorPermission
import com.koms.app.ui.components.DojoSelector
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterQuickActionCard
import com.koms.app.ui.components.MasterStatCard
import com.koms.app.ui.components.MasterStatusBadge

@Composable
fun SeniorDashboardScreen(
    onNavigateToApplications: (String, Boolean) -> Unit,
    onNavigateToStudents: (String, Boolean) -> Unit,
    onNavigateToAttendance: (String, Boolean, Boolean, Boolean) -> Unit,
    onNavigateToFees: (String, Boolean, Boolean) -> Unit,
    onNavigateToGradings: (String, Boolean) -> Unit,
    onNavigateToReports: (String) -> Unit,
    onNavigateToEvents: (String) -> Unit,
    onNavigateToTournaments: (String) -> Unit,
    onNavigateToAnnouncements: (String) -> Unit,
    onNavigateToSettings: (String) -> Unit,
    onSignOut: () -> Unit,
    viewModel: SeniorDashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Senior Instructor Portal",
                subtitle = "Delegated Dojo Operations",
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh permissions")
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign out")
                    }
                },
            )
        },
    ) { padding ->
        when (val res = uiState.resource) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState(
                message = "Verifying active Senior permissions...",
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = viewModel::refresh,
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> SeniorDashboardContent(
                data = res.data,
                uiState = uiState,
                onSelectDojo = viewModel::selectDojo,
                onNavigateToApplications = onNavigateToApplications,
                onNavigateToStudents = onNavigateToStudents,
                onNavigateToAttendance = onNavigateToAttendance,
                onNavigateToFees = onNavigateToFees,
                onNavigateToGradings = onNavigateToGradings,
                onNavigateToReports = onNavigateToReports,
                onNavigateToEvents = onNavigateToEvents,
                onNavigateToTournaments = onNavigateToTournaments,
                onNavigateToAnnouncements = onNavigateToAnnouncements,
                onNavigateToSettings = onNavigateToSettings,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SeniorDashboardContent(
    data: SeniorDashboardData,
    uiState: SeniorDashboardUiState,
    onSelectDojo: (String) -> Unit,
    onNavigateToApplications: (String, Boolean) -> Unit,
    onNavigateToStudents: (String, Boolean) -> Unit,
    onNavigateToAttendance: (String, Boolean, Boolean, Boolean) -> Unit,
    onNavigateToFees: (String, Boolean, Boolean) -> Unit,
    onNavigateToGradings: (String, Boolean) -> Unit,
    onNavigateToReports: (String) -> Unit,
    onNavigateToEvents: (String) -> Unit,
    onNavigateToTournaments: (String) -> Unit,
    onNavigateToAnnouncements: (String) -> Unit,
    onNavigateToSettings: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val perms = data.grantedPermissions
    val dojoId = data.dojo.id

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = data.senior.fullName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Senpai • ${data.dojo.name} (${data.dojo.code})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        MasterStatusBadge(status = "SENIOR")
                    }
                    Text(
                        text = "${data.dojo.organisationName} • ${listOfNotNull(data.dojo.city, data.dojo.state).joinToString(", ")}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    if (uiState.authorizedAssignments.size > 1) {
                        Spacer(modifier = Modifier.height(6.dp))
                        DojoSelector(
                            assignments = uiState.authorizedAssignments,
                            selectedDojoId = uiState.selectedDojoId,
                            onSelectDojo = onSelectDojo,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Active Master-Granted Permissions (${perms.size}/17)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (perms.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Zero Automatic Privileges Active",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "Your Master has not assigned any operational permissions yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    perms.sorted().forEach { code ->
                        AssistChip(
                            onClick = {},
                            label = { Text(code.replace('_', ' '), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        }

        if (perms.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (SeniorPermission.STUDENT_VIEW in perms) {
                        MasterStatCard(
                            label = "Active Students",
                            value = data.statistics.activeStudents.toString(),
                            icon = Icons.Default.Groups,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (SeniorPermission.APPLICATION_VIEW in perms || SeniorPermission.STUDENT_APPROVE in perms) {
                        MasterStatCard(
                            label = "Pending Apps",
                            value = data.statistics.pendingApplications.toString(),
                            icon = Icons.Default.AssignmentInd,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (SeniorPermission.ATTENDANCE_VIEW in perms || SeniorPermission.ATTENDANCE_MARK in perms) {
                        MasterStatCard(
                            label = "Today Sessions",
                            value = data.statistics.todayAttendanceSessions.toString(),
                            icon = Icons.Default.EventAvailable,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (SeniorPermission.FEE_VIEW in perms || SeniorPermission.FEE_RECORD in perms) {
                        MasterStatCard(
                            label = "Pending Fees",
                            value = data.statistics.pendingFeeAssessments.toString(),
                            icon = Icons.Default.CurrencyRupee,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (perms.isEmpty()) {
            item {
                KomsEmptyState(
                    title = "No Permitted Modules Yet",
                    message = "Ask your Dojo Master to enable the exact permissions needed for your role, then tap Refresh.",
                    icon = Icons.Default.Lock,
                )
            }
        } else {
            item {
                Text(
                    text = "Permitted Operational Modules",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (SeniorPermission.APPLICATION_VIEW in perms || SeniorPermission.STUDENT_APPROVE in perms) {
                item {
                    val canApprove = SeniorPermission.STUDENT_APPROVE in perms
                    MasterQuickActionCard(
                        title = "Registration Applications",
                        subtitle = if (canApprove) "Review, approve or request corrections" else "View-only dojo application queue",
                        icon = Icons.Default.AssignmentInd,
                        onClick = { onNavigateToApplications(dojoId, canApprove) },
                    )
                }
            }
            if (SeniorPermission.STUDENT_VIEW in perms) {
                item {
                    val canEdit = SeniorPermission.STUDENT_EDIT in perms
                    MasterQuickActionCard(
                        title = if (canEdit) "Student Directory (View & Edit)" else "Student Directory (Read-Only)",
                        subtitle = if (canEdit) "Search, inspect & update student biodata" else "Search dojo students & inspect attendance summary",
                        icon = Icons.Default.Groups,
                        onClick = { onNavigateToStudents(dojoId, canEdit) },
                    )
                }
            }
            if (SeniorPermission.ATTENDANCE_VIEW in perms || SeniorPermission.ATTENDANCE_MARK in perms) {
                item {
                    val canMark = SeniorPermission.ATTENDANCE_MARK in perms
                    val canEdit = SeniorPermission.ATTENDANCE_EDIT in perms
                    val canReport = SeniorPermission.REPORT_VIEW in perms
                    MasterQuickActionCard(
                        title = "Attendance & QR Check-In",
                        subtitle = if (canMark) "Create sessions, mark attendance & scan Student QR IDs" else "View dojo attendance sessions",
                        icon = Icons.Default.EventAvailable,
                        onClick = { onNavigateToAttendance(dojoId, canMark, canEdit, canReport) },
                    )
                }
            }
            if (SeniorPermission.REPORT_VIEW in perms) {
                item {
                    MasterQuickActionCard(
                        title = "Attendance Reports & Export",
                        subtitle = "Daily, Weekly, Monthly PDF/CSV reports",
                        icon = Icons.Default.EventAvailable,
                        onClick = { onNavigateToReports(dojoId) },
                    )
                }
            }
            if (SeniorPermission.FEE_VIEW in perms || SeniorPermission.FEE_RECORD in perms || SeniorPermission.FEE_CONFIG in perms) {
                item {
                    val canRecord = SeniorPermission.FEE_RECORD in perms
                    val canConfig = SeniorPermission.FEE_CONFIG in perms
                    MasterQuickActionCard(
                        title = "Manual Fee Management (INR)",
                        subtitle = if (canRecord) "Assess INR dues, record payments & issue receipts" else "View dojo INR fee balances & receipts",
                        icon = Icons.Default.CurrencyRupee,
                        onClick = { onNavigateToFees(dojoId, canRecord, canConfig) },
                    )
                }
            }
            if (SeniorPermission.GRADING_VIEW in perms || SeniorPermission.GRADING_RECORD in perms) {
                item {
                    val canRecord = SeniorPermission.GRADING_RECORD in perms
                    MasterQuickActionCard(
                        title = "Belt & Grading Records",
                        subtitle = if (canRecord) "View belt history & record grading results" else "View dojo grading history",
                        icon = Icons.Default.WorkspacePremium,
                        onClick = { onNavigateToGradings(dojoId, canRecord) },
                    )
                }
            }
            if (SeniorPermission.EVENT_MANAGE in perms) {
                item {
                    MasterQuickActionCard(
                        title = "Dojo Events & Participants",
                        subtitle = "Inspect scheduled dojo events & participant rosters",
                        icon = Icons.Default.EmojiEvents,
                        onClick = { onNavigateToEvents(dojoId) },
                    )
                }
            }
            if (SeniorPermission.TOURNAMENT_SCORE in perms) {
                item {
                    MasterQuickActionCard(
                        title = "Tournament 5-Judge Scoring",
                        subtitle = "Submit scores only for your assigned judge slot",
                        icon = Icons.Default.Gavel,
                        onClick = { onNavigateToTournaments(dojoId) },
                    )
                }
            }
            if (SeniorPermission.ANNOUNCEMENT_PUBLISH in perms) {
                item {
                    MasterQuickActionCard(
                        title = "Dojo Announcements",
                        subtitle = "Publish targeted dojo notices to Students or Seniors",
                        icon = Icons.Default.Campaign,
                        onClick = { onNavigateToAnnouncements(dojoId) },
                    )
                }
            }
            if (SeniorPermission.DOJO_SETTINGS_VIEW in perms) {
                item {
                    MasterQuickActionCard(
                        title = "Dojo Settings (Read-Only)",
                        subtitle = "View dojo profile, timezone & attendance grace window",
                        icon = Icons.Default.Settings,
                        onClick = { onNavigateToSettings(dojoId) },
                    )
                }
            }
        }
    }
}
