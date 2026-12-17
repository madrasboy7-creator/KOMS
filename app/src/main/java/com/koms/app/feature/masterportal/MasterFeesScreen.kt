package com.koms.app.feature.masterportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.MasterFeeAssessment
import com.koms.app.ui.components.FeeAssessmentCard
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MasterFeesScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterFeesViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadFees(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    MasterFeesContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onRefresh = { viewModel.loadFees(dojoId) },
        onCreateAssessment = { memId, feeTypeId, period, dueDate, amount, notes ->
            viewModel.createAssessment(dojoId, memId, feeTypeId, period, dueDate, amount, notes)
        },
        onRecordPayment = { assessmentId, amount, notes, waive ->
            viewModel.recordPayment(dojoId, assessmentId, amount, notes, waive)
        },
        onOpenHistory = { assessmentId -> viewModel.loadHistory(dojoId, assessmentId) },
    )
}

@Composable
fun MasterFeesContent(
    state: MasterFeesUiState,
    onNavigateBack: () -> Unit,
    onRefresh: () -> Unit,
    onCreateAssessment: (String, String, String, String, String, String?) -> Unit,
    onRecordPayment: (String, String, String?, Boolean) -> Unit,
    onOpenHistory: (String) -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<MasterFeeAssessment?>(null) }
    var historyTarget by remember { mutableStateOf<MasterFeeAssessment?>(null) }

    var selectedStudentId by remember { mutableStateOf("") }
    var selectedFeeTypeId by remember { mutableStateOf("") }
    var billingPeriod by remember { mutableStateOf(SimpleDateFormat("yyyy-MM", Locale.US).format(Date())) }
    var dueDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var amountDueInr by remember { mutableStateOf("") }
    var assessNotes by remember { mutableStateOf("") }

    var receivedInr by remember { mutableStateOf("") }
    var paymentNotes by remember { mutableStateOf("") }
    var waiveRemaining by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Manual Fee Management",
                subtitle = "INR (₹) ledger • No payment gateway",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Create fee assessment")
            }
        },
    ) { padding ->
        when (val resource = state.overviewResource) {
            is AsyncResource.Loading, is AsyncResource.Idle ->
                KomsLoadingState("Loading fee ledger...", modifier = Modifier.padding(padding))
            is AsyncResource.Error ->
                KomsErrorState(resource.message, onRetry = onRefresh, modifier = Modifier.padding(padding))
            is AsyncResource.Success -> {
                val overview = resource.data
                val summary = overview.summary
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Dojo INR Fee Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Total Assessed: ₹${summary.totalAssessedInr}")
                                Text("Collected: ₹${summary.totalCollectedInr}", color = KomsSuccess, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Outstanding Balance: ₹${summary.totalOutstandingInr} (${summary.pendingCount} pending)",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Offline/manual records only — no online payment gateway.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    state.actionMessage?.let { msg ->
                        item {
                            Surface(color = KomsSuccessContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(msg, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                    state.actionError?.let { err ->
                        item {
                            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }

                    if (overview.assessments.items.isEmpty()) {
                        item {
                            KomsEmptyState(
                                title = "No fee assessments",
                                message = "Tap + to create a manual INR fee assessment for a student.",
                                icon = Icons.Default.CurrencyRupee,
                            )
                        }
                    } else {
                        items(overview.assessments.items, key = { it.id }) { assessment ->
                            FeeAssessmentCard(
                                assessment = assessment,
                                onRecordPayment = {
                                    receivedInr = assessment.outstandingBalanceInr
                                    paymentNotes = ""
                                    waiveRemaining = false
                                    paymentTarget = assessment
                                },
                                onViewHistory = {
                                    historyTarget = assessment
                                    onOpenHistory(assessment.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var studentMenu by remember { mutableStateOf(false) }
        var typeMenu by remember { mutableStateOf(false) }
        val chosenStudent = state.students.firstOrNull { it.membershipId == selectedStudentId }
        val chosenType = state.feeTypes.firstOrNull { it.id == selectedFeeTypeId }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create INR Fee Assessment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsSecondaryButton(
                        text = chosenStudent?.let { "${it.fullName} (${it.membershipNumber})" } ?: "Select Student *",
                        onClick = { studentMenu = true },
                    )
                    DropdownMenu(expanded = studentMenu, onDismissRequest = { studentMenu = false }) {
                        state.students.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.fullName} (${st.membershipNumber})") },
                                onClick = {
                                    selectedStudentId = st.membershipId
                                    studentMenu = false
                                },
                            )
                        }
                    }

                    KomsSecondaryButton(
                        text = chosenType?.let { "${it.name} (₹${it.defaultAmountInr})" } ?: "Select Fee Type *",
                        onClick = { typeMenu = true },
                    )
                    DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                        state.feeTypes.forEach { ft ->
                            DropdownMenuItem(
                                text = { Text("${ft.name} (₹${ft.defaultAmountInr})") },
                                onClick = {
                                    selectedFeeTypeId = ft.id
                                    if (amountDueInr.isBlank()) amountDueInr = ft.defaultAmountInr
                                    typeMenu = false
                                },
                            )
                        }
                    }

                    KomsTextField(billingPeriod, { billingPeriod = it }, "Billing Period * (e.g. 2026-12)")
                    KomsTextField(dueDate, { dueDate = it }, "Due Date * (YYYY-MM-DD)")
                    KomsTextField(amountDueInr, { amountDueInr = it }, "Amount Due (INR ₹) *")
                    KomsTextField(assessNotes, { assessNotes = it }, "Notes")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        onCreateAssessment(selectedStudentId, selectedFeeTypeId, billingPeriod, dueDate, amountDueInr, assessNotes)
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    paymentTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("Record Manual INR Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.studentName} • Outstanding: ₹${target.outstandingBalanceInr}")
                    KomsTextField(receivedInr, { receivedInr = it }, "Amount Received (INR ₹) *")
                    KomsTextField(paymentNotes, { paymentNotes = it }, "Receipt / Cash / Reference Note")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = waiveRemaining, onCheckedChange = { waiveRemaining = it })
                        Text("Waive remaining balance")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        paymentTarget = null
                        onRecordPayment(id, receivedInr, paymentNotes, waiveRemaining)
                    },
                ) { Text("Record") }
            },
            dismissButton = {
                TextButton(onClick = { paymentTarget = null }) { Text("Cancel") }
            },
        )
    }

    historyTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("Audit Trail: ${target.studentName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.selectedHistory.isEmpty()) {
                        Text("No status/payment audit entries loaded yet.")
                    } else {
                        state.selectedHistory.forEach { entry ->
                            Text(
                                "${entry.recordedAtIso.take(10)}: ${entry.previousStatus ?: "-"} -> ${entry.newStatus} (+₹${entry.deltaReceivedInr}, Total ₹${entry.newAmountReceivedInr})",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyTarget = null }) { Text("Close") }
            },
        )
    }
}
