package com.koms.app.feature.grandmaster.announcements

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
import androidx.compose.material3.Checkbox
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
import com.koms.app.domain.model.GmAnnouncement
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmBlackTopBar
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

data class GmAnnouncementsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val statusFilter: String = "ALL",
    val items: List<GmAnnouncement> = emptyList(),
    val showCreateDialog: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterAnnouncementsViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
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
            repository.listAnnouncements(status = filter, limit = 50)
                .onSuccess { page -> _uiState.update { it.copy(isLoading = false, items = page.items) } }
                .onFailure { err -> _uiState.update { it.copy(isLoading = false, error = (err as? ApiException)?.apiError?.message ?: err.message) } }
        }
    }

    fun setFilter(status: String) {
        _uiState.update { it.copy(statusFilter = status) }
        load()
    }

    fun toggleCreate(show: Boolean) = _uiState.update { it.copy(showCreateDialog = show, error = null) }

    fun create(title: String, body: String, category: String, status: String, isPublic: Boolean, targetRoles: List<String>) {
        if (title.isBlank() || body.isBlank()) {
            _uiState.update { it.copy(error = "Title and message are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            repository.createAnnouncement(title, body, category, status, isPublic, targetRoles, emptyList())
                .onSuccess { created ->
                    val pushNote = if (created.pushDeliveryStatus == "IN_APP_STORED_FCM_NOT_CONFIGURED") {
                        " (stored in-app; FCM push not configured)"
                    } else ""
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            showCreateDialog = false,
                            message = "Announcement saved as ${created.status}$pushNote.",
                        )
                    }
                    load()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
                }
        }
    }

    fun changeStatus(id: String, status: String) {
        viewModelScope.launch {
            repository.updateAnnouncementStatus(id, status, if (status != "PUBLISHED") false else null)
                .onSuccess { load() }
                .onFailure { err -> _uiState.update { it.copy(error = (err as? ApiException)?.apiError?.message ?: err.message) } }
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

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Announcements",
                subtitle = "Global Notices & Policies",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { viewModel.toggleCreate(true) },
                containerColor = KomsObsidian,
                contentColor = androidx.compose.ui.graphics.Color.White,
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
                listOf("ALL", "PUBLISHED", "DRAFT", "ARCHIVED").forEach { st ->
                    FilterChip(
                        selected = state.statusFilter == st,
                        onClick = { viewModel.setFilter(st) },
                        label = { Text(st) },
                    )
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading announcements...")
                state.items.isEmpty() -> KomsEmptyState("No announcements yet", "Tap + to publish an organisation announcement.")
                else -> {
                    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.items, key = { it.id }) { a ->
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        GmStatusBadge(a.status, positive = a.status == "PUBLISHED", neutral = a.status != "PUBLISHED")
                                    }
                                    Text(a.body, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Category: ${a.category ?: "GENERAL"} • Public: ${if (a.isPublic) "Yes" else "No"} • ${KomsDateFormatter.formatIsoTimestamp(a.publishedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        if (a.status != "PUBLISHED") {
                                            TextButton(onClick = { viewModel.changeStatus(a.id, "PUBLISHED") }) { Text("Publish") }
                                        }
                                        if (a.status != "ARCHIVED") {
                                            TextButton(onClick = { viewModel.changeStatus(a.id, "ARCHIVED") }) { Text("Archive") }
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
        var body by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("POLICY") }
        var publishNow by remember { mutableStateOf(true) }
        var isPublic by remember { mutableStateOf(false) }
        var toMasters by remember { mutableStateOf(true) }
        var toSeniors by remember { mutableStateOf(true) }
        var toStudents by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { viewModel.toggleCreate(false) },
            title = { Text("New Announcement") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title *") }, singleLine = true)
                    OutlinedTextField(body, { body = it }, label = { Text("Message *") }, minLines = 3)
                    OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(publishNow, { publishNow = it })
                        Text("Publish immediately")
                    }
                    if (publishNow) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(isPublic, { isPublic = it })
                            Text("Visible on Public Portal")
                        }
                    }
                    Text("Audience:", style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(toMasters, { toMasters = it }); Text("Masters")
                        Checkbox(toSeniors, { toSeniors = it }); Text("Seniors")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(toStudents, { toStudents = it }); Text("Students")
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
                        viewModel.create(title, body, category, if (publishNow) "PUBLISHED" else "DRAFT", if (publishNow) isPublic else false, roles)
                    },
                ) {
                    Text(if (state.isBusy) "Saving..." else "Save")
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.toggleCreate(false) }) { Text("Cancel") } },
        )
    }
}
