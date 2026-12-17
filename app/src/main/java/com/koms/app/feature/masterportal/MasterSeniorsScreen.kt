package com.koms.app.feature.masterportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PermissionToggleItem
import com.koms.app.ui.components.SeniorInstructorCard
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer

@Composable
fun MasterSeniorsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    onOpenPermissions: (String) -> Unit,
    viewModel: MasterSeniorsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadSeniors(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAssignDialog by remember { mutableStateOf(false) }
    var assignEmail by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Senior Instructors",
                subtitle = "Zero automatic privileges",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAssignDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Assign Senior")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            state.actionMessage?.let { msg ->
                Surface(
                    color = KomsSuccessContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(msg, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                }
            }
            state.actionError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }

            when (val resource = state.seniorsResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading Senior instructors...")
                is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadSeniors(dojoId) })
                is AsyncResource.Success -> {
                    val seniors = resource.data
                    if (seniors.isEmpty()) {
                        KomsEmptyState(
                            title = "No Senior instructors assigned",
                            message = "Tap + to assign an instructor to this dojo. New Seniors start with 0 permissions.",
                            icon = Icons.Default.Security,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(seniors, key = { it.assignmentId }) { senior ->
                                SeniorInstructorCard(
                                    senior = senior,
                                    onManagePermissions = { onOpenPermissions(senior.userId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAssignDialog) {
        AlertDialog(
            onDismissRequest = { showAssignDialog = false },
            title = { Text("Assign Senior to Dojo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("A newly assigned Senior instructor receives zero automatic permissions until you grant them explicitly.")
                    KomsTextField(
                        value = assignEmail,
                        onValueChange = { assignEmail = it },
                        label = "Registered Email *",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAssignDialog = false
                        viewModel.assignSenior(dojoId, assignEmail)
                    },
                ) { Text("Assign") }
            },
            dismissButton = {
                TextButton(onClick = { showAssignDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun MasterSeniorPermissionsScreen(
    dojoId: String,
    seniorUserId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterSeniorsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId, seniorUserId) { viewModel.preparePermissionEditor(dojoId, seniorUserId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    MasterSeniorPermissionsContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onTogglePermission = viewModel::togglePermission,
        onSavePermissions = { viewModel.savePermissions(dojoId, seniorUserId) },
        onRevokeSenior = {
            viewModel.revokeSenior(dojoId, seniorUserId)
            onNavigateBack()
        },
    )
}

@Composable
fun MasterSeniorPermissionsContent(
    state: MasterSeniorsUiState,
    onNavigateBack: () -> Unit,
    onTogglePermission: (String, Boolean) -> Unit,
    onSavePermissions: () -> Unit,
    onRevokeSenior: () -> Unit,
) {
    var showConfirmSave by remember { mutableStateOf(false) }
    var showConfirmRevoke by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Senior Permissions",
                subtitle = state.selectedSenior?.fullName ?: "Explicit grants only",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "New Senior assignments start with ZERO automatic privileges. Only explicitly toggled permissions below are granted and audited.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            state.actionMessage?.let { msg ->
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

            state.actionError?.let { err ->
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

            val grouped = state.permissionCatalog.groupBy { item ->
                when {
                    item.code.startsWith("APPLICATION") || item.code.startsWith("STUDENT") -> "Applications & Students"
                    item.code.startsWith("ATTENDANCE") -> "Attendance"
                    item.code.startsWith("FEE") -> "Manual INR Fees"
                    item.code.startsWith("GRADING") -> "Belt & Grading"
                    item.code.startsWith("EVENT") || item.code.startsWith("TOURNAMENT") -> "Events & Tournaments"
                    else -> "Announcements & Settings"
                }
            }

            grouped.forEach { (category, permissions) ->
                item {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(permissions, key = { it.id }) { perm ->
                    PermissionToggleItem(
                        permission = perm,
                        granted = state.draftPermissions.contains(perm.code),
                        onToggle = { enabled -> onTogglePermission(perm.code, enabled) },
                    )
                }
            }

            item {
                KomsPrimaryButton(
                    text = "Save Permission Grants (${state.draftPermissions.size})",
                    onClick = { showConfirmSave = true },
                    isLoading = state.isSubmitting,
                )
            }

            item {
                KomsSecondaryButton(
                    text = "Revoke Senior Assignment",
                    onClick = { showConfirmRevoke = true },
                    enabled = !state.isSubmitting,
                )
            }
        }
    }

    if (showConfirmSave) {
        AlertDialog(
            onDismissRequest = { showConfirmSave = false },
            title = { Text("Confirm Permission Update") },
            text = {
                Text("Grant ${state.draftPermissions.size} explicit permissions to ${state.selectedSenior?.fullName ?: "this Senior"}? Revoked permissions take effect immediately.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmSave = false
                        onSavePermissions()
                    },
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSave = false }) { Text("Cancel") }
            },
        )
    }

    if (showConfirmRevoke) {
        AlertDialog(
            onDismissRequest = { showConfirmRevoke = false },
            title = { Text("Revoke Senior Assignment") },
            text = { Text("Revoke this Senior's assignment from the dojo and clear all granted permissions?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmRevoke = false
                        onRevokeSenior()
                    },
                ) { Text("Revoke") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmRevoke = false }) { Text("Cancel") }
            },
        )
    }
}
