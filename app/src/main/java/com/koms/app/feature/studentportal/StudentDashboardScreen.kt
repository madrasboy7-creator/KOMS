package com.koms.app.feature.studentportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.koms.app.ui.components.KomsStudentBottomNavigation
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.StudentBottomTab
import com.koms.app.ui.components.StudentDashboardHeader
import com.koms.app.ui.components.StudentQRIDCard
import com.koms.app.ui.components.StudentQuickActionCard

@Composable
fun StudentDashboardScreen(
    onNavigateToProfile: () -> Unit,
    onNavigateToQrId: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToGradings: () -> Unit,
    onNavigateToAchievements: () -> Unit,
    onNavigateToCertificates: () -> Unit,
    onNavigateToFees: () -> Unit,
    onNavigateToAnnouncements: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToEventsTournaments: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onTabSelected: (StudentBottomTab) -> Unit = {},
    onSignOut: () -> Unit,
    viewModel: StudentDashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        bottomBar = {
            KomsStudentBottomNavigation(
                selectedTab = StudentBottomTab.HOME,
                onTabSelected = onTabSelected,
            )
        },
        topBar = {
            KomsTopBar(
                title = "Student Portal",
                subtitle = "KOMS Active Member",
                actions = {
                    IconButton(onClick = { viewModel.onEvent(StudentDashboardEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh dashboard",
                        )
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(
                    message = "Loading your Student Dashboard...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp),
                ) {
                    KomsErrorState(
                        message = resource.message,
                        onRetry = { viewModel.onEvent(StudentDashboardEvent.Refresh) },
                        modifier = Modifier.weight(1f),
                    )
                    KomsSecondaryButton(
                        text = "Sign Out",
                        onClick = onSignOut,
                    )
                }
            }
            is AsyncResource.Success -> {
                val payload = resource.data
                val dashboard = payload.data

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (payload.isFromCache) {
                        item {
                            KomsCachedDataBanner(
                                lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                onRefresh = { viewModel.onEvent(StudentDashboardEvent.Refresh) },
                            )
                        }
                    }

                    item {
                        StudentDashboardHeader(profile = dashboard.profile)
                    }

                    item {
                        StudentQRIDCard(
                            qrToken = dashboard.qrPreview,
                            fallbackProfile = dashboard.profile,
                            compact = true,
                            onViewFullId = onNavigateToQrId,
                        )
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(text = "Personal Summary", style = MaterialTheme.typography.titleMedium)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    SummaryStat("Attendance", "${dashboard.attendancePercentage}%")
                                    SummaryStat("Sessions", dashboard.totalAttendanceSessions.toString())
                                    SummaryStat("Achievements", dashboard.achievementsCount.toString())
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    SummaryStat("Certificates", dashboard.certificatesCount.toString())
                                    SummaryStat("Pending Fees", dashboard.pendingFeesCount.toString())
                                    SummaryStat("Balance", "₹${dashboard.totalOutstandingInr}")
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Student Modules",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StudentQuickActionCard(
                                    title = "My Profile",
                                    subtitle = "Details & contact",
                                    icon = Icons.Default.Person,
                                    onClick = onNavigateToProfile,
                                    modifier = Modifier.weight(1f),
                                )
                                StudentQuickActionCard(
                                    title = "Digital QR ID",
                                    subtitle = "Full ID card",
                                    icon = Icons.Default.QrCode2,
                                    onClick = onNavigateToQrId,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StudentQuickActionCard(
                                    title = "Attendance",
                                    subtitle = "${dashboard.attendancePercentage}% rate",
                                    icon = Icons.Default.EventAvailable,
                                    onClick = onNavigateToAttendance,
                                    modifier = Modifier.weight(1f),
                                )
                                StudentQuickActionCard(
                                    title = "Belt & Grading",
                                    subtitle = dashboard.profile.currentBeltRank?.name ?: "View rank",
                                    icon = Icons.Default.MilitaryTech,
                                    onClick = onNavigateToGradings,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StudentQuickActionCard(
                                    title = "Achievements",
                                    subtitle = "${dashboard.achievementsCount} recorded",
                                    icon = Icons.Default.EmojiEvents,
                                    onClick = onNavigateToAchievements,
                                    modifier = Modifier.weight(1f),
                                )
                                StudentQuickActionCard(
                                    title = "Certificates",
                                    subtitle = "${dashboard.certificatesCount} issued",
                                    icon = Icons.Default.WorkspacePremium,
                                    onClick = onNavigateToCertificates,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StudentQuickActionCard(
                                    title = "Fee History",
                                    subtitle = "₹${dashboard.totalOutstandingInr} due",
                                    icon = Icons.Default.CurrencyRupee,
                                    badgeCount = dashboard.pendingFeesCount,
                                    onClick = onNavigateToFees,
                                    modifier = Modifier.weight(1f),
                                )
                                StudentQuickActionCard(
                                    title = "Announcements",
                                    subtitle = "Org & dojo",
                                    icon = Icons.Default.Campaign,
                                    onClick = onNavigateToAnnouncements,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StudentQuickActionCard(
                                    title = "Events & Tournaments",
                                    subtitle = "Registrations & scores",
                                    icon = Icons.Default.Event,
                                    onClick = onNavigateToEventsTournaments,
                                    modifier = Modifier.weight(1f),
                                )
                                StudentQuickActionCard(
                                    title = "Settings",
                                    subtitle = "Alerts & security",
                                    icon = Icons.Default.Settings,
                                    onClick = onNavigateToSettings,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            StudentQuickActionCard(
                                title = "Notifications Centre",
                                subtitle = if (dashboard.unreadNotificationsCount > 0) {
                                    "${dashboard.unreadNotificationsCount} unread alert(s)"
                                } else {
                                    "All caught up"
                                },
                                icon = Icons.Default.Notifications,
                                badgeCount = dashboard.unreadNotificationsCount,
                                onClick = onNavigateToNotifications,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (dashboard.recentActivities.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recent Activity",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        items(dashboard.recentActivities, key = { it.id }) { activity ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = activity.title,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "${activity.subtitle} • ${KomsDateFormatter.formatIsoTimestamp(activity.occurredAtIso)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        KomsSecondaryButton(
                            text = "Sign Out of Student Portal",
                            onClick = onSignOut,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
