package com.koms.app.feature.masterportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.MasterFeeAssessment
import com.koms.app.ui.components.FeeAssessmentCard
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatCard
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.components.ReportSummaryCard
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasterFeesScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterFeesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateAssessmentDialog by remember { mutableStateOf(false) }
    var showCreateFeeTypeDialog by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<MasterFeeAssessment?>(null) }

    LaunchedEffect(dojoId) { viewModel.loadFeesWorkspace(dojoId) }
    LaunchedEffect(selectedTab) {
        if (selectedTab == 3 && state.monthlyReportResource is AsyncResource.Idle) {
            viewModel.loadMonthlyReport(dojoId)
        }
    }

    LaunchedEffect(state.actionMessage, state.actionError) {
        state.actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
        state.actionError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Fees & Manual Receipts",
                subtitle = "INR Fee Tracking • Zero Payment Gateway",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            when (selectedTab) {
                0 -> FloatingActionButton(onClick = { showCreateAssessmentDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Assess student fee")
                }
                2 -> FloatingActionButton(onClick = { showCreateFeeTypeDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Configure fee type")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Dues") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Payments") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Fee Config") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Report") })
            }

            when (selectedTab) {
                0 -> {
                    when (val res = state.assessmentsResource) {
                        is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading INR fee ledger...")
                        is AsyncResource.Error -> KomsErrorState(res.message, onRetry = { viewModel.loadFeesWorkspace(dojoId) })
                        is AsyncResource.Success -> {
                            val overview = res.data
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        MasterStatCard("Expected", "₹${overview.summary.totalExpectedInr}", Icons.Default.CurrencyRupee, Modifier.weight(1f))
                                        MasterStatCard("Collected", "₹${overview.summary.totalCollectedInr}", Icons.Default.CurrencyRupee, Modifier.weight(1f), KomsSuccess)
                                        MasterStatCard("Pending", "₹${overview.summary.totalOutstandingInr}", Icons.Default.CurrencyRupee, Modifier.weight(1f))
                                    }
                                }
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        MasterStatCard("Partial (${overview.summary.partialCount})", "₹${overview.summary.partialCollectedInr}", Icons.AutoMirrored.Filled.ReceiptLong, Modifier.weight(1f))
                                        MasterStatCard("Waived (${overview.summary.waivedCount})", "₹${overview.summary.waivedAmountInr}", Icons.AutoMirrored.Filled.ReceiptLong, Modifier.weight(1f))
                                        MasterStatCard("This Month", "₹${overview.summary.monthlyCollectionInr}", Icons.Default.CurrencyRupee, Modifier.weight(1f), KomsSuccess)
                                    }
                                }
                                item {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(null to "All", "PENDING" to "Pending", "PARTIAL" to "Partial", "PAID" to "Paid", "WAIVED" to "Waived")
                                            .forEach { (code, label) ->
                                                FilterChip(
                                                    selected = state.statusFilter == code,
                                                    onClick = { viewModel.updateStatusFilter(dojoId, code) },
                                                    label = { Text(label) },
                                                )
                                            }
                                    }
                                }
                                if (overview.assessments.items.isEmpty()) {
                                    item {
                                        KomsEmptyState(
                                            title = "No matching fee records",
                                            message = "Tap + to assign an INR fee due to any dojo student.",
                                            icon = Icons.Default.CurrencyRupee,
                                        )
                                    }
                                } else {
                                    items(overview.assessments.items, key = { it.id }) { assessment ->
                                        FeeAssessmentCard(
                                            assessment = assessment,
                                            onRecordPayment = { paymentTarget = assessment },
                                            onViewHistory = { viewModel.loadAssessmentHistory(dojoId, assessment.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (state.paymentHistory.isEmpty()) {
                        KomsEmptyState(
                            title = "No Payments Recorded",
                            message = "Permanent INR payment entries and printable receipts appear here once collected.",
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.paymentHistory, key = { it.id }) { pay ->
                                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${pay.studentName} (${pay.membershipNumber})", fontWeight = FontWeight.Bold)
                                                Text("${pay.feeTypeName} • ${pay.billingPeriod}", style = MaterialTheme.typography.bodySmall)
                                            }
                                            Text(
                                                if (pay.isWaiver) "WAIVED" else "₹${pay.amountPaidInr}",
                                                fontWeight = FontWeight.Bold,
                                                color = KomsSuccess,
                                            )
                                        }
                                        Text(
                                            "Receipt: ${pay.receiptNumber ?: "—"} • ${pay.paymentMethod} • ${pay.paymentDate}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text("Recorded by ${pay.recordedByName}", style = MaterialTheme.typography.labelSmall)
                                        pay.receiptId?.let { rcptId ->
                                            OutlinedButton(
                                                onClick = { viewModel.openReceiptDetail(dojoId, rcptId) },
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("View / Download Receipt PDF")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (state.feeTypes.isEmpty()) {
                        KomsEmptyState(
                            title = "No Fee Categories Configured",
                            message = "Tap + to configure Admission, Monthly Training, Grading, or Tournament INR fees.",
                            icon = Icons.Default.CurrencyRupee,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.feeTypes, key = { it.id }) { ft ->
                                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("${ft.name} (${ft.code})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${ft.feeCategory.replace('_', ' ')} • ${ft.billingCycle} • ₹${ft.defaultAmountInr}",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            ft.description?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                                        }
                                        Switch(
                                            checked = ft.isActive,
                                            onCheckedChange = { viewModel.toggleFeeTypeActive(dojoId, ft) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                var monthFilter by remember(state.reportMonthFilter) { mutableStateOf(state.reportMonthFilter) }
                                KomsTextField(monthFilter, { monthFilter = it }, "Month Filter (YYYY-MM)", modifier = Modifier.weight(1f))
                                OutlinedButton(
                                    onClick = {
                                        viewModel.updateReportMonthFilter(monthFilter)
                                        viewModel.loadMonthlyReport(dojoId)
                                    },
                                ) { Text("Refresh") }
                            }
                        }
                        when (val repRes = state.monthlyReportResource) {
                            is AsyncResource.Loading, is AsyncResource.Idle -> item { KomsLoadingState("Loading monthly fee summary...") }
                            is AsyncResource.Error -> item { KomsErrorState(repRes.message, onRetry = { viewModel.loadMonthlyReport(dojoId) }) }
                            is AsyncResource.Success -> {
                                val rep = repRes.data
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        KomsPrimaryButton("Export PDF", { viewModel.exportMonthlyReportPdf(context, rep) }, Modifier.weight(1f))
                                        KomsSecondaryButton("Export CSV", { viewModel.exportMonthlyReportCsv(context, rep) }, Modifier.weight(1f))
                                    }
                                }
                                item {
                                    ReportSummaryCard(
                                        title = "Collection Summary (INR)",
                                        rows = listOf(
                                            "Expected Fees" to "₹${rep.totalExpectedInr}",
                                            "Collected Fees" to "₹${rep.totalCollectedInr}",
                                            "Pending Balance" to "₹${rep.totalOutstandingInr}",
                                            "Paid / Partial / Pending / Waived" to "${rep.paidCount} / ${rep.partialCount} / ${rep.pendingCount} / ${rep.waivedCount}",
                                            "Total Payment Entries" to rep.paymentCount.toString(),
                                        ),
                                    )
                                }
                                if (rep.methodBreakdown.isNotEmpty()) {
                                    item {
                                        ReportSummaryCard(
                                            title = "Payment Methods",
                                            rows = rep.methodBreakdown.map { (m, amt) -> m to "₹$amt" },
                                        )
                                    }
                                }
                                if (rep.monthlyCollections.isNotEmpty()) {
                                    item {
                                        ReportSummaryCard(
                                            title = "Monthly Collections",
                                            rows = rep.monthlyCollections.map { (m, amt) -> m to "₹$amt" },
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

    paymentTarget?.let { target ->
        var amount by remember(target.id) { mutableStateOf(target.outstandingBalanceInr) }
        var paymentMethod by remember { mutableStateOf("CASH") }
        var paymentDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var referenceNote by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var waive by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("Record Manual INR Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.studentName} • Balance Due: ₹${target.outstandingBalanceInr}", fontWeight = FontWeight.SemiBold)
                    KomsTextField(amount, { amount = it }, "Amount Received (INR) *")
                    Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH" to "Cash", "BANK_TRANSFER" to "Bank Transfer", "OTHER" to "Other").forEach { (code, label) ->
                            FilterChip(selected = paymentMethod == code, onClick = { paymentMethod = code }, label = { Text(label) })
                        }
                    }
                    KomsTextField(paymentDate, { paymentDate = it }, "Payment Date (YYYY-MM-DD)")
                    KomsTextField(referenceNote, { referenceNote = it }, "Reference / Bank Ref (Optional)")
                    KomsTextField(notes, { notes = it }, "Remarks")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = waive, onCheckedChange = { waive = it })
                        Text("Waive remaining balance")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.actionInFlight,
                    onClick = {
                        viewModel.recordManualPayment(
                            dojoId = dojoId,
                            assessmentId = target.id,
                            amountReceivedInr = amount,
                            paymentMethod = paymentMethod,
                            paymentDate = paymentDate,
                            referenceNote = referenceNote,
                            notes = notes,
                            waiveRemaining = waive,
                        )
                        paymentTarget = null
                    },
                ) { Text("Save Payment & Issue Receipt") }
            },
            dismissButton = { TextButton(onClick = { paymentTarget = null }) { Text("Cancel") } },
        )
    }

    state.lastPaymentOutcome?.let { outcome ->
        AlertDialog(
            onDismissRequest = viewModel::dismissLastPaymentOutcome,
            title = { Text("Payment Recorded & Receipt Issued") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Receipt Number: ${outcome.receiptNumber ?: "N/A"}", fontWeight = FontWeight.Bold)
                    Text("Amount Recorded: ₹${outcome.deltaPaidInr} (${outcome.paymentMethod})")
                    Text("Remaining Balance: ₹${outcome.outstandingBalanceInr} • Status: ${outcome.status}")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val rcptId = outcome.receiptId
                        viewModel.dismissLastPaymentOutcome()
                        if (!rcptId.isNullOrBlank()) {
                            viewModel.openReceiptDetail(dojoId, rcptId)
                        }
                    },
                ) { Text("View Receipt PDF") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissLastPaymentOutcome) { Text("Done") }
            },
        )
    }

    state.selectedReceiptDetail?.let { rcpt ->
        AlertDialog(
            onDismissRequest = viewModel::dismissReceiptDetail,
            title = { Text("Receipt ${rcpt.receiptNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Student: ${rcpt.studentName} (${rcpt.membershipNumber})", fontWeight = FontWeight.SemiBold)
                    Text("Fee: ${rcpt.feeTypeName} • ${rcpt.billingPeriod}")
                    Text("Total Assessed: ₹${rcpt.totalAmountInr}")
                    Text("Amount Paid Now: ₹${rcpt.amountPaidInr}", color = KomsSuccess, fontWeight = FontWeight.Bold)
                    Text("Remaining Balance: ₹${rcpt.balanceAfterInr}")
                    Text("Method: ${rcpt.paymentMethod} • Date: ${rcpt.paymentDate}")
                    Text("Issued By: ${rcpt.issuedByName}")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.exportReceiptPdf(context, rcpt)
                        viewModel.dismissReceiptDetail()
                    },
                ) { Text("Download PDF") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissReceiptDetail) { Text("Close") }
            },
        )
    }

    if (showCreateAssessmentDialog) {
        var selectedMembershipId by remember { mutableStateOf("") }
        var selectedStudentLabel by remember { mutableStateOf("Select Student") }
        var selectedFeeTypeId by remember { mutableStateOf("") }
        var selectedTypeLabel by remember { mutableStateOf("Select Fee Category") }
        var billingPeriod by remember { mutableStateOf(LocalDate.now().toString().take(7)) }
        var dueDate by remember { mutableStateOf(LocalDate.now().plusDays(10).toString()) }
        var amountDue by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var expStudent by remember { mutableStateOf(false) }
        var expType by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateAssessmentDialog = false },
            title = { Text("Assess Student INR Fee") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { expStudent = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedStudentLabel) }
                        DropdownMenu(expanded = expStudent, onDismissRequest = { expStudent = false }) {
                            state.students.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text("${st.fullName} (${st.membershipNumber})") },
                                    onClick = { selectedMembershipId = st.membershipId; selectedStudentLabel = st.fullName; expStudent = false },
                                )
                            }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { expType = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedTypeLabel) }
                        DropdownMenu(expanded = expType, onDismissRequest = { expType = false }) {
                            state.feeTypes.filter { it.isActive }.forEach { ft ->
                                DropdownMenuItem(
                                    text = { Text("${ft.name} (₹${ft.defaultAmountInr})") },
                                    onClick = {
                                        selectedFeeTypeId = ft.id
                                        selectedTypeLabel = ft.name
                                        amountDue = ft.defaultAmountInr
                                        expType = false
                                    },
                                )
                            }
                        }
                    }
                    KomsTextField(billingPeriod, { billingPeriod = it }, "Billing Period (YYYY-MM)")
                    KomsTextField(dueDate, { dueDate = it }, "Due Date (YYYY-MM-DD)")
                    KomsTextField(amountDue, { amountDue = it }, "Amount Due (INR)")
                    KomsTextField(notes, { notes = it }, "Remarks (Optional)")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createAssessment(dojoId, selectedMembershipId, selectedFeeTypeId, billingPeriod, dueDate, amountDue, notes)
                        showCreateAssessmentDialog = false
                    },
                ) { Text("Save Assessment") }
            },
            dismissButton = { TextButton(onClick = { showCreateAssessmentDialog = false }) { Text("Cancel") } },
        )
    }

    if (showCreateFeeTypeDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var defaultAmt by remember { mutableStateOf("1000.00") }
        var billingCycle by remember { mutableStateOf("MONTHLY") }
        var feeCategory by remember { mutableStateOf("MONTHLY_TRAINING") }
        var description by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateFeeTypeDialog = false },
            title = { Text("Configure Fee Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(name, { name = it }, "Fee Name * (e.g. Monthly Training Fee)")
                    KomsTextField(code, { code = it }, "Code * (e.g. MONTHLY_FEE)")
                    KomsTextField(defaultAmt, { defaultAmt = it }, "Default INR Amount *")
                    Text("Fee Type", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ADMISSION", "MONTHLY_TRAINING", "ANNUAL", "GRADING", "TOURNAMENT", "OTHER").forEach { cat ->
                            FilterChip(selected = feeCategory == cat, onClick = { feeCategory = cat }, label = { Text(cat.replace('_', ' ')) })
                        }
                    }
                    Text("Billing Cycle", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MONTHLY", "QUARTERLY", "ANNUAL", "ONE_TIME").forEach { cy ->
                            FilterChip(selected = billingCycle == cy, onClick = { billingCycle = cy }, label = { Text(cy) })
                        }
                    }
                    KomsTextField(description, { description = it }, "Description")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFeeType(dojoId, name, code, defaultAmt, billingCycle, feeCategory, description)
                        showCreateFeeTypeDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFeeTypeDialog = false }) { Text("Cancel") } },
        )
    }

    if (state.selectedHistory.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = viewModel::clearHistory,
            title = { Text("Immutable Payment History") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.selectedHistory, key = { it.id }) { h ->
                        Surface(color = KomsSuccessContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${h.previousStatus ?: "NEW"} → ${h.newStatus} • Delta ₹${h.deltaReceivedInr}", fontWeight = FontWeight.Bold)
                                Text("Cumulative Received: ₹${h.newAmountReceivedInr}", style = MaterialTheme.typography.bodySmall)
                                Text(KomsDateFormatter.formatIsoTimestamp(h.recordedAtIso), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::clearHistory) { Text("Close") } },
        )
    }
}
