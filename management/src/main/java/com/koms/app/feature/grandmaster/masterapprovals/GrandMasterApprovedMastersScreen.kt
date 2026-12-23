package com.koms.app.feature.grandmaster.masterapprovals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.EditApprovedMasterRequestDto
import com.koms.app.core.network.GmMasterApplicationItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.SuspendOrReactivateMasterRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmApprovedMastersUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val filter: String = "APPROVED",
    val query: String = "",
    val items: List<GmMasterApplicationItemDto> = emptyList(),
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterApprovedMastersViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmApprovedMastersUiState())
    val uiState: StateFlow<GmApprovedMastersUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        val st = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = apiService.getGmMasterApplications(
                    status = st.filter,
                    query = st.query.trim().ifBlank { null },
                )
                _uiState.update { it.copy(isLoading = false, items = res.items) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun setFilter(f: String) { _uiState.update { it.copy(filter = f) }; load() }
    fun setQuery(q: String) { _uiState.update { it.copy(query = q) } }

    fun suspend(authId: String, remarks: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching { apiService.suspendGmMaster(authId, SuspendOrReactivateMasterRequestDto(remarks.ifBlank { null })) }
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, message = "Master account suspended.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) } }
        }
    }

    fun reactivate(authId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching { apiService.reactivateGmMaster(authId, SuspendOrReactivateMasterRequestDto()) }
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, message = "Master account reactivated.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) } }
        }
    }

    fun editMaster(authId: String, fullName: String, phone: String, qual: String, category: String, style: String, dojo: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching {
                apiService.editGmApprovedMaster(
                    authId,
                    EditApprovedMasterRequestDto(
                        fullName = fullName.trim().ifBlank { null },
                        phone = phone.trim().ifBlank { null },
                        qualification = qual.trim().ifBlank { null },
                        categoryName = category.trim().ifBlank { null },
                        styleName = style.trim().ifBlank { null },
                        dojoName = dojo.trim().ifBlank { null },
                    ),
                )
            }
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, message = "Approved Master details updated.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) } }
        }
    }
}

@Composable
fun GrandMasterApprovedMastersScreen(
    onNavigateBack: () -> Unit,
    onViewApplication: (String) -> Unit,
    viewModel: GrandMasterApprovedMastersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingMaster by remember { mutableStateOf<GmMasterApplicationItemDto?>(null) }
    var suspendingMaster by remember { mutableStateOf<GmMasterApplicationItemDto?>(null) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Approved Masters",
                subtitle = "Active & Suspended Dojo Masters",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = viewModel::load) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().background(KomsLightCanvas).padding(innerPadding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.message?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(it, color = KomsSuccess, modifier = Modifier.padding(10.dp))
                }
            }
            state.error?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(it, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                }
            }

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                label = { Text("Search Master Name, Email, Phone, or Dojo") },
                trailingIcon = { IconButton(onClick = viewModel::load) { Icon(Icons.Default.Search, contentDescription = "Search") } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.filter == "APPROVED", onClick = { viewModel.setFilter("APPROVED") }, label = { Text("Approved") })
                FilterChip(selected = state.filter == "SUSPENDED", onClick = { viewModel.setFilter("SUSPENDED") }, label = { Text("Suspended") })
            }

            when {
                state.isLoading -> KomsLoadingState("Loading Masters...")
                state.items.isEmpty() -> KomsEmptyState("No Masters found", "Approved Dojo Masters appear here.")
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.items, key = { it.id }) { m ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(m.fullName, fontWeight = FontWeight.Bold, color = KomsObsidian, modifier = Modifier.weight(1f))
                                    GmStatusBadge(if (m.accountActive && m.status == "APPROVED") "ACTIVE" else m.status, positive = m.accountActive && m.status == "APPROVED")
                                }
                                Text("${m.email} • ${m.phone ?: "—"}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                Text("Dojo: ${m.dojoName ?: "—"}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = KomsObsidian)
                                Text("Category: ${m.categoryName ?: "—"} • Style: ${m.styleName ?: "—"}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                                Text("Approved: ${m.reviewedAt?.let { KomsDateFormatter.formatIsoTimestamp(it) } ?: "—"}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { onViewApplication(m.id) }) { Text("View Application") }
                                        if (m.status == "APPROVED" && m.accountActive) {
                                            TextButton(onClick = { suspendingMaster = m }) { Text("Suspend", color = KomsAccentCrimson) }
                                        } else {
                                            TextButton(onClick = { viewModel.reactivate(m.id) }) { Text("Reactivate", color = KomsSuccess) }
                                        }
                                    }
                                    IconButton(onClick = { editingMaster = m }) { Icon(Icons.Default.Edit, contentDescription = "Edit permitted info") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    suspendingMaster?.let { target ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { suspendingMaster = null },
            title = { Text("Suspend ${target.fullName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Suspending revokes Master backend & login access immediately.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(reason, { reason = it }, label = { Text("Suspension Reason") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.suspend(target.id, reason)
                    suspendingMaster = null
                }) { Text("Suspend", color = KomsAccentCrimson) }
            },
            dismissButton = { TextButton(onClick = { suspendingMaster = null }) { Text("Cancel") } },
        )
    }

    editingMaster?.let { m ->
        var name by remember(m) { mutableStateOf(m.fullName) }
        var phone by remember(m) { mutableStateOf(m.phone.orEmpty()) }
        var qual by remember(m) { mutableStateOf(m.qualification.orEmpty()) }
        var cat by remember(m) { mutableStateOf(m.categoryName.orEmpty()) }
        var style by remember(m) { mutableStateOf(m.styleName.orEmpty()) }
        var dojo by remember(m) { mutableStateOf(m.dojoName.orEmpty()) }

        AlertDialog(
            onDismissRequest = { editingMaster = null },
            title = { Text("Edit Approved Master Info") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Master Name") })
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone") })
                    OutlinedTextField(qual, { qual = it }, label = { Text("Qualification / Dan Rank") })
                    OutlinedTextField(cat, { cat = it }, label = { Text("Category") })
                    OutlinedTextField(style, { style = it }, label = { Text("Style") })
                    OutlinedTextField(dojo, { dojo = it }, label = { Text("Dojo Name") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.editMaster(m.id, name, phone, qual, cat, style, dojo)
                    editingMaster = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingMaster = null }) { Text("Cancel") } },
        )
    }
}
