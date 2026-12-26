package com.koms.app.feature.studentportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.FeeHistoryItem
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsStudentBottomNavigation
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.components.StudentBottomTab
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer

@Composable
fun StudentFeesScreen(
    onNavigateBack: () -> Unit,
    onTabSelected: (StudentBottomTab) -> Unit = {},
    viewModel: StudentFeesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = androidx.compose.runtime.remember { SnackbarHostState() }

    LaunchedEffect(state.exportError) {
        state.exportError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearExportError()
        }
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Fees & Payment Receipts",
                subtitle = "INR Status & Printable Receipts",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(StudentFeesEvent.Refresh) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh fees")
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(message = "Loading fee status...", modifier = Modifier.padding(innerPadding))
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
                val fees = payload.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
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
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Read-only INR ledger maintained manually by your Dojo Master. Online payment gateways are not used.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Fee Summary (${fees.summary.currencyCode})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Assessed", style = MaterialTheme.typography.bodyMedium)
                                    Text("₹${fees.summary.totalAssessedInr}", fontWeight = FontWeight.Bold)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total Paid", style = MaterialTheme.typography.bodyMedium)
                                    Text("₹${fees.summary.totalPaidInr}", fontWeight = FontWeight.Bold, color = KomsSuccess)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Outstanding Due", style = MaterialTheme.typography.bodyMedium)
                                    Text("₹${fees.summary.totalOutstandingInr}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                }
                                Text(
                                    text = "Pending Items: ${fees.summary.pendingCount}${fees.summary.latestPaymentDateIso?.let { " • Last Paid ${KomsDateFormatter.formatIsoTimestamp(it)}" } ?: ""}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    item {
                        Text("Fee Assessments (${fees.assessments.items.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    if (fees.assessments.items.isEmpty()) {
                        item {
                            KomsEmptyState(
                                title = "No Fee Records",
                                message = "Dojo fee assessments recorded by your Master will appear here.",
                                icon = Icons.Default.CurrencyRupee,
                            )
                        }
                    } else {
                        items(fees.assessments.items, key = { it.id }) { assessment ->
                            FeeHistoryItem(
                                fee = assessment,
                                onClick = { viewModel.onEvent(StudentFeesEvent.SelectFee(assessment)) },
                            )
                        }
                    }

                    item {
                        Text("Official Payment Receipts (${state.receipts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    if (state.receipts.isEmpty()) {
                        item {
                            Text(
                                "Payment receipts appear here once manual fee collections are recorded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(state.receipts, key = { it.historyId }) { rcpt ->
                            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rcpt.receiptNumber, fontWeight = FontWeight.Bold)
                                            Text("${rcpt.feeTypeName} • ${rcpt.billingPeriod}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                                            Text("₹${rcpt.amountPaidInr}", fontWeight = FontWeight.Bold, color = KomsSuccess)
                                            MasterStatusBadge(rcpt.status)
                                        }
                                    }
                                    Text(
                                        "${rcpt.paymentMethod ?: "MANUAL"} • ${rcpt.paymentDate ?: KomsDateFormatter.formatIsoTimestamp(rcpt.issuedAtIso)} • By ${rcpt.issuedByName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = { viewModel.downloadReceiptPdf(context, rcpt) },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Download Official Receipt PDF")
                                    }
                                }
                            }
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Period: ${fee.billingPeriod}")
                    Text("Assessed: ₹${fee.amountDueInr}")
                    Text("Received: ₹${fee.amountReceivedInr}", color = KomsSuccess, fontWeight = FontWeight.Bold)
                    Text("Balance: ₹${fee.outstandingBalanceInr}")
                    Text("Due Date: ${fee.dueDate} • Status: ${fee.status}")
                    fee.notes?.let { Text("Notes: $it") }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.onEvent(StudentFeesEvent.SelectFee(null)) }) { Text("Close") }
            },
        )
    }
}
