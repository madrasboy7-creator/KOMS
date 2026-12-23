package com.koms.app.feature.grandmaster.tournaments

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.AddGmTournamentCategoryRequestDto
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.CreateGmTournamentRequestDto
import com.koms.app.core.network.GmTournamentCandidateItemDto
import com.koms.app.core.network.GmTournamentItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.TournamentCandidateDecisionRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsLoadingState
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

data class GmTournamentsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val items: List<GmTournamentItemDto> = emptyList(),
    val showCreate: Boolean = false,
    val addCategoryForId: String? = null,
    val candidatesTournamentId: String? = null,
    val candidatesTitle: String = "",
    val candidates: List<GmTournamentCandidateItemDto> = emptyList(),
    val isLoadingCandidates: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterTournamentsViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmTournamentsUiState())
    val uiState: StateFlow<GmTournamentsUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = apiService.getGmTournaments()
                _uiState.update { it.copy(isLoading = false, items = res.items) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun toggleCreate(show: Boolean) = _uiState.update { it.copy(showCreate = show, error = null) }
    fun setCategoryTarget(id: String?) = _uiState.update { it.copy(addCategoryForId = id, error = null) }
    fun closeCandidates() = _uiState.update { it.copy(candidatesTournamentId = null, candidates = emptyList()) }

    fun openCandidates(tournamentId: String, title: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(candidatesTournamentId = tournamentId, candidatesTitle = title, isLoadingCandidates = true, error = null) }
            try {
                val res = apiService.getGmTournamentCandidates(tournamentId)
                _uiState.update { it.copy(isLoadingCandidates = false, candidates = res.items) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoadingCandidates = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun decideCandidate(tournamentId: String, participantId: String, decision: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                apiService.decideGmTournamentCandidate(
                    tournamentId,
                    participantId,
                    TournamentCandidateDecisionRequestDto(decision = decision),
                )
                val res = apiService.getGmTournamentCandidates(tournamentId)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        candidates = res.items,
                        message = "Candidate updated to $decision.",
                    )
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun create(title: String, venue: String, dateIso: String, desc: String, isPublic: Boolean, notify: Boolean) {
        if (title.isBlank()) {
            _uiState.update { it.copy(error = "Tournament title is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                val res = apiService.createGmTournament(
                    CreateGmTournamentRequestDto(
                        title = title.trim(),
                        venue = venue.trim().ifBlank { null },
                        description = desc.trim().ifBlank { null },
                        tournamentDate = dateIso.trim(),
                        isPublic = isPublic,
                        status = "SCHEDULED",
                        sendNotification = notify,
                        targetRoles = listOf("MASTER", "SENIOR", "STUDENT"),
                    ),
                )
                val note = res.notificationSummary?.let { " | Notifications queued: ${it.outboxQueued}" }.orEmpty()
                _uiState.update { it.copy(isBusy = false, showCreate = false, message = "Tournament created$note.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun addCategory(tournamentId: String, type: String, equipment: String?, divisionName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                apiService.addGmTournamentCategory(
                    tournamentId,
                    AddGmTournamentCategoryRequestDto(
                        categoryType = type,
                        kobudoEquipment = if (type == "KOBUDO") equipment else null,
                        divisionName = divisionName.trim(),
                    ),
                )
                _uiState.update { it.copy(isBusy = false, addCategoryForId = null, message = "Division added (5-judge scoring rules preserved).") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }
}

@Composable
fun GrandMasterTournamentsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterTournamentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Tournaments",
                subtitle = "Kata, Kumite & Kobudo (5-Judge Scoring)",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.toggleCreate(true) },
                containerColor = KomsObsidian,
                contentColor = Color.White,
                shape = RoundedCornerShape(999.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New Tournament", fontWeight = FontWeight.Bold) },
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
            when {
                state.isLoading -> KomsLoadingState("Loading tournaments...")
                state.items.isEmpty() -> KomsEmptyState("No tournaments scheduled", "Tap + New Tournament to create a championship.")
                else -> LazyColumn(contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.items, key = { it.id }) { t ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(t.title, fontWeight = FontWeight.Bold, color = KomsObsidian, modifier = Modifier.weight(1f))
                                    GmStatusBadge(t.status, positive = t.status == "SCHEDULED" || t.status == "ACTIVE")
                                }
                                Text("${KomsDateFormatter.formatIsoDate(t.tournamentDate)} • ${t.venue ?: "Venue TBD"}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                t.categories.forEach { c ->
                                    Text(
                                        "• ${c.divisionName} (${c.categoryType}${if (c.kobudoEquipment != null) ": ${c.kobudoEquipment}" else ""}) — ${c.judgeCount}/5 judges",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KomsWarmGold,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { viewModel.setCategoryTarget(t.id) }) {
                                        Text("+ Add Category")
                                    }
                                    TextButton(onClick = { viewModel.openCandidates(t.id, t.title) }) {
                                        Text("Review Candidates")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showCreate) {
        var title by remember { mutableStateOf("") }
        var venue by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("2027-02-20") }
        var desc by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(true) }
        var notify by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { viewModel.toggleCreate(false) },
            title = { Text("Create Tournament") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title *") })
                    OutlinedTextField(venue, { venue = it }, label = { Text("Venue") })
                    OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") })
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") })
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(isPublic, { isPublic = it }); Text("Publicly visible") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(notify, { notify = it }); Text("Queue Notification Outbox") }
                }
            },
            confirmButton = {
                TextButton(enabled = !state.isBusy, onClick = { viewModel.create(title, venue, date, desc, isPublic, notify) }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { viewModel.toggleCreate(false) }) { Text("Cancel") } },
        )
    }

    state.addCategoryForId?.let { tid ->
        var type by remember { mutableStateOf("KATA") }
        var equipment by remember { mutableStateOf("BO") }
        var division by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.setCategoryTarget(null) },
            title = { Text("Add Tournament Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("KATA", "KUMITE", "KOBUDO").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                        }
                    }
                    if (type == "KOBUDO") {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("NUNCHAKU", "SAI", "BO", "TEKKO").forEach { eq ->
                                FilterChip(selected = equipment == eq, onClick = { equipment = eq }, label = { Text(eq, style = MaterialTheme.typography.labelSmall) })
                            }
                        }
                    }
                    OutlinedTextField(division, { division = it }, label = { Text("Division Name *") })
                }
            },
            confirmButton = {
                TextButton(enabled = !state.isBusy && division.isNotBlank(), onClick = { viewModel.addCategory(tid, type, if (type == "KOBUDO") equipment else null, division) }) { Text("Add Division") }
            },
            dismissButton = { TextButton(onClick = { viewModel.setCategoryTarget(null) }) { Text("Cancel") } },
        )
    }

    state.candidatesTournamentId?.let { tid ->
        AlertDialog(
            onDismissRequest = { viewModel.closeCandidates() },
            title = { Text("Candidates • ${state.candidatesTitle}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        state.isLoadingCandidates -> Text("Loading submitted candidates...")
                        state.candidates.isEmpty() -> Text("No candidates submitted for this tournament yet.")
                        else -> state.candidates.forEach { c ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, GmSoftCardBorder),
                                color = Color.White,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${c.studentName} (${c.beltName})", fontWeight = FontWeight.Bold, color = KomsObsidian)
                                    Text("${c.dojoName} • ${c.divisionName} [${c.status}]", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4A5568))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(enabled = !state.isBusy, onClick = { viewModel.decideCandidate(tid, c.id, "APPROVED") }) { Text("Approve") }
                                        TextButton(enabled = !state.isBusy, onClick = { viewModel.decideCandidate(tid, c.id, "CHANGES_REQUESTED") }) { Text("Changes") }
                                        TextButton(enabled = !state.isBusy, onClick = { viewModel.decideCandidate(tid, c.id, "REJECTED") }) { Text("Reject") }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.closeCandidates() }) { Text("Close") }
            },
        )
    }
}
