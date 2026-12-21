package com.koms.app.feature.studentportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.StudentFeeAssessment
import com.koms.app.ui.components.FeeHistoryItem
import com.koms.app.ui.components.FeeSummaryCard
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsStudentBottomNavigation
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.StudentBottomTab

@Composable
fun StudentFeesScreen(
    onNavigateBack: () -> Unit,
    onTabSelected: (StudentBottomTab) -> Unit = {},
    viewModel: StudentFeesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedFeeTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Fee History (INR)",
                subtitle = "Entry & Monthly records • Read-only",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(StudentFeesEvent.Refresh) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh fee history")
                    }
                },
            )
        },
        bottomBar = {
            KomsStudentBottomNavigation(
                selectedTab = StudentBottomTab.FEES,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(
                    message = "Loading INR fee history...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Error -> {
                KomsErrorState(
                    message = resource.message,
                    onRetry = { viewModel.onEvent(StudentFeesEvent.Refresh) },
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (payload.isFromCache) {
                        item {
                            KomsCachedDataBanner(
                                lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                onRefresh = { viewModel.onEvent(StudentFeesEvent.Refresh) },
                            )
                        }
                    }

                    item {
                        FeeSummaryCard(summary = data.summary)
                    }

                    item {
                        PrimaryTabRow(selectedTabIndex = selectedFeeTab) {
                            Tab(selected = selectedFeeTab == 0, onClick = { selectedFeeTab = 0 }, text = { Text("All") })
                            Tab(selected = selectedFeeTab == 1, onClick = { selectedFeeTab = 1 }, text = { Text("Entry Fee") })
                            Tab(selected = selectedFeeTab == 2, onClick = { selectedFeeTab = 2 }, text = { Text("Monthly Fees") })
                        }
                    }

                    val filteredFees = when (selectedFeeTab) {
                        1 -> data.assessments.items.filter(::isEntryFee)
                        2 -> data.assessments.items.filterNot(::isEntryFee)
                        else -> data.assessments.items
                    }

                    if (filteredFees.isEmpty()) {
                        item {
                            KomsEmptyState(
                                title = "No fee assessments recorded",
                                message = "Manual INR fee assessments recorded by your Dojo Master will appear here.",
                                icon = Icons.Default.CurrencyRupee,
                            )
                        }
                    } else {
                        items(filteredFees, key = { it.id }) { fee ->
                            FeeHistoryItem(
                                fee = fee,
                                onClick = { viewModel.onEvent(StudentFeesEvent.SelectFee(fee)) },
                            )
                        }
                    }
                }
            }
        }
    }

    state.selectedFee?.let { fee ->
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(StudentFeesEvent.SelectFee(null)) },
            title = { Text(fee.feeTypeName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Billing Period: ${fee.billingPeriod} (${fee.billingPeriodStart} to ${fee.billingPeriodEnd})")
                    Text("Due Date: ${KomsDateFormatter.formatIsoDate(fee.dueDate)}")
                    Text("Status: ${if (fee.isOverdue && fee.status != "PAID") "OVERDUE" else fee.status}")
                    Text("Assessed Amount: ₹${fee.amountDueInr}")
                    Text("Amount Recorded Paid: ₹${fee.amountReceivedInr}")
                    Text("Outstanding Balance: ₹${fee.outstandingBalanceInr}")
                    Text("Last Updated: ${KomsDateFormatter.formatIsoTimestamp(fee.updatedAtIso)}")
                    fee.notes?.let { Text("Notes: $it") }
                    Text("All fee records reflect manual entries by authorised dojo staff.")
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.onEvent(StudentFeesEvent.SelectFee(null)) }) {
                    Text("Close")
                }
            },
        )
    }
}

private fun isEntryFee(fee: StudentFeeAssessment): Boolean {
    val cycle = fee.billingCycle.uppercase()
    val code = fee.feeTypeCode.uppercase()
    val name = fee.feeTypeName.uppercase()
    return cycle == "ONE_TIME" ||
        code.contains("ENTRY") ||
        code.contains("ADMISSION") ||
        name.contains("ENTRY") ||
        name.contains("ADMISSION")
}
