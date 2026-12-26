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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.koms.app.ui.components.AttendanceSessionCard
import com.koms.app.ui.components.CameraQrScannerView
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
import com.koms.app.ui.theme.KomsWarningContainer
import com.koms.app.ui.theme.KomsWarningContent
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasterAttendanceScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    onOpenSessionDetail: (String) -> Unit,
    viewModel: MasterAttendanceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateSessionDialog by remember { mutableStateOf(false) }
    var showCreateBatchDialog by remember { mutableStateOf(false) }

    LaunchedEffect(dojoId) {
        viewModel.loadAttendanceWorkspace(dojoId)
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 2 && state.reportResource is AsyncResource.Idle) {
            viewModel.loadReport(dojoId)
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
                title = "Attendance & Batches",
                subtitle = "Daily Roll, QR Check-in & Reports",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            when (selectedTab) {
                0 -> FloatingActionButton(onClick = { showCreateSessionDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "New attendance session")
                }
                1 -> FloatingActionButton(onClick = { showCreateBatchDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "New training batch")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.pendingOfflineSyncCount > 0) {
                Surface(
                    color = KomsWarningContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = KomsWarningContent, modifier = Modifier.size(18.dp))
                            Text(
                                "${state.pendingOfflineSyncCount} offline attendance mark(s) pending sync",
                                color = KomsWarningContent,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        TextButton(onClick = { viewModel.retryOfflineSync(dojoId) }) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sync Now")
                        }
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Sessions") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Batches") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Reports") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        state.dashboardData?.let { dash ->
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Today's Summary (${dash.date})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        MasterStatCard("Total Students", dash.totalStudents.toString(), Icons.Default.Groups, Modifier.weight(1f))
                                        MasterStatCard("Present Today", dash.presentToday.toString(), Icons.Default.CheckCircle, Modifier.weight(1f), KomsSuccess)
                                        MasterStatCard("Rate (Excl Leave)", "${dash.attendancePercentage}%", Icons.Default.EventAvailable, Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        MasterStatCard("Absent", dash.absentToday.toString(), Icons.Default.EventAvailable, Modifier.weight(1f))
                                        MasterStatCard("Late", dash.lateToday.toString(), Icons.Default.EventAvailable, Modifier.weight(1f))
                                        MasterStatCard("On Leave", dash.leaveToday.toString(), Icons.Default.EventAvailable, Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                KomsTextField(
                                    value = state.selectedDateFilter,
                                    onValueChange = viewModel::updateDateFilter,
                                    label = "Filter Date (YYYY-MM-DD)",
                                    modifier = Modifier.weight(1f),
                                )
                                var expandBatch by remember { mutableStateOf(false) }
                                val batchName = state.batches.firstOrNull { it.id == state.selectedBatchFilterId }?.name ?: "All Batches"
                                Box {
                                    OutlinedButton(onClick = { expandBatch = true }) { Text(batchName, maxLines = 1) }
                                    DropdownMenu(expanded = expandBatch, onDismissRequest = { expandBatch = false }) {
                                        DropdownMenuItem(text = { Text("All Batches") }, onClick = { expandBatch = false; viewModel.selectBatchFilter(dojoId, null) })
                                        state.batches.forEach { b ->
                                            DropdownMenuItem(text = { Text("${b.name} (${b.code})") }, onClick = { expandBatch = false; viewModel.selectBatchFilter(dojoId, b.id) })
                                        }
                                    }
                                }
                                OutlinedButton(onClick = { viewModel.loadAttendanceWorkspace(dojoId) }) { Text("Filter") }
                            }
                        }

                        when (val res = state.sessionsResource) {
                            is AsyncResource.Loading, is AsyncResource.Idle -> item { KomsLoadingState("Loading sessions...") }
                            is AsyncResource.Error -> item { KomsErrorState(res.message, onRetry = { viewModel.loadAttendanceWorkspace(dojoId) }) }
                            is AsyncResource.Success -> {
                                val sessions = res.data.data.items
                                if (sessions.isEmpty()) {
                                    item {
                                        KomsEmptyState(
                                            title = "No attendance sessions",
                                            message = "Tap + to schedule a training session for any dojo batch.",
                                            icon = Icons.Default.EventAvailable,
                                        )
                                    }
                                } else {
                                    items(sessions, key = { it.id }) { session ->
                                        Column {
                                            session.trainingBatchName?.let { bName ->
                                                Text("Batch: $bName", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            AttendanceSessionCard(
                                                session = session,
                                                onClick = { onOpenSessionDetail(session.id) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (state.batches.isEmpty()) {
                        KomsEmptyState(
                            title = "No Training Batches",
                            message = "Tap + to add Morning, Evening, Kids, or Black Belt batches.",
                            icon = Icons.Default.Groups,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.batches, key = { it.id }) { batch ->
                                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("${batch.name} (${batch.code})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            batch.scheduleSummary?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                            if (!batch.startTime.isNullOrBlank()) {
                                                Text("Time: ${batch.startTime} - ${batch.endTime ?: "—"}", style = MaterialTheme.typography.bodySmall)
                                            }
                                            Text(
                                                "${batch.studentCount} students • ${batch.sessionCount} sessions",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Switch(
                                            checked = batch.isActive,
                                            onCheckedChange = { viewModel.toggleBatchActive(dojoId, batch) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (code, label) ->
                                        FilterChip(
                                            selected = state.selectedReportPeriod == code,
                                            onClick = { viewModel.updateReportParams(dojoId, code, state.reportFromDate, state.reportToDate) },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    var fromDate by remember(state.reportFromDate) { mutableStateOf(state.reportFromDate) }
                                    var toDate by remember(state.reportToDate) { mutableStateOf(state.reportToDate) }
                                    KomsTextField(fromDate, { fromDate = it }, "From (YYYY-MM-DD)", modifier = Modifier.weight(1f))
                                    KomsTextField(toDate, { toDate = it }, "To (YYYY-MM-DD)", modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = { viewModel.updateReportParams(dojoId, state.selectedReportPeriod, fromDate, toDate) }) {
                                        Text("Apply")
                                    }
                                }
                            }
                        }

                        when (val repRes = state.reportResource) {
                            is AsyncResource.Loading, is AsyncResource.Idle -> item { KomsLoadingState("Compiling attendance report...") }
                            is AsyncResource.Error -> item { KomsErrorState(repRes.message, onRetry = { viewModel.loadReport(dojoId) }) }
                            is AsyncResource.Success -> {
                                val rep = repRes.data
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        KomsPrimaryButton(
                                            text = "Export PDF",
                                            onClick = { viewModel.exportReportPdf(context, rep) },
                                            modifier = Modifier.weight(1f),
                                        )
                                        KomsSecondaryButton(
                                            text = "Export CSV/Excel",
                                            onClick = { viewModel.exportReportCsv(context, rep) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                item {
                                    ReportSummaryCard(
                                        title = "Overall Attendance (${rep.period})",
                                        rows = listOf(
                                            "Attendance % (Excl. Leave)" to "${rep.overall.attendancePercentage}%",
                                            "Total Records / Eligible" to "${rep.overall.totalSessions} / ${rep.overall.eligibleSessions}",
                                            "Present / Late" to "${rep.overall.presentCount} / ${rep.overall.lateCount}",
                                            "Absent / Approved Leave" to "${rep.overall.absentCount} / ${rep.overall.excusedCount}",
                                        ),
                                    )
                                }
                                if (rep.batchBreakdown.isNotEmpty()) {
                                    item {
                                        ReportSummaryCard(
                                            title = "Batch-wise Breakdown",
                                            rows = rep.batchBreakdown.map { b ->
                                                b.label to "${b.attendancePercentage}% (${b.presentCount + b.lateCount}/${b.eligibleSessions})"
                                            },
                                        )
                                    }
                                }
                                if (rep.studentBreakdown.isNotEmpty()) {
                                    item {
                                        Text("Individual Student Attendance (${rep.studentBreakdown.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    items(rep.studentBreakdown) { st ->
                                        Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(st.label, fontWeight = FontWeight.SemiBold)
                                                    Text("${st.sublabel ?: ""} • P:${st.presentCount} L:${st.lateCount} A:${st.absentCount} Lv:${st.excusedCount}", style = MaterialTheme.typography.bodySmall)
                                                }
                                                Text("${st.attendancePercentage}%", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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

    if (showCreateSessionDialog) {
        var title by remember { mutableStateOf("") }
        var sessionDate by remember { mutableStateOf(LocalDate.now().toString()) }
        var startTime by remember { mutableStateOf("06:30") }
        var endTime by remember { mutableStateOf("08:00") }
        var batchId by remember { mutableStateOf<String?>(null) }
        var expandBatch by remember { mutableStateOf(false) }
        val selectedBatchName = state.batches.firstOrNull { it.id == batchId }?.name ?: "All Dojo Batches"

        AlertDialog(
            onDismissRequest = { showCreateSessionDialog = false },
            title = { Text("Create Attendance Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(title, { title = it }, "Session Title *")
                    KomsTextField(sessionDate, { sessionDate = it }, "Date (YYYY-MM-DD) *")
                    Box {
                        OutlinedButton(onClick = { expandBatch = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedBatchName) }
                        DropdownMenu(expanded = expandBatch, onDismissRequest = { expandBatch = false }) {
                            DropdownMenuItem(text = { Text("All Dojo Students") }, onClick = { batchId = null; expandBatch = false })
                            state.batches.filter { it.isActive }.forEach { b ->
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
                        viewModel.createSession(dojoId, title, sessionDate, startTime, endTime, batchId)
                        showCreateSessionDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateSessionDialog = false }) { Text("Cancel") } },
        )
    }

    if (showCreateBatchDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var scheduleSummary by remember { mutableStateOf("") }
        var startTime by remember { mutableStateOf("18:00") }
        var endTime by remember { mutableStateOf("19:30") }
        var instructor by remember { mutableStateOf("") }
        var maxCapacity by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateBatchDialog = false },
            title = { Text("Create Training Batch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(name, { name = it }, "Batch Name * (e.g. Evening Kumite)")
                    KomsTextField(code, { code = it }, "Batch Code * (e.g. EVE-A)")
                    KomsTextField(scheduleSummary, { scheduleSummary = it }, "Schedule (e.g. Mon / Wed / Fri)")
                    KomsTextField(startTime, { startTime = it }, "Start Time")
                    KomsTextField(endTime, { endTime = it }, "End Time")
                    KomsTextField(instructor, { instructor = it }, "Instructor Name")
                    KomsTextField(maxCapacity, { maxCapacity = it }, "Max Capacity")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createBatch(dojoId, name, code, scheduleSummary, startTime, endTime, instructor, maxCapacity)
                        showCreateBatchDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateBatchDialog = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasterAttendanceSessionDetailScreen(
    dojoId: String,
    sessionId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterAttendanceViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showQrScanner by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(dojoId, sessionId) {
        viewModel.loadSessionDetail(dojoId, sessionId)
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
                title = "Session Attendance Roll",
                subtitle = "Mark, Bulk Present, QR & Audit",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.loadSessionHistory(dojoId, sessionId)
                            showHistoryDialog = true
                        },
                    ) {
                        Icon(Icons.Default.History, contentDescription = "Audit trail")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showQrScanner = true }) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Student QR")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = state.sessionDetailResource) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading session roster...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(res.message, onRetry = { viewModel.loadSessionDetail(dojoId, sessionId) }, modifier = Modifier.padding(padding))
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
                                Text(
                                    "${detail.sessionDate}${detail.trainingBatchName?.let { " • Batch: $it" } ?: ""} • ${detail.roster.size} students",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    KomsPrimaryButton(
                                        text = "Mark All Present",
                                        onClick = { viewModel.markAllPresent(dojoId, sessionId) },
                                        isLoading = state.actionInFlight,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (detail.queuedOfflineCount > 0 || state.pendingOfflineSyncCount > 0) {
                                        OutlinedButton(
                                            onClick = { viewModel.retryOfflineSync(dojoId, sessionId) },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text("Sync (${maxOf(detail.queuedOfflineCount, state.pendingOfflineSyncCount)})")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    state.lastQrOutcome?.let { qr ->
                        item {
                            Surface(color = KomsSuccessContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "QR Checked In: ${qr.studentName} (${qr.membershipNumber}) — ${qr.status}",
                                    color = KomsSuccess,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    items(detail.roster, key = { it.membershipId }) { entry ->
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.studentName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${entry.membershipNumber}${entry.trainingBatchName?.let { " • $it" } ?: ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (entry.isPendingOfflineSync) {
                                            MasterStatusBadge("QUEUED")
                                        }
                                        MasterStatusBadge(entry.status ?: "UNMARKED")
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        "PRESENT" to "Present",
                                        "LATE" to "Late",
                                        "ABSENT" to "Absent",
                                        "EXCUSED" to "Leave",
                                    ).forEach { (statusCode, label) ->
                                        FilterChip(
                                            selected = entry.status?.uppercase() == statusCode,
                                            onClick = { viewModel.markSingleAttendance(dojoId, sessionId, entry.membershipId, statusCode) },
                                            label = { Text(label) },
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

    if (showQrScanner) {
        AlertDialog(
            onDismissRequest = { showQrScanner = false },
            title = { Text("Scan Student QR ID") },
            text = {
                CameraQrScannerView(
                    isProcessing = state.actionInFlight,
                    onQrScanned = { token ->
                        showQrScanner = false
                        viewModel.submitQrCheckIn(dojoId, sessionId, token)
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { showQrScanner = false }) { Text("Close") }
            },
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Attendance Audit Trail") },
            text = {
                if (state.sessionHistory.isEmpty()) {
                    Text("No status changes recorded for this session yet.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.sessionHistory, key = { it.id }) { h ->
                            Column {
                                Text("${h.studentName} (${h.membershipNumber})", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${h.previousStatus ?: "NEW"} → ${h.newStatus} by ${h.changedByName}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(KomsDateFormatter.formatIsoTimestamp(h.changedAtIso), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Close") }
            },
        )
    }
}
