package com.koms.app.feature.grandmaster.masters

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.GmDojoItem
import com.koms.app.domain.model.GmEligibleUser
import com.koms.app.domain.model.GmMasterAssignmentItem
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmMastersUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val statusFilter: String = "active",
    val assignments: List<GmMasterAssignmentItem> = emptyList(),
    val activeDojos: List<GmDojoItem> = emptyList(),
    val eligibleUsers: List<GmEligibleUser> = emptyList(),
    val message: String? = null,
    val error: String? = null,
    val showAssignDialog: Boolean = false,
    val reassignTarget: GmMasterAssignmentItem? = null,
    val revokeTarget: GmMasterAssignmentItem? = null,
)

@HiltViewModel
class GrandMasterMastersViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmMastersUiState())
    val uiState: StateFlow<GmMastersUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        val status = _uiState.value.statusFilter
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val mRes = repository.listMasters(status = status, limit = 50)
            val dRes = repository.listDojos(status = "active", limit = 50)
            mRes.onSuccess { page ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        assignments = page.items,
                        activeDojos = dRes.getOrNull()?.items.orEmpty(),
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
            }
        }
    }

    fun setFilter(status: String) {
        _uiState.update { it.copy(statusFilter = status) }
        load()
    }

    fun openAssignDialog() {
        _uiState.update { it.copy(showAssignDialog = true, error = null) }
        searchEligible("")
    }

    fun closeAssignDialog() = _uiState.update { it.copy(showAssignDialog = false) }

    fun searchEligible(q: String) {
        viewModelScope.launch {
            repository.listEligibleUsers(query = q, limit = 30)
                .onSuccess { page -> _uiState.update { it.copy(eligibleUsers = page.items) } }
                .onFailure { err -> _uiState.update { it.copy(error = (err as? ApiException)?.apiError?.message ?: err.message) } }
        }
    }

    fun assign(userId: String, dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            repository.assignMaster(userId, dojoId)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, showAssignDialog = false, message = msg) }
                    load()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
                }
        }
    }

    fun setReassignTarget(item: GmMasterAssignmentItem?) = _uiState.update { it.copy(reassignTarget = item, error = null) }
    fun setRevokeTarget(item: GmMasterAssignmentItem?) = _uiState.update { it.copy(revokeTarget = item, error = null) }

    fun reassign(assignmentId: String, targetDojoId: String, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            repository.reassignMaster(assignmentId, targetDojoId, reason)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, reassignTarget = null, message = msg) }
                    load()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
                }
        }
    }

    fun revoke(assignmentId: String, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            repository.revokeMaster(assignmentId, reason)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, revokeTarget = null, message = msg) }
                    load()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
                }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrandMasterMastersScreen(
    onNavigateBack: () -> Unit,
    onRegisterMaster: () -> Unit = {},
    viewModel: GrandMasterMastersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Masters",
                subtitle = "Appointments & Dojo Assignments",
                onNavigateBack = onNavigateBack,
                actions = {
                    TextButton(onClick = onRegisterMaster) {
                        Text("Create New", color = KomsWarmGold, fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = viewModel::openAssignDialog,
                containerColor = KomsObsidian,
                contentColor = androidx.compose.ui.graphics.Color.White,
                shape = RoundedCornerShape(999.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Master", fontWeight = FontWeight.Bold) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.message != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(state.message!!, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                }
            }
            if (state.error != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                listOf("active" to "Active", "revoked" to "Revoked History", "all" to "All").forEach { (key, label) ->
                    FilterChip(
                        selected = state.statusFilter == key,
                        onClick = { viewModel.setFilter(key) },
                        label = { Text(label) },
                    )
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading Master directory...")
                state.assignments.isEmpty() -> KomsEmptyState("No Master assignments", "Tap + to appoint an eligible user as a Dojo Master.")
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.assignments, key = { it.assignmentId }) { item ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text(item.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        GmStatusBadge(if (item.isActive) "ACTIVE" else "REVOKED", positive = item.isActive)
                                    }
                                    Text(item.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Dojo: ${item.dojoName ?: "—"} ${if (item.dojoCode != null) "(${item.dojoCode})" else ""}", style = MaterialTheme.typography.bodyMedium)
                                    Text("Assigned: ${KomsDateFormatter.formatIsoTimestamp(item.assignedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!item.revocationReason.isNullOrBlank()) {
                                        Text("Reason: ${item.revocationReason}", style = MaterialTheme.typography.bodySmall, color = KomsAccentCrimson)
                                    }
                                    if (item.isActive) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            TextButton(onClick = { viewModel.setReassignTarget(item) }) {
                                                Text("Reassign", color = KomsWarmGold)
                                            }
                                            TextButton(onClick = { viewModel.setRevokeTarget(item) }) {
                                                Text("Revoke", color = KomsAccentCrimson)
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

    if (state.showAssignDialog) {
        var search by remember { mutableStateOf("") }
        var selectedUserId by remember { mutableStateOf<String?>(null) }
        var selectedDojoId by remember { mutableStateOf<String?>(state.activeDojos.firstOrNull()?.id) }

        AlertDialog(
            onDismissRequest = viewModel::closeAssignDialog,
            title = { Text("Appoint Dojo Master") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(search, { search = it }, label = { Text("Search user name/email") }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.searchEligible(search) }) { Text("Find") }
                    }
                    Text("1. Select Eligible Account:", style = MaterialTheme.typography.labelLarge)
                    state.eligibleUsers.take(8).forEach { u ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedUserId == u.userId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable { selectedUserId = u.userId },
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(u.fullName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text("${u.email} • ${u.currentRolesSummary}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Text("2. Select Active Dojo:", style = MaterialTheme.typography.labelLarge)
                    state.activeDojos.forEach { d ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedDojoId == d.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable { selectedDojoId = d.id },
                        ) {
                            Text("${d.name} (${d.code})", modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isBusy && selectedUserId != null && selectedDojoId != null,
                    onClick = { viewModel.assign(selectedUserId!!, selectedDojoId!!) },
                ) {
                    Text(if (state.isBusy) "Assigning..." else "Confirm Appointment")
                }
            },
            dismissButton = { TextButton(onClick = viewModel::closeAssignDialog) { Text("Cancel") } },
        )
    }

    state.reassignTarget?.let { target ->
        var selectedDojoId by remember { mutableStateOf(state.activeDojos.firstOrNull { it.id != target.dojoId }?.id) }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.setReassignTarget(null) },
            title = { Text("Reassign ${target.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.activeDojos.filter { it.id != target.dojoId }.forEach { d ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedDojoId == d.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable { selectedDojoId = d.id },
                        ) {
                            Text("${d.name} (${d.code})", modifier = Modifier.padding(10.dp))
                        }
                    }
                    OutlinedTextField(reason, { reason = it }, label = { Text("Reason (optional)") })
                }
            },
            confirmButton = {
                TextButton(enabled = !state.isBusy && selectedDojoId != null, onClick = { viewModel.reassign(target.assignmentId, selectedDojoId!!, reason) }) {
                    Text("Confirm Reassign")
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.setReassignTarget(null) }) { Text("Cancel") } },
        )
    }

    state.revokeTarget?.let { target ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.setRevokeTarget(null) },
            title = { Text("Revoke Master Assignment?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Revokes ${target.fullName}'s Master access for ${target.dojoName}. History is preserved.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(reason, { reason = it }, label = { Text("Revocation reason") })
                }
            },
            confirmButton = {
                TextButton(enabled = !state.isBusy, onClick = { viewModel.revoke(target.assignmentId, reason) }) {
                    Text("Revoke", color = KomsAccentCrimson)
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.setRevokeTarget(null) }) { Text("Cancel") } },
        )
    }
}
