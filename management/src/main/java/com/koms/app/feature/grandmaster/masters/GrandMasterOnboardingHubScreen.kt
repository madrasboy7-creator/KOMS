package com.koms.app.feature.grandmaster.masters

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.GmOnboardingDojoItemDto
import com.koms.app.core.network.GmOnboardingMasterItemDto
import com.koms.app.core.network.GmOnboardingOverviewDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmOnboardingHubUiState(
    val isLoading: Boolean = true,
    val overview: GmOnboardingOverviewDto? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterOnboardingHubViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmOnboardingHubUiState())
    val uiState: StateFlow<GmOnboardingHubUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching { apiService.getGmOnboardingOverview() }
                .onSuccess { res ->
                    _uiState.update { it.copy(isLoading = false, overview = res) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, error = errorParser.parse(err).message) }
                }
        }
    }
}

@Composable
fun GrandMasterOnboardingHubScreen(
    onNavigateBack: () -> Unit,
    onCreateMasterAccount: () -> Unit,
    onOpenMasterDetail: (GmOnboardingMasterItemDto) -> Unit,
    onOpenDojoDetail: (String) -> Unit,
    viewModel: GrandMasterOnboardingHubViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var beltFilter by rememberSaveable { mutableStateOf("ALL") }
    var approvalFilter by rememberSaveable { mutableStateOf("ALL") }
    var activeTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Master & Dojo Management",
                subtitle = "Create Masters, Register Dojos & Track Approvals",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading && state.overview == null -> {
                KomsLoadingState("Loading Master & Dojo Management...", Modifier.padding(innerPadding))
            }
            state.error != null && state.overview == null -> {
                KomsErrorState(state.error!!, viewModel::refresh, Modifier.padding(innerPadding))
            }
            state.overview != null -> {
                val overview = state.overview!!
                val stats = overview.stats
                val filteredMasters = overview.masters.filter { m ->
                    val matchesQ = searchQuery.isBlank() ||
                        m.fullName.contains(searchQuery, ignoreCase = true) ||
                        m.masterCode.contains(searchQuery, ignoreCase = true) ||
                        (m.dojoName?.contains(searchQuery, ignoreCase = true) == true)
                    val matchesBelt = beltFilter == "ALL" || m.beltRank.equals(beltFilter, ignoreCase = true)
                    val matchesStatus = approvalFilter == "ALL" || m.approvalStatus.equals(approvalFilter, ignoreCase = true)
                    matchesQ && matchesBelt && matchesStatus
                }
                val filteredDojos = overview.dojos.filter { d ->
                    val matchesQ = searchQuery.isBlank() ||
                        d.name.contains(searchQuery, ignoreCase = true) ||
                        d.code.contains(searchQuery, ignoreCase = true) ||
                        (d.primaryMasterName?.contains(searchQuery, ignoreCase = true) == true)
                    val matchesStatus = approvalFilter == "ALL" || d.approvalStatus.equals(approvalFilter, ignoreCase = true)
                    matchesQ && matchesStatus
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Button(
                            onClick = onCreateMasterAccount,
                            colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("+ CREATE MASTER ACCOUNT", fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                                HubStatCard("Total Masters", stats.totalMasters.toString(), KomsObsidian, Modifier.weight(1f))
                                HubStatCard("Registered Dojos", stats.totalDojos.toString(), KomsAccentCrimson, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                                HubStatCard("Pending", stats.pendingApprovals.toString(), KomsWarmGold, Modifier.weight(1f))
                                HubStatCard("Approved", stats.approvedDojos.toString(), KomsSuccess, Modifier.weight(1f))
                                HubStatCard("Rejected", stats.rejectedRegistrations.toString(), Color(0xFFB91C1C), Modifier.weight(1f))
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            placeholder = { Text("Search Masters, IDs, or Dojos...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("ALL", "PENDING", "APPROVED", "REJECTED").forEach { st ->
                                FilterChip(
                                    selected = approvalFilter == st,
                                    onClick = { approvalFilter = st },
                                    label = { Text(if (st == "ALL") "All Statuses" else st) },
                                )
                            }
                            listOf("ALL", "1st Dan", "2nd Dan", "3rd Dan", "4th Dan", "5th Dan").forEach { belt ->
                                if (belt != "ALL") {
                                    FilterChip(
                                        selected = beltFilter == belt,
                                        onClick = { beltFilter = if (beltFilter == belt) "ALL" else belt },
                                        label = { Text(belt) },
                                    )
                                }
                            }
                        }
                    }

                    item {
                        PrimaryTabRow(selectedTabIndex = activeTab) {
                            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Master List (${filteredMasters.size})") })
                            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Dojo List (${filteredDojos.size})") })
                        }
                    }

                    if (activeTab == 0) {
                        if (filteredMasters.isEmpty()) {
                            item {
                                KomsEmptyState(
                                    icon = Icons.Default.Person,
                                    title = "No Masters match filters",
                                    message = "Tap + CREATE MASTER ACCOUNT above to onboard a new Master and Dojo.",
                                )
                            }
                        } else {
                            items(filteredMasters, key = { it.userId }) { master ->
                                MasterSummaryRowCard(master = master, onClick = { onOpenMasterDetail(master) })
                            }
                        }
                    } else {
                        if (filteredDojos.isEmpty()) {
                            item {
                                KomsEmptyState(
                                    icon = Icons.Default.Apartment,
                                    title = "No Dojos match filters",
                                    message = "Registered dojos appear here with their Grand Master approval status.",
                                )
                            }
                        } else {
                            items(filteredDojos, key = { it.id }) { dojo ->
                                DojoSummaryRowCard(dojo = dojo, onClick = { onOpenDojoDetail(dojo.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubStatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GmSoftCardBorder),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        }
    }
}

@Composable
private fun MasterSummaryRowCard(master: GmOnboardingMasterItemDto, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GmSoftCardBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(master.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                    Text(master.masterCode, style = MaterialTheme.typography.labelMedium, color = KomsWarmGold, fontWeight = FontWeight.Bold)
                }
                GmStatusBadge(
                    label = master.approvalStatus,
                    positive = master.approvalStatus == "APPROVED",
                )
            }
            Text(
                text = listOfNotNull(
                    master.beltRank,
                    master.experienceYears?.let { "$it yrs exp" },
                    master.phone,
                ).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = Color.DarkGray,
            )
            if (!master.dojoName.isNullOrBlank()) {
                Text("Dojo: ${master.dojoName} (${master.candidateCount} candidates)", style = MaterialTheme.typography.labelMedium, color = KomsAccentCrimson)
            }
        }
    }
}

@Composable
private fun DojoSummaryRowCard(dojo: GmOnboardingDojoItemDto, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GmSoftCardBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(dojo.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                    Text(dojo.code, style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                }
                GmStatusBadge(
                    label = dojo.approvalStatus,
                    positive = dojo.approvalStatus == "APPROVED",
                )
            }
            Text(
                text = listOfNotNull(
                    dojo.primaryMasterName?.let { "Master: $it" },
                    dojo.classDays.takeIf { it.isNotEmpty() }?.joinToString(", "),
                ).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = Color.DarkGray,
            )
            Text(
                text = "Entry: ₹${dojo.entryFeeInr?.toInt() ?: 0} • Monthly: ₹${dojo.monthlyFeeInr?.toInt() ?: 0} • ${dojo.candidateCount} candidates",
                style = MaterialTheme.typography.labelMedium,
                color = KomsAccentCrimson,
            )
        }
    }
}
