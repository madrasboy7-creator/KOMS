package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.MasterGradingOverview
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterGradingsUiState(
    val dojoId: String = "",
    val overviewResource: AsyncResource<MasterDataResult<MasterGradingOverview>> = AsyncResource.Loading,
    val students: List<MasterStudentSummary> = emptyList(),
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterGradingsViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterGradingsUiState())
    val uiState: StateFlow<MasterGradingsUiState> = _uiState.asStateFlow()

    fun loadGradings(dojoId: String) {
        _uiState.update { it.copy(dojoId = dojoId, overviewResource = AsyncResource.Loading, actionError = null) }
        viewModelScope.launch {
            val gradingsDeferred = async { repository.loadGradings(dojoId) }
            val studentsDeferred = async { repository.loadStudents(dojoId, status = "ACTIVE", limit = 100) }
            val gradings = gradingsDeferred.await()
            val students = studentsDeferred.await().getOrNull()?.data?.items.orEmpty()
            gradings
                .onSuccess { data ->
                    _uiState.update { it.copy(overviewResource = AsyncResource.Success(data), students = students) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(overviewResource = AsyncResource.Error(error.toMasterMessage("Unable to load gradings"), error))
                    }
                }
        }
    }

    fun recordGrading(
        dojoId: String,
        membershipId: String,
        toBeltRankId: String,
        gradingDate: String,
        passed: Boolean,
        remarks: String?,
    ) {
        if (membershipId.isBlank() || toBeltRankId.isBlank() || gradingDate.isBlank()) {
            _uiState.update { it.copy(actionError = "Select a student, target belt, and grading date.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionMessage = null, actionError = null) }
        viewModelScope.launch {
            repository.recordGrading(
                dojoId = dojoId,
                membershipId = membershipId,
                toBeltRankId = toBeltRankId,
                gradingDate = gradingDate.trim(),
                passed = passed,
                remarks = remarks?.trim()?.ifBlank { null },
            )
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = "Official grading recorded and audited.") }
                    loadGradings(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to record grading"))
                    }
                }
        }
    }
}
