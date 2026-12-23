package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterAttendanceUiState(
    val dojoId: String = "",
    val sessionsResource: AsyncResource<MasterDataResult<PaginatedList<MasterAttendanceSession>>> = AsyncResource.Loading,
    val detailResource: AsyncResource<MasterAttendanceSessionDetail> = AsyncResource.Idle,
    val isSubmitting: Boolean = false,
    val qrCheckInOutcome: QrCheckInOutcome? = null,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterAttendanceViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterAttendanceUiState())
    val uiState: StateFlow<MasterAttendanceUiState> = _uiState.asStateFlow()

    fun loadSessions(dojoId: String) {
        _uiState.update { it.copy(dojoId = dojoId, sessionsResource = AsyncResource.Loading, actionError = null) }
        viewModelScope.launch {
            repository.loadAttendanceSessions(dojoId)
                .onSuccess { res -> _uiState.update { it.copy(sessionsResource = AsyncResource.Success(res)) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(sessionsResource = AsyncResource.Error(error.toMasterMessage("Unable to load attendance sessions"), error))
                    }
                }
        }
    }

    fun createSession(
        dojoId: String,
        title: String,
        date: String,
        startTime: String?,
        endTime: String?,
    ) {
        if (title.isBlank() || date.isBlank()) {
            _uiState.update { it.copy(actionError = "Session title and date (YYYY-MM-DD) are required.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.createAttendanceSession(
                dojoId = dojoId,
                sessionTitle = title.trim(),
                sessionDate = date.trim(),
                startTime = startTime?.trim()?.ifBlank { null },
                endTime = endTime?.trim()?.ifBlank { null },
            )
                .onSuccess { created ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Session '${created.sessionTitle}' created for ${created.sessionDate}.",
                        )
                    }
                    loadSessions(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to create session"))
                    }
                }
        }
    }

    fun loadSessionDetail(dojoId: String, sessionId: String) {
        _uiState.update {
            it.copy(
                dojoId = dojoId,
                detailResource = AsyncResource.Loading,
                qrCheckInOutcome = null,
                actionError = null,
            )
        }
        viewModelScope.launch {
            repository.loadAttendanceSessionDetail(dojoId, sessionId)
                .onSuccess { detail -> _uiState.update { it.copy(detailResource = AsyncResource.Success(detail)) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(detailResource = AsyncResource.Error(error.toMasterMessage("Unable to load session roster"), error))
                    }
                }
        }
    }

    fun markStudent(dojoId: String, sessionId: String, membershipId: String, status: String) {
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.markAttendance(dojoId, sessionId, listOf(Triple(membershipId, status, null)))
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            detailResource = AsyncResource.Success(updated),
                            actionMessage = "Attendance recorded ($status).",
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to record attendance"))
                    }
                }
        }
    }

    fun checkInWithQr(dojoId: String, sessionId: String, token: String) {
        val cleaned = token.trim()
        if (cleaned.isBlank()) {
            _uiState.update { it.copy(actionError = "QR token cannot be blank.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.qrCheckIn(dojoId, sessionId, cleaned)
                .onSuccess { outcome ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            qrCheckInOutcome = outcome,
                            actionMessage = "Verified ${outcome.studentName} (${outcome.membershipNumber}) as ${outcome.status}.",
                        )
                    }
                    loadSessionDetail(dojoId, sessionId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("QR check-in failed"))
                    }
                }
        }
    }
}
