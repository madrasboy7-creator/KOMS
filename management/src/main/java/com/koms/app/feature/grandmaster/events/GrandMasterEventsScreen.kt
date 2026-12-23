package com.koms.app.feature.grandmaster.events

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.CreateGmEventRequestDto
import com.koms.app.core.network.GmEventItemDto
import com.koms.app.core.network.GmMediaItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.UpdateGmEventRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.feature.grandmaster.cms.GmMediaPickerDialog
import com.koms.app.feature.grandmaster.cms.GmRemoteImagePreview
import com.koms.app.feature.grandmaster.cms.readAndValidatePickedImage
import com.koms.app.feature.grandmaster.cms.uploadImageToSupabaseMedia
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

data class GmEventsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val items: List<GmEventItemDto> = emptyList(),
    val mediaItems: List<GmMediaItemDto> = emptyList(),
    val showCreate: Boolean = false,
    val editingItem: GmEventItemDto? = null,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterEventsViewModel @Inject constructor(
    val apiService: KomsApiService,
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
                val media = runCatching { apiService.getGmMedia().items }.getOrDefault(emptyList())
                _uiState.update { it.copy(isLoading = false, items = res.items, mediaItems = media) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun toggleCreate(show: Boolean) = _uiState.update { it.copy(showCreate = show, editingItem = null, error = null) }
    fun openEdit(item: GmEventItemDto?) = _uiState.update { it.copy(editingItem = item, showCreate = false, error = null) }

    fun saveEvent(
        existingId: String?,
        title: String,
        desc: String,
        type: String,
        loc: String,
        startIso: String,
        endIso: String,
        bannerUrl: String,
        regInfo: String,
        contactInfo: String,
        status: String,
        isPublic: Boolean,
        notify: Boolean,
    ) {
        if (title.isBlank()) {
            _uiState.update { it.copy(error = "Event name is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                if (existingId == null) {
                    val res = apiService.createGmEvent(
                        CreateGmEventRequestDto(
                            title = title.trim(),
                            description = desc.trim().ifBlank { null },
                            eventType = type.trim().ifBlank { "SEMINAR" },
                            location = loc.trim().ifBlank { null },
                            startsAt = startIso.trim(),
                            endsAt = endIso.trim(),
                            isPublic = status == "PUBLISHED" && isPublic,
                            bannerUrl = bannerUrl.trim().ifBlank { null },
                            registrationInfo = regInfo.trim().ifBlank { null },
                            contactInfo = contactInfo.trim().ifBlank { null },
                            status = status,
                            sendNotification = notify,
                            targetRoles = listOf("MASTER", "SENIOR", "STUDENT"),
                        ),
                    )
                    val note = res.notificationSummary?.let { " | Queued: ${it.outboxQueued} (${it.pushDeliveryStatus})" }.orEmpty()
                    _uiState.update { it.copy(isBusy = false, showCreate = false, message = "Event saved$note.") }
                } else {
                    apiService.updateGmEvent(
                        existingId,
                        UpdateGmEventRequestDto(
                            title = title.trim(),
                            description = desc.trim().ifBlank { null },
                            location = loc.trim().ifBlank { null },
                            startsAt = startIso.trim(),
                            endsAt = endIso.trim(),
                            isPublic = status == "PUBLISHED" && isPublic,
                            bannerUrl = bannerUrl.trim().ifBlank { null },
                            registrationInfo = regInfo.trim().ifBlank { null },
                            contactInfo = contactInfo.trim().ifBlank { null },
                            status = status,
                            sendNotification = notify,
                        ),
                    )
                    _uiState.update { it.copy(isBusy = false, editingItem = null, message = "Event updated.") }
                }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun togglePublish(item: GmEventItemDto) {
        val nextStatus = if (item.status == "PUBLISHED" && item.isPublic) "UNPUBLISHED" else "PUBLISHED"
        viewModelScope.launch {
            runCatching {
                apiService.updateGmEvent(
                    item.id,
                    UpdateGmEventRequestDto(status = nextStatus, isPublic = nextStatus == "PUBLISHED"),
                )
            }
                .onSuccess {
                    _uiState.update { it.copy(message = "Event \"${item.title}\" set to $nextStatus.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            runCatching { apiService.deleteGmEvent(eventId) }
                .onSuccess {
                    _uiState.update { it.copy(message = "Event deleted.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }
}

@Composable
fun GrandMasterEventsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterEventsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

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
            when {
                state.isLoading -> KomsLoadingState("Loading events...")
                state.items.isEmpty() -> KomsEmptyState("No organisation events", "Tap + New Event to publish a seminar or camp.")
                else -> LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.items, key = { it.id }) { e ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                e.bannerUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                    GmRemoteImagePreview(url, e.title, Modifier.fillMaxWidth().height(110.dp))
                                }
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(e.title, fontWeight = FontWeight.Bold, color = KomsObsidian, modifier = Modifier.weight(1f))
                                    GmStatusBadge(e.status, positive = e.status == "PUBLISHED" && e.isPublic)
                                }
                                Text("${e.eventType} • ${e.dojoName}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                Text("${KomsDateFormatter.formatIsoTimestamp(e.startsAt)}${if (!e.location.isNullOrBlank()) " • ${e.location}" else ""}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                                e.registrationInfo?.takeIf { it.isNotBlank() }?.let { Text("Registration: $it", style = MaterialTheme.typography.bodySmall) }
                                e.contactInfo?.takeIf { it.isNotBlank() }?.let { Text("Contact: $it", style = MaterialTheme.typography.bodySmall) }
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    TextButton(onClick = { viewModel.togglePublish(e) }) {
                                        Text(if (e.status == "PUBLISHED" && e.isPublic) "Unpublish" else "Publish")
                                    }
                                    Row {
                                        IconButton(onClick = { viewModel.openEdit(e) }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                                        IconButton(onClick = { viewModel.deleteEvent(e.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = KomsAccentCrimson) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showCreate || state.editingItem != null) {
        val editing = state.editingItem
        var title by remember(editing) { mutableStateOf(editing?.title.orEmpty()) }
        var desc by remember(editing) { mutableStateOf(editing?.description.orEmpty()) }
        var type by remember(editing) { mutableStateOf(editing?.eventType ?: "SEMINAR") }
        var loc by remember(editing) { mutableStateOf(editing?.location.orEmpty()) }
        var startIso by remember(editing) { mutableStateOf(editing?.startsAt ?: "2027-01-25T09:00:00Z") }
        var endIso by remember(editing) { mutableStateOf(editing?.endsAt ?: "2027-01-25T17:00:00Z") }
        var bannerUrl by remember(editing) { mutableStateOf(editing?.bannerUrl.orEmpty()) }
        var regInfo by remember(editing) { mutableStateOf(editing?.registrationInfo.orEmpty()) }
        var contactInfo by remember(editing) { mutableStateOf(editing?.contactInfo.orEmpty()) }
        var status by remember(editing) { mutableStateOf(editing?.status ?: "PUBLISHED") }
        var isPublic by remember(editing) { mutableStateOf(editing?.isPublic ?: true) }
        var notify by remember { mutableStateOf(false) }
        var showMediaPicker by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { viewModel.toggleCreate(false) },
            title = { Text(if (editing == null) "Create Event" else "Edit Event") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Event Name *") })
                    OutlinedTextField(type, { type = it }, label = { Text("Category (SEMINAR/CAMP/GRADING)") })
                    OutlinedTextField(loc, { loc = it }, label = { Text("Venue") })
                    OutlinedTextField(desc, { desc = it }, label = { Text("Event Description") }, minLines = 2)
                    OutlinedTextField(bannerUrl, { bannerUrl = it }, label = { Text("Event Banner URL") })
                    OutlinedButton(onClick = { showMediaPicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Event Banner") }
                    OutlinedTextField(startIso, { startIso = it }, label = { Text("Start Date/Time (ISO-8601 UTC)") })
                    OutlinedTextField(endIso, { endIso = it }, label = { Text("End Date/Time (ISO-8601 UTC)") })
                    OutlinedTextField(regInfo, { regInfo = it }, label = { Text("Registration Information") })
                    OutlinedTextField(contactInfo, { contactInfo = it }, label = { Text("Contact Information") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PUBLISHED", "DRAFT", "UNPUBLISHED").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(isPublic, { isPublic = it }); Text("Publish to Public Portal") }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(notify, { notify = it }); Text("Send Push/Outbox Notification") }
                }
            },
            confirmButton = {
                TextButton(enabled = !state.isBusy, onClick = {
                    viewModel.saveEvent(editing?.id, title, desc, type, loc, startIso, endIso, bannerUrl, regInfo, contactInfo, status, isPublic, notify)
                }) {
                    Text(if (state.isBusy) "Saving..." else "Save")
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.toggleCreate(false) }) { Text("Cancel") } },
        )

        if (showMediaPicker) {
            GmMediaPickerDialog(
                mediaItems = state.mediaItems,
                onDismiss = { showMediaPicker = false },
                onSelectUrl = { url -> bannerUrl = url; showMediaPicker = false },
                onUploadUri = { uri ->
                    readAndValidatePickedImage(context, uri).mapCatching { payload ->
                        uploadImageToSupabaseMedia(viewModel.apiService, "organisation-assets", "events", payload).getOrThrow()
                    }
                },
            )
        }
    }
}
