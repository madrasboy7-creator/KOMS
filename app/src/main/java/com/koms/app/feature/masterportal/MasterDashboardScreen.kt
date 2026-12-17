package com.koms.app.feature.masterportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterDashboardHeader
import com.koms.app.ui.components.MasterQuickActionCard
import com.koms.app.ui.components.MasterStatCard
import com.koms.app.ui.theme.KomsSuccess

@Composable
fun MasterDashboardScreen(
    onNavigateToApplications: (String) -> Unit,
    onNavigateToStudents: (String) -> Unit,
    onNavigateToSeniors: (String) -> Unit,
    onNavigateToAttendance: (String) -> Unit,
    onNavigateToGradings: (String) -> Unit,
    onNavigateToAchievementsCertificates: (String) -> Unit,
    onNavigateToFees: (String) -> Unit,
    onNavigateToEvents: (String) -> Unit,
    onNavigateToTournaments: (String) -> Unit,
    onNavigateToReports: (String) -> Unit,
    onNavigateToAnnouncements: (String) -> Unit,
    onNavigateToSettingsAndAudit: (String) -> Unit,
    onSignOut: () -> Unit,
    viewModel: MasterDashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MasterDashboardContent(
        state = state,
        onSelectDojo = viewModel::selectDojo,
        onRefresh = viewModel::refresh,
        onNavigateToApplications = onNavigateToApplications,
        onNavigateToStudents = onNavigateToStudents,
        onNavigateToSeniors = onNavigateToSeniors,
        onNavigateToAttendance = onNavigateToAttendance,
        onNavigateToGradings = onNavigateToGradings,
        onNavigateToAchievementsCertificates = onNavigateToAchievementsCertificates,
        onNavigateToFees = onNavigateToFees,
        onNavigateToEvents = onNavigateToEvents,
        onNavigateToTournaments = onNavigateToTournaments,
        onNavigateToReports = onNavigateToReports,
        onNavigateToAnnouncements = onNavigateToAnnouncements,
        onNavigateToSettingsAndAudit = onNavigateToSettingsAndAudit,
        onSignOut = onSignOut,
    )
}

@Composable
fun MasterDashboardContent(
    state: MasterDashboardUiState,
    onSelectDojo: (String) -> Unit,
    onRefresh: () -> Unit,
    onNavigateToApplications: (String) -> Unit,
    onNavigateToStudents: (String) -> Unit,
    onNavigateToSeniors: (String) -> Unit,
    onNavigateToAttendance: (String) -> Unit,
    onNavigateToGradings: (String) -> Unit,
    onNavigateToAchievementsCertificates: (String) -> Unit,
    onNavigateToFees: (String) -> Unit,
    onNavigateToEvents: (String) -> Unit,
    onNavigateToTournaments: (String) -> Unit,
    onNavigateToReports: (String) -> Unit,
    onNavigateToAnnouncements: (String) -> Unit,
    onNavigateToSettingsAndAudit: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Master Portal",
                subtitle = "Dojo Management & Operations",
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh dashboard")
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                },
            )
        },
    ) { padding ->
        when (val resource = state.resource) {
            is AsyncResource.Loading, is AsyncResource.Idle -> {
                KomsLoadingState(
                    message = "Loading dojo control centre...",
                    modifier = Modifier.padding(padding),
                )
            }
            is AsyncResource.Error -> {
                KomsErrorState(
                    message = resource.message,
                    onRetry = onRefresh,
                    modifier = Modifier.padding(padding),
                )
            }
            is AsyncResource.Success -> {
                val result = resource.data
                val data = result.data
                val dojoId = state.selectedDojoId.ifBlank { data.dojo.id }
                val stats = data.statistics

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (result.isFromCache) {
                        item {
                            KomsCachedDataBanner(
                                lastSyncedEpochMs = result.lastSyncedEpochMs,
                                onRefresh = onRefresh,
                            )
                        }
                    }

                    item {
                        MasterDashboardHeader(
                            masterName = state.masterName.ifBlank { "Master" },
                            dojo = data.dojo,
                            assignments = state.authorizedAssignments,
                            selectedDojoId = dojoId,
                            onSelectDojo = onSelectDojo,
                        )
                    }

                    item {
                        Text(
                            text = "Dojo Overview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MasterStatCard(
                                    label = "Active / Total Students",
                                    value = "${stats.activeStudents} / ${stats.totalStudents}",
                                    icon = Icons.Default.Groups,
                                    modifier = Modifier.weight(1f),
                                )
                                MasterStatCard(
                                    label = "Pending Applications",
                                    value = stats.pendingApplications.toString(),
                                    icon = Icons.Default.PendingActions,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MasterStatCard(
                                    label = "Attendance Rate",
                                    value = "${stats.attendancePercentage}%",
                                    icon = Icons.Default.EventAvailable,
                                    accentColor = KomsSuccess,
                                    modifier = Modifier.weight(1f),
                                )
                                MasterStatCard(
                                    label = "Outstanding Fees (INR)",
                                    value = "₹${stats.outstandingFeeBalanceInr}",
                                    icon = Icons.Default.CurrencyRupee,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MasterStatCard(
                                    label = "Senior Instructors",
                                    value = stats.totalSeniors.toString(),
                                    icon = Icons.Default.Security,
                                    modifier = Modifier.weight(1f),
                                )
                                MasterStatCard(
                                    label = "Events / Tournaments",
                                    value = "${stats.upcomingEvents} / ${stats.upcomingTournaments}",
                                    icon = Icons.Default.EmojiEvents,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Dojo Management Modules",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MasterQuickActionCard(
                                title = "Registration Applications",
                                subtitle = "${stats.pendingApplications} pending • ${stats.rejectedApplications} rejected",
                                icon = Icons.AutoMirrored.Filled.Assignment,
                                onClick = { onNavigateToApplications(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Student Management",
                                subtitle = "${stats.totalStudents} registered dojo students",
                                icon = Icons.Default.Groups,
                                onClick = { onNavigateToStudents(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Senior Instructor Permissions",
                                subtitle = "${stats.totalSeniors} assigned Seniors (explicit grants only)",
                                icon = Icons.Default.Security,
                                onClick = { onNavigateToSeniors(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Attendance & QR Check-in",
                                subtitle = "${stats.todayAttendanceSessions} session(s) today • Live CameraX scanner",
                                icon = Icons.Default.EventAvailable,
                                onClick = { onNavigateToAttendance(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Belt & Grading",
                                subtitle = "${stats.totalGradingRecords} recorded examinations",
                                icon = Icons.Default.MilitaryTech,
                                onClick = { onNavigateToGradings(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Achievements & Certificates",
                                subtitle = "Award honours & issue official certificates",
                                icon = Icons.Default.WorkspacePremium,
                                onClick = { onNavigateToAchievementsCertificates(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Fee Management (Manual INR)",
                                subtitle = "${stats.pendingFeeAssessments} pending • ₹${stats.outstandingFeeBalanceInr} due",
                                icon = Icons.Default.CurrencyRupee,
                                onClick = { onNavigateToFees(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Events Management",
                                subtitle = "${stats.upcomingEvents} upcoming dojo events",
                                icon = Icons.Default.Event,
                                onClick = { onNavigateToEvents(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Tournaments & 5-Judge Scoring",
                                subtitle = "${stats.upcomingTournaments} active/upcoming tournaments",
                                icon = Icons.Default.EmojiEvents,
                                onClick = { onNavigateToTournaments(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Dojo Reports",
                                subtitle = "Students, attendance, INR collections, grading",
                                icon = Icons.Default.Assessment,
                                onClick = { onNavigateToReports(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Announcements",
                                subtitle = "Publish internal & public dojo notices",
                                icon = Icons.Default.Campaign,
                                onClick = { onNavigateToAnnouncements(dojoId) },
                            )
                            MasterQuickActionCard(
                                title = "Dojo Settings & Audit Log",
                                subtitle = "Grace window, public intake & read-only audit trail",
                                icon = Icons.Default.Settings,
                                onClick = { onNavigateToSettingsAndAudit(dojoId) },
                            )
                        }
                    }

                    if (data.recentActivities.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recent Dojo Activity",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(data.recentActivities, key = { it.id }) { activity ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activity.action.replace('_', ' '),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${activity.entityType} • ${KomsDateFormatter.formatIsoTimestamp(activity.createdAtIso)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        KomsSecondaryButton(
                            text = "Sign Out",
                            onClick = onSignOut,
                        )
                    }
                }
            }
        }
    }
}
