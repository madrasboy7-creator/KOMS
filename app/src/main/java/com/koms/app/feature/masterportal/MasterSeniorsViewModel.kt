package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.MasterSenior
import com.koms.app.domain.model.PermissionCatalogItem
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterSeniorsUiState(
    val dojoId: String = "",
    val seniorsResource: AsyncResource<List<MasterSenior>> = AsyncResource.Loading,
    val permissionCatalog: List<PermissionCatalogItem> = emptyList(),
    val selectedSenior: MasterSenior? = null,
    val draftPermissions: Set<String> = emptySet(),
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterSeniorsViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterSeniorsUiState())
    val uiState: StateFlow<MasterSeniorsUiState> = _uiState.asStateFlow()

    fun loadSeniors(dojoId: String) {
        _uiState.update { it.copy(dojoId = dojoId, seniorsResource = AsyncResource.Loading, actionError = null) }
        viewModelScope.launch {
            val seniorsDeferred = async { repository.loadSeniors(dojoId) }
            val catalogDeferred = async { repository.loadPermissionCatalog(dojoId) }
            val seniorsResult = seniorsDeferred.await()
            val catalogResult = catalogDeferred.await()
            seniorsResult
                .onSuccess { seniors ->
                    _uiState.update {
                        it.copy(
                            seniorsResource = AsyncResource.Success(seniors),
                            permissionCatalog = catalogResult.getOrDefault(it.permissionCatalog),
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(seniorsResource = AsyncResource.Error(error.toMasterMessage("Unable to load Senior instructors"), error))
                    }
                }
        }
    }

    fun assignSenior(dojoId: String, email: String) {
        val trimmed = email.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(actionError = "Please enter the user's registered email.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.assignSenior(dojoId, trimmed)
                .onSuccess { created ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "${created.fullName} assigned as Senior with 0 automatic permissions.",
                        )
                    }
                    loadSeniors(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to assign Senior"))
                    }
                }
        }
    }

    fun revokeSenior(dojoId: String, seniorUserId: String) {
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.revokeSenior(dojoId, seniorUserId)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Senior assignment revoked and all dojo permissions cleared.",
                        )
                    }
                    loadSeniors(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to revoke Senior"))
                    }
                }
        }
    }

    fun preparePermissionEditor(dojoId: String, seniorUserId: String) {
        _uiState.update { it.copy(dojoId = dojoId, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            val seniors = repository.loadSeniors(dojoId).getOrNull().orEmpty()
            val catalog = repository.loadPermissionCatalog(dojoId).getOrNull().orEmpty()
            val target = seniors.firstOrNull { it.userId == seniorUserId }
            _uiState.update {
                it.copy(
                    seniorsResource = AsyncResource.Success(seniors),
                    permissionCatalog = catalog,
                    selectedSenior = target,
                    draftPermissions = target?.grantedPermissions?.toSet() ?: emptySet(),
                )
            }
        }
    }

    fun togglePermission(code: String, enabled: Boolean) {
        _uiState.update { state ->
            val updated = state.draftPermissions.toMutableSet()
            if (enabled) updated.add(code) else updated.remove(code)
            state.copy(draftPermissions = updated, actionMessage = null, actionError = null)
        }
    }

    fun savePermissions(dojoId: String, seniorUserId: String) {
        val codes = _uiState.value.draftPermissions.toList().sorted()
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.updateSeniorPermissions(dojoId, seniorUserId, codes)
                .onSuccess { confirmed ->
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            draftPermissions = confirmed.toSet(),
                            selectedSenior = state.selectedSenior?.copy(grantedPermissions = confirmed),
                            actionMessage = "Saved ${confirmed.size} explicit permissions. Revoked access is invalidated immediately.",
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to save permissions"))
                    }
                }
        }
    }
}
