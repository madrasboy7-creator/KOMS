package com.koms.app.feature.grandmaster.masterapprovals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.GmMasterApplicationItemDto
import com.koms.app.core.network.GmMasterApprovalStatsDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmReferenceStatTile
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.feature.grandmaster.cms.GmRemoteImagePreview
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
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

data class GmMasterApprovalsUiState(
    val isLoading: Boolean = true,
    val statusFilter: String = "ALL",
    val query: String = "",
    val stats: GmMasterApprovalStatsDto = GmMasterApprovalStatsDto(),
    val items: List<GmMasterApplicationItemDto> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class GrandMasterMasterApprovalsViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmMasterApprovalsUiState())
    val uiState: StateFlow<GmMasterApprovalsUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        val st = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = apiService.getGmMasterApplications(
                    status = st.statusFilter,
                    query = st.query.trim().ifBlank { null },
                )
                _uiState.update { it.copy(isLoading = false, stats = res.stats, items = res.items) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun setFilter(status: String) {
        _uiState.update { it.copy(statusFilter = status) }
        load()
    }

    fun onQueryChange(q: String) {
        _uiState.update { it.copy(query = q) }
    }
}

@Composable
fun GrandMasterMasterApprovalsScreen(
    onNavigateBack: () -> Unit,
    onOpenReview: (String) -> Unit,
    viewModel: GrandMasterMasterApprovalsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Dojo Master Approvals",
                subtitle = "Review & Manage Master Applications",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = viewModel::load) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(KomsLightCanvas).padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Approval Statistics", fontWeight = FontWeight.Bold, color = KomsObsidian)
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                            GmReferenceStatTile("Total", state.stats.totalApplications.toString(), KomsObsidian, Color(0xFFF1F5F9), Icons.Default.Groups, Modifier.weight(1f))
                            GmReferenceStatTile("Pending", state.stats.pendingApplications.toString(), KomsWarmGold, KomsGoldSoft, Icons.Default.PendingActions, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                            GmReferenceStatTile("Approved", state.stats.approvedMasters.toString(), KomsSuccess, Color(0xFFE4F6EC), Icons.Default.CheckCircle, Modifier.weight(1f))
                            GmReferenceStatTile("Rejected", state.stats.rejectedApplications.toString(), KomsAccentCrimson, KomsAccentCrimsonSoft.copy(alpha = 0.65f), Icons.Default.Warning, Modifier.weight(1f))
                            GmReferenceStatTile("Suspended", state.stats.suspendedMasters.toString(), Color(0xFF475569), Color(0xFFE2E8F0), Icons.Default.PauseCircle, Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    label = { Text("Search Name, Email, Phone, Dojo, or App ID") },
                    trailingIcon = {
                        IconButton(onClick = viewModel::load) {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "PENDING", "APPROVED", "REJECTED", "SUSPENDED", "ACTION_REQUIRED").forEach { st ->
                        FilterChip(
                            selected = state.statusFilter == st,
                            onClick = { viewModel.setFilter(st) },
                            label = { Text(st.replace('_', ' ')) },
                        )
                    }
                }
            }

            state.error?.let {
                item {
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                        Text(it, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            when {
                state.isLoading -> item { KomsLoadingState("Loading Master applications...") }
                state.items.isEmpty() -> item { KomsEmptyState("No Master applications", "Applications submitted via the Master signup flow will appear here.") }
                else -> items(state.items, key = { it.id }) { app ->
                    Card(
                        onClick = { onOpenReview(app.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GmSoftCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            GmRemoteImagePreview(app.profilePhotoUrl ?: app.dojoLogoUrl, app.fullName, Modifier.size(52.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(app.fullName, fontWeight = FontWeight.Bold, color = KomsObsidian, modifier = Modifier.weight(1f))
                                    GmStatusBadge(
                                        label = app.status,
                                        positive = app.status == "APPROVED",
                                        neutral = app.status == "PENDING" || app.status == "ACTION_REQUIRED",
                                    )
                                }
                                Text("${app.applicationCode} • ${app.dojoName ?: "Dojo Pending"}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = KomsWarmGold)
                                Text("${app.email} • ${app.phone ?: "—"}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                val catStyle = listOfNotNull(app.categoryName, app.styleName).joinToString(" • ")
                                if (catStyle.isNotBlank()) Text(catStyle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                                Text("Submitted: ${KomsDateFormatter.formatIsoTimestamp(app.submittedAt)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                            }
                        }
                    }
                }
            }
        }
    }
}
