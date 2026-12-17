package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.FeeHistoryEntry
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterFeesOverview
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

data class MasterFeesUiState(
    val dojoId: String = "",
    val overviewResource: AsyncResource<MasterFeesOverview> = AsyncResource.Loading,
    val feeTypes: List<MasterFeeType> = emptyList(),
    val students: List<MasterStudentSummary> = emptyList(),
    val selectedHistory: List<FeeHistoryEntry> = emptyList(),
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterFeesViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterFeesUiState())
    val uiState: StateFlow<MasterFeesUiState> = _uiState.asStateFlow()

    fun loadFees(dojoId: String) {
        _uiState.update { it.copy(dojoId = dojoId, overviewResource = AsyncResource.Loading, actionError = null) }
        viewModelScope.launch {
            val overviewDeferred = async { repository.loadFeeAssessments(dojoId) }
            val typesDeferred = async { repository.loadFeeTypes(dojoId) }
            val studentsDeferred = async { repository.loadStudents(dojoId, status = "ACTIVE", limit = 100) }
            val overview = overviewDeferred.await()
            val types = typesDeferred.await().getOrNull().orEmpty()
            val students = studentsDeferred.await().getOrNull()?.data?.items.orEmpty()
            overview
                .onSuccess { data ->
                    _uiState.update {
                        it.copy(
                            overviewResource = AsyncResource.Success(data),
                            feeTypes = types,
                            students = students,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(overviewResource = AsyncResource.Error(error.toMasterMessage("Unable to load INR fee records"), error))
                    }
                }
        }
    }

    fun createAssessment(
        dojoId: String,
        membershipId: String,
        feeTypeId: String,
        billingPeriod: String,
        dueDate: String,
        amountDueInr: String,
        notes: String?,
    ) {
        if (membershipId.isBlank() || feeTypeId.isBlank() || billingPeriod.isBlank() || dueDate.isBlank() || amountDueInr.isBlank()) {
            _uiState.update { it.copy(actionError = "Student, fee type, billing period, due date, and INR amount are required.") }
            return
        }
        val periodStart = dueDate.trim().take(7).let { "$it-01" }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.createFeeAssessment(
                dojoId = dojoId,
                membershipId = membershipId,
                feeTypeId = feeTypeId,
                billingPeriod = billingPeriod.trim(),
                billingPeriodStart = periodStart,
                billingPeriodEnd = dueDate.trim(),
                dueDate = dueDate.trim(),
                amountDueInr = amountDueInr.trim(),
                notes = notes?.trim()?.ifBlank { null },
            )
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = "Fee assessment created in INR (₹).") }
                    loadFees(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to create fee assessment"))
                    }
                }
        }
    }

    fun recordPayment(
        dojoId: String,
        assessmentId: String,
        amountReceivedInr: String,
        notes: String?,
        waiveRemaining: Boolean,
    ) {
        if (amountReceivedInr.isBlank()) {
            _uiState.update { it.copy(actionError = "Enter the received INR amount.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.recordManualFeePayment(
                dojoId = dojoId,
                assessmentId = assessmentId,
                amountReceivedInr = amountReceivedInr.trim(),
                notes = notes?.trim()?.ifBlank { null },
                waiveRemaining = waiveRemaining,
            )
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = "Manual INR payment recorded & audited.") }
                    loadFees(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to record payment"))
                    }
                }
        }
    }

    fun loadHistory(dojoId: String, assessmentId: String) {
        viewModelScope.launch {
            repository.loadFeeHistory(dojoId, assessmentId)
                .onSuccess { list -> _uiState.update { it.copy(selectedHistory = list) } }
                .onFailure { error ->
                    _uiState.update { it.copy(actionError = error.toMasterMessage("Unable to load fee history")) }
                }
        }
    }
}
