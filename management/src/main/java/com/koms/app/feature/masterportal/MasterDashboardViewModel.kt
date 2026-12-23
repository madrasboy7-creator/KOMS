package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.MasterDashboardData
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.RoleAssignmentSummary
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal fun Throwable.toMasterMessage(fallback: String): String {
    return (this as? ApiException)?.apiError?.message ?: this.message ?: fallback
}

data class MasterDashboardUiState(
    val masterName: String = "",
    val authorizedAssignments: List<RoleAssignmentSummary> = emptyList(),
    val selectedDojoId: String = "",
    val resource: AsyncResource<MasterDataResult<MasterDashboardData>> = AsyncResource.Loading,
) : UiState

@HiltViewModel
class MasterDashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val masterRepository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterDashboardUiState())
    val uiState: StateFlow<MasterDashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.sessionState.collect { sessionState ->
                if (sessionState is SessionState.Authenticated &&
                    sessionState.session.portalRole == PortalRole.MASTER
                ) {
                    val masterAssignments = sessionState.session.assignments.filter {
                        it.portalRole == PortalRole.MASTER && !it.dojoId.isNullOrBlank()
                    }
                    val currentSelected = _uiState.value.selectedDojoId
                    val sessionDojoId = sessionState.session.dojoId
                    val verifiedDojoId = when {
                        currentSelected.isNotBlank() && masterAssignments.any { it.dojoId == currentSelected } -> currentSelected
                        !sessionDojoId.isNullOrBlank() &&
                            masterAssignments.any { it.dojoId == sessionDojoId } -> sessionDojoId
                        else -> masterAssignments.firstOrNull()?.dojoId
                            ?: sessionDojoId.orEmpty()
                    }
                    val shouldLoad = verifiedDojoId.isNotBlank() &&
                        (_uiState.value.selectedDojoId != verifiedDojoId || _uiState.value.resource !is AsyncResource.Success)
                    _uiState.update {
                        it.copy(
                            masterName = sessionState.session.fullName,
                            authorizedAssignments = masterAssignments,
                            selectedDojoId = verifiedDojoId,
                        )
                    }
                    if (shouldLoad) {
                        loadDashboard(verifiedDojoId)
                    }
                }
            }
        }
    }

    fun selectDojo(dojoId: String) {
        val allowed = _uiState.value.authorizedAssignments.any { it.dojoId == dojoId }
        if (!allowed || dojoId == _uiState.value.selectedDojoId) return
        _uiState.update { it.copy(selectedDojoId = dojoId) }
        loadDashboard(dojoId)
    }

    fun refresh() {
        val dojoId = _uiState.value.selectedDojoId
        if (dojoId.isNotBlank()) {
            loadDashboard(dojoId)
        }
    }

    private fun loadDashboard(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            masterRepository.loadDashboard(dojoId)
                .onSuccess { data ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(data)) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            resource = AsyncResource.Error(
                                message = error.toMasterMessage("Unable to load Master Dashboard"),
                                cause = error,
                            ),
                        )
                    }
                }
        }
    }
}
