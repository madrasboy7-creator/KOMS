package com.koms.app.feature.grandmaster.announcements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.koms.app.core.network.ApiException
import com.koms.app.core.network.CreateGmAnnouncementRequestDto
import com.koms.app.core.network.GmAnnouncementDto
import com.koms.app.core.network.GmMediaItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.UpdateGmAnnouncementRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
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

data class GmAnnouncementsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val statusFilter: String = "ALL",
    val items: List<GmAnnouncementDto> = emptyList(),
    val mediaItems: List<GmMediaItemDto> = emptyList(),
    val showCreateDialog: Boolean = false,
    val editingItem: GmAnnouncementDto? = null,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterAnnouncementsViewModel @Inject constructor(
    val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmAnnouncementsUiState())
    val uiState: StateFlow<GmAnnouncementsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        val filter = _uiState.value.statusFilter
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val page = apiService.getGrandMasterAnnouncements(status = filter, limit = 50)
                val media = runCatching { apiService.getGmMedia().items }.getOrDefault(emptyList())
                _uiState.update { it.copy(isLoading = false, items = page.items, mediaItems = media) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun setFilter(status: String) {
        _uiState.update { it.copy(statusFilter = status) }
        load()
    }

    fun toggleCreate(show: Boolean) = _uiState.update { it.copy(showCreateDialog = show, editingItem = null, error = null) }
    fun openEdit(item: GmAnnouncementDto?) = _uiState.update { it.copy(editingItem = item, showCreateDialog = false, error = null) }

    fun saveAnnouncement(
        existingId: String?,
        title: String,
        shortDesc: String,
        body: String,
        coverUrl: String,
        category: String,
        status: String,
        isPublic: Boolean,
        scheduledAt: String,
        expiresAt: String,
        targetRoles: List<String>,
    ) {
        if (title.isBlank() || body.isBlank()) {
            _uiState.update { it.copy(error = "Title and full description are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                if (existingId == null) {
                    apiService.createGrandMasterAnnouncement(
                        CreateGmAnnouncementRequestDto(
                            title = title.trim(),
                            shortDescription = shortDesc.trim().ifBlank { null },
                            body = body.trim(),
                            coverImageUrl = coverUrl.trim().ifBlank { null },
                            category = category.trim().ifBlank { "GENERAL" },
                            status = status,
                            isPublic = if (status == "PUBLISHED") isPublic else false,
                            targetRoles = targetRoles,
                            scheduledAt = scheduledAt.trim().ifBlank { null },
                            expiresAt = expiresAt.trim().ifBlank { null },
                        ),
                    )
                } else {
                    apiService.updateGrandMasterAnnouncement(
                        existingId,
                        UpdateGmAnnouncementRequestDto(
                            title = title.trim(),
                            shortDescription = shortDesc.trim().ifBlank { null },
                            body = body.trim(),
                            coverImageUrl = coverUrl.trim().ifBlank { null },
                            category = category.trim().ifBlank { "GENERAL" },
                            status = status,
                            isPublic = if (status == "PUBLISHED") isPublic else false,
                            scheduledAt = scheduledAt.trim().ifBlank { null },
                            expiresAt = expiresAt.trim().ifBlank { null },
                        ),
                    )
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        showCreateDialog = false,
                        editingItem = null,
                        message = "Announcement saved ($status).",
                    )
                }
                load()
            } catch (t: Throwable) {
                val msg = (t as? ApiException)?.apiError?.message ?: errorParser.parse(t).message
                _uiState.update { it.copy(isBusy = false, error = msg) }
            }
        }
    }

    fun changeStatus(id: String, status: String) {
        viewModelScope.launch {
            runCatching {
                apiService.updateGrandMasterAnnouncement(
                    id,
                    UpdateGmAnnouncementRequestDto(status = status, isPublic = status == "PUBLISHED"),
                )
            }
                .onSuccess {
                    _uiState.update { it.copy(message = "Announcement updated to $status.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            runCatching { apiService.deleteGrandMasterAnnouncement(id) }
                .onSuccess {
                    _uiState.update { it.copy(message = "Announcement deleted.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrandMasterAnnouncementsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterAnnouncementsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Announcements",
                subtitle = "Public & Organisation Notices",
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
                text = { Text("New Notice", fontWeight = FontWeight.Bold) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.message?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(it, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                }
            }
            state.error?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(it, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                listOf("ALL", "PUBLISHED", "SCHEDULED", "DRAFT", "ARCHIVED").forEach { st ->
                    FilterChip(
                        selected = state.statusFilter == st,
                        onClick = { viewModel.setFilter(st) },
                        label = { Text(st) },
                    )
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading announcements...")
                state.items.isEmpty() -> KomsEmptyState("No announcements yet", "Tap + New Notice to create or schedule an announcement.")
                else -> {
                    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.items, key = { it.id }) { a ->
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    a.coverImageUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                        GmRemoteImagePreview(url, a.title, Modifier.fillMaxWidth().height(110.dp))
                                    }
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        GmStatusBadge(a.status, positive = a.status == "PUBLISHED", neutral = a.status != "PUBLISHED")
                                    }
                                    a.shortDescription?.takeIf { it.isNotBlank() }?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(a.body, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Category: ${a.category ?: "GENERAL"} • Public: ${if (a.isPublic) "Yes" else "No"} • ${KomsDateFormatter.formatIsoTimestamp(a.publishedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (a.status != "PUBLISHED") {
                                                TextButton(onClick = { viewModel.changeStatus(a.id, "PUBLISHED") }) { Text("Publish") }
                                            } else {
                                                TextButton(onClick = { viewModel.changeStatus(a.id, "DRAFT") }) { Text("Unpublish") }
                                            }
                                        }
                                        Row {
                                            IconButton(onClick = { viewModel.openEdit(a) }) { Icon(Icons.Default.Edit, contentDescription = "Edit") }
                                            IconButton(onClick = { viewModel.deleteAnnouncement(a.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = KomsAccentCrimson) }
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

    if (state.showCreateDialog || state.editingItem != null) {
        val editing = state.editingItem
        var title by remember(editing) { mutableStateOf(editing?.title.orEmpty()) }
        var shortDesc by remember(editing) { mutableStateOf(editing?.shortDescription.orEmpty()) }
        var body by remember(editing) { mutableStateOf(editing?.body.orEmpty()) }
        var coverUrl by remember(editing) { mutableStateOf(editing?.coverImageUrl.orEmpty()) }
        var category by remember(editing) { mutableStateOf(editing?.category ?: "GENERAL") }
        var status by remember(editing) { mutableStateOf(editing?.status ?: "PUBLISHED") }
        var isPublic by remember(editing) { mutableStateOf(editing?.isPublic ?: true) }
        var scheduledAt by remember(editing) { mutableStateOf(editing?.scheduledAt.orEmpty()) }
        var expiresAt by remember(editing) { mutableStateOf(editing?.expiresAt.orEmpty()) }
        var toMasters by remember { mutableStateOf(true) }
        var toSeniors by remember { mutableStateOf(true) }
        var toStudents by remember { mutableStateOf(true) }
        var showMediaPicker by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { viewModel.toggleCreate(false) },
            title = { Text(if (editing == null) "New Announcement" else "Edit Announcement") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Announcement Title *") }, singleLine = true)
                    OutlinedTextField(shortDesc, { shortDesc = it }, label = { Text("Short Description") }, singleLine = true)
                    OutlinedTextField(body, { body = it }, label = { Text("Full Description *") }, minLines = 3)
                    OutlinedTextField(coverUrl, { coverUrl = it }, label = { Text("Cover Image URL") })
                    OutlinedButton(onClick = { showMediaPicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Cover Image") }
                    OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PUBLISHED", "DRAFT", "SCHEDULED").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                    if (status == "SCHEDULED") {
                        OutlinedTextField(scheduledAt, { scheduledAt = it }, label = { Text("Scheduled At (ISO UTC)") })
                    }
                    OutlinedTextField(expiresAt, { expiresAt = it }, label = { Text("Expiry Date (ISO UTC, optional)") })
                    if (status == "PUBLISHED") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(isPublic, { isPublic = it })
                            Text("Visible in Public App")
                        }
                    }
                    if (editing == null) {
                        Text("Audience:", style = MaterialTheme.typography.labelMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(toMasters, { toMasters = it }); Text("Masters")
                            Checkbox(toSeniors, { toSeniors = it }); Text("Seniors")
                            Checkbox(toStudents, { toStudents = it }); Text("Students")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.isBusy,
                    onClick = {
                        val roles = buildList {
                            if (toMasters) add("MASTER")
                            if (toSeniors) add("SENIOR")
                            if (toStudents) add("STUDENT")
                        }
                        viewModel.saveAnnouncement(editing?.id, title, shortDesc, body, coverUrl, category, status, isPublic, scheduledAt, expiresAt, roles)
                    },
                ) {
                    Text(if (state.isBusy) "Saving..." else "Save")
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.toggleCreate(false) }) { Text("Cancel") } },
        )

        if (showMediaPicker) {
            GmMediaPickerDialog(
                mediaItems = state.mediaItems,
                onDismiss = { showMediaPicker = false },
                onSelectUrl = { url -> coverUrl = url; showMediaPicker = false },
                onUploadUri = { uri ->
                    readAndValidatePickedImage(context, uri).mapCatching { payload ->
                        uploadImageToSupabaseMedia(viewModel.apiService, "organisation-assets", "announcements", payload).getOrThrow()
                    }
                },
            )
        }
    }
}
