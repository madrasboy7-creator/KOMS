package com.koms.app.feature.grandmaster.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.koms.app.feature.grandmaster.GmBarChart
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmBottomNavigation
import com.koms.app.feature.grandmaster.GmBottomTab
import com.koms.app.feature.grandmaster.GmMetricBarRow
import com.koms.app.feature.grandmaster.GmNavActionRow
import com.koms.app.feature.grandmaster.GmReferenceStatTile
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsAccentCrimsonSoft
import com.koms.app.ui.theme.KomsGoldSoft
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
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
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false, data = dashboard, errorMessage = null) }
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
    onNavigateToCms: () -> Unit,
    onNavigateToEvents: () -> Unit,
    onNavigateToTournaments: () -> Unit,
    onNavigateToGradings: () -> Unit = {},
    onNavigateToAuthorisations: () -> Unit,
    onNavigateToDojoApprovals: () -> Unit,
    onNavigateToOnboardingHub: () -> Unit = {},
    onSignOut: () -> Unit,
    viewModel: GrandMasterDashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showMoreTab by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = if (showMoreTab) "Settings & Tools" else "Dashboard",
                subtitle = state.data?.orgName ?: "Grand Master Portal",
                showEmblem = true,
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = Color.White)
                    }
                },
            )
        },
        bottomBar = {
            GmBottomNavigation(
                selectedTab = if (showMoreTab) GmBottomTab.MORE else GmBottomTab.HOME,
                onTabSelected = { tab ->
                    when (tab) {
                        GmBottomTab.HOME -> showMoreTab = false
                        GmBottomTab.DOJOS -> onNavigateToDojos()
                        GmBottomTab.MASTERS -> onNavigateToMasters()
                        GmBottomTab.ANALYTICS -> onNavigateToAnalytics()
                        GmBottomTab.MORE -> showMoreTab = true
                    }
                },
            )
        },
    ) { innerPadding ->
        if (showMoreTab) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KomsLightCanvas)
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = KomsObsidian),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("GRAND MASTER", style = MaterialTheme.typography.labelSmall, color = KomsWarmGold, fontWeight = FontWeight.Bold)
                            Text(state.grandMasterName, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(state.data?.orgName.orEmpty(), style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                        }
                    }
                }
                item { GmNavActionRow("MASTER & DOJO MANAGEMENT", "Create Master accounts, register dojos & view IDs", Icons.Default.Shield, KomsAccentCrimson, onNavigateToOnboardingHub) }
                item { GmNavActionRow("DOJO APPROVAL REQUESTS", "Review, approve or reject Master-submitted dojos", Icons.Default.Apartment, KomsSuccess, onNavigateToDojoApprovals) }
                item { GmNavActionRow("Master Authorisation", "Authorise, suspend or revoke dojo registration rights", Icons.Default.Shield, KomsWarmGold, onNavigateToAuthorisations) }
                item { GmNavActionRow("Public Portal CMS", "Edit homepage, sections, media & publish live", Icons.Default.EditNote, KomsAccentCrimson, onNavigateToCms) }
                item { GmNavActionRow("Organisation Events", "Create seminars, camps & notify members", Icons.Default.Event, KomsWarmGold, onNavigateToEvents) }
                item { GmNavActionRow("Tournaments & Kobudo", "Categories, Nunchaku/Sai/Bo/Tekko & 5-judge slots", Icons.Default.EmojiEvents, Color(0xFF1A4B84), onNavigateToTournaments) }
                item { GmNavActionRow("Grading Management", "Grading events, notices & belt progression approvals", Icons.Default.Shield, KomsWarmGold, onNavigateToGradings) }
                item { GmNavActionRow("Organisation Profile", "Name, motto, emblem & HQ contact", Icons.Default.AccountBalance, KomsWarmGold, onNavigateToOrganisation) }
                item { GmNavActionRow("Announcements", "Broadcast global policies & updates", Icons.Default.Campaign, KomsAccentCrimson, onNavigateToAnnouncements) }
                item { GmNavActionRow("Audit Logs", "Append-only governance history", Icons.Default.History, Color(0xFF1A4B84), onNavigateToAuditLogs) }
                item { GmNavActionRow("Organisation Settings", "Governance policy configuration", Icons.Default.Settings, KomsObsidian, onNavigateToSettings) }
                item { GmNavActionRow("My Profile", "Account details & active scope", Icons.Default.Person, KomsSuccess, onNavigateToProfile) }
                item { GmNavActionRow("Logout", "Sign out securely from KOMS", Icons.AutoMirrored.Filled.Logout, KomsAccentCrimson, onSignOut) }
            }
            return@Scaffold
        }

        when {
            state.isLoading && state.data == null -> {
                KomsLoadingState("Loading organisation overview...", Modifier.padding(innerPadding))
            }
            state.errorMessage != null && state.data == null -> {
                KomsErrorState(state.errorMessage!!, viewModel::refresh, Modifier.padding(innerPadding))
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
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, GmSoftCardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "Organization Overview",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = KomsObsidian,
                                    )
                                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                                        GmReferenceStatTile(
                                            label = "Total Dojos",
                                            value = data.stats.totalDojos.toString(),
                                            accent = KomsAccentCrimson,
                                            tintBg = KomsAccentCrimsonSoft.copy(alpha = 0.65f),
                                            icon = Icons.Default.Apartment,
                                            modifier = Modifier.weight(1f),
                                        )
                                        GmReferenceStatTile(
                                            label = "Total Masters",
                                            value = data.stats.totalMasters.toString(),
                                            accent = KomsWarmGold,
                                            tintBg = KomsGoldSoft,
                                            icon = Icons.Default.Shield,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                                        GmReferenceStatTile(
                                            label = "Total Students",
                                            value = data.stats.activeStudents.toString(),
                                            accent = Color(0xFF1A4B84),
                                            tintBg = Color(0xFFEAF1F9),
                                            icon = Icons.Default.Groups,
                                            modifier = Modifier.weight(1f),
                                        )
                                        GmReferenceStatTile(
                                            label = "Fees Received",
                                            value = "₹${data.feeSummary.totalReceivedInr}",
                                            accent = KomsSuccess,
                                            tintBg = Color(0xFFE4F6EC),
                                            icon = Icons.Default.CurrencyRupee,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            GmNavActionRow(
                                title = "MASTER & DOJO MANAGEMENT",
                                subtitle = "Create Master accounts, register dojos & generate IDs",
                                icon = Icons.Default.Shield,
                                accent = KomsAccentCrimson,
                                onClick = onNavigateToOnboardingHub,
                            )
                        }
                        item {
                            GmNavActionRow(
                                title = "DOJO APPROVAL REQUESTS",
                                subtitle = "Review, approve or reject pending dojo registrations",
                                icon = Icons.Default.Apartment,
                                accent = KomsSuccess,
                                onClick = onNavigateToDojoApprovals,
                            )
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, GmSoftCardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "Student Growth",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = KomsObsidian,
                                    )
                                    val points = data.monthlyGrowth
                                    if (points.isEmpty()) {
                                        Text("No monthly growth records yet.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                    } else {
                                        GmBarChart(
                                            labels = points.map { it.month },
                                            values = points.map { it.newMembers },
                                        )
                                    }
                                }
                            }
                        }

                        if (data.dojoDistribution.isNotEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, GmSoftCardBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Branch Performance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                        val maxS = data.dojoDistribution.maxOf { it.activeStudents }.coerceAtLeast(1)
                                        data.dojoDistribution.take(5).forEach { branch ->
                                            GmMetricBarRow(
                                                label = "${branch.dojoName} (${branch.dojoCode})",
                                                valueLabel = "${branch.activeStudents} students • ${branch.attendancePercent}%",
                                                fraction = branch.activeStudents.toFloat() / maxS.toFloat(),
                                                color = if (branch.isActive) KomsAccentCrimson else Color(0xFF9CA3AF),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (data.recentAudits.isNotEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, GmSoftCardBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Recent Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                        data.recentAudits.take(5).forEach { log ->
                                            Text(
                                                text = "• ${log.action} — ${log.actorName} (${KomsDateFormatter.formatIsoTimestamp(log.createdAt)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF4A5568),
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
