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
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.GmCmsSummaryDto
import com.koms.app.core.network.GmMasterApprovalStatsDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.domain.model.GmDashboardData
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmBottomNavigation
import com.koms.app.feature.grandmaster.GmBottomTab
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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    val cmsSummary: GmCmsSummaryDto? = null,
    val masterApprovalStats: GmMasterApprovalStatsDto? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class GrandMasterDashboardViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
    authRepository: AuthRepository,
    private val apiService: KomsApiService,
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
            coroutineScope {
                val cmsJob = async { runCatching { apiService.getGmCmsSummary() }.getOrNull() }
                val masterStatsJob = async {
                    runCatching { apiService.getGmMasterApplications(status = "ALL").stats }.getOrNull()
                }
                repository.getDashboard()
                    .onSuccess { dashboard ->
                        val cms = cmsJob.await()
                        val masterStats = masterStatsJob.await()
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                data = dashboard,
                                cmsSummary = cms ?: it.cmsSummary,
                                masterApprovalStats = masterStats ?: it.masterApprovalStats,
                                errorMessage = null,
                            )
                        }
                    }
                    .onFailure { err ->
                        cmsJob.cancel()
                        masterStatsJob.cancel()
                        val msg = (err as? ApiException)?.apiError?.message
                            ?: err.message
                            ?: "Unable to load Grand Master dashboard."
                        _uiState.update { it.copy(isLoading = false, isRefreshing = false, errorMessage = msg) }
                    }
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
    onNavigateToMasterApprovals: () -> Unit = {},
    onNavigateToApprovedMasters: () -> Unit = {},
    onNavigateToCategoriesStyles: () -> Unit = {},
    onNavigateToPublicDojos: () -> Unit = {},
    onSignOut: () -> Unit,
    viewModel: GrandMasterDashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showMoreTab by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = if (showMoreTab) "Grand Master Navigation" else "Dashboard",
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
                        GmBottomTab.MASTERS -> onNavigateToApprovedMasters()
                        GmBottomTab.CMS -> onNavigateToCms()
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
                item { GmNavActionRow("Dashboard", "Overview, metrics & governance shortcuts", Icons.Default.Dashboard, KomsObsidian, onClick = { showMoreTab = false }) }
                item { GmNavActionRow("Dojo Master Approvals", "Review, approve, reject or request corrections", Icons.Default.PendingActions, KomsAccentCrimson, onNavigateToMasterApprovals) }
                item { GmNavActionRow("Approved Masters", "View, edit, suspend & reactivate Masters", Icons.Default.VerifiedUser, KomsSuccess, onNavigateToApprovedMasters) }
                item { GmNavActionRow("Public UI Management", "Control KOMS Community pages, banners, announcements & events", Icons.Default.EditNote, KomsWarmGold, onNavigateToCms) }
                item { GmNavActionRow("Categories & Styles", "Manage martial arts categories, styles & publishing", Icons.Default.Category, KomsWarmGold, onNavigateToCategoriesStyles) }
                item { GmNavActionRow("Dojo Management", "Dojos, public dojo profiles & activation", Icons.Default.Apartment, Color(0xFF1A4B84), onNavigateToDojos) }
                item { GmNavActionRow("Reports", "Governance reports & append-only audit logs", Icons.Default.History, Color(0xFF1A4B84), onNavigateToAuditLogs) }
                item { GmNavActionRow("Settings", "Governance policy configuration", Icons.Default.Settings, KomsObsidian, onNavigateToSettings) }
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
                val masterStats = state.masterApprovalStats
                val cms = state.cmsSummary
                val pendingCount = masterStats?.pendingApplications ?: data.stats.pendingApplications
                val approvedMastersCount = masterStats?.approvedMasters ?: data.stats.totalMasters
                val rejectedCount = masterStats?.rejectedApplications ?: 0
                val suspendedCount = masterStats?.suspendedMasters ?: 0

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
                                            label = "Total Masters",
                                            value = data.stats.totalMasters.toString(),
                                            accent = KomsWarmGold,
                                            tintBg = KomsGoldSoft,
                                            icon = Icons.Default.Shield,
                                            modifier = Modifier.weight(1f),
                                        )
                                        GmReferenceStatTile(
                                            label = "Total Dojos",
                                            value = data.stats.totalDojos.toString(),
                                            accent = KomsAccentCrimson,
                                            tintBg = KomsAccentCrimsonSoft.copy(alpha = 0.65f),
                                            icon = Icons.Default.Apartment,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                                        GmReferenceStatTile(
                                            label = "Pending Approvals",
                                            value = pendingCount.toString(),
                                            accent = Color(0xFF1A4B84),
                                            tintBg = Color(0xFFEAF1F9),
                                            icon = Icons.Default.PendingActions,
                                            modifier = Modifier.weight(1f),
                                        )
                                        GmReferenceStatTile(
                                            label = "Approved Masters",
                                            value = approvedMastersCount.toString(),
                                            accent = KomsSuccess,
                                            tintBg = Color(0xFFE4F6EC),
                                            icon = Icons.Default.CheckCircle,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                                        GmReferenceStatTile(
                                            label = "Rejected Apps",
                                            value = rejectedCount.toString(),
                                            accent = KomsAccentCrimson,
                                            tintBg = KomsAccentCrimsonSoft.copy(alpha = 0.55f),
                                            icon = Icons.Default.Cancel,
                                            modifier = Modifier.weight(1f),
                                        )
                                        GmReferenceStatTile(
                                            label = "Suspended Masters",
                                            value = suspendedCount.toString(),
                                            accent = Color(0xFF7C5312),
                                            tintBg = Color(0xFFFEF3C7),
                                            icon = Icons.Default.PauseCircle,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }

                        // Module A Section 2: Public UI Management Dashboard Card
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = KomsObsidian),
                                border = BorderStroke(1.dp, KomsWarmGold.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text(
                                                "KOMS COMMUNITY CONTROL",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = KomsWarmGold,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                "Public UI Management",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Icon(Icons.Default.Public, contentDescription = null, tint = KomsWarmGold)
                                    }

                                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                                        GmPublicMetricPill("Published Sections", (cms?.publishedSections ?: 0).toString(), Modifier.weight(1f))
                                        GmPublicMetricPill("Draft Sections", (cms?.draftSections ?: 0).toString(), Modifier.weight(1f))
                                    }
                                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                                        GmPublicMetricPill(
                                            "Active Announcements",
                                            (cms?.activeAnnouncements ?: data.recentAnnouncements.size).toString(),
                                            Modifier.weight(1f),
                                        )
                                        GmPublicMetricPill("Upcoming Events", (cms?.upcomingEvents ?: 0).toString(), Modifier.weight(1f))
                                    }

                                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                                    GmDarkMetaRow(
                                        label = "Last Updated",
                                        value = cms?.lastUpdated?.let { KomsDateFormatter.formatIsoTimestamp(it) } ?: "—",
                                    )
                                    GmDarkMetaRow(
                                        label = "Last Published By",
                                        value = cms?.lastPublishedBy ?: "—",
                                    )

                                    Button(
                                        onClick = onNavigateToCms,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = KomsWarmGold,
                                            contentColor = KomsObsidian,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Manage Public UI", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Module B: Dojo Master Approvals Summary Card
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, GmSoftCardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        "Dojo Master Approvals",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = KomsObsidian,
                                    )
                                    Text(
                                        "${masterStats?.totalApplications ?: 0} total applications • $pendingCount pending review",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF475569),
                                    )
                                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = onNavigateToMasterApprovals,
                                            colors = ButtonDefaults.buttonColors(containerColor = KomsObsidian),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("Review Applications")
                                        }
                                        OutlinedButton(
                                            onClick = onNavigateToApprovedMasters,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("Approved Masters")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            GmNavActionRow(
                                title = "CATEGORIES & MARTIAL ARTS STYLES",
                                subtitle = "Add, edit, delete & publish categories and styles",
                                icon = Icons.Default.Category,
                                accent = KomsWarmGold,
                                onClick = onNavigateToCategoriesStyles,
                            )
                        }
                        item {
                            GmNavActionRow(
                                title = "PUBLIC DOJO INFORMATION",
                                subtitle = "Control public dojo visibility, logos & social links",
                                icon = Icons.Default.Public,
                                accent = KomsSuccess,
                                onClick = onNavigateToPublicDojos,
                            )
                        }
                        item {
                            GmNavActionRow(
                                title = "DOJO MANAGEMENT",
                                subtitle = "Create, edit, activate or deactivate dojo records",
                                icon = Icons.Default.Apartment,
                                accent = Color(0xFF1A4B84),
                                onClick = onNavigateToDojos,
                            )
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

@Composable
private fun GmPublicMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
    }
}

@Composable
private fun GmDarkMetaRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
        Text(value, style = MaterialTheme.typography.bodySmall, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}
