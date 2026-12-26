package com.koms.app.feature.seniorportal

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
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
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.ui.components.AttendanceSessionCard
import com.koms.app.ui.components.CameraQrScannerView
import com.koms.app.ui.components.FeeAssessmentCard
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
import com.koms.app.ui.components.StudentDirectoryItem
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import java.time.LocalDate

@Composable
private fun SeniorOpsFeedback(
    uiState: SeniorOperationsUiState,
    snackbarHostState: SnackbarHostState,
    onClear: () -> Unit,
) {
    LaunchedEffect(uiState.actionMessage, uiState.errorMessage) {
        uiState.actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClear()
        }
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClear()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeniorStudentsOpsScreen(
    dojoId: String,
    canEdit: Boolean,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingBiodata by remember { mutableStateOf(false) }

    LaunchedEffect(dojoId) { viewModel.loadStudents(dojoId) }
    SeniorOpsFeedback(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Students",
                subtitle = if (canEdit) "STUDENT_VIEW + STUDENT_EDIT granted" else "Read-only STUDENT_VIEW access",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KomsTextField(
                    value = uiState.studentQuery,
                    onValueChange = viewModel::updateStudentQuery,
                    label = "Search Name, ID or Phone",
                    leadingIcon = Icons.Default.Search,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { viewModel.loadStudents(dojoId) }) { Text("Search") }
            }

            FlowRow(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(null to "All", "ACTIVE" to "Active", "INACTIVE" to "Inactive", "SUSPENDED" to "Suspended")
                    .forEach { (code, label) ->
                        FilterChip(
                            selected = uiState.selectedStudentStatus == code,
                            onClick = { viewModel.updateStudentFilters(dojoId, code, uiState.selectedBatchFilterId) },
                            label = { Text(label) },
                        )
                    }
            }

            when (val res = uiState.students) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading students...")
                is AsyncResource.Error -> KomsErrorState(
                    message = res.message,
                    onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadStudents(dojoId) },
                )
                is AsyncResource.Success -> {
                    val list = res.data.items
                    if (list.isEmpty()) {
                        KomsEmptyState("No Students Found", "No matching students in this dojo.")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(list, key = { it.membershipId }) { st ->
                                StudentDirectoryItem(student = st, onClick = { viewModel.openStudentDetail(dojoId, st.membershipId) })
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
            title = { Text("${detail.fullName} (${detail.membershipNumber})") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Status: ${detail.status} • Belt: ${detail.currentBeltName ?: "Unranked"}", fontWeight = FontWeight.SemiBold)
                    Text("Dojo: ${detail.dojoName ?: "—"} (${detail.branchCode ?: detail.dojoCode ?: "—"})")
                    Text("Batch: ${detail.trainingBatchName ?: "Unassigned"}")
                    Text("Attendance (Excl. Leave): ${detail.presentAttendanceCount}/${detail.eligibleAttendanceSessions} (${detail.attendancePercentage}%)")
                    Text("Email: ${detail.email}")
                    Text("WhatsApp / Phone: ${detail.primaryWhatsapp ?: detail.phone ?: "—"}")
                    detail.dateOfBirth?.let { Text("DOB: $it${detail.ageYears?.let { yrs -> " ($yrs yrs)" } ?: ""}") }
                    detail.bloodGroup?.let { Text("Blood Group: $it") }
                    detail.residentialAddress?.let { Text("Address: $it") }
                }
            },
            confirmButton = {
                if (canEdit) {
                    TextButton(onClick = { editingBiodata = true }) { Text("Edit Biodata") }
                } else {
                    TextButton(onClick = viewModel::clearStudentDetail) { Text("Close") }
                }
            },
            dismissButton = {
                if (canEdit) {
                    TextButton(onClick = viewModel::clearStudentDetail) { Text("Close") }
                }
            },
        )
    }

    val targetDetail = uiState.selectedStudentDetail
    if (editingBiodata && targetDetail != null && canEdit) {
        var phone by remember(targetDetail.membershipId) { mutableStateOf(targetDetail.phone.orEmpty()) }
        var whatsapp by remember(targetDetail.membershipId) { mutableStateOf(targetDetail.primaryWhatsapp.orEmpty()) }
        var address by remember(targetDetail.membershipId) { mutableStateOf(targetDetail.residentialAddress.orEmpty()) }
        var danKyu by remember(targetDetail.membershipId) { mutableStateOf(targetDetail.danKyuGrade.orEmpty()) }

        AlertDialog(
            onDismissRequest = { editingBiodata = false },
            title = { Text("Edit Permitted Biodata") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(phone, { phone = it }, "Contact Phone")
                    KomsTextField(whatsapp, { whatsapp = it }, "Primary WhatsApp")
                    KomsTextField(address, { address = it }, "Residential Address", singleLine = false, minLines = 2)
                    KomsTextField(danKyu, { danKyu = it }, "Dan / Kyu Grade")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateStudentBiodata(
                            dojoId = dojoId,
                            membershipId = targetDetail.membershipId,
                            input = StudentBiodataInput(
                                phone = phone.trim().takeIf { it.isNotBlank() },
                                primaryWhatsapp = whatsapp.trim().takeIf { it.isNotBlank() },
                                residentialAddress = address.trim().takeIf { it.isNotBlank() },
                                danKyuGrade = danKyu.trim().takeIf { it.isNotBlank() },
                            ),
                        )
                        editingBiodata = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingBiodata = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun SeniorAttendanceOpsScreen(
    dojoId: String,
    canMark: Boolean,
    canEdit: Boolean,
    canViewReports: Boolean,
    onNavigateBack: () -> Unit,
    onOpenSession: (String) -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreate by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(LocalDate.now().toString()) }
    var startTime by remember { mutableStateOf("06:30") }
    var endTime by remember { mutableStateOf("08:00") }
    var batchId by remember { mutableStateOf<String?>(null) }
    var expandBatch by remember { mutableStateOf(false) }

    LaunchedEffect(dojoId) { viewModel.loadAttendanceSessions(dojoId) }
    SeniorOpsFeedback(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Attendance",
                subtitle = when {
                    canMark && canEdit -> "Mark, Edit & Offline Sync active"
                    canMark -> "Create sessions & mark roll"
                    else -> "Read-only ATTENDANCE_VIEW"
                },
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            if (canMark) {
                FloatingActionButton(onClick = { showCreate = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Create training session")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            uiState.attendanceDashboard?.let { dash ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MasterStatCard("Students", dash.totalStudents.toString(), Icons.Default.Groups, Modifier.weight(1f))
                        MasterStatCard("Present", dash.presentToday.toString(), Icons.Default.CheckCircle, Modifier.weight(1f), KomsSuccess)
                        MasterStatCard("Rate", "${dash.attendancePercentage}%", Icons.Default.EventAvailable, Modifier.weight(1f))
                    }
                }
            }

            when (val res = uiState.sessions) {
                is AsyncResource.Loading, is AsyncResource.Idle -> item { KomsLoadingState("Loading sessions...") }
                is AsyncResource.Error -> item {
                    KomsErrorState(
                        message = res.message,
                        onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadAttendanceSessions(dojoId) },
                    )
                }
                is AsyncResource.Success -> {
                    if (res.data.items.isEmpty()) {
                        item { KomsEmptyState("No Sessions", "Tap + to schedule a dojo training session.") }
                    } else {
                        items(res.data.items, key = { it.id }) { session ->
                            Column {
                                session.trainingBatchName?.let { Text("Batch: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                                AttendanceSessionCard(session = session, onClick = { onOpenSession(session.id) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        val batchName = uiState.batches.firstOrNull { it.id == batchId }?.name ?: "All Dojo Batches"
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New Attendance Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(title, { title = it }, "Session Title *")
                    KomsTextField(dateIso, { dateIso = it }, "Date (YYYY-MM-DD) *")
                    Box {
                        OutlinedButton(onClick = { expandBatch = true }, modifier = Modifier.fillMaxWidth()) { Text(batchName) }
                        DropdownMenu(expanded = expandBatch, onDismissRequest = { expandBatch = false }) {
                            DropdownMenuItem(text = { Text("All Dojo Students") }, onClick = { batchId = null; expandBatch = false })
                            uiState.batches.filter { it.isActive }.forEach { b ->
                                DropdownMenuItem(text = { Text("${b.name} (${b.code})") }, onClick = { batchId = b.id; expandBatch = false })
                            }
                        }
                    }
                    KomsTextField(startTime, { startTime = it }, "Start Time")
                    KomsTextField(endTime, { endTime = it }, "End Time")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createAttendanceSession(dojoId, title, dateIso, startTime, endTime, batchId)
                        showCreate = false
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeniorAttendanceSessionDetailOpsScreen(
    dojoId: String,
    sessionId: String,
    canMark: Boolean,
    canEdit: Boolean,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showQrScanner by remember { mutableStateOf(false) }

    LaunchedEffect(dojoId, sessionId) { viewModel.loadAttendanceSessionDetail(dojoId, sessionId) }
    SeniorOpsFeedback(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Session Roster",
                subtitle = when {
                    canMark && canEdit -> "Mark, Edit & Offline Sync enabled"
                    canMark -> "Mark unmarked rows (Edit requires ATTENDANCE_EDIT)"
                    else -> "View-only roster"
                },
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
                onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadAttendanceSessionDetail(dojoId, sessionId) },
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
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(detail.sessionTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${detail.sessionDate} • ${detail.roster.size} active students", style = MaterialTheme.typography.bodySmall)
                                if (canMark) {
                                    KomsPrimaryButton(
                                        text = "Mark All Present",
                                        onClick = { viewModel.markAllPresent(dojoId, sessionId) },
                                        isLoading = uiState.actionInFlight,
                                    )
                                }
                            }
                        }
                    }

                    uiState.lastQrOutcome?.let { qr ->
                        item {
                            Surface(color = KomsSuccessContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text("${qr.studentName} (${qr.membershipNumber}) checked in PRESENT", color = KomsSuccess, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }

                    items(detail.roster, key = { it.membershipId }) { entry ->
                        val canChangeThisRow = canMark && (entry.status == null || canEdit)
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.studentName, fontWeight = FontWeight.SemiBold)
                                        Text(entry.membershipNumber, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (entry.isPendingOfflineSync) MasterStatusBadge("QUEUED")
                                        MasterStatusBadge(entry.status ?: "UNMARKED")
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("PRESENT" to "Present", "LATE" to "Late", "ABSENT" to "Absent", "EXCUSED" to "Leave")
                                        .forEach { (code, label) ->
                                            FilterChip(
                                                selected = entry.status?.uppercase() == code,
                                                enabled = canChangeThisRow,
                                                onClick = { viewModel.markSingleAttendance(dojoId, sessionId, entry.membershipId, code) },
                                                label = { Text(label) },
                                            )
                                        }
                                }
                                if (canMark && !canEdit && entry.status != null) {
                                    Text("Locked after marking (ATTENDANCE_EDIT required to modify)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            title = { Text("Scan Student QR ID") },
            text = {
                CameraQrScannerView(
                    isProcessing = uiState.actionInFlight,
                    onQrScanned = { token ->
                        showQrScanner = false
                        viewModel.processQrCheckIn(dojoId, sessionId, token)
                    },
                )
            },
            confirmButton = { TextButton(onClick = { showQrScanner = false }) { Text("Close") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeniorFeesOpsScreen(
    dojoId: String,
    canRecord: Boolean,
    canConfigure: Boolean,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var paymentTarget by remember { mutableStateOf<MasterFeeAssessment?>(null) }
    var showCreateType by remember { mutableStateOf(false) }

    LaunchedEffect(dojoId) { viewModel.loadFees(dojoId) }
    SeniorOpsFeedback(uiState, snackbarHostState, viewModel::clearFeedback)

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Fees (INR)",
                subtitle = "Manual recording & receipts • Zero gateway",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            if (selectedTab == 2 && canConfigure) {
                FloatingActionButton(onClick = { showCreateType = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Configure fee category")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Dues") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Receipts") })
                if (canConfigure) {
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Config") })
                }
            }

            when (selectedTab) {
                0 -> {
                    when (val res = uiState.fees) {
                        is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading INR fees...")
                        is AsyncResource.Error -> KomsErrorState(
                            message = res.message,
                            onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadFees(dojoId) },
                        )
                        is AsyncResource.Success -> {
                            val overview = res.data
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        MasterStatCard("Expected", "₹${overview.summary.totalExpectedInr}", Icons.Default.CurrencyRupee, Modifier.weight(1f))
                                        MasterStatCard("Collected", "₹${overview.summary.totalCollectedInr}", Icons.Default.CurrencyRupee, Modifier.weight(1f), KomsSuccess)
                                        MasterStatCard("Pending", "₹${overview.summary.totalOutstandingInr}", Icons.Default.CurrencyRupee, Modifier.weight(1f))
                                    }
                                }
                                item {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(null to "All", "PENDING" to "Pending", "PARTIAL" to "Partial", "PAID" to "Paid", "WAIVED" to "Waived")
                                            .forEach { (code, label) ->
                                                FilterChip(
                                                    selected = uiState.selectedFeeStatus == code,
                                                    onClick = { viewModel.updateFeeStatusFilter(dojoId, code) },
                                                    label = { Text(label) },
                                                )
                                            }
                                    }
                                }
                                items(overview.assessments.items, key = { it.id }) { assessment ->
                                    FeeAssessmentCard(
                                        assessment = assessment,
                                        onRecordPayment = {
                                            if (canRecord) paymentTarget = assessment
                                        },
                                        onViewHistory = { selectedTab = 1 },
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (uiState.paymentHistory.isEmpty()) {
                        KomsEmptyState("No Receipts Yet", "Permanent INR payment receipts appear here.")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(uiState.paymentHistory, key = { it.id }) { pay ->
                                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${pay.studentName} (${pay.membershipNumber})", fontWeight = FontWeight.Bold)
                                            Text("₹${pay.amountPaidInr}", fontWeight = FontWeight.Bold, color = KomsSuccess)
                                        }
                                        Text("${pay.receiptNumber ?: "Manual"} • ${pay.paymentMethod} • ${pay.paymentDate}", style = MaterialTheme.typography.bodySmall)
                                        pay.receiptId?.let { rcptId ->
                                            OutlinedButton(
                                                onClick = { viewModel.openReceiptDetail(dojoId, rcptId) },
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Download Receipt PDF")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val types = (uiState.fees as? AsyncResource.Success)?.data?.feeTypes.orEmpty()
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(types, key = { it.id }) { ft ->
                            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("${ft.name} (${ft.code})", fontWeight = FontWeight.Bold)
                                    Text("${ft.feeCategory.replace('_', ' ')} • ${ft.billingCycle} • ₹${ft.defaultAmountInr}", style = MaterialTheme.typography.bodySmall)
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
        var refNote by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var waive by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("Record Manual INR Payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.studentName} • Balance Due: ₹${target.outstandingBalanceInr}")
                    KomsTextField(amount, { amount = it }, "Amount Received (INR)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH" to "Cash", "BANK_TRANSFER" to "Bank Transfer", "OTHER" to "Other").forEach { (code, label) ->
                            FilterChip(selected = paymentMethod == code, onClick = { paymentMethod = code }, label = { Text(label) })
                        }
                    }
                    KomsTextField(paymentDate, { paymentDate = it }, "Payment Date (YYYY-MM-DD)")
                    KomsTextField(refNote, { refNote = it }, "Reference Note")
                    KomsTextField(notes, { notes = it }, "Remarks")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = waive, onCheckedChange = { waive = it })
                        Text("Waive remaining balance")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.recordManualPayment(dojoId, target.id, amount, notes, waive, paymentMethod, paymentDate, refNote)
                        paymentTarget = null
                    },
                ) { Text("Save Payment") }
            },
            dismissButton = { TextButton(onClick = { paymentTarget = null }) { Text("Cancel") } },
        )
    }

    uiState.selectedReceiptDetail?.let { rcpt ->
        AlertDialog(
            onDismissRequest = viewModel::dismissReceiptDetail,
            title = { Text("Receipt ${rcpt.receiptNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${rcpt.studentName} (${rcpt.membershipNumber})", fontWeight = FontWeight.Bold)
                    Text("${rcpt.feeTypeName} • ${rcpt.billingPeriod}")
                    Text("Paid Now: ₹${rcpt.amountPaidInr} (${rcpt.paymentMethod})")
                    Text("Balance Remaining: ₹${rcpt.balanceAfterInr}")
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.exportReceiptPdf(context, rcpt); viewModel.dismissReceiptDetail() }) { Text("Download PDF") }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissReceiptDetail) { Text("Close") } },
        )
    }

    if (showCreateType) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var amt by remember { mutableStateOf("1000.00") }
        var cat by remember { mutableStateOf("MONTHLY_TRAINING") }
        AlertDialog(
            onDismissRequest = { showCreateType = false },
            title = { Text("Add Fee Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(name, { name = it }, "Name *")
                    KomsTextField(code, { code = it }, "Code *")
                    KomsTextField(amt, { amt = it }, "Default INR Amount *")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ADMISSION", "MONTHLY_TRAINING", "ANNUAL", "GRADING", "TOURNAMENT", "OTHER").forEach { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.replace('_', ' ')) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createFeeType(dojoId, name, code, amt, "MONTHLY", cat)
                        showCreateType = false
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateType = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeniorReportsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: SeniorOperationsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var period by remember { mutableStateOf("MONTHLY") }

    LaunchedEffect(dojoId) { viewModel.loadAttendanceReport(dojoId, period) }

    Scaffold(
        topBar = {
            KomsTopBar(title = "Dojo Attendance Reports", subtitle = "REPORT_VIEW • PDF & CSV", onNavigateBack = onNavigateBack)
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (code, label) ->
                    FilterChip(
                        selected = period == code,
                        onClick = {
                            period = code
                            viewModel.loadAttendanceReport(dojoId, code)
                        },
                        label = { Text(label) },
                    )
                }
            }
            when (val res = uiState.attendanceReport) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Compiling attendance report...")
                is AsyncResource.Error -> KomsErrorState(
                    message = res.message,
                    onRetry = { if (uiState.permissionRevoked) onNavigateBack() else viewModel.loadAttendanceReport(dojoId, period) },
                )
                is AsyncResource.Success -> {
                    val rep = res.data
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        KomsPrimaryButton("Export PDF", { viewModel.exportAttendanceReportPdf(context, rep) }, Modifier.weight(1f))
                        KomsSecondaryButton("Export CSV", { viewModel.exportAttendanceReportCsv(context, rep) }, Modifier.weight(1f))
                    }
                    ReportSummaryCard(
                        title = "Attendance Overview (${rep.period})",
                        rows = listOf(
                            "Attendance Rate (Excl. Leave)" to "${rep.overall.attendancePercentage}%",
                            "Present / Late / Absent / Leave" to "${rep.overall.presentCount} / ${rep.overall.lateCount} / ${rep.overall.absentCount} / ${rep.overall.excusedCount}",
                        ),
                    )
                }
            }
        }
    }
}
