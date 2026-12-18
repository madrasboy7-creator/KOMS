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
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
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
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.components.PendingApplicationCard
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer

private val applicationFilters = listOf("ALL", "PENDING", "NEEDS_CORRECTION", "APPROVED", "REJECTED")

@Composable
fun MasterApplicationsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    viewModel: MasterApplicationsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadApplications(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MasterApplicationsContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onFilterSelected = { status -> viewModel.loadApplications(dojoId, status) },
        onRetry = { viewModel.loadApplications(dojoId) },
        onOpenDetail = onOpenDetail,
    )
}

@Composable
fun MasterApplicationsContent(
    state: MasterApplicationsUiState,
    onNavigateBack: () -> Unit,
    onFilterSelected: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Registration Applications",
                subtitle = "Review & activate dojo memberships",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(applicationFilters) { filter ->
                    FilterChip(
                        selected = state.selectedStatus == filter,
                        onClick = { onFilterSelected(filter) },
                        label = { Text(filter.replace('_', ' ')) },
                    )
                }
            }

            when (val resource = state.resource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading applications...")
                is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = onRetry)
                is AsyncResource.Success -> {
                    val items = resource.data.data.items
                    if (items.isEmpty()) {
                        KomsEmptyState(
                            title = "No applications found",
                            message = "No registration applications match the selected status filter.",
                            icon = Icons.Default.Inbox,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (resource.data.isFromCache) {
                                item {
                                    KomsCachedDataBanner(resource.data.lastSyncedEpochMs, onRefresh = onRetry)
                                }
                            }
                            items(items, key = { it.id }) { app ->
                                PendingApplicationCard(
                                    application = app,
                                    onClick = { onOpenDetail(app.id) },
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
fun MasterApplicationDetailScreen(
    dojoId: String,
    applicationId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterApplicationsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId, applicationId) { viewModel.loadApplicationDetail(dojoId, applicationId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showApproveDialog by remember { mutableStateOf(false) }
    var showCorrectionDialog by remember { mutableStateOf(false) }
    var showRejectDialog by remember { mutableStateOf(false) }
    var approveNotes by remember { mutableStateOf("") }
    var correctionNotes by remember { mutableStateOf("") }
    var rejectReason by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Application Review",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        when (val detail = state.detailResource) {
            is AsyncResource.Loading, is AsyncResource.Idle ->
                KomsLoadingState("Loading application...", modifier = Modifier.padding(padding))
            is AsyncResource.Error ->
                KomsErrorState(
                    detail.message,
                    onRetry = { viewModel.loadApplicationDetail(dojoId, applicationId) },
                    modifier = Modifier.padding(padding),
                )
            is AsyncResource.Success -> {
                val app = detail.data
                val canReview = app.status == "PENDING" || app.status == "NEEDS_CORRECTION" || app.status == "UNDER_REVIEW"

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    state.decisionBanner?.let { banner ->
                        item {
                            Surface(
                                color = KomsSuccessContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = banner.message,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = KomsSuccess,
                                    )
                                    banner.membershipNumber?.let { num ->
                                        Text(
                                            text = "Generated Student ID: $num",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = KomsSuccess,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    state.decisionError?.let { err ->
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = app.applicantName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    MasterStatusBadge(app.status)
                                }
                                Text("Reference: ${app.referenceCode}", style = MaterialTheme.typography.labelLarge)
                                Text("Email: ${app.applicantEmail}", style = MaterialTheme.typography.bodyMedium)
                                Text("Phone: ${app.applicantPhone}", style = MaterialTheme.typography.bodyMedium)
                                app.dateOfBirth?.let { Text("Date of Birth: $it", style = MaterialTheme.typography.bodyMedium) }
                                app.guardianName?.let { Text("Guardian: $it", style = MaterialTheme.typography.bodyMedium) }
                                app.previousExperience?.let {
                                    Text("Prior Karate Experience: $it", style = MaterialTheme.typography.bodyMedium)
                                }
                                app.reviewNotes?.let {
                                    Text("Review Notes: $it", style = MaterialTheme.typography.bodySmall)
                                }
                                app.membership?.let { mem ->
                                    Text(
                                        text = "Activated Membership: ${mem.membershipNumber} (${mem.status})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = KomsSuccess,
                                    )
                                }
                            }
                        }
                    }

                    if (canReview) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                KomsPrimaryButton(
                                    text = "Approve & Activate Student Membership",
                                    onClick = { showApproveDialog = true },
                                    isLoading = state.isSubmittingDecision,
                                )
                                KomsSecondaryButton(
                                    text = "Request Correction",
                                    onClick = { showCorrectionDialog = true },
                                    enabled = !state.isSubmittingDecision,
                                )
                                KomsSecondaryButton(
                                    text = "Reject Application",
                                    onClick = { showRejectDialog = true },
                                    enabled = !state.isSubmittingDecision,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showApproveDialog) {
        AlertDialog(
            onDismissRequest = { showApproveDialog = false },
            title = { Text("Confirm Membership Approval") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Approving creates or activates an official student membership for this dojo and records an audit log.")
                    KomsTextField(
                        value = approveNotes,
                        onValueChange = { approveNotes = it },
                        label = "Review Notes (Optional)",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showApproveDialog = false
                        viewModel.approveApplication(dojoId, applicationId, approveNotes)
                    },
                ) {
                    Text("Approve")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApproveDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("Reject Registration Application") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Provide the reason for rejecting this registration application.")
                    KomsTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = "Rejection Reason *",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRejectDialog = false
                        viewModel.rejectApplication(dojoId, applicationId, rejectReason)
                    },
                ) {
                    Text("Reject")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showCorrectionDialog) {
        AlertDialog(
            onDismissRequest = { showCorrectionDialog = false },
            title = { Text("Request Application Correction") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Describe what the applicant must correct before approval.")
                    KomsTextField(
                        value = correctionNotes,
                        onValueChange = { correctionNotes = it },
                        label = "Correction Instructions *",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCorrectionDialog = false
                        viewModel.requestCorrection(dojoId, applicationId, correctionNotes)
                    },
                ) {
                    Text("Send Request")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCorrectionDialog = false }) { Text("Cancel") }
            },
        )
    }
}
