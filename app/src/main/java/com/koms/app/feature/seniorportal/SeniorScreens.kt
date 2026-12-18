package com.koms.app.feature.seniorportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterFeeAssessment
import com.koms.app.ui.components.AttendanceSessionCard
import com.koms.app.ui.components.CameraQrScannerView
import com.koms.app.ui.components.FeeAssessmentCard
import com.koms.app.ui.components.JudgeScoreCard
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.components.PendingApplicationCard
import com.koms.app.ui.components.ReportSummaryCard
import com.koms.app.ui.components.StudentDirectoryItem
import com.koms.app.ui.components.TournamentCard

@Composable
private fun SeniorFeedbackHost(
    uiState: SeniorOperationsUiState,
    snackbarHostState: SnackbarHostState,
    onClear: () -> Unit,
) {
    LaunchedEffect(uiState.actionMessage, uiState.errorMessage) {
        val msg = uiState.actionMessage ?: uiState.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClear()
        }
    }
}

// --- 1. APPLICATIONS (APPLICATION_VIEW / STUDENT_APPROVE) ---

@Composable
fun SeniorApplicationsScreen(
    dojoId: String,
    canApprove: Boolean,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedApp by remember { mutableStateOf<MasterApplication?>(null) }
    var correctionApp by remember { mutableStateOf<MasterApplication?>(null) }
    var correctionNotes by remember { mutableStateOf("") }
    var rejectApp by remember { mutableStateOf<MasterApplication?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    LaunchedEffect(dojoId) { viewModel.loadApplications(dojoId, "PENDING") }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Applications",
                subtitle = if (canApprove) "STUDENT_APPROVE active" else "Read-only queue",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("PENDING", "NEEDS_CORRECTION", "APPROVED", "REJECTED").forEach { st ->
                    FilterChip(
                        selected = uiState.selectedAppStatus == st,
                        onClick = { viewModel.loadApplications(dojoId, st) },
                        label = { Text(st.replace('_', ' '), maxLines = 1) },
                    )
                }
            }
            when (val res = uiState.applications) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading applications...")
                is AsyncResource.Error -> KomsErrorState(
                    message = res.message,
                    onRetry = {
                        if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadApplications(dojoId)
                    },
                )
                is AsyncResource.Success -> {
                    if (res.data.items.isEmpty()) {
                        KomsEmptyState(
                            title = "No Applications",
                            message = "No ${uiState.selectedAppStatus ?: ""} applications found for this dojo.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(res.data.items, key = { it.id }) { app ->
                                PendingApplicationCard(
                                    application = app,
                                    onClick = { selectedApp = app },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedApp?.let { app ->
        AlertDialog(
            onDismissRequest = { selectedApp = null },
            title = { Text(app.applicantName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ref: ${app.referenceCode}", style = MaterialTheme.typography.labelLarge)
                    Text("Email: ${app.applicantEmail}")
                    Text("Phone: ${app.applicantPhone}")
                    Text("Status: ${app.status}")
                    app.reviewNotes?.let { Text("Review Notes: $it") }
                    if (canApprove && (app.status == "PENDING" || app.status == "NEEDS_CORRECTION")) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KomsPrimaryButton(
                                text = "Approve",
                                onClick = {
                                    viewModel.approveApplication(dojoId, app.id, "Approved by Senior Instructor")
                                    selectedApp = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                            KomsSecondaryButton(
                                text = "Correction",
                                onClick = {
                                    correctionApp = app
                                    correctionNotes = ""
                                    selectedApp = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        TextButton(
                            onClick = {
                                rejectApp = app
                                rejectReason = ""
                                selectedApp = null
                            },
                        ) { Text("Reject Application", color = MaterialTheme.colorScheme.error) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedApp = null }) { Text("Close") }
            },
        )
    }

    correctionApp?.let { app ->
        AlertDialog(
            onDismissRequest = { correctionApp = null },
            title = { Text("Request Correction") },
            text = {
                KomsTextField(
                    value = correctionNotes,
                    onValueChange = { correctionNotes = it },
                    label = "Correction instructions",
                    singleLine = false,
                    minLines = 2,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.requestCorrection(dojoId, app.id, correctionNotes)
                        correctionApp = null
                    },
                ) { Text("Send Request") }
            },
            dismissButton = {
                TextButton(onClick = { correctionApp = null }) { Text("Cancel") }
            },
        )
    }

    rejectApp?.let { app ->
        AlertDialog(
            onDismissRequest = { rejectApp = null },
            title = { Text("Reject Application") },
            text = {
                KomsTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = "Rejection reason",
                    singleLine = false,
                    minLines = 2,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.rejectApplication(dojoId, app.id, rejectReason)
                        rejectApp = null
                    },
                ) { Text("Reject") }
            },
            dismissButton = {
                TextButton(onClick = { rejectApp = null }) { Text("Cancel") }
            },
        )
    }
}

// --- 2. STUDENTS (STUDENT_VIEW - READ ONLY) ---

@Composable
fun SeniorStudentsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(dojoId) { viewModel.loadStudents(dojoId) }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Students",
                subtitle = "Read-only STUDENT_VIEW access",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KomsTextField(
                    value = uiState.studentQuery,
                    onValueChange = viewModel::updateStudentQuery,
                    label = "Search name, ID or email",
                    leadingIcon = Icons.Default.Search,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { viewModel.loadStudents(dojoId) }) {
                    Text("Go")
                }
            }
            when (val res = uiState.students) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading students...")
                is AsyncResource.Error -> KomsErrorState(
                    message = res.message,
                    onRetry = {
                        if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadStudents(dojoId)
                    },
                )
                is AsyncResource.Success -> {
                    if (res.data.items.isEmpty()) {
                        KomsEmptyState(
                            title = "No Students Found",
                            message = "No matching student records exist in this dojo.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(res.data.items, key = { it.membershipId }) { student ->
                                StudentDirectoryItem(
                                    student = student,
                                    onClick = { viewModel.openStudentDetail(dojoId, student.membershipId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.selectedStudentDetail?.let { detail ->
        AlertDialog(
            onDismissRequest = viewModel::clearStudentDetail,
            title = { Text(detail.fullName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Student ID: ${detail.membershipNumber}", fontWeight = FontWeight.Bold)
                    Text("Status: ${detail.status}")
                    Text("Style / Belt: ${detail.karateStyleName ?: "Unassigned"} • ${detail.currentBeltName ?: "Unranked"}")
                    Text("Email: ${detail.email}")
                    detail.phone?.let { Text("Phone: $it") }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Attendance: ${detail.presentAttendanceCount}/${detail.totalAttendanceSessions} (${detail.attendancePercentage}%)",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::clearStudentDetail) { Text("Close") }
            },
        )
    }
}

// --- 3. ATTENDANCE & QR CHECK-IN ---

@Composable
fun SeniorAttendanceScreen(
    dojoId: String,
    canMark: Boolean,
    onNavigateBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreate by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf("2026-12-18") }
    var startTime by remember { mutableStateOf("18:00") }
    var endTime by remember { mutableStateOf("19:30") }

    LaunchedEffect(dojoId) { viewModel.loadAttendanceSessions(dojoId) }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Attendance",
                subtitle = if (canMark) "Marking & QR Check-In enabled" else "View-only attendance",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            if (canMark) {
                FloatingActionButton(onClick = { showCreate = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Create session")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = uiState.sessions) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading sessions...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = {
                    if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadAttendanceSessions(dojoId)
                },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                if (res.data.items.isEmpty()) {
                    KomsEmptyState(
                        title = "No Attendance Sessions",
                        message = if (canMark) "Tap + to create a training session." else "No training sessions recorded yet.",
                        modifier = Modifier.padding(padding),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(res.data.items, key = { it.id }) { session ->
                            AttendanceSessionCard(session = session, onClick = { onOpenSession(session.id) })
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New Attendance Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(value = title, onValueChange = { title = it }, label = "Session Title")
                    KomsTextField(value = dateIso, onValueChange = { dateIso = it }, label = "Date (YYYY-MM-DD)")
                    KomsTextField(value = startTime, onValueChange = { startTime = it }, label = "Start Time (optional)")
                    KomsTextField(value = endTime, onValueChange = { endTime = it }, label = "End Time (optional)")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createAttendanceSession(dojoId, title, dateIso, startTime, endTime)
                        showCreate = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun SeniorAttendanceSessionDetailScreen(
    dojoId: String,
    sessionId: String,
    canMark: Boolean,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showQrScanner by remember { mutableStateOf(false) }

    LaunchedEffect(dojoId, sessionId) { viewModel.loadAttendanceSessionDetail(dojoId, sessionId) }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Session Roster",
                subtitle = if (canMark) "Mark attendance or scan Student QR ID" else "View-only roster",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            if (canMark) {
                FloatingActionButton(onClick = { showQrScanner = true }) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Student QR")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = uiState.sessionDetail) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading roster...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = {
                    if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadAttendanceSessionDetail(dojoId, sessionId)
                },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                val detail = res.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(detail.sessionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${detail.sessionDate} • ${detail.roster.size} active students",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                    uiState.lastQrOutcome?.let { qr ->
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Verified QR Check-In: ${qr.studentName} (${qr.membershipNumber}) → ${qr.status}",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }
                    items(detail.roster, key = { it.membershipId }) { entry ->
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.studentName, fontWeight = FontWeight.SemiBold)
                                        Text(entry.membershipNumber, style = MaterialTheme.typography.bodySmall)
                                    }
                                    MasterStatusBadge(status = entry.status ?: "UNMARKED")
                                }
                                if (canMark) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("PRESENT", "LATE", "ABSENT", "EXCUSED").forEach { st ->
                                            FilterChip(
                                                selected = entry.status == st,
                                                onClick = { viewModel.markSingleAttendance(dojoId, sessionId, entry.membershipId, st) },
                                                label = { Text(st, style = MaterialTheme.typography.labelSmall) },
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
    }

    if (showQrScanner) {
        AlertDialog(
            onDismissRequest = { showQrScanner = false },
            title = { Text("Scan Student Digital QR ID") },
            text = {
                CameraQrScannerView(
                    onQrScanned = { token ->
                        showQrScanner = false
                        viewModel.processQrCheckIn(dojoId, sessionId, token)
                    },
                    isProcessing = uiState.actionInFlight,
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = { showQrScanner = false }) { Text("Close") }
            },
        )
    }
}

// --- 4. MANUAL FEE MANAGEMENT (INR — NO PAYMENT GATEWAY) ---

@Composable
fun SeniorFeesScreen(
    dojoId: String,
    canRecord: Boolean,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var paymentTarget by remember { mutableStateOf<MasterFeeAssessment?>(null) }
    var amountInput by remember { mutableStateOf("") }
    var paymentNotes by remember { mutableStateOf("") }
    var waiveRemaining by remember { mutableStateOf(false) }

    var showCreateAssessment by remember { mutableStateOf(false) }
    var selectedMembershipId by remember { mutableStateOf("") }
    var selectedStudentLabel by remember { mutableStateOf("Select Student") }
    var selectedFeeTypeId by remember { mutableStateOf("") }
    var selectedFeeTypeLabel by remember { mutableStateOf("Select Fee Type") }
    var billingPeriod by remember { mutableStateOf("2026-12") }
    var dueDate by remember { mutableStateOf("2026-12-31") }
    var assessAmount by remember { mutableStateOf("") }

    LaunchedEffect(dojoId) {
        viewModel.loadFees(dojoId)
        if (canRecord) viewModel.loadStudents(dojoId)
    }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Manual Fee Tracking (INR)",
                subtitle = if (canRecord) "Assess & record manual INR fees" else "View-only INR records",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            if (canRecord) {
                FloatingActionButton(onClick = { showCreateAssessment = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Create fee assessment")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = uiState.fees) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading INR fee records...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadFees(dojoId) },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                val overview = res.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        ReportSummaryCard(
                            title = "Dojo Fee Ledger (Manual INR Only)",
                            rows = listOf(
                                "Total Assessed" to "₹${overview.summary.totalAssessedInr}",
                                "Total Collected" to "₹${overview.summary.totalCollectedInr}",
                                "Outstanding" to "₹${overview.summary.totalOutstandingInr}",
                                "Pending Count" to overview.summary.pendingCount.toString(),
                            ),
                        )
                    }
                    if (overview.assessments.items.isEmpty()) {
                        item {
                            KomsEmptyState(
                                title = "No Fee Assessments",
                                message = "No INR fee assessments have been recorded in this dojo.",
                            )
                        }
                    } else {
                        items(overview.assessments.items, key = { it.id }) { item ->
                            FeeAssessmentCard(
                                assessment = item,
                                onRecordPayment = {
                                    if (canRecord) {
                                        paymentTarget = item
                                        amountInput = item.outstandingBalanceInr
                                        paymentNotes = ""
                                        waiveRemaining = false
                                    }
                                },
                                onViewHistory = {},
                            )
                        }
                    }
                }
            }
        }
    }

    paymentTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("Record Manual INR Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.studentName} • Balance ₹${target.outstandingBalanceInr}")
                    KomsTextField(value = amountInput, onValueChange = { amountInput = it }, label = "Amount Received (INR)")
                    KomsTextField(value = paymentNotes, onValueChange = { paymentNotes = it }, label = "Manual Receipt Notes")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = waiveRemaining, onCheckedChange = { waiveRemaining = it })
                        Text("Waive remaining balance")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.recordManualPayment(dojoId, target.id, amountInput, paymentNotes, waiveRemaining)
                        paymentTarget = null
                    },
                ) { Text("Record") }
            },
            dismissButton = {
                TextButton(onClick = { paymentTarget = null }) { Text("Cancel") }
            },
        )
    }

    if (showCreateAssessment) {
        val studentsList = (uiState.students as? AsyncResource.Success)?.data?.items.orEmpty()
        val feeTypes = (uiState.fees as? AsyncResource.Success)?.data?.feeTypes.orEmpty()
        var expandStudent by remember { mutableStateOf(false) }
        var expandType by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateAssessment = false },
            title = { Text("New INR Fee Assessment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { expandStudent = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedStudentLabel)
                    }
                    DropdownMenu(expanded = expandStudent, onDismissRequest = { expandStudent = false }) {
                        studentsList.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.fullName} (${st.membershipNumber})") },
                                onClick = {
                                    selectedMembershipId = st.membershipId
                                    selectedStudentLabel = st.fullName
                                    expandStudent = false
                                },
                            )
                        }
                    }
                    OutlinedButton(onClick = { expandType = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedFeeTypeLabel)
                    }
                    DropdownMenu(expanded = expandType, onDismissRequest = { expandType = false }) {
                        feeTypes.forEach { ft ->
                            DropdownMenuItem(
                                text = { Text("${ft.name} (₹${ft.defaultAmountInr})") },
                                onClick = {
                                    selectedFeeTypeId = ft.id
                                    selectedFeeTypeLabel = ft.name
                                    assessAmount = ft.defaultAmountInr
                                    expandType = false
                                },
                            )
                        }
                    }
                    KomsTextField(value = billingPeriod, onValueChange = { billingPeriod = it }, label = "Billing Period (e.g. 2026-12)")
                    KomsTextField(value = dueDate, onValueChange = { dueDate = it }, label = "Due Date (YYYY-MM-DD)")
                    KomsTextField(value = assessAmount, onValueChange = { assessAmount = it }, label = "Amount Due (INR)")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFeeAssessment(dojoId, selectedMembershipId, selectedFeeTypeId, billingPeriod, dueDate, assessAmount)
                        showCreateAssessment = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateAssessment = false }) { Text("Cancel") }
            },
        )
    }
}

// --- 5. BELT & GRADING (GRADING_VIEW / GRADING_RECORD) ---

@Composable
fun SeniorGradingsScreen(
    dojoId: String,
    canRecord: Boolean,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showRecord by remember { mutableStateOf(false) }
    var selectedMembershipId by remember { mutableStateOf("") }
    var selectedStudentName by remember { mutableStateOf("Select Student") }
    var selectedBeltId by remember { mutableStateOf("") }
    var selectedBeltName by remember { mutableStateOf("Select Target Belt") }
    var gradingDate by remember { mutableStateOf("2026-12-18") }
    var passed by remember { mutableStateOf(true) }
    var remarks by remember { mutableStateOf("") }

    LaunchedEffect(dojoId) {
        viewModel.loadGradings(dojoId)
        if (canRecord) viewModel.loadStudents(dojoId)
    }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Belt & Grading",
                subtitle = if (canRecord) "GRADING_RECORD active" else "Read-only history",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            if (canRecord) {
                FloatingActionButton(onClick = { showRecord = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Record grading")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = uiState.gradings) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading grading records...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadGradings(dojoId) },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                if (res.data.history.isEmpty()) {
                    KomsEmptyState("No Grading History", "No dojo belt promotions have been recorded.", Modifier.padding(padding))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(res.data.history, key = { it.id }) { g ->
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(g.studentName, fontWeight = FontWeight.SemiBold)
                                        Text("${g.fromBeltName ?: "Unranked"} → ${g.toBeltName}", style = MaterialTheme.typography.bodyMedium)
                                        Text("${g.gradingDate} • ${g.karateStyleName}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    MasterStatusBadge(status = if (g.passed) "PASSED" else "FAILED")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRecord) {
        val students = (uiState.students as? AsyncResource.Success)?.data?.items.orEmpty()
        val belts = (uiState.gradings as? AsyncResource.Success)?.data?.beltCatalog.orEmpty()
        var expandStudent by remember { mutableStateOf(false) }
        var expandBelt by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showRecord = false },
            title = { Text("Record Belt Grading") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { expandStudent = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedStudentName) }
                    DropdownMenu(expanded = expandStudent, onDismissRequest = { expandStudent = false }) {
                        students.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.fullName} (${st.membershipNumber})") },
                                onClick = { selectedMembershipId = st.membershipId; selectedStudentName = st.fullName; expandStudent = false },
                            )
                        }
                    }
                    OutlinedButton(onClick = { expandBelt = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedBeltName) }
                    DropdownMenu(expanded = expandBelt, onDismissRequest = { expandBelt = false }) {
                        belts.forEach { b ->
                            DropdownMenuItem(
                                text = { Text("${b.name} (${b.karateStyleName})") },
                                onClick = { selectedBeltId = b.id; selectedBeltName = b.name; expandBelt = false },
                            )
                        }
                    }
                    KomsTextField(value = gradingDate, onValueChange = { gradingDate = it }, label = "Grading Date (YYYY-MM-DD)")
                    KomsTextField(value = remarks, onValueChange = { remarks = it }, label = "Examiner Remarks")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = passed, onCheckedChange = { passed = it })
                        Text("Passed examination & promote belt")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.recordGrading(dojoId, selectedMembershipId, selectedBeltId, gradingDate, passed, remarks.takeIf { it.isNotBlank() })
                        showRecord = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRecord = false }) { Text("Cancel") } },
        )
    }
}

// --- 6. EVENTS (EVENT_MANAGE) ---

@Composable
fun SeniorEventsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreate by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf("SEMINAR") }
    var location by remember { mutableStateOf("") }
    var startsAt by remember { mutableStateOf("2026-12-26T09:00:00Z") }
    var endsAt by remember { mutableStateOf("2026-12-26T17:00:00Z") }
    var isPublic by remember { mutableStateOf(true) }

    LaunchedEffect(dojoId) { viewModel.loadEvents(dojoId) }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = { KomsTopBar(title = "Dojo Events", subtitle = "EVENT_MANAGE scheduling & participants", onNavigateBack = onNavigateBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) {
                Icon(Icons.Default.Add, contentDescription = "Create dojo event")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = uiState.events) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading events...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadEvents(dojoId) },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                if (res.data.isEmpty()) {
                    KomsEmptyState("No Events", "Tap + to create a dojo event.", Modifier.padding(padding))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(res.data, key = { it.id }) { ev ->
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(ev.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        MasterStatusBadge(status = ev.eventType)
                                    }
                                    ev.location?.let { Text("Venue: $it", style = MaterialTheme.typography.bodySmall) }
                                    Text("Registrations: ${ev.registrationCount} • ${if (ev.isPublic) "Public" else "Dojo-only"}", style = MaterialTheme.typography.labelLarge)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        KomsSecondaryButton(
                                            text = "Participants (${ev.registrationCount})",
                                            onClick = { viewModel.loadEventRegistrations(dojoId, ev.id, ev.title) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedButton(
                                            onClick = { viewModel.toggleEventVisibility(dojoId, ev.id, !ev.isPublic) },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(if (ev.isPublic) "Make Internal" else "Publish Public")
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

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Dojo Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(value = title, onValueChange = { title = it }, label = "Event Title")
                    KomsTextField(value = eventType, onValueChange = { eventType = it }, label = "Type (SEMINAR/WORKSHOP/CAMP/OTHER)")
                    KomsTextField(value = location, onValueChange = { location = it }, label = "Venue / Location")
                    KomsTextField(value = startsAt, onValueChange = { startsAt = it }, label = "Starts At (ISO UTC)")
                    KomsTextField(value = endsAt, onValueChange = { endsAt = it }, label = "Ends At (ISO UTC)")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                        Text("Visible on Public Portal", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createEvent(dojoId, title, eventType, location, startsAt, endsAt, isPublic)
                        title = ""
                        showCreate = false
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
        )
    }

    uiState.selectedEventTitle?.let { evTitle ->
        AlertDialog(
            onDismissRequest = viewModel::clearEventRegistrations,
            title = { Text("Participants • $evTitle") },
            text = {
                if (uiState.eventRegistrations.isEmpty()) {
                    Text("No students registered for this event yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiState.eventRegistrations.forEach { reg ->
                            Text("• ${reg.studentName} (${reg.membershipNumber}) — ${reg.status}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::clearEventRegistrations) { Text("Close") }
            },
        )
    }
}

// --- 7. TOURNAMENTS & 5-JUDGE SCORING (TOURNAMENT_SCORE + Explicit JudgeAssignment) ---

@Composable
fun SeniorTournamentsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    onOpenTournament: (String) -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(dojoId) { viewModel.loadTournaments(dojoId) }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = { KomsTopBar(title = "Tournament Scoring", subtitle = "5-Judge slot enforcement", onNavigateBack = onNavigateBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = uiState.tournaments) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading tournaments...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadTournaments(dojoId) },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                if (res.data.isEmpty()) {
                    KomsEmptyState("No Tournaments", "No tournaments hosted by your dojo.", Modifier.padding(padding))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(res.data, key = { it.id }) { t ->
                            TournamentCard(tournament = t, onClick = { onOpenTournament(t.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SeniorTournamentDetailScreen(
    dojoId: String,
    tournamentId: String,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var scoreTarget by remember { mutableStateOf<Pair<String, String>?>(null) } // categoryId to participantId
    var scoreTargetLabel by remember { mutableStateOf("") }
    var rawScoreInput by remember { mutableStateOf("8.5") }

    LaunchedEffect(dojoId, tournamentId) { viewModel.loadTournamentDetail(dojoId, tournamentId) }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = { KomsTopBar(title = "5-Judge Panel Scoring", subtitle = "Drops highest & lowest of 5 scores", onNavigateBack = onNavigateBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = uiState.tournamentDetail) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading division panel...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadTournamentDetail(dojoId, tournamentId) },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                val detail = res.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(detail.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${detail.tournamentDate} • ${detail.venue ?: "Dojo Arena"}", style = MaterialTheme.typography.bodySmall)
                    }
                    items(detail.categories, key = { it.id }) { cat ->
                        val isAssignedJudge = cat.judges.any { it.isCurrentUser }
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "${cat.divisionName} (${cat.categoryType}${cat.kobudoEquipment?.let { " • $it" } ?: ""})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (isAssignedJudge) "You are an assigned Judge in this division" else "Read-only: You are not assigned a judge slot here",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isAssignedJudge) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
                                cat.judges.forEach { slot -> JudgeScoreCard(slot = slot) }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                cat.participants.forEach { part ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${part.studentName} (${part.membershipNumber})", fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = part.result?.let {
                                                    "Final: ${it.finalScore} (Dropped L:${it.droppedLowestScore} / H:${it.droppedHighestScore})"
                                                } ?: "${part.scoresCount}/5 judge scores recorded",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                        if (isAssignedJudge) {
                                            OutlinedButton(
                                                onClick = {
                                                    scoreTarget = cat.id to part.participantId
                                                    scoreTargetLabel = part.studentName
                                                    rawScoreInput = "8.5"
                                                },
                                            ) { Text("Score") }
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

    scoreTarget?.let { (catId, partId) ->
        AlertDialog(
            onDismissRequest = { scoreTarget = null },
            title = { Text("Submit Judge Score") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Competitor: $scoreTargetLabel")
                    KomsTextField(
                        value = rawScoreInput,
                        onValueChange = { rawScoreInput = it },
                        label = "Score (1.0 - 10.0)",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.submitJudgeScore(dojoId, tournamentId, catId, partId, rawScoreInput)
                        scoreTarget = null
                    },
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { scoreTarget = null }) { Text("Cancel") } },
        )
    }
}

// --- 8. ANNOUNCEMENTS & 9. READ-ONLY SETTINGS ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeniorAnnouncementsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreate by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(false) }
    var targetRole by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dojoId) { viewModel.loadAnnouncements(dojoId) }
    SeniorFeedbackHost(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = { KomsTopBar(title = "Dojo Announcements", subtitle = "ANNOUNCEMENT_PUBLISH", onNavigateBack = onNavigateBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) {
                Icon(Icons.Default.Add, contentDescription = "Publish announcement")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = uiState.announcements) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading announcements...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadAnnouncements(dojoId) },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                if (res.data.isEmpty()) {
                    KomsEmptyState("No Announcements", "Tap + to publish a dojo announcement.", Modifier.padding(padding))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(res.data, key = { it.id }) { ann ->
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(ann.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        MasterStatusBadge(status = ann.targetRole ?: if (ann.isPublic) "PUBLIC" else "DOJO")
                                    }
                                    Text(ann.body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Publish Dojo Announcement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(value = title, onValueChange = { title = it }, label = "Title")
                    KomsTextField(value = body, onValueChange = { body = it }, label = "Message Body", singleLine = false, minLines = 3)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(null to "All Dojo", "STUDENT" to "Students", "SENIOR" to "Seniors").forEach { (roleVal, label) ->
                            FilterChip(
                                selected = targetRole == roleVal,
                                onClick = { targetRole = roleVal },
                                label = { Text(label) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                        Text("Visible on Public Portal", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.publishAnnouncement(dojoId, title, body, isPublic, targetRole)
                        title = ""
                        body = ""
                        showCreate = false
                    },
                ) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun SeniorSettingsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(dojoId) { viewModel.loadSettings(dojoId) }

    Scaffold(
        topBar = { KomsTopBar(title = "Dojo Settings", subtitle = "Read-only DOJO_SETTINGS_VIEW", onNavigateBack = onNavigateBack) },
    ) { padding ->
        when (val res = uiState.settings) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading dojo settings...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                message = res.message,
                onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadSettings(dojoId) },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                val s = res.data
                Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                    ReportSummaryCard(
                        title = "${s.name} (${s.code})",
                        rows = listOf(
                            "Address" to (s.address ?: "Not configured"),
                            "City / State" to listOfNotNull(s.city, s.state, s.country).joinToString(", "),
                            "Timezone" to s.timezone,
                            "Currency" to s.currencyCode,
                            "Grace Window" to "${s.attendanceGraceMinutes} minutes",
                            "Public Registration" to if (s.allowPublicRegistration) "Enabled" else "Closed",
                        ),
                    )
                }
            }
        }
    }
}
