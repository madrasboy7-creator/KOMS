package com.koms.app.feature.masterportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.components.StudentDirectoryItem
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer

private val studentStatusFilters = listOf("ALL", "ACTIVE", "SUSPENDED", "TRANSFERRED", "INACTIVE")

@Composable
fun MasterStudentsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    onOpenStudentDetail: (String) -> Unit,
    viewModel: MasterStudentsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadStudents(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Students",
                subtitle = "Directory & membership records",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                KomsTextField(
                    value = state.query,
                    onValueChange = { viewModel.loadStudents(dojoId, query = it) },
                    label = "Search by name, ID or email",
                    leadingIcon = Icons.Default.Search,
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(studentStatusFilters) { filter ->
                    FilterChip(
                        selected = state.selectedStatus == filter,
                        onClick = { viewModel.loadStudents(dojoId, status = filter) },
                        label = { Text(filter) },
                    )
                }
            }
            when (val resource = state.listResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading students...")
                is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadStudents(dojoId) })
                is AsyncResource.Success -> {
                    val items = resource.data.data.items
                    if (items.isEmpty()) {
                        KomsEmptyState(
                            title = "No students found",
                            message = "No dojo students match your current filter.",
                            icon = Icons.Default.Groups,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (resource.data.isFromCache) {
                                item {
                                    KomsCachedDataBanner(
                                        resource.data.lastSyncedEpochMs,
                                        onRefresh = { viewModel.loadStudents(dojoId) },
                                    )
                                }
                            }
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
}

@Composable
fun MasterStudentDetailScreen(
    dojoId: String,
    membershipId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterStudentsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId, membershipId) { viewModel.loadStudentDetail(dojoId, membershipId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showStatusDialog by remember { mutableStateOf(false) }
    var selectedStatus by remember { mutableStateOf("ACTIVE") }
    var editPhone by remember { mutableStateOf("") }
    var editEmail by remember { mutableStateOf("") }
    var statusReason by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Student Profile",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        when (val resource = state.detailResource) {
            is AsyncResource.Loading, is AsyncResource.Idle ->
                KomsLoadingState("Loading student profile...", modifier = Modifier.padding(padding))
            is AsyncResource.Error ->
                KomsErrorState(
                    resource.message,
                    onRetry = { viewModel.loadStudentDetail(dojoId, membershipId) },
                    modifier = Modifier.padding(padding),
                )
            is AsyncResource.Success -> {
                val student = resource.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    state.updateMessage?.let { msg ->
                        item {
                            Surface(
                                color = KomsSuccessContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(msg, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                    state.updateError?.let { err ->
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }

                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = student.fullName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    MasterStatusBadge(student.status)
                                }
                                Text("Membership ID: ${student.membershipNumber}")
                                Text("Email: ${student.email}")
                                student.phone?.let { Text("Phone: $it") }
                                student.dateOfBirth?.let { Text("Date of Birth: $it") }
                                student.guardianName?.let { Text("Guardian: $it") }
                                Text("Karate Style: ${student.karateStyleName ?: "Assigned at grading"}")
                                Text("Current Belt: ${student.currentBeltName ?: "Unranked"}")
                                Text(
                                    text = "Attendance: ${student.presentAttendanceCount} / ${student.totalAttendanceSessions} (${student.attendancePercentage}%)",
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    item {
                        KomsSecondaryButton(
                            text = "Manage Membership & Contact",
                            onClick = {
                                selectedStatus = student.status
                                editPhone = student.phone.orEmpty()
                                editEmail = student.email
                                showStatusDialog = true
                            },
                        )
                    }

                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Grading History (${student.gradings.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (student.gradings.isEmpty()) {
                                    Text("No official gradings recorded yet.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    student.gradings.forEach { g ->
                                        Text("${g.gradingDate}: ${g.fromBeltName ?: "-"} -> ${g.toBeltName} (${if (g.passed) "PASSED" else "PENDING"})")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Fee History (Manual INR, ${student.fees.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (student.fees.isEmpty()) {
                                    Text("No fee assessments recorded.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    student.fees.forEach { f ->
                                        Text("${f.feeTypeName} (${f.billingPeriod}) • ₹${f.amountReceivedInr} / ₹${f.amountDueInr} • ${f.status}")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Honours: ${student.achievements.size} achievements • ${student.certificates.size} certificates",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                student.certificates.forEach { c ->
                                    Text("${c.certificateNumber} — ${c.title} (${c.issuedDate})", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStatusDialog) {
        AlertDialog(
            onDismissRequest = { showStatusDialog = false },
            title = { Text("Update Membership Status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ACTIVE", "SUSPENDED", "TRANSFERRED", "INACTIVE").forEach { statusOption ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = selectedStatus == statusOption,
                                onClick = { selectedStatus = statusOption },
                            )
                            Text(statusOption)
                        }
                    }
                    KomsTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = "Permitted Phone",
                    )
                    KomsTextField(
                        value = editEmail,
                        onValueChange = { editEmail = it },
                        label = "Permitted Email",
                    )
                    KomsTextField(
                        value = statusReason,
                        onValueChange = { statusReason = it },
                        label = "Audit Reason (Optional)",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStatusDialog = false
                        viewModel.updateMembershipStatus(
                            dojoId = dojoId,
                            membershipId = membershipId,
                            newStatus = selectedStatus,
                            reason = statusReason,
                            phone = editPhone,
                            email = editEmail,
                        )
                    },
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showStatusDialog = false }) { Text("Cancel") }
            },
        )
    }
}
