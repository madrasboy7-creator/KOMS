package com.koms.app.feature.studentportal

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.AttendanceFilterStatus
import com.koms.app.ui.components.AttendanceHistoryItem
import com.koms.app.ui.components.AttendanceSummaryCard
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar

@Composable
fun StudentAttendanceScreen(
    onNavigateBack: () -> Unit,
    viewModel: StudentAttendanceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDateFilter by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Attendance History",
                subtitle = "Read-only dojo records",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { showDateFilter = !showDateFilter }) {
                        Icon(imageVector = Icons.Default.FilterList, contentDescription = "Date range filter")
                    }
                    IconButton(onClick = { viewModel.onEvent(StudentAttendanceEvent.Refresh) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh attendance")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AttendanceFilterStatus.entries.forEach { status ->
                    FilterChip(
                        selected = state.selectedStatus == status,
                        onClick = { viewModel.onEvent(StudentAttendanceEvent.SelectStatus(status)) },
                        label = { Text(status.label) },
                    )
                }
            }

            if (showDateFilter) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KomsTextField(
                                value = state.fromDate,
                                onValueChange = { viewModel.onEvent(StudentAttendanceEvent.FromDateChanged(it)) },
                                label = "From (YYYY-MM-DD)",
                                modifier = Modifier.weight(1f),
                            )
                            KomsTextField(
                                value = state.toDate,
                                onValueChange = { viewModel.onEvent(StudentAttendanceEvent.ToDateChanged(it)) },
                                label = "To (YYYY-MM-DD)",
                                modifier = Modifier.weight(1f),
                            )
                        }
                        state.dateFilterError?.let {
                            Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = { viewModel.onEvent(StudentAttendanceEvent.ClearFilters) }) {
                                Text("Clear")
                            }
                            TextButton(onClick = { viewModel.onEvent(StudentAttendanceEvent.ApplyDateFilter) }) {
                                Text("Apply")
                            }
                        }
                    }
                }
            }

            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> {
                    KomsLoadingState(message = "Loading attendance records...")
                }
                is AsyncResource.Error -> {
                    KomsErrorState(
                        message = resource.message,
                        onRetry = { viewModel.onEvent(StudentAttendanceEvent.Refresh) },
                    )
                }
                is AsyncResource.Success -> {
                    val payload = resource.data
                    val data = payload.data
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (payload.isFromCache) {
                            item {
                                KomsCachedDataBanner(
                                    lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                    onRefresh = { viewModel.onEvent(StudentAttendanceEvent.Refresh) },
                                )
                            }
                        }

                        item {
                            AttendanceSummaryCard(summary = data.summary)
                        }

                        if (data.summary.monthlyBreakdown.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    data.summary.monthlyBreakdown.take(6).forEach { monthly ->
                                        FilterChip(
                                            selected = state.selectedMonth == monthly.month,
                                            onClick = {
                                                viewModel.onEvent(StudentAttendanceEvent.SelectMonth(monthly.month))
                                            },
                                            label = { Text("${monthly.month} (${monthly.attendancePercentage}%)") },
                                        )
                                    }
                                }
                            }
                        }

                        if (data.records.items.isEmpty()) {
                            item {
                                KomsEmptyState(
                                    title = "No attendance records",
                                    message = "Attendance sessions recorded by your Dojo Master or authorised Senior instructor will appear here.",
                                    icon = Icons.Default.EventAvailable,
                                    actionLabel = if (state.selectedStatus != AttendanceFilterStatus.ALL || state.selectedMonth != null) {
                                        "Clear Filters"
                                    } else {
                                        null
                                    },
                                    onAction = { viewModel.onEvent(StudentAttendanceEvent.ClearFilters) },
                                )
                            }
                        } else {
                            items(data.records.items, key = { it.id }) { record ->
                                AttendanceHistoryItem(record = record)
                            }
                            if (data.records.hasMore) {
                                item {
                                    OutlinedButton(
                                        onClick = { viewModel.onEvent(StudentAttendanceEvent.LoadMore) },
                                        enabled = !state.isLoadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(if (state.isLoadingMore) "Loading more..." else "Load more records")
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
