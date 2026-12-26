package com.koms.app.feature.masterportal

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentFormMetadata
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsRemoteImage
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.components.ReportSummaryCard
import com.koms.app.ui.components.StudentDirectoryItem
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasterStudentsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    onOpenStudentDetail: (String) -> Unit,
    viewModel: MasterStudentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(dojoId) {
        viewModel.loadFormMetadata(dojoId)
        viewModel.loadStudents(dojoId)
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
                title = "Dojo Students",
                subtitle = state.formMetadata?.dojo?.let { "${it.name} (${it.code})" } ?: "Student Registry & Biodata",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Register new student")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KomsTextField(
                        value = state.query,
                        onValueChange = viewModel::updateQuery,
                        label = "Search Name, Student ID or Phone",
                        leadingIcon = Icons.Default.Search,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = { viewModel.loadStudents(dojoId) }) {
                        Text("Search")
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(null to "All", "ACTIVE" to "Active", "INACTIVE" to "Inactive", "SUSPENDED" to "Suspended", "TRANSFERRED" to "Transferred")
                        .forEach { (code, label) ->
                            FilterChip(
                                selected = state.statusFilter == code,
                                onClick = { viewModel.updateStatusFilter(dojoId, code) },
                                label = { Text(label) },
                            )
                        }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    var expandBelt by remember { mutableStateOf(false) }
                    val selectedBeltLabel = state.formMetadata?.beltRanks
                        ?.firstOrNull { it.id == state.beltRankFilterId }?.name ?: "All Belts"
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { expandBelt = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(selectedBeltLabel, maxLines = 1)
                        }
                        DropdownMenu(expanded = expandBelt, onDismissRequest = { expandBelt = false }) {
                            DropdownMenuItem(
                                text = { Text("All Belt Ranks") },
                                onClick = {
                                    expandBelt = false
                                    viewModel.updateBeltFilter(dojoId, null)
                                },
                            )
                            state.formMetadata?.beltRanks.orEmpty().forEach { belt ->
                                DropdownMenuItem(
                                    text = { Text("${belt.name} (${belt.karateStyleName})") },
                                    onClick = {
                                        expandBelt = false
                                        viewModel.updateBeltFilter(dojoId, belt.id)
                                    },
                                )
                            }
                        }
                    }

                    var expandBatch by remember { mutableStateOf(false) }
                    val selectedBatchLabel = state.formMetadata?.batches
                        ?.firstOrNull { it.id == state.batchFilterId }?.name ?: "All Batches"
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(onClick = { expandBatch = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(selectedBatchLabel, maxLines = 1)
                        }
                        DropdownMenu(expanded = expandBatch, onDismissRequest = { expandBatch = false }) {
                            DropdownMenuItem(
                                text = { Text("All Batches") },
                                onClick = {
                                    expandBatch = false
                                    viewModel.updateBatchFilter(dojoId, null)
                                },
                            )
                            state.formMetadata?.batches.orEmpty().forEach { batch ->
                                DropdownMenuItem(
                                    text = { Text("${batch.name} (${batch.code})") },
                                    onClick = {
                                        expandBatch = false
                                        viewModel.updateBatchFilter(dojoId, batch.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            when (val res = state.studentsResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading students...")
                is AsyncResource.Error -> KomsErrorState(res.message, onRetry = { viewModel.loadStudents(dojoId) })
                is AsyncResource.Success -> {
                    val items = res.data.data.items
                    if (items.isEmpty()) {
                        KomsEmptyState(
                            title = "No Students Found",
                            message = "Register a new student with + or clear active filters.",
                            icon = Icons.Default.Groups,
                            actionLabel = "Clear Filters",
                            onAction = { viewModel.clearAllFilters(dojoId) },
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(items, key = { it.membershipId }) { student ->
                                StudentDirectoryItem(
                                    student = student,
                                    onClick = { onOpenStudentDetail(student.membershipId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        StudentBiodataEditorDialog(
            title = "Register New Student",
            metadata = state.formMetadata,
            initialDetail = null,
            isSaving = state.actionInFlight,
            onDismiss = { showCreateDialog = false },
            onSubmit = { input ->
                viewModel.createStudent(dojoId, input) { showCreateDialog = false }
            },
        )
    }

    state.createdStudentResult?.let { created ->
        AlertDialog(
            onDismissRequest = viewModel::dismissCreatedStudentResult,
            title = { Text("Student Registered") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Generated Unique Student ID:", style = MaterialTheme.typography.labelLarge)
                    Text(created.membershipNumber, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    created.temporaryPassword?.let { pwd ->
                        Text(
                            "Temporary Login Password (share securely with student): $pwd",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissCreatedStudentResult) { Text("OK") }
            },
        )
    }
}

@Composable
fun MasterStudentDetailScreen(
    dojoId: String,
    membershipId: String,
    onNavigateBack: () -> Unit,
    onNavigateToAttendance: () -> Unit = {},
    onNavigateToFees: () -> Unit = {},
    viewModel: MasterStudentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showEditDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }
    var showUploadDocDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            viewModel.uploadAndAttachPhoto(context, dojoId, membershipId, uri)
        }
    }

    LaunchedEffect(dojoId, membershipId) {
        viewModel.loadFormMetadata(dojoId)
        viewModel.loadStudentDetail(dojoId, membershipId)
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
                title = "Student Profile",
                subtitle = "Full Biodata, Attendance & Fees",
                onNavigateBack = onNavigateBack,
                actions = {
                    val detail = (state.detailResource as? AsyncResource.Success)?.data
                    if (detail != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit student biodata")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when (val res = state.detailResource) {
            is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading student biodata...", Modifier.padding(padding))
            is AsyncResource.Error -> KomsErrorState(
                res.message,
                onRetry = { viewModel.loadStudentDetail(dojoId, membershipId) },
                modifier = Modifier.padding(padding),
            )
            is AsyncResource.Success -> {
                val detail = res.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!detail.photoUrl.isNullOrBlank()) {
                                            KomsRemoteImage(
                                                imageUrl = detail.photoUrl,
                                                contentDescription = detail.fullName,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Text(
                                                text = detail.fullName.take(2).uppercase(),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(detail.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${detail.membershipNumber} • ${detail.currentBeltName ?: "Unranked"}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        MasterStatusBadge(status = detail.status)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { photoPicker.launch("image/*") },
                                        enabled = !state.isUploadingMedia,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (state.isUploadingMedia) "Uploading..." else "Update Photo")
                                    }
                                    OutlinedButton(
                                        onClick = { showStatusDialog = true },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Change Status")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KomsPrimaryButton(
                                text = "Profile PDF",
                                onClick = { viewModel.exportStudentProfilePdf(context, detail) },
                                modifier = Modifier.weight(1f),
                            )
                            KomsSecondaryButton(
                                text = "ID Card PDF",
                                onClick = { viewModel.exportStudentIdCardPdf(context, detail) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onNavigateToAttendance, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Attendance")
                            }
                            OutlinedButton(onClick = onNavigateToFees, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.CurrencyRupee, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Fees History")
                            }
                        }
                    }

                    item {
                        ReportSummaryCard(
                            title = "Personal Biodata",
                            rows = listOf(
                                "Date of Birth / Age" to "${detail.dateOfBirth ?: "—"} ${detail.ageYears?.let { "($it yrs)" } ?: ""}".trim(),
                                "Gender / Blood Group" to "${detail.gender ?: "—"} / ${detail.bloodGroup ?: "—"}",
                                "Father's Name" to (detail.fatherName ?: "—"),
                                "Mother's Name" to (detail.motherName ?: "—"),
                                "Primary WhatsApp" to (detail.primaryWhatsapp ?: detail.phone ?: "—"),
                                "Alternate Phone" to (detail.alternatePhone ?: "—"),
                                "Email Address" to detail.email,
                                "Residential Address" to (detail.residentialAddress ?: "—"),
                                "Emergency Contact" to (detail.emergencyContact ?: detail.guardianName ?: "—"),
                            ),
                        )
                    }

                    item {
                        ReportSummaryCard(
                            title = "Karate & Dojo Information",
                            rows = listOf(
                                "Dojo / Branch" to "${detail.dojoName ?: "—"} (${detail.branchCode ?: detail.dojoCode ?: "—"})",
                                "Assigned Master" to (detail.assignedMasterName ?: "—"),
                                "Assigned Senior" to (detail.assignedSeniorName ?: "—"),
                                "Karate Style" to (detail.karateStyleName ?: "—"),
                                "Current Belt / Dan-Kyu" to "${detail.currentBeltName ?: "Unranked"} ${detail.danKyuGrade?.let { "($it)" } ?: ""}".trim(),
                                "Prev Grading" to (detail.previousGradingDate ?: "—"),
                                "Next Eligibility" to (detail.nextGradingEligibleDate ?: "—"),
                                "Training Batch" to "${detail.trainingBatchName ?: "Unassigned"} ${detail.trainingBatchSchedule?.let { "($it)" } ?: ""}".trim(),
                                "Date of Joining" to (detail.dateOfJoining ?: detail.joinedAtIso.take(10)),
                                "Registration Date" to (detail.registrationDate ?: detail.joinedAtIso.take(10)),
                            ),
                        )
                    }

                    item {
                        ReportSummaryCard(
                            title = "Attendance & Fee Snapshot",
                            rows = listOf(
                                "Attendance Rate (Excl. Leave)" to "${detail.attendancePercentage}%",
                                "Eligible Sessions" to "${detail.presentAttendanceCount} / ${detail.eligibleAttendanceSessions}",
                                "Present / Late / Absent / Leave" to "${detail.exactPresentCount} / ${detail.lateCount} / ${detail.absentCount} / ${detail.excusedCount}",
                                "Fee Assessments" to detail.fees.size.toString(),
                                "Recorded Payments" to detail.paymentHistory.size.toString(),
                            ),
                        )
                    }

                    item {
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Supporting Documents (${detail.documents.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    OutlinedButton(onClick = { showUploadDocDialog = true }) {
                                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Upload")
                                    }
                                }
                                if (detail.documents.isEmpty()) {
                                    Text("No student documents uploaded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    detail.documents.forEach { doc ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(doc.title, fontWeight = FontWeight.SemiBold)
                                                Text("${doc.documentType} • ${KomsDateFormatter.formatIsoTimestamp(doc.createdAtIso)}", style = MaterialTheme.typography.bodySmall)
                                            }
                                            IconButton(onClick = { viewModel.deleteDocument(dojoId, membershipId, doc.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete document", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (detail.paymentHistory.isNotEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Recent INR Payments (${detail.paymentHistory.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    detail.paymentHistory.forEach { pay ->
                                        Surface(color = KomsSuccessContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(pay.receiptNumber ?: "Manual Payment", fontWeight = FontWeight.Bold, color = KomsSuccess)
                                                    Text("${pay.paymentDate} • ${pay.paymentMethod}", style = MaterialTheme.typography.bodySmall)
                                                }
                                                Text("₹${pay.amountPaidInr}", fontWeight = FontWeight.Bold, color = KomsSuccess)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (detail.statusHistory.isNotEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Status History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    detail.statusHistory.forEach { h ->
                                        Text(
                                            "${h.previousStatus ?: "NEW"} → ${h.newStatus} (${KomsDateFormatter.formatIsoTimestamp(h.changedAtIso)})${h.reason?.let { " • $it" } ?: ""}",
                                            style = MaterialTheme.typography.bodySmall,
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

    val currentDetail = (state.detailResource as? AsyncResource.Success)?.data
    if (showEditDialog && currentDetail != null) {
        StudentBiodataEditorDialog(
            title = "Edit Student Profile",
            metadata = state.formMetadata,
            initialDetail = currentDetail,
            isSaving = state.actionInFlight,
            onDismiss = { showEditDialog = false },
            onSubmit = { input ->
                viewModel.updateFullProfile(dojoId, membershipId, input) { showEditDialog = false }
            },
        )
    }

    if (showStatusDialog && currentDetail != null) {
        var selectedStatus by remember(currentDetail.status) { mutableStateOf(currentDetail.status) }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showStatusDialog = false },
            title = { Text("Update Student Status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ACTIVE", "INACTIVE", "SUSPENDED", "TRANSFERRED").forEach { st ->
                            FilterChip(selected = selectedStatus == st, onClick = { selectedStatus = st }, label = { Text(st) })
                        }
                    }
                    KomsTextField(value = reason, onValueChange = { reason = it }, label = "Reason / Remarks")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateStudentStatus(dojoId, membershipId, selectedStatus, reason)
                        showStatusDialog = false
                    },
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showStatusDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showUploadDocDialog) {
        var docType by remember { mutableStateOf("REGISTRATION_FORM") }
        var docTitle by remember { mutableStateOf("") }
        var pendingPicker by remember { mutableStateOf(false) }
        val docLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            pendingPicker = false
            if (uri != null) {
                viewModel.uploadAndAttachDocument(context, dojoId, membershipId, docType, docTitle, uri)
                showUploadDocDialog = false
            }
        }
        AlertDialog(
            onDismissRequest = { showUploadDocDialog = false },
            title = { Text("Upload Student Document") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(value = docTitle, onValueChange = { docTitle = it }, label = "Document Title (e.g. Signed Form / Aadhaar)")
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("REGISTRATION_FORM", "ID_PROOF", "MEDICAL_CERT", "OTHER").forEach { t ->
                            FilterChip(selected = docType == t, onClick = { docType = t }, label = { Text(t.replace('_', ' ')) })
                        }
                    }
                    Text("Allowed formats: PDF, JPEG, PNG, WebP (Max 5 MB)", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPicker = true
                        docLauncher.launch(arrayOf("application/pdf", "image/*"))
                    },
                ) { Text(if (pendingPicker) "Selecting..." else "Pick File & Upload") }
            },
            dismissButton = {
                TextButton(onClick = { showUploadDocDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentBiodataEditorDialog(
    title: String,
    metadata: MasterStudentFormMetadata?,
    initialDetail: MasterStudentDetail?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (StudentBiodataInput) -> Unit,
) {
    var fullName by remember(initialDetail) { mutableStateOf(initialDetail?.fullName.orEmpty()) }
    var email by remember(initialDetail) { mutableStateOf(initialDetail?.email.orEmpty()) }
    var phone by remember(initialDetail) { mutableStateOf(initialDetail?.phone.orEmpty()) }
    var primaryWhatsapp by remember(initialDetail) { mutableStateOf(initialDetail?.primaryWhatsapp.orEmpty()) }
    var alternatePhone by remember(initialDetail) { mutableStateOf(initialDetail?.alternatePhone.orEmpty()) }
    var dob by remember(initialDetail) { mutableStateOf(initialDetail?.dateOfBirth.orEmpty()) }
    var dateOfJoining by remember(initialDetail) { mutableStateOf(initialDetail?.dateOfJoining.orEmpty()) }
    var gender by remember(initialDetail) { mutableStateOf(initialDetail?.gender ?: "MALE") }
    var bloodGroup by remember(initialDetail) { mutableStateOf(initialDetail?.bloodGroup.orEmpty()) }
    var fatherName by remember(initialDetail) { mutableStateOf(initialDetail?.fatherName.orEmpty()) }
    var motherName by remember(initialDetail) { mutableStateOf(initialDetail?.motherName.orEmpty()) }
    var residentialAddress by remember(initialDetail) { mutableStateOf(initialDetail?.residentialAddress.orEmpty()) }
    var danKyuGrade by remember(initialDetail) { mutableStateOf(initialDetail?.danKyuGrade.orEmpty()) }
    var prevGradingDate by remember(initialDetail) { mutableStateOf(initialDetail?.previousGradingDate.orEmpty()) }
    var nextGradingEligible by remember(initialDetail) { mutableStateOf(initialDetail?.nextGradingEligibleDate.orEmpty()) }
    var emergencyContact by remember(initialDetail) { mutableStateOf(initialDetail?.emergencyContact.orEmpty()) }

    var selectedStyleId by remember(initialDetail) { mutableStateOf(initialDetail?.karateStyleId) }
    var selectedBeltId by remember(initialDetail) { mutableStateOf(initialDetail?.currentBeltRankId) }
    var selectedBatchId by remember(initialDetail) { mutableStateOf(initialDetail?.trainingBatchId) }
    var selectedMasterId by remember(initialDetail) { mutableStateOf(initialDetail?.assignedMasterUserId) }
    var selectedSeniorId by remember(initialDetail) { mutableStateOf(initialDetail?.assignedSeniorUserId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KomsTextField(fullName, { fullName = it }, "Full Name *")
                KomsTextField(email, { email = it }, "Email Address")
                KomsTextField(primaryWhatsapp, { primaryWhatsapp = it }, "Primary WhatsApp Mobile")
                KomsTextField(phone, { phone = it }, "Contact Phone")
                KomsTextField(alternatePhone, { alternatePhone = it }, "Alternate Mobile")
                KomsTextField(dob, { dob = it }, "Date of Birth (YYYY-MM-DD)")
                KomsTextField(dateOfJoining, { dateOfJoining = it }, "Date of Joining (YYYY-MM-DD)")
                Text("Gender", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("MALE", "FEMALE", "OTHER").forEach { g ->
                        FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g) })
                    }
                }
                KomsTextField(bloodGroup, { bloodGroup = it }, "Blood Group (e.g. O+)")
                KomsTextField(fatherName, { fatherName = it }, "Father's Name")
                KomsTextField(motherName, { motherName = it }, "Mother's Name")
                KomsTextField(residentialAddress, { residentialAddress = it }, "Complete Residential Address", singleLine = false, minLines = 2)
                KomsTextField(emergencyContact, { emergencyContact = it }, "Emergency Contact")

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Karate & Training Assignment", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                if (metadata != null) {
                    var expStyle by remember { mutableStateOf(false) }
                    val styleLabel = metadata.karateStyles.firstOrNull { it.id == selectedStyleId }?.name ?: "Select Karate Style"
                    Box {
                        OutlinedButton(onClick = { expStyle = true }, modifier = Modifier.fillMaxWidth()) { Text(styleLabel) }
                        DropdownMenu(expanded = expStyle, onDismissRequest = { expStyle = false }) {
                            metadata.karateStyles.forEach { st ->
                                DropdownMenuItem(text = { Text(st.name) }, onClick = { selectedStyleId = st.id; expStyle = false })
                            }
                        }
                    }

                    var expBelt by remember { mutableStateOf(false) }
                    val beltLabel = metadata.beltRanks.firstOrNull { it.id == selectedBeltId }?.name ?: "Select Belt Rank"
                    Box {
                        OutlinedButton(onClick = { expBelt = true }, modifier = Modifier.fillMaxWidth()) { Text(beltLabel) }
                        DropdownMenu(expanded = expBelt, onDismissRequest = { expBelt = false }) {
                            metadata.beltRanks.forEach { b ->
                                DropdownMenuItem(text = { Text("${b.name} (${b.karateStyleName})") }, onClick = { selectedBeltId = b.id; expBelt = false })
                            }
                        }
                    }

                    var expBatch by remember { mutableStateOf(false) }
                    val batchLabel = metadata.batches.firstOrNull { it.id == selectedBatchId }?.name ?: "Select Training Batch"
                    Box {
                        OutlinedButton(onClick = { expBatch = true }, modifier = Modifier.fillMaxWidth()) { Text(batchLabel) }
                        DropdownMenu(expanded = expBatch, onDismissRequest = { expBatch = false }) {
                            metadata.batches.forEach { b ->
                                DropdownMenuItem(text = { Text("${b.name} (${b.code})") }, onClick = { selectedBatchId = b.id; expBatch = false })
                            }
                        }
                    }

                    var expSenior by remember { mutableStateOf(false) }
                    val seniorLabel = metadata.seniors.firstOrNull { it.userId == selectedSeniorId }?.fullName ?: "Assign Senior (Optional)"
                    Box {
                        OutlinedButton(onClick = { expSenior = true }, modifier = Modifier.fillMaxWidth()) { Text(seniorLabel) }
                        DropdownMenu(expanded = expSenior, onDismissRequest = { expSenior = false }) {
                            metadata.seniors.forEach { s ->
                                DropdownMenuItem(text = { Text(s.fullName) }, onClick = { selectedSeniorId = s.userId; expSenior = false })
                            }
                        }
                    }
                }

                KomsTextField(danKyuGrade, { danKyuGrade = it }, "Dan / Kyu Grade")
                KomsTextField(prevGradingDate, { prevGradingDate = it }, "Previous Grading Date (YYYY-MM-DD)")
                KomsTextField(nextGradingEligible, { nextGradingEligible = it }, "Next Grading Eligibility (YYYY-MM-DD)")
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    onSubmit(
                        StudentBiodataInput(
                            fullName = fullName.trim().takeIf { it.isNotBlank() },
                            email = email.trim().takeIf { it.isNotBlank() },
                            phone = phone.trim().ifBlank { primaryWhatsapp.trim() }.takeIf { it.isNotBlank() },
                            dateOfBirth = dob.trim().takeIf { it.isNotBlank() },
                            dateOfJoining = dateOfJoining.trim().takeIf { it.isNotBlank() },
                            gender = gender,
                            bloodGroup = bloodGroup.trim().takeIf { it.isNotBlank() },
                            fatherName = fatherName.trim().takeIf { it.isNotBlank() },
                            motherName = motherName.trim().takeIf { it.isNotBlank() },
                            primaryWhatsapp = primaryWhatsapp.trim().takeIf { it.isNotBlank() },
                            alternatePhone = alternatePhone.trim().takeIf { it.isNotBlank() },
                            residentialAddress = residentialAddress.trim().takeIf { it.isNotBlank() },
                            karateStyleId = selectedStyleId,
                            currentBeltRankId = selectedBeltId,
                            danKyuGrade = danKyuGrade.trim().takeIf { it.isNotBlank() },
                            previousGradingDate = prevGradingDate.trim().takeIf { it.isNotBlank() },
                            nextGradingEligibleDate = nextGradingEligible.trim().takeIf { it.isNotBlank() },
                            trainingBatchId = selectedBatchId,
                            assignedMasterUserId = selectedMasterId ?: metadata?.masters?.firstOrNull()?.userId,
                            assignedSeniorUserId = selectedSeniorId,
                            emergencyContact = emergencyContact.trim().takeIf { it.isNotBlank() },
                        ),
                    )
                },
            ) { Text(if (isSaving) "Saving..." else "Save Student") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
