package com.koms.app.feature.grandmaster.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.GmDashboardData
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmHeroBanner
import com.koms.app.feature.grandmaster.GmMetricBarRow
import com.koms.app.feature.grandmaster.GmNavActionRow
import com.koms.app.feature.grandmaster.GmStatCard
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsSecondary
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmDashboardUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val grandMasterName: String = "Grand Master",
    val data: GmDashboardData? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class GrandMasterDashboardViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
    authRepository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmDashboardUiState())
    val uiState: StateFlow<GmDashboardUiState> = _uiState.asStateFlow()

    init {
        val name = (authRepository.sessionState.value as? SessionState.Authenticated)?.session?.fullName
        if (!name.isNullOrBlank()) {
            _uiState.update { it.copy(grandMasterName = name) }
        }
        load(isRefresh = false)
    }

    fun refresh() = load(isRefresh = true)

    private fun load(isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = if (!isRefresh && it.data == null) true else it.isLoading,
                    isRefreshing = isRefresh,
                    errorMessage = null,
                )
            }
            repository.getDashboard()
                .onSuccess { dashboard ->
                    _uiState.update {
                        it.copy(isLoading = false, isRefreshing = false, data = dashboard, errorMessage = null)
                    }
                }
                .onFailure { err ->
                    val msg = (err as? ApiException)?.apiError?.message
                        ?: err.message
                        ?: "Unable to load Grand Master dashboard."
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false, errorMessage = msg) }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrandMasterDashboardScreen(
    onNavigateToOrganisation: () -> Unit,
    onNavigateToDojos: () -> Unit,
    onNavigateToMasters: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToAnnouncements: () -> Unit,
    onNavigateToAuditLogs: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: GrandMasterDashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Grand Master",
                subtitle = "Organisation Authority",
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout")
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading && state.data == null -> {
                KomsLoadingState(
                    message = "Loading organisation dashboard...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            state.errorMessage != null && state.data == null -> {
                KomsErrorState(
                    message = state.errorMessage!!,
                    onRetry = viewModel::refresh,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            state.data != null -> {
                val data = state.data!!
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = viewModel::refresh,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            GmHeroBanner(
                                organisationName = data.orgName,
                                motto = data.orgMotto,
                                grandMasterName = state.grandMasterName,
                                isActive = data.orgActive,
                            )
                        }

                        item {
                            Text(
                                text = "Organisation Overview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GmStatCard(
                                    label = "Total Dojos",
                                    value = data.stats.totalDojos.toString(),
                                    subtitle = "${data.stats.activeDojos} active • ${data.stats.inactiveDojos} inactive",
                                    accent = KomsWarmGold,
                                    icon = Icons.Default.Apartment,
                                    modifier = Modifier.weight(1f),
                                )
                                GmStatCard(
                                    label = "Active Students",
                                    value = data.stats.activeStudents.toString(),
                                    subtitle = "${data.stats.totalStudents} total members",
                                    accent = KomsSecondary,
                                    icon = Icons.Default.Groups,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GmStatCard(
                                    label = "Masters",
                                    value = data.stats.totalMasters.toString(),
                                    subtitle = "${data.stats.totalSeniors} seniors",
                                    accent = KomsAccentCrimson,
                                    icon = Icons.Default.Shield,
                                    modifier = Modifier.weight(1f),
                                )
                                GmStatCard(
                                    label = "Pending Apps",
                                    value = data.stats.pendingApplications.toString(),
                                    subtitle = "${data.stats.upcomingEvents} upcoming events",
                                    accent = KomsSuccess,
                                    icon = Icons.Default.PendingActions,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Attendance & Fee Summary (INR)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    GmMetricBarRow(
                                        label = "Organisation Attendance Rate",
                                        valueLabel = "${data.stats.overallAttendancePercent}%",
                                        fraction = (data.stats.overallAttendancePercent / 100.0).toFloat(),
                                        color = KomsSuccess,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            "Received: ₹${data.feeSummary.totalReceivedInr}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KomsSuccess,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            "Outstanding: ₹${data.feeSummary.totalOutstandingInr}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KomsAccentCrimson,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }

                        if (data.dojoDistribution.isNotEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "Dojo Distribution",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        val maxStudents = data.dojoDistribution.maxOf { it.activeStudents }.coerceAtLeast(1)
                                        data.dojoDistribution.take(6).forEach { branch ->
                                            GmMetricBarRow(
                                                label = "${branch.dojoName} (${branch.dojoCode})",
                                                valueLabel = "${branch.activeStudents} students",
                                                fraction = branch.activeStudents.toFloat() / maxStudents.toFloat(),
                                                color = if (branch.isActive) KomsWarmGold else KomsAccentCrimson,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Management Modules",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                GmNavActionRow("Organisation Profile", "Identity, motto, logo & HQ contact", Icons.Default.AccountBalance, KomsWarmGold, onNavigateToOrganisation)
                                GmNavActionRow("Dojo Management", "Add, edit, activate or deactivate branches", Icons.Default.Apartment, KomsSecondary, onNavigateToDojos)
                                GmNavActionRow("Master Management", "Appoint, reassign or revoke Dojo Masters", Icons.Default.SupervisorAccount, KomsAccentCrimson, onNavigateToMasters)
                                GmNavActionRow("Organisation Analytics", "Growth, attendance & INR fee reporting", Icons.Default.Analytics, KomsSuccess, onNavigateToAnalytics)
                                GmNavActionRow("Announcements", "Broadcast policies and global updates", Icons.Default.Campaign, KomsWarmGold, onNavigateToAnnouncements)
                                GmNavActionRow("Audit Logs", "Append-only governance history", Icons.Default.History, KomsSecondary, onNavigateToAuditLogs)
                                GmNavActionRow("Organisation Settings", "Governance policy configuration", Icons.Default.Settings, KomsAccentCrimson, onNavigateToSettings)
                                GmNavActionRow("Profile & Session", "View account details or sign out", Icons.Default.Person, KomsSuccess, onNavigateToProfile)
                            }
                        }

                        if (data.recentAudits.isNotEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(Icons.Default.Event, contentDescription = null, tint = KomsWarmGold)
                                            Text("Recent Governance Activity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        }
                                        data.recentAudits.take(5).forEach { log ->
                                            Text(
                                                text = "• ${log.action} — ${log.actorName} (${KomsDateFormatter.formatIsoTimestamp(log.createdAt)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
