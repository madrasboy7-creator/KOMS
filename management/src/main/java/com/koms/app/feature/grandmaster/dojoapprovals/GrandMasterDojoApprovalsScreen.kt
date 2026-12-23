package com.koms.app.feature.grandmaster.dojoapprovals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import com.koms.app.core.network.GmDojoApplicationItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.RejectDojoAppRequestDto
import com.koms.app.core.network.ReviewDojoAppRequestDto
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
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmDojoApprovalsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val statusFilter: String = "PENDING",
    val items: List<GmDojoApplicationItemDto> = emptyList(),
    val selectedApp: GmDojoApplicationItemDto? = null,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterDojoApprovalsViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmDojoApprovalsUiState())
    val uiState: StateFlow<GmDojoApprovalsUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        val st = _uiState.value.statusFilter
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = apiService.getGmDojoApplications(status = st)
                _uiState.update { it.copy(isLoading = false, items = res.items) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun setFilter(status: String) {
        _uiState.update { it.copy(statusFilter = status) }
        load()
    }

    fun select(app: GmDojoApplicationItemDto?) = _uiState.update { it.copy(selectedApp = app) }

    fun approve(appId: String, notes: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                val res = apiService.approveGmDojoApplication(appId, ReviewDojoAppRequestDto(notes.ifBlank { null }))
                _uiState.update { it.copy(isBusy = false, selectedApp = null, message = "Dojo \"${res.dojoName}\" (${res.dojoCode}) approved and published.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun reject(appId: String, reason: String) {
        if (reason.isBlank()) {
            _uiState.update { it.copy(error = "Rejection reason is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                apiService.rejectGmDojoApplication(appId, RejectDojoAppRequestDto(reason))
                _uiState.update { it.copy(isBusy = false, selectedApp = null, message = "Dojo application rejected.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun requestCorrection(appId: String, reason: String) {
        if (reason.isBlank()) {
            _uiState.update { it.copy(error = "Correction note is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                apiService.requestCorrectionGmDojoApplication(appId, RejectDojoAppRequestDto(reason))
                _uiState.update { it.copy(isBusy = false, selectedApp = null, message = "Correction requested from applicant.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }
}

@Composable
fun GrandMasterDojoApprovalsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterDojoApprovalsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Dojo Approvals",
                subtitle = "Master-Submitted Dojo Registrations",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().background(KomsLightCanvas).padding(innerPadding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.message != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(state.message!!, color = KomsSuccess, modifier = Modifier.padding(10.dp))
                }
            }
            if (state.error != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                }
            }

            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PENDING", "NEEDS_CORRECTION", "APPROVED", "REJECTED", "ALL").forEach { st ->
                    FilterChip(selected = state.statusFilter == st, onClick = { viewModel.setFilter(st) }, label = { Text(st) })
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading dojo applications...")
                state.items.isEmpty() -> KomsEmptyState("No dojo applications", "Applications submitted by authorised Masters will appear here.")
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.items, key = { it.id }) { app ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text("${app.proposedName} (${app.proposedCode})", fontWeight = FontWeight.Bold, color = KomsObsidian, modifier = Modifier.weight(1f))
                                    GmStatusBadge(app.status, positive = app.status == "APPROVED", neutral = app.status == "PENDING")
                                }
                                Text("Master: ${app.masterName} (${app.masterEmail})", style = MaterialTheme.typography.bodySmall)
                                Text("Location: ${listOfNotNull(app.area, app.city, app.state, app.pinCode).joinToString(", ").ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                Text("Submitted: ${KomsDateFormatter.formatIsoTimestamp(app.submittedAt)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                                TextButton(onClick = { viewModel.select(app) }) { Text("Review Full Details") }
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedApp?.let { app ->
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.select(null) },
            title = { Text("${app.proposedName} (${app.proposedCode})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Applicant: ${app.masterName}", fontWeight = FontWeight.Bold)
                    if (!app.masterExperience.isNullOrBlank()) Text("Experience: ${app.masterExperience}", style = MaterialTheme.typography.bodySmall)
                    if (!app.trainedUnder.isNullOrBlank()) Text("Trained Under: ${app.trainedUnder}", style = MaterialTheme.typography.bodySmall)
                    if (!app.achievements.isNullOrBlank()) Text("Achievements: ${app.achievements}", style = MaterialTheme.typography.bodySmall)
                    if (!app.trainingTimings.isNullOrBlank()) Text("Timings: ${app.trainingTimings}", style = MaterialTheme.typography.bodySmall)
                    if (!app.entryFeeInr.isNullOrBlank() || !app.monthlyFeeInr.isNullOrBlank()) {
                        Text("Fees (INR): Entry ₹${app.entryFeeInr ?: "0"} • Monthly ₹${app.monthlyFeeInr ?: "0"}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Review / Correction Note") })
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (app.status != "APPROVED") {
                        TextButton(enabled = !state.isBusy, onClick = { viewModel.requestCorrection(app.id, notes) }) { Text("Correction", color = KomsWarmGold) }
                        TextButton(enabled = !state.isBusy, onClick = { viewModel.reject(app.id, notes) }) { Text("Reject", color = KomsAccentCrimson) }
                        TextButton(enabled = !state.isBusy, onClick = { viewModel.approve(app.id, notes) }) { Text("Approve", color = KomsSuccess) }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.select(null) }) { Text("Close") } },
        )
    }
}
