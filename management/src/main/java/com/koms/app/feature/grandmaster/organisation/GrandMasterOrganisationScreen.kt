package com.koms.app.feature.grandmaster.organisation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.GmOrganisation
import com.koms.app.domain.repository.GrandMasterPortalRepository
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.ui.components.KomsErrorState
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

data class GmOrgUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val organisation: GmOrganisation? = null,
    val name: String = "",
    val shortName: String = "",
    val motto: String = "",
    val karateStyle: String = "",
    val kobudoAffiliation: String = "",
    val description: String = "",
    val primaryContact: String = "",
    val contactEmail: String = "",
    val officialPhone: String = "",
    val officialAddress: String = "",
    val website: String = "",
    val logoUrl: String = "",
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterOrganisationViewModel @Inject constructor(
    private val repository: GrandMasterPortalRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmOrgUiState())
    val uiState: StateFlow<GmOrgUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, message = null) }
            repository.getOrganisation()
                .onSuccess { org ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            organisation = org,
                            name = org.name,
                            shortName = org.shortName.orEmpty(),
                            motto = org.motto.orEmpty(),
                            karateStyle = org.karateStyle.orEmpty(),
                            kobudoAffiliation = org.kobudoAffiliation.orEmpty(),
                            description = org.description.orEmpty(),
                            primaryContact = org.primaryContact.orEmpty(),
                            contactEmail = org.contactEmail.orEmpty(),
                            officialPhone = org.officialPhone.orEmpty(),
                            officialAddress = org.officialAddress.orEmpty(),
                            website = org.website.orEmpty(),
                            logoUrl = org.logoUrl.orEmpty(),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, error = (err as? ApiException)?.apiError?.message ?: err.message)
                    }
                }
        }
    }

    fun onField(update: (GmOrgUiState) -> GmOrgUiState) {
        _uiState.update { update(it).copy(message = null, error = null) }
    }

    fun save() {
        val s = _uiState.value
        if (s.name.isBlank()) {
            _uiState.update { it.copy(error = "Organisation name is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, message = null) }
            repository.updateOrganisation(
                name = s.name,
                shortName = s.shortName,
                description = s.description,
                karateStyle = s.karateStyle,
                kobudoAffiliation = s.kobudoAffiliation,
                motto = s.motto,
                primaryContact = s.primaryContact,
                contactEmail = s.contactEmail,
                officialPhone = s.officialPhone,
                officialAddress = s.officialAddress,
                website = s.website,
                logoUrl = s.logoUrl,
            ).onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        organisation = updated,
                        message = "Organisation profile saved to database.",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isSaving = false, error = (err as? ApiException)?.apiError?.message ?: err.message)
                }
            }
        }
    }
}

@Composable
fun GrandMasterOrganisationScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterOrganisationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Organisation Profile",
                subtitle = state.organisation?.slug ?: "Identity & Contact",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading -> KomsLoadingState("Loading organisation profile...", Modifier.padding(innerPadding))
            state.organisation == null && state.error != null -> KomsErrorState(state.error!!, viewModel::load, Modifier.padding(innerPadding))
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.message != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = KomsSuccessContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(state.message!!, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                        }
                    }
                    if (state.error != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(state.error!!, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                        }
                    }

                    state.organisation?.let { org ->
                        Text("Organisation ID: ${org.id}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    OutlinedTextField(value = state.name, onValueChange = { v -> viewModel.onField { it.copy(name = v) } }, label = { Text("Organisation Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.shortName, onValueChange = { v -> viewModel.onField { it.copy(shortName = v) } }, label = { Text("Short Name / Brand") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.motto, onValueChange = { v -> viewModel.onField { it.copy(motto = v) } }, label = { Text("Motto") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.karateStyle, onValueChange = { v -> viewModel.onField { it.copy(karateStyle = v) } }, label = { Text("Karate Style") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.kobudoAffiliation, onValueChange = { v -> viewModel.onField { it.copy(kobudoAffiliation = v) } }, label = { Text("Kobudo Affiliation") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.description, onValueChange = { v -> viewModel.onField { it.copy(description = v) } }, label = { Text("Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.primaryContact, onValueChange = { v -> viewModel.onField { it.copy(primaryContact = v) } }, label = { Text("Primary Contact") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.contactEmail, onValueChange = { v -> viewModel.onField { it.copy(contactEmail = v) } }, label = { Text("Contact Email") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.officialPhone, onValueChange = { v -> viewModel.onField { it.copy(officialPhone = v) } }, label = { Text("Official Phone") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.officialAddress, onValueChange = { v -> viewModel.onField { it.copy(officialAddress = v) } }, label = { Text("Official Address") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.website, onValueChange = { v -> viewModel.onField { it.copy(website = v) } }, label = { Text("Website URL (https://...)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = state.logoUrl, onValueChange = { v -> viewModel.onField { it.copy(logoUrl = v) } }, label = { Text("Logo Image URL (https://...)") }, modifier = Modifier.fillMaxWidth())

                    KomsPrimaryButton(
                        text = if (state.isSaving) "Saving..." else "Save Organisation Profile",
                        enabled = !state.isSaving,
                        onClick = viewModel::save,
                    )
                }
            }
        }
    }
}
