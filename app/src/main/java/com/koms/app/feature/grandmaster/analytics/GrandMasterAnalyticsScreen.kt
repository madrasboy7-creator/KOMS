package com.koms.app.feature.grandmaster.analytics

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
import androidx.compose.material3.Text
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
import com.koms.app.domain.model.GmAnalyticsData
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmMetricBarRow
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

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Organisation Analytics",
                subtitle = "Aggregated Privacy-Safe Reports",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = viewModel::load) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh analytics")
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> KomsLoadingState("Running aggregate reports...", Modifier.padding(innerPadding))
            state.data == null -> KomsErrorState(state.error ?: "Unable to load analytics.", viewModel::load, Modifier.padding(innerPadding))
            else -> {
                val d = state.data!!
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Membership & Branch Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Dojos: ${d.activeDojos} active / ${d.totalDojos} total (${d.inactiveDojos} inactive)", style = MaterialTheme.typography.bodyMedium)
                                Text("Active: ${d.activeMemberships} • Inactive: ${d.inactiveMemberships} • Suspended: ${d.suspendedMemberships} • Transferred: ${d.transferredMemberships}", style = MaterialTheme.typography.bodySmall)
                                Text("Upcoming Events: ${d.upcomingEvents} • Upcoming Tournaments: ${d.upcomingTournaments}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Fee Reporting Summary (INR — Reporting Only)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Total Assessed: ₹${d.feeSummary.totalDueInr}", style = MaterialTheme.typography.bodyMedium)
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Text("Received: ₹${d.feeSummary.totalReceivedInr}", color = KomsSuccess, fontWeight = FontWeight.SemiBold)
                                    Text("Outstanding: ₹${d.feeSummary.totalOutstandingInr}", color = KomsAccentCrimson, fontWeight = FontWeight.SemiBold)
                                }
                                Text("Paid: ${d.feeSummary.paidCount} • Pending: ${d.feeSummary.pendingCount} • Partial: ${d.feeSummary.partialCount} • Waived: ${d.feeSummary.waivedCount}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Attendance Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                GmMetricBarRow("Overall Attendance", "${d.attendanceOverallPercent}%", (d.attendanceOverallPercent / 100.0).toFloat(), KomsSuccess)
                                Text("Present: ${d.attendancePresent} • Late: ${d.attendanceLate} • Absent: ${d.attendanceAbsent} • Excused: ${d.attendanceExcused} (Total: ${d.attendanceTotalRecords})", style = MaterialTheme.typography.bodySmall)
                                d.attendanceTrends.forEach { (month, pct) ->
                                    GmMetricBarRow(month, "$pct%", (pct / 100.0).toFloat(), KomsSecondary)
                                }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Grading & Belt Distribution", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Assessments: ${d.gradingTotal} (Passed: ${d.gradingPassed}, Failed: ${d.gradingFailed})", style = MaterialTheme.typography.bodySmall)
                                val maxBelt = (d.beltDistribution.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                                d.beltDistribution.forEach { (belt, count) ->
                                    GmMetricBarRow(belt, "$count students", count.toFloat() / maxBelt.toFloat(), KomsWarmGold)
                                }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Dojo-Wise Comparison", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (d.dojoComparison.isEmpty()) {
                                    Text("No dojo records yet.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    d.dojoComparison.forEach { dojo ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("${dojo.dojoName} (${dojo.dojoCode})${if (!dojo.isActive) " [INACTIVE]" else ""}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                            Text("Students: ${dojo.activeStudents}/${dojo.totalStudents} • Attendance: ${dojo.attendancePercent}% • Outstanding: ₹${dojo.outstandingFeesInr}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
