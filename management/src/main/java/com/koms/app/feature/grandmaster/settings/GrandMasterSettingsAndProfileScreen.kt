package com.koms.app.feature.grandmaster.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmSettingsUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val session: AuthenticatedSession? = null,
    val supportEmail: String = "",
    val policyNote: String = "",
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterSettingsViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
    authRepository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        GmSettingsUiState(
            session = (authRepository.sessionState.value as? SessionState.Authenticated)?.session,
        ),
    )
    val uiState: StateFlow<GmSettingsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.getSettings()
                .onSuccess { map ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            supportEmail = map["org.support_email"].orEmpty(),
                            policyNote = map["org.governance_note"].orEmpty(),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
                }
        }
    }

    fun onSupportEmail(v: String) = _uiState.update { it.copy(supportEmail = v, message = null) }
    fun onPolicyNote(v: String) = _uiState.update { it.copy(policyNote = v, message = null) }

    fun save() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, message = null) }
            repository.updateSettings(
                mapOf(
                    "org.support_email" to s.supportEmail.trim().ifBlank { null },
                    "org.governance_note" to s.policyNote.trim().ifBlank { null },
                ),
            ).onSuccess {
                _uiState.update { it.copy(isSaving = false, message = "Organisation policy settings saved.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false, error = (err as? ApiException)?.apiError?.message ?: err.message) }
            }
        }
    }
}

@Composable
fun GrandMasterSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Organisation Settings",
                subtitle = "Policies & Defaults",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        if (state.isLoading) {
            KomsLoadingState("Loading settings...", Modifier.padding(innerPadding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.message != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(state.message!!, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                }
            }
            if (state.error != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }

            OutlinedTextField(state.supportEmail, viewModel::onSupportEmail, label = { Text("Organisation Support Email") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(state.policyNote, viewModel::onPolicyNote, label = { Text("Governance Policy Note") }, minLines = 4, modifier = Modifier.fillMaxWidth())

            KomsPrimaryButton(
                text = if (state.isSaving) "Saving..." else "Save Settings",
                enabled = !state.isSaving,
                onClick = viewModel::save,
            )
        }
    }
}

@Composable
fun GrandMasterProfileScreen(
    session: AuthenticatedSession,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
) {
    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Profile & Session",
                subtitle = "Grand Master Account",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(session.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Role: ${session.portalRole.name}", style = MaterialTheme.typography.bodyMedium)
                    Text("Email: ${session.email}", style = MaterialTheme.typography.bodyMedium)
                    if (!session.phone.isNullOrBlank()) Text("Phone: ${session.phone}", style = MaterialTheme.typography.bodyMedium)
                    Text("Organisation: ${session.organisationName}", style = MaterialTheme.typography.bodyMedium)
                    Text("User ID: ${session.userId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            KomsPrimaryButton(text = "Sign Out", onClick = onSignOut)
        }
    }
}
