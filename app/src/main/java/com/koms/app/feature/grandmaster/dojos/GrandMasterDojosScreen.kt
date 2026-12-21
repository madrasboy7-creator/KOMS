package com.koms.app.feature.grandmaster.dojos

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
import androidx.compose.material.icons.filled.Search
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
import com.koms.app.domain.model.GmDojoDetailData
import com.koms.app.domain.model.GmDojoItem
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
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

data class GmDojosUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val query: String = "",
    val statusFilter: String = "all",
    val sort: String = "name_asc",
    val items: List<GmDojoItem> = emptyList(),
    val total: Int = 0,
    val error: String? = null,
    val message: String? = null,
    val showAddDialog: Boolean = false,
)

@HiltViewModel
class GrandMasterDojosViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmDojosUiState())
    val uiState: StateFlow<GmDojosUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.listDojos(query = s.query, status = s.statusFilter, sort = s.sort, page = 1, limit = 50)
                .onSuccess { page ->
                    _uiState.update { it.copy(isLoading = false, items = page.items, total = page.total) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
                }
        }
    }

    fun onQueryChange(q: String) {
        _uiState.update { it.copy(query = q) }
    }

    fun onStatusFilter(status: String) {
        _uiState.update { it.copy(statusFilter = status) }
        load()
    }

    fun toggleAddDialog(show: Boolean) {
        _uiState.update { it.copy(showAddDialog = show, error = null) }
    }

    fun createDojo(
        name: String,
        code: String,
        city: String,
        district: String,
        state: String,
        pinCode: String,
        address: String,
        contactNumber: String,
        email: String,
        trainingInfo: String,
    ) {
        if (name.isBlank() || code.isBlank()) {
            _uiState.update { it.copy(error = "Dojo name and code are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null, message = null) }
            repository.createDojo(
                name = name,
                code = code,
                address = address,
                city = city,
                district = district,
                state = state,
                pinCode = pinCode,
                contactNumber = contactNumber,
                email = email,
                trainingInfo = trainingInfo,
            ).onSuccess { created ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        showAddDialog = false,
                        message = "Dojo \"${created.name}\" (${created.code}) created.",
                    )
                }
                load()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isSubmitting = false, error = (err as? ApiException)?.apiError?.message ?: err.message)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrandMasterDojosScreen(
    onNavigateBack: () -> Unit,
    onOpenDojoDetail: (String) -> Unit,
    onRegisterDojo: () -> Unit = {},
    viewModel: GrandMasterDojosViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Dojos",
                subtitle = "${state.total} registered branches",
                onNavigateBack = onNavigateBack,
                actions = {
                    TextButton(onClick = onRegisterDojo) {
                        Text("Register", color = KomsWarmGold, fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { viewModel.toggleAddDialog(true) },
                containerColor = KomsObsidian,
                contentColor = androidx.compose.ui.graphics.Color.White,
                shape = RoundedCornerShape(999.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Add Dojo", fontWeight = FontWeight.Bold) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.message != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(state.message!!, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = { Text("Search name, code, city, or ID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::load) {
                    Icon(Icons.Default.Search, contentDescription = "Search")
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All", "active" to "Active", "inactive" to "Inactive").forEach { (key, label) ->
                    FilterChip(
                        selected = state.statusFilter == key,
                        onClick = { viewModel.onStatusFilter(key) },
                        label = { Text(label) },
                    )
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading dojos...")
                state.error != null && state.items.isEmpty() -> KomsErrorState(state.error!!, viewModel::load)
                state.items.isEmpty() -> KomsEmptyState("No dojos found", "Tap + to register a new dojo branch.")
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.items, key = { it.id }) { dojo ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenDojoDetail(dojo.id) },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(dojo.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        GmStatusBadge(if (dojo.isActive) "ACTIVE" else "INACTIVE", positive = dojo.isActive)
                                    }
                                    Text(
                                        text = "Code: ${dojo.code} • ${listOfNotNull(dojo.city, dojo.state).joinToString(", ").ifBlank { "Location not set" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Master: ${dojo.assignedMasterName ?: "Unassigned"}",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        Text(
                                            text = "${dojo.activeStudentCount} active students",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KomsWarmGold,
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

    if (state.showAddDialog) {
        AddDojoDialog(
            isSubmitting = state.isSubmitting,
            error = state.error,
            onDismiss = { viewModel.toggleAddDialog(false) },
            onSubmit = viewModel::createDojo,
        )
    }
}

@Composable
private fun AddDojoDialog(
    isSubmitting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, String, String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var pinCode by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var trainingInfo by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Dojo") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(name, { name = it }, label = { Text("Dojo Name *") }, singleLine = true)
                OutlinedTextField(code, { code = it }, label = { Text("Dojo Code * (e.g. MDD-01)") }, singleLine = true)
                OutlinedTextField(address, { address = it }, label = { Text("Address") })
                OutlinedTextField(city, { city = it }, label = { Text("City") }, singleLine = true)
                OutlinedTextField(district, { district = it }, label = { Text("District") }, singleLine = true)
                OutlinedTextField(state, { state = it }, label = { Text("State") }, singleLine = true)
                OutlinedTextField(pinCode, { pinCode = it }, label = { Text("PIN Code") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Contact Number") }, singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(trainingInfo, { trainingInfo = it }, label = { Text("Training Schedule / Info") })
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = { onSubmit(name, code, city, district, state, pinCode, address, phone, email, trainingInfo) },
            ) {
                Text(if (isSubmitting) "Creating..." else "Create Dojo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

data class GmDojoDetailUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val detail: GmDojoDetailData? = null,
    val message: String? = null,
    val error: String? = null,
    val showEditDialog: Boolean = false,
    val showStatusDialog: Boolean = false,
)

@HiltViewModel
class GrandMasterDojoDetailViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmDojoDetailUiState())
    val uiState: StateFlow<GmDojoDetailUiState> = _uiState.asStateFlow()

    private var currentDojoId: String? = null

    fun load(dojoId: String) {
        currentDojoId = dojoId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.getDojoDetail(dojoId)
                .onSuccess { d -> _uiState.update { it.copy(isLoading = false, detail = d) } }
                .onFailure { err -> _uiState.update { it.copy(isLoading = false, error = (err as? ApiException)?.apiError?.message ?: err.message) } }
        }
    }

    fun toggleEdit(show: Boolean) = _uiState.update { it.copy(showEditDialog = show) }
    fun toggleStatusDialog(show: Boolean) = _uiState.update { it.copy(showStatusDialog = show) }

    fun updateDojo(name: String, city: String, address: String, phone: String, email: String, trainingInfo: String) {
        val id = currentDojoId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            repository.updateDojo(id, name = name, city = city, address = address, contactNumber = phone, email = email, trainingInfo = trainingInfo)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, showEditDialog = false, message = "Dojo updated.") }
                    load(id)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
                }
        }
    }

    fun updateStatus(activate: Boolean, reason: String) {
        val id = currentDojoId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            repository.setDojoStatus(id, activate, reason)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            showStatusDialog = false,
                            message = if (activate) "Dojo activated." else "Dojo deactivated (all history preserved).",
                        )
                    }
                    load(id)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
                }
        }
    }
}

@Composable
fun GrandMasterDojoDetailScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterDojoDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(dojoId) { viewModel.load(dojoId) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = state.detail?.dojo?.name ?: "Dojo Details",
                subtitle = state.detail?.dojo?.code ?: "",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> KomsLoadingState("Loading dojo details...", Modifier.padding(innerPadding))
            state.detail == null -> KomsErrorState(state.error ?: "Unable to load dojo.", { viewModel.load(dojoId) }, Modifier.padding(innerPadding))
            else -> {
                val detail = state.detail!!
                val dojo = detail.dojo
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.message != null) {
                        Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(state.message!!, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                        }
                    }

                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text(dojo.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                GmStatusBadge(if (dojo.isActive) "ACTIVE" else "INACTIVE", positive = dojo.isActive)
                            }
                            Text("ID: ${dojo.id}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Code: ${dojo.code}", style = MaterialTheme.typography.bodyMedium)
                            Text("Address: ${listOfNotNull(dojo.address, dojo.city, dojo.district, dojo.state, dojo.pinCode).joinToString(", ").ifBlank { "Not specified" }}", style = MaterialTheme.typography.bodySmall)
                            if (!dojo.contactNumber.isNullOrBlank()) Text("Phone: ${dojo.contactNumber}", style = MaterialTheme.typography.bodySmall)
                            if (!dojo.email.isNullOrBlank()) Text("Email: ${dojo.email}", style = MaterialTheme.typography.bodySmall)
                            if (!dojo.trainingInfo.isNullOrBlank()) Text("Training: ${dojo.trainingInfo}", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Dojo Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Active Students: ${detail.activeStudents} / ${detail.totalStudents}", style = MaterialTheme.typography.bodyMedium)
                            Text("Pending Applications: ${detail.pendingApplications}", style = MaterialTheme.typography.bodyMedium)
                            Text("Active Seniors: ${detail.activeSeniors}", style = MaterialTheme.typography.bodyMedium)
                            Text("Attendance Rate: ${detail.attendancePercent}% (${detail.attendanceRecordsTotal} records)", style = MaterialTheme.typography.bodyMedium)
                            Text("Outstanding Fees (INR): ₹${detail.outstandingFeesInr}", style = MaterialTheme.typography.bodyMedium, color = KomsAccentCrimson)
                        }
                    }

                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Assigned Masters (${detail.masters.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (detail.masters.isEmpty()) {
                                Text("No active Master assigned yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                detail.masters.forEach { m ->
                                    Text("• ${m.fullName} (${m.email})", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        KomsPrimaryButton("Edit Dojo", onClick = { viewModel.toggleEdit(true) }, modifier = Modifier.weight(1f))
                        KomsSecondaryButton(
                            text = if (dojo.isActive) "Deactivate" else "Activate",
                            onClick = { viewModel.toggleStatusDialog(true) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (detail.recentActivity.isNotEmpty()) {
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Recent Activity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                detail.recentActivity.forEach { log ->
                                    Text("• ${log.action} — ${log.actorName} (${KomsDateFormatter.formatIsoTimestamp(log.createdAt)})", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                if (state.showEditDialog) {
                    var eName by remember { mutableStateOf(dojo.name) }
                    var eCity by remember { mutableStateOf(dojo.city.orEmpty()) }
                    var eAddr by remember { mutableStateOf(dojo.address.orEmpty()) }
                    var ePhone by remember { mutableStateOf(dojo.contactNumber.orEmpty()) }
                    var eEmail by remember { mutableStateOf(dojo.email.orEmpty()) }
                    var eTrain by remember { mutableStateOf(dojo.trainingInfo.orEmpty()) }
                    AlertDialog(
                        onDismissRequest = { viewModel.toggleEdit(false) },
                        title = { Text("Edit Dojo") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(eName, { eName = it }, label = { Text("Name") })
                                OutlinedTextField(eCity, { eCity = it }, label = { Text("City") })
                                OutlinedTextField(eAddr, { eAddr = it }, label = { Text("Address") })
                                OutlinedTextField(ePhone, { ePhone = it }, label = { Text("Phone") })
                                OutlinedTextField(eEmail, { eEmail = it }, label = { Text("Email") })
                                OutlinedTextField(eTrain, { eTrain = it }, label = { Text("Training Info") })
                            }
                        },
                        confirmButton = {
                            TextButton(enabled = !state.isBusy, onClick = { viewModel.updateDojo(eName, eCity, eAddr, ePhone, eEmail, eTrain) }) {
                                Text("Save")
                            }
                        },
                        dismissButton = { TextButton(onClick = { viewModel.toggleEdit(false) }) { Text("Cancel") } },
                    )
                }

                if (state.showStatusDialog) {
                    var reason by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { viewModel.toggleStatusDialog(false) },
                        title = { Text(if (dojo.isActive) "Deactivate Dojo?" else "Activate Dojo?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    if (dojo.isActive) {
                                        "Deactivating uses soft deactivation. All student, fee, attendance, grading, and audit records are preserved. New admissions will be blocked."
                                    } else {
                                        "Reactivating restores operational status and allows student admissions again."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                OutlinedTextField(reason, { reason = it }, label = { Text("Reason (optional)") })
                            }
                        },
                        confirmButton = {
                            TextButton(enabled = !state.isBusy, onClick = { viewModel.updateStatus(!dojo.isActive, reason) }) {
                                Text(if (dojo.isActive) "Deactivate" else "Activate")
                            }
                        },
                        dismissButton = { TextButton(onClick = { viewModel.toggleStatusDialog(false) }) { Text("Cancel") } },
                    )
                }
            }
        }
    }
}
