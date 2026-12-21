package com.koms.app.feature.grandmaster.audit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.GmAuditLogEntry
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmAuditUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val items: List<GmAuditLogEntry> = emptyList(),
    val selected: GmAuditLogEntry? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterAuditLogsViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmAuditUiState())
    val uiState: StateFlow<GmAuditUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun onQueryChange(q: String) = _uiState.update { it.copy(query = q) }
    fun select(entry: GmAuditLogEntry?) = _uiState.update { it.copy(selected = entry) }

    fun load() {
        val q = _uiState.value.query
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.listAuditLogs(query = q, limit = 50)
                .onSuccess { page -> _uiState.update { it.copy(isLoading = false, items = page.items) } }
                .onFailure { err -> _uiState.update { it.copy(isLoading = false, error = (err as? ApiException)?.apiError?.message ?: err.message) } }
        }
    }
}

@Composable
fun GrandMasterAuditLogsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterAuditLogsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Audit Logs",
                subtitle = "Append-Only Governance Trail",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = { Text("Search action, entity, or actor") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::load) {
                    Icon(Icons.Default.Search, contentDescription = "Search audit logs")
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading audit trail...")
                state.error != null && state.items.isEmpty() -> KomsErrorState(state.error!!, viewModel::load)
                state.items.isEmpty() -> KomsEmptyState("No audit logs found", "Administrative actions will appear here.")
                else -> {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.items, key = { it.id }) { log ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.select(log) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(log.action, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = KomsWarmGold)
                                    Text("${log.actorName} (${log.actorRole ?: "SYSTEM"}) • ${log.entityType}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${KomsDateFormatter.formatIsoTimestamp(log.createdAt)}${if (log.dojoName != null) " • ${log.dojoName}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.selected?.let { entry ->
        AlertDialog(
            onDismissRequest = { viewModel.select(null) },
            title = { Text(entry.action) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Actor: ${entry.actorName} (${entry.actorRole ?: "SYSTEM"})")
                    Text("Entity: ${entry.entityType} ${entry.entityId ?: ""}")
                    if (entry.dojoName != null) Text("Dojo: ${entry.dojoName}")
                    Text("Timestamp: ${KomsDateFormatter.formatIsoTimestamp(entry.createdAt)}")
                    if (entry.metadataSummary.isNotBlank()) {
                        Text("Details: ${entry.metadataSummary}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.select(null) }) { Text("Close") } },
        )
    }
}
