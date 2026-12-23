package com.koms.app.feature.grandmaster.gradings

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.koms.app.core.network.ApproveGradingProgressionRequestDto
import com.koms.app.core.network.CreateGmGradingEventRequestDto
import com.koms.app.core.network.GmGradingEventItemDto
import com.koms.app.core.network.GmGradingRecordItemDto
import com.koms.app.core.network.KomsApiService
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

data class GmGradingsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val selectedTab: Int = 0, // 0 = Grading Events, 1 = Belt Progressions
    val gradingEvents: List<GmGradingEventItemDto> = emptyList(),
    val gradingRecords: List<GmGradingRecordItemDto> = emptyList(),
    val showCreateDialog: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterGradingsViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmGradingsUiState())
    val uiState: StateFlow<GmGradingsUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = apiService.getGmGradings()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        gradingEvents = res.gradingEvents,
                        gradingRecords = res.gradingRecords,
                    )
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun selectTab(tab: Int) = _uiState.update { it.copy(selectedTab = tab) }
    fun toggleCreateDialog(show: Boolean) = _uiState.update { it.copy(showCreateDialog = show, error = null) }

    fun createGradingEvent(
        title: String,
        location: String,
        dateIso: String,
        description: String,
        isPublic: Boolean,
        notify: Boolean,
    ) {
        if (title.isBlank() || dateIso.isBlank()) {
            _uiState.update { it.copy(error = "Title and date are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                val d = dateIso.trim()
                val res = apiService.createGmGradingEvent(
                    CreateGmGradingEventRequestDto(
                        title = title.trim(),
                        location = location.trim().ifBlank { null },
                        description = description.trim().ifBlank { null },
                        startsAt = "${d}T09:00:00Z",
                        endsAt = "${d}T17:00:00Z",
                        isPublic = isPublic,
                        sendNotification = notify,
                    ),
                )
                val note = res.notificationSummary?.let { " | Notices queued: ${it.outboxQueued}" }.orEmpty()
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        showCreateDialog = false,
                        message = "Grading event created$note.",
                    )
                }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun decideProgression(recordId: String, approve: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                val res = apiService.approveGmGradingProgression(
                    recordId,
                    ApproveGradingProgressionRequestDto(approve = approve),
                )
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        message = if (res.passed) {
                            "Approved ${res.studentName} promotion to ${res.toBeltName}."
                        } else {
                            "Marked ${res.studentName} grading as not approved."
                        },
                    )
                }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }
}

@Composable
fun GrandMasterGradingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterGradingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Grading Management",
                subtitle = "Grading events, notices & belt progression approvals",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.toggleCreateDialog(true) },
                containerColor = KomsObsidian,
                contentColor = Color.White,
                shape = RoundedCornerShape(999.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New Grading", fontWeight = FontWeight.Bold) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KomsLightCanvas)
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = state.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    label = { Text("Grading Events (${state.gradingEvents.size})") },
                )
                FilterChip(
                    selected = state.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    label = { Text("Belt Progressions (${state.gradingRecords.size})") },
                )
            }

            if (state.message != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(state.message!!, color = KomsSuccess, modifier = Modifier.padding(10.dp))
                }
            }
            if (state.error != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading grading management...")
                state.selectedTab == 0 -> {
                    if (state.gradingEvents.isEmpty()) {
                        KomsEmptyState("No grading events", "Tap + New Grading to schedule an examination and notify dojos.")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.gradingEvents, key = { it.id }) { ev ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, GmSoftCardBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                            Text(ev.title, fontWeight = FontWeight.Bold, color = KomsObsidian, modifier = Modifier.weight(1f))
                                            GmStatusBadge(if (ev.isPublic) "PUBLIC" else "INTERNAL", positive = ev.isPublic)
                                        }
                                        Text(
                                            "${KomsDateFormatter.formatIsoDate(ev.startsAt)} • ${ev.location ?: "HQ / Designated Dojo"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF4A5568),
                                        )
                                        ev.description?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                        }
                                        Text(
                                            "Scope: ${ev.dojoName} • Registrations: ${ev.registrationsCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = KomsWarmGold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (state.gradingRecords.isEmpty()) {
                        KomsEmptyState("No grading records yet", "Assessed belt grading records from dojos will appear here.")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.gradingRecords, key = { it.id }) { rec ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color.White),
                                    border = BorderStroke(1.dp, GmSoftCardBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(rec.studentName, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                                Text("${rec.dojoName} • ${rec.membershipNumber}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4A5568))
                                            }
                                            GmStatusBadge(
                                                if (rec.isPromoted) "PROMOTED" else if (rec.passed) "PASSED" else "PENDING",
                                                positive = rec.isPromoted || rec.passed,
                                            )
                                        }
                                        Text(
                                            "${rec.fromBeltName} → ${rec.toBeltName} (${rec.gradingDate})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = KomsWarmGold,
                                        )
                                        Text("Assessed by: ${rec.assessedByName}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4A5568))
                                        if (!rec.isPromoted) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    enabled = !state.isBusy,
                                                    onClick = { viewModel.decideProgression(rec.id, true) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = KomsSuccess),
                                                ) { Text("Approve Promotion") }
                                                OutlinedButton(
                                                    enabled = !state.isBusy,
                                                    onClick = { viewModel.decideProgression(rec.id, false) },
                                                ) { Text("Reject", color = KomsAccentCrimson) }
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

    if (state.showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("2027-03-15") }
        var description by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(false) }
        var notify by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { viewModel.toggleCreateDialog(false) },
            title = { Text("Create Grading Event") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Grading Title *") })
                    OutlinedTextField(location, { location = it }, label = { Text("Location / Venue") })
                    OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") })
                    OutlinedTextField(description, { description = it }, label = { Text("Eligibility & Rules") })
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(isPublic, { isPublic = it }); Text("Publicly visible") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(notify, { notify = it }); Text("Publish Grading Notice (FCM)") }
                }
            },
            confirmButton = {
                TextButton(enabled = !state.isBusy, onClick = {
                    viewModel.createGradingEvent(title, location, date, description, isPublic, notify)
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { viewModel.toggleCreateDialog(false) }) { Text("Cancel") } },
        )
    }
}
