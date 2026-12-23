package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.ApplicationDecisionResult
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterApplicationsUiState(
    val dojoId: String = "",
    val selectedStatus: String = "ALL",
    val resource: AsyncResource<MasterDataResult<PaginatedList<MasterApplication>>> = AsyncResource.Loading,
    val detailResource: AsyncResource<MasterApplication> = AsyncResource.Idle,
    val isSubmittingDecision: Boolean = false,
    val decisionBanner: ApplicationDecisionResult? = null,
    val decisionError: String? = null,
) : UiState

@HiltViewModel
class MasterApplicationsViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterApplicationsUiState())
    val uiState: StateFlow<MasterApplicationsUiState> = _uiState.asStateFlow()

    fun loadApplications(dojoId: String, status: String = _uiState.value.selectedStatus) {
        _uiState.update {
            it.copy(
                dojoId = dojoId,
                selectedStatus = status,
                resource = AsyncResource.Loading,
                decisionError = null,
            )
        }
        viewModelScope.launch {
            val apiStatus = status.takeIf { it != "ALL" }
            repository.loadApplications(dojoId = dojoId, status = apiStatus)
                .onSuccess { result ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(result)) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(resource = AsyncResource.Error(error.toMasterMessage("Unable to load applications"), error))
                    }
                }
        }
    }

    fun loadApplicationDetail(
        dojoId: String,
        applicationId: String,
        preserveDecisionFeedback: Boolean = false,
    ) {
        _uiState.update {
            it.copy(
                dojoId = dojoId,
                detailResource = AsyncResource.Loading,
                decisionBanner = if (preserveDecisionFeedback) it.decisionBanner else null,
                decisionError = if (preserveDecisionFeedback) it.decisionError else null,
            )
        }
        viewModelScope.launch {
            repository.loadApplicationDetail(dojoId, applicationId)
                .onSuccess { app ->
                    _uiState.update { it.copy(detailResource = AsyncResource.Success(app)) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(detailResource = AsyncResource.Error(error.toMasterMessage("Unable to load application details"), error))
                    }
                }
        }
    }

    fun approveApplication(dojoId: String, applicationId: String, reviewNotes: String?) {
        _uiState.update { it.copy(isSubmittingDecision = true, decisionError = null) }
        viewModelScope.launch {
            repository.approveApplication(dojoId, applicationId, reviewNotes?.trim()?.ifBlank { null })
                .onSuccess { result ->
                    _uiState.update { it.copy(isSubmittingDecision = false, decisionBanner = result) }
                    loadApplicationDetail(dojoId, applicationId, preserveDecisionFeedback = true)
                    loadApplications(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSubmittingDecision = false,
                            decisionError = error.toMasterMessage("Failed to approve application"),
                        )
                    }
                }
        }
    }

    fun rejectApplication(dojoId: String, applicationId: String, reason: String) {
        val trimmed = reason.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(decisionError = "Rejection reason is required.") }
            return
        }
        _uiState.update { it.copy(isSubmittingDecision = true, decisionError = null) }
        viewModelScope.launch {
            repository.rejectApplication(dojoId, applicationId, trimmed)
                .onSuccess { result ->
                    _uiState.update { it.copy(isSubmittingDecision = false, decisionBanner = result) }
                    loadApplicationDetail(dojoId, applicationId, preserveDecisionFeedback = true)
                    loadApplications(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSubmittingDecision = false,
                            decisionError = error.toMasterMessage("Failed to reject application"),
                        )
                    }
                }
        }
    }

    fun requestCorrection(dojoId: String, applicationId: String, notes: String) {
        val trimmed = notes.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(decisionError = "Correction details are required.") }
            return
        }
        _uiState.update { it.copy(isSubmittingDecision = true, decisionError = null) }
        viewModelScope.launch {
            repository.requestCorrection(dojoId, applicationId, trimmed)
                .onSuccess { result ->
                    _uiState.update { it.copy(isSubmittingDecision = false, decisionBanner = result) }
                    loadApplicationDetail(dojoId, applicationId, preserveDecisionFeedback = true)
                    loadApplications(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSubmittingDecision = false,
                            decisionError = error.toMasterMessage("Failed to request correction"),
                        )
                    }
                }
        }
    }
}
