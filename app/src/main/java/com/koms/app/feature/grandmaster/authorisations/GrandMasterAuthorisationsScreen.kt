package com.koms.app.feature.grandmaster.authorisations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.CreateGmMasterAuthorisationRequestDto
import com.koms.app.core.network.GmMasterAuthorisationItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.UpdateGmMasterAuthStatusRequestDto
import com.koms.app.domain.model.GmEligibleUser
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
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

data class GmAuthUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val statusFilter: String = "ALL",
    val items: List<GmMasterAuthorisationItemDto> = emptyList(),
    val eligibleUsers: List<GmEligibleUser> = emptyList(),
    val showGrantDialog: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterAuthorisationsViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val gmRepository: GrandMasterPortalRepository,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmAuthUiState())
    val uiState: StateFlow<GmAuthUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        val st = _uiState.value.statusFilter
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val res = apiService.getGmAuthorisations(status = st)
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

    fun openGrantDialog() {
        _uiState.update { it.copy(showGrantDialog = true, error = null) }
        searchEligible("")
    }

    fun closeGrantDialog() = _uiState.update { it.copy(showGrantDialog = false) }

    fun searchEligible(q: String) {
        viewModelScope.launch {
            gmRepository.listEligibleUsers(query = q, limit = 25)
                .onSuccess { page -> _uiState.update { it.copy(eligibleUsers = page.items) } }
        }
    }

    fun grant(userId: String, qualification: String, trainedUnder: String, notes: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                apiService.createGmAuthorisation(
                    CreateGmMasterAuthorisationRequestDto(
                        userId = userId,
                        qualification = qualification.ifBlank { null },
                        trainedUnder = trainedUnder.ifBlank { null },
                        notes = notes.ifBlank { null },
                        status = "APPROVED",
                    ),
                )
                _uiState.update { it.copy(isBusy = false, showGrantDialog = false, message = "Master dojo-registration authority granted.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun changeStatus(authId: String, newStatus: String) {
        viewModelScope.launch {
            try {
                apiService.updateGmAuthorisationStatus(authId, UpdateGmMasterAuthStatusRequestDto(status = newStatus))
                _uiState.update { it.copy(message = "Authorisation updated to $newStatus.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(error = errorParser.parse(t).message) }
            }
        }
    }
}

@Composable
fun GrandMasterAuthorisationsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterAuthorisationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Master Authorisation",
                subtitle = "Dojo Registration Authority",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::openGrantDialog,
                containerColor = KomsObsidian,
                contentColor = Color.White,
                shape = RoundedCornerShape(999.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Authorise Master", fontWeight = FontWeight.Bold) },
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
                listOf("ALL", "PENDING", "APPROVED", "SUSPENDED", "REVOKED", "REJECTED").forEach { st ->
                    FilterChip(selected = state.statusFilter == st, onClick = { viewModel.setFilter(st) }, label = { Text(st) })
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading Master authorisations...")
                state.items.isEmpty() -> KomsEmptyState("No Master authorisations", "Tap + Authorise Master to grant dojo-registration authority.")
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.items, key = { it.id }) { item ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Text(item.fullName, fontWeight = FontWeight.Bold, color = KomsObsidian, modifier = Modifier.weight(1f))
                                    GmStatusBadge(item.status, positive = item.status == "APPROVED", neutral = item.status == "PENDING")
                                }
                                Text(item.email, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                if (!item.qualification.isNullOrBlank()) Text("Qualification: ${item.qualification}", style = MaterialTheme.typography.bodySmall)
                                if (!item.trainedUnder.isNullOrBlank()) Text("Trained under: ${item.trainedUnder}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (item.status != "APPROVED") TextButton(onClick = { viewModel.changeStatus(item.id, "APPROVED") }) { Text("Approve", color = KomsSuccess) }
                                    if (item.status == "APPROVED") TextButton(onClick = { viewModel.changeStatus(item.id, "SUSPENDED") }) { Text("Suspend", color = KomsWarmGold) }
                                    if (item.status != "REVOKED") TextButton(onClick = { viewModel.changeStatus(item.id, "REVOKED") }) { Text("Revoke", color = KomsAccentCrimson) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showGrantDialog) {
        var q by remember { mutableStateOf("") }
        var selectedUser by remember { mutableStateOf<String?>(null) }
        var qual by remember { mutableStateOf("") }
        var trained by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = viewModel::closeGrantDialog,
            title = { Text("Grant Master Authority") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(q, { q = it }, label = { Text("Search account") }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.searchEligible(q) }) { Text("Find") }
                    }
                    state.eligibleUsers.take(6).forEach { u ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selectedUser == u.userId) MaterialTheme.colorScheme.primaryContainer else KomsLightCanvas,
                            modifier = Modifier.fillMaxWidth().clickable { selectedUser = u.userId },
                        ) {
                            Column(Modifier.padding(8.dp)) {
                                Text(u.fullName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text(u.email, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    OutlinedTextField(qual, { qual = it }, label = { Text("Dan Rank / Qualification") })
                    OutlinedTextField(trained, { trained = it }, label = { Text("Trained Under") })
                    OutlinedTextField(notes, { notes = it }, label = { Text("Authorisation Notes") })
                }
            },
            confirmButton = {
                TextButton(enabled = !state.isBusy && selectedUser != null, onClick = { viewModel.grant(selectedUser!!, qual, trained, notes) }) {
                    Text(if (state.isBusy) "Saving..." else "Authorise")
                }
            },
            dismissButton = { TextButton(onClick = viewModel::closeGrantDialog) { Text("Cancel") } },
        )
    }
}
