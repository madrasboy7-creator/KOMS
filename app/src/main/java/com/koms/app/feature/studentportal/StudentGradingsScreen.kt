package com.koms.app.feature.studentportal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.BeltProgressionTimeline
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsStudentBottomNavigation
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.StudentBottomTab
import com.koms.app.ui.components.parseHexColorOrDefault

@Composable
fun StudentGradingsScreen(
    onNavigateBack: () -> Unit,
    onTabSelected: (StudentBottomTab) -> Unit = {},
    viewModel: StudentGradingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        bottomBar = {
            KomsStudentBottomNavigation(
                selectedTab = StudentBottomTab.PROGRESS,
                onTabSelected = onTabSelected,
            )
        },
        topBar = {
            KomsTopBar(
                title = "Belt & Grading",
                subtitle = "Official progression records",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(StudentGradingsEvent.Refresh) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh gradings")
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(
                    message = "Loading belt & grading records...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Error -> {
                KomsErrorState(
                    message = resource.message,
                    onRetry = { viewModel.onEvent(StudentGradingsEvent.Refresh) },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Success -> {
                val payload = resource.data
                val data = payload.data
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
                                onRefresh = { viewModel.onEvent(StudentGradingsEvent.Refresh) },
                            )
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                val beltColor = parseHexColorOrDefault(
                                    data.currentBeltRank?.colorHex,
                                    MaterialTheme.colorScheme.primary,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(beltColor)
                                        .border(2.dp, Color.White, CircleShape),
                                )
                                Column {
                                    Text(
                                        text = data.currentBeltRank?.name ?: "Rank Pending Assignment",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    data.karateStyleName?.let {
                                        Text(
                                            text = "Style: $it",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    data.latestGradingDate?.let {
                                        Text(
                                            text = "Latest grading: ${KomsDateFormatter.formatIsoDate(it)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (data.beltCatalog.isEmpty() && data.history.isEmpty()) {
                        item {
                            KomsEmptyState(
                                title = "No grading records yet",
                                message = "Official belt examinations recorded by your Dojo Master will appear here.",
                                icon = Icons.Default.MilitaryTech,
                            )
                        }
                    } else {
                        item {
                            BeltProgressionTimeline(
                                beltCatalog = data.beltCatalog,
                                currentBeltRankId = data.currentBeltRank?.id,
                                history = data.history,
                                onSelectRecord = { record ->
                                    viewModel.onEvent(StudentGradingsEvent.SelectRecord(record))
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    state.selectedRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(StudentGradingsEvent.SelectRecord(null)) },
            title = { Text(record.toBeltName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Style: ${record.karateStyleName}")
                    record.fromBeltName?.let { Text("Previous Belt: $it") }
                    Text("Date: ${KomsDateFormatter.formatIsoDate(record.gradingDate)}")
                    Text("Dojo: ${record.dojoName}")
                    Text("Outcome: ${if (record.passed) "Passed" else "Not Passed"}")
                    if (!record.remarks.isNullOrBlank()) {
                        Text("Remarks: ${record.remarks}")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.onEvent(StudentGradingsEvent.SelectRecord(null)) }) {
                    Text("Close")
                }
            },
        )
    }
}
