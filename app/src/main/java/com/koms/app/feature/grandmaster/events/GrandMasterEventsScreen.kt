package com.koms.app.feature.grandmaster.events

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
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.CreateGmEventRequestDto
import com.koms.app.core.network.GmEventItemDto
import com.koms.app.core.network.KomsApiService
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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmEventsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val items: List<GmEventItemDto> = emptyList(),
    val showCreate: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterEventsViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmEventsUiState())
    val uiState: StateFlow<GmEventsUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = apiService.getGmEvents()
                _uiState.update { it.copy(isLoading = false, items = res.items) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun toggleCreate(show: Boolean) = _uiState.update { it.copy(showCreate = show, error = null) }

    fun create(title: String, desc: String, type: String, location: String, startIso: String, endIso: String, isPublic: Boolean, notify: Boolean, roles: List<String>) {
        if (title.isBlank()) {
            _uiState.update { it.copy(error = "Event title is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                val res = apiService.createGmEvent(
                    CreateGmEventRequestDto(
                        title = title.trim(),
                        description = desc.trim().ifBlank { null },
                        eventType = type.trim().ifBlank { "SEMINAR" },
                        location = location.trim().ifBlank { null },
                        startsAt = startIso.trim(),
                        endsAt = endIso.trim(),
                        isPublic = isPublic,
                        sendNotification = notify,
                        targetRoles = roles,
                    ),
                )
                val note = res.notificationSummary?.let { " | Notifications queued: ${it.outboxQueued} (${it.pushDeliveryStatus})" }.orEmpty()
                _uiState.update { it.copy(isBusy = false, showCreate = false, message = "Event created$note.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }
}

@Composable
fun GrandMasterEventsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterEventsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Organisation Events",
                subtitle = "Seminars, Camps & Workshops",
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
                text = { Text("New Event", fontWeight = FontWeight.Bold) },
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
                state.isLoading -> KomsLoadingState("Loading events...")
                state.items.isEmpty() -> KomsEmptyState("No organisation events", "Tap + New Event to publish a seminar or camp.")
                else -> LazyColumn(contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.items, key = { it.id }) { e ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(e.title, fontWeight = FontWeight.Bold, color = KomsObsidian, modifier = Modifier.weight(1f))
                                    GmStatusBadge(if (e.isPublic) "PUBLIC" else "INTERNAL", positive = e.isPublic)
                                }
                                Text("${e.eventType} • ${e.dojoName}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                Text("${KomsDateFormatter.formatIsoTimestamp(e.startsAt)}${if (!e.location.isNullOrBlank()) " • ${e.location}" else ""}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showCreate) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("SEMINAR") }
        var loc by remember { mutableStateOf("") }
        var startIso by remember { mutableStateOf("2027-01-25T09:00:00Z") }
        var endIso by remember { mutableStateOf("2027-01-25T17:00:00Z") }
        var isPublic by remember { mutableStateOf(true) }
        var notify by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { viewModel.toggleCreate(false) },
            title = { Text("Create Organisation Event") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title *") })
                    OutlinedTextField(type, { type = it }, label = { Text("Category (SEMINAR/CAMP/GRADING)") })
                    OutlinedTextField(loc, { loc = it }, label = { Text("Venue") })
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, minLines = 2)
                    OutlinedTextField(startIso, { startIso = it }, label = { Text("Start (ISO-8601 UTC)") })
                    OutlinedTextField(endIso, { endIso = it }, label = { Text("End (ISO-8601 UTC)") })
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(isPublic, { isPublic = it }); Text("Publish to Public Portal") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(notify, { notify = it }); Text("Queue Notification Outbox") }
                }
            },
            confirmButton = {
                TextButton(enabled = !state.isBusy, onClick = { viewModel.create(title, desc, type, loc, startIso, endIso, isPublic, notify, listOf("MASTER", "SENIOR", "STUDENT")) }) {
                    Text(if (state.isBusy) "Saving..." else "Publish")
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.toggleCreate(false) }) { Text("Cancel") } },
        )
    }
}
