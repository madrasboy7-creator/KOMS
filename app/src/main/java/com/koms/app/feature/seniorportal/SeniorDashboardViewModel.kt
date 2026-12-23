package com.koms.app.feature.seniorportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.RoleAssignmentSummary
import com.koms.app.domain.model.SeniorDashboardData
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.domain.repository.SeniorPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal fun Throwable.toSeniorMessage(fallback: String): String {
    return (this as? ApiException)?.apiError?.message ?: this.message ?: fallback
}

internal fun Throwable.isPermissionForbidden(): Boolean =
    (this as? ApiException)?.apiError?.statusCode == 403

data class SeniorDashboardUiState(
    val seniorName: String = "",
    val authorizedAssignments: List<RoleAssignmentSummary> = emptyList(),
    val selectedDojoId: String = "",
    val resource: AsyncResource<SeniorDashboardData> = AsyncResource.Loading,
) : UiState

@HiltViewModel
class SeniorDashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val seniorRepository: SeniorPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SeniorDashboardUiState())
    val uiState: StateFlow<SeniorDashboardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.sessionState.collect { sessionState ->
                if (sessionState is SessionState.Authenticated &&
                    sessionState.session.portalRole == PortalRole.SENIOR
                ) {
                    val seniorAssignments = sessionState.session.assignments.filter {
                        it.portalRole == PortalRole.SENIOR && !it.dojoId.isNullOrBlank()
                    }
                    val currentSelected = _uiState.value.selectedDojoId
                    val sessionDojoId = sessionState.session.dojoId
                    val verifiedDojoId = when {
                        currentSelected.isNotBlank() && seniorAssignments.any { it.dojoId == currentSelected } -> currentSelected
                        !sessionDojoId.isNullOrBlank() &&
                            seniorAssignments.any { it.dojoId == sessionDojoId } -> sessionDojoId
                        else -> seniorAssignments.firstOrNull()?.dojoId
                            ?: sessionDojoId.orEmpty()
                    }
                    val shouldLoad = verifiedDojoId.isNotBlank() &&
                        (_uiState.value.selectedDojoId != verifiedDojoId || _uiState.value.resource !is AsyncResource.Success)
                    _uiState.update {
                        it.copy(
                            seniorName = sessionState.session.fullName,
                            authorizedAssignments = seniorAssignments,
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
        if (!allowed && _uiState.value.authorizedAssignments.isNotEmpty()) return
        _uiState.update { it.copy(selectedDojoId = dojoId, resource = AsyncResource.Loading) }
        loadDashboard(dojoId)
    }

    fun refresh() {
        val dojoId = _uiState.value.selectedDojoId.takeIf { it.isNotBlank() }
        loadDashboard(dojoId)
    }

    private fun loadDashboard(dojoId: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            seniorRepository.loadDashboard(dojoId).fold(
                onSuccess = { data ->
                    _uiState.update {
                        it.copy(
                            selectedDojoId = data.dojo.id,
                            resource = AsyncResource.Success(data),
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(resource = AsyncResource.Error(error.toSeniorMessage("Unable to load Senior dashboard")))
                    }
                },
            )
        }
    }
}
