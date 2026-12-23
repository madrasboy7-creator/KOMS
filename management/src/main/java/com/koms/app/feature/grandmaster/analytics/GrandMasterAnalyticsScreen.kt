package com.koms.app.feature.grandmaster.analytics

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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.koms.app.domain.model.GmAnalyticsData
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmAreaLineChart
import com.koms.app.feature.grandmaster.GmBarBlue
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmMetricBarRow
import com.koms.app.feature.grandmaster.GmProgressRingCard
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.theme.KomsAccentCrimson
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

data class GmAnalyticsUiState(
    val isLoading: Boolean = true,
    val data: GmAnalyticsData? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterAnalyticsViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmAnalyticsUiState())
    val uiState: StateFlow<GmAnalyticsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.getFullAnalytics()
                .onSuccess { d -> _uiState.update { it.copy(isLoading = false, data = d) } }
                .onFailure { err -> _uiState.update { it.copy(isLoading = false, error = (err as? ApiException)?.apiError?.message ?: err.message) } }
        }
    }
}

@Composable
fun GrandMasterAnalyticsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterAnalyticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Attendance", "Finance")

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            Column {
                GmBlackTopBar(
                    title = "Analytics",
                    subtitle = "Aggregated Organisation Reports",
                    onNavigateBack = onNavigateBack,
                    actions = {
                        IconButton(onClick = viewModel::load) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                        }
                    },
                )
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.White,
                    contentColor = KomsObsidian,
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(label, fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        when {
            state.isLoading -> KomsLoadingState("Running aggregate reports...", Modifier.padding(innerPadding))
            state.data == null -> KomsErrorState(state.error ?: "Unable to load analytics.", viewModel::load, Modifier.padding(innerPadding))
            else -> {
                val d = state.data!!
                val due = d.feeSummary.totalDueInr.toDoubleOrNull() ?: 0.0
                val rec = d.feeSummary.totalReceivedInr.toDoubleOrNull() ?: 0.0
                val collectionRatio = if (due > 0) (rec / due).toFloat() else 0f
                val totalMembers = (d.activeMemberships + d.inactiveMemberships + d.suspendedMemberships + d.transferredMemberships).coerceAtLeast(1)
                val activeRatio = d.activeMemberships.toFloat() / totalMembers.toFloat()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(KomsLightCanvas)
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (selectedTab == 0) {
                        item {
                            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Student Growth", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                    if (d.monthlyRegistrations.isEmpty()) {
                                        Text("No registrations recorded yet.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                    } else {
                                        GmAreaLineChart(
                                            labels = d.monthlyRegistrations.map { it.month },
                                            values = d.monthlyRegistrations.map { it.newMembers.toFloat() },
                                        )
                                    }
                                }
                            }
                        }

                        // Three circular rings matching reference Analytics screen
                        item {
                            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    GmProgressRingCard("Attendance", "${d.attendanceOverallPercent.toInt()}%", (d.attendanceOverallPercent / 100.0).toFloat(), KomsSuccess)
                                    GmProgressRingCard("Collected", "${(collectionRatio * 100).toInt()}%", collectionRatio, GmBarBlue)
                                    GmProgressRingCard("Active", "${(activeRatio * 100).toInt()}%", activeRatio, KomsWarmGold)
                                }
                            }
                        }

                        item {
                            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Grading & Belt Distribution", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                    Text("Assessments: ${d.gradingTotal} (Passed: ${d.gradingPassed}, Failed: ${d.gradingFailed})", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                    val maxBelt = (d.beltDistribution.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                                    d.beltDistribution.forEach { (belt, count) ->
                                        GmMetricBarRow(belt, "$count students", count.toFloat() / maxBelt.toFloat(), KomsWarmGold)
                                    }
                                }
                            }
                        }
                    } else if (selectedTab == 1) {
                        item {
                            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Attendance Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                    GmMetricBarRow("Overall Rate", "${d.attendanceOverallPercent}%", (d.attendanceOverallPercent / 100.0).toFloat(), KomsSuccess)
                                    Text("Present: ${d.attendancePresent} • Late: ${d.attendanceLate} • Absent: ${d.attendanceAbsent} • Excused: ${d.attendanceExcused}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                    if (d.attendanceTrends.isNotEmpty()) {
                                        GmAreaLineChart(
                                            labels = d.attendanceTrends.map { it.first },
                                            values = d.attendanceTrends.map { it.second.toFloat() },
                                            lineColor = KomsSuccess,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Manual Fee Reporting (INR)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                    Text("Total Assessed: ₹${d.feeSummary.totalDueInr}", style = MaterialTheme.typography.bodyMedium, color = KomsObsidian)
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                        Text("Received: ₹${d.feeSummary.totalReceivedInr}", color = KomsSuccess, fontWeight = FontWeight.Bold)
                                        Text("Outstanding: ₹${d.feeSummary.totalOutstandingInr}", color = KomsAccentCrimson, fontWeight = FontWeight.Bold)
                                    }
                                    Text("Paid: ${d.feeSummary.paidCount} • Pending: ${d.feeSummary.pendingCount} • Partial: ${d.feeSummary.partialCount} • Waived: ${d.feeSummary.waivedCount}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Dojo Comparison", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                d.dojoComparison.forEach { dojo ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${dojo.dojoName} (${dojo.dojoCode})${if (!dojo.isActive) " [INACTIVE]" else ""}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = KomsObsidian)
                                        Text("Students: ${dojo.activeStudents}/${dojo.totalStudents} • Attendance: ${dojo.attendancePercent}% • Outstanding: ₹${dojo.outstandingFeesInr}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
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
