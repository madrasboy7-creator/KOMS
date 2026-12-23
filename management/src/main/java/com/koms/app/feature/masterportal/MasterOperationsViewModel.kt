package com.koms.app.feature.masterportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterAuditLogItem
import com.koms.app.domain.model.MasterDojoSettings
import com.koms.app.domain.model.MasterReportsData
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterOperationsUiState(
    val dojoId: String = "",
    val fromDate: String = "",
    val toDate: String = "",
    val reportsResource: AsyncResource<MasterReportsData> = AsyncResource.Loading,
    val announcementsResource: AsyncResource<List<MasterAnnouncement>> = AsyncResource.Loading,
    val settingsResource: AsyncResource<MasterDojoSettings> = AsyncResource.Loading,
    val auditLogsResource: AsyncResource<PaginatedList<MasterAuditLogItem>> = AsyncResource.Loading,
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterOperationsViewModel @Inject constructor(
    private val repository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterOperationsUiState())
    val uiState: StateFlow<MasterOperationsUiState> = _uiState.asStateFlow()

    fun loadReports(dojoId: String, from: String = _uiState.value.fromDate, to: String = _uiState.value.toDate) {
        _uiState.update {
            it.copy(
                dojoId = dojoId,
                fromDate = from,
                toDate = to,
                reportsResource = AsyncResource.Loading,
                actionError = null,
            )
        }
        viewModelScope.launch {
            repository.loadReports(
                dojoId = dojoId,
                from = from.trim().ifBlank { null },
                to = to.trim().ifBlank { null },
            )
                .onSuccess { data -> _uiState.update { it.copy(reportsResource = AsyncResource.Success(data)) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(reportsResource = AsyncResource.Error(error.toMasterMessage("Unable to load dojo reports"), error))
                    }
                }
        }
    }

    fun loadAnnouncements(dojoId: String) {
        _uiState.update { it.copy(dojoId = dojoId, announcementsResource = AsyncResource.Loading, actionError = null) }
        viewModelScope.launch {
            repository.loadAnnouncements(dojoId)
                .onSuccess { list -> _uiState.update { it.copy(announcementsResource = AsyncResource.Success(list)) } }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(announcementsResource = AsyncResource.Error(error.toMasterMessage("Unable to load announcements"), error))
                    }
                }
        }
    }

    fun createAnnouncement(
        dojoId: String,
        title: String,
        body: String,
        isPublic: Boolean,
        targetRole: String? = null,
    ) {
        if (title.isBlank() || body.isBlank()) {
            _uiState.update { it.copy(actionError = "Announcement title and body are required.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.createAnnouncement(dojoId, title.trim(), body.trim(), isPublic, targetRole)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = if (isPublic) "Published public & dojo announcement." else "Published dojo announcement to members.",
                        )
                    }
                    loadAnnouncements(dojoId)
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false, actionError = error.toMasterMessage("Failed to publish announcement")) }
                }
        }
    }

    fun loadSettingsAndAudit(dojoId: String) {
        _uiState.update {
            it.copy(
                dojoId = dojoId,
                settingsResource = AsyncResource.Loading,
                auditLogsResource = AsyncResource.Loading,
                actionError = null,
            )
        }
        viewModelScope.launch {
            val settingsDeferred = async { repository.loadDojoSettings(dojoId) }
            val auditDeferred = async { repository.loadAuditLogs(dojoId) }
            val settings = settingsDeferred.await()
            val audit = auditDeferred.await()
            _uiState.update { state ->
                state.copy(
                    settingsResource = settings.fold(
                        onSuccess = { AsyncResource.Success(it) },
                        onFailure = { AsyncResource.Error(it.toMasterMessage("Unable to load dojo settings"), it) },
                    ),
                    auditLogsResource = audit.fold(
                        onSuccess = { AsyncResource.Success(it) },
                        onFailure = { AsyncResource.Error(it.toMasterMessage("Unable to load audit logs"), it) },
                    ),
                )
            }
        }
    }

    fun updateSettings(
        dojoId: String,
        address: String?,
        city: String?,
        stateName: String?,
        timezone: String?,
        graceMinutesText: String,
        allowPublicRegistration: Boolean,
    ) {
        val graceMinutes = graceMinutesText.trim().toIntOrNull()
        if (graceMinutes == null || graceMinutes < 0 || graceMinutes > 120) {
            _uiState.update { it.copy(actionError = "Attendance grace minutes must be between 0 and 120.") }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, actionError = null, actionMessage = null) }
        viewModelScope.launch {
            repository.updateDojoSettings(
                dojoId = dojoId,
                address = address?.trim()?.ifBlank { null },
                city = city?.trim()?.ifBlank { null },
                state = stateName?.trim()?.ifBlank { null },
                timezone = timezone?.trim()?.ifBlank { null },
                attendanceGraceMinutes = graceMinutes,
                allowPublicRegistration = allowPublicRegistration,
            )
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            settingsResource = AsyncResource.Success(updated),
                            actionMessage = "Dojo settings updated & audited.",
                        )
                    }
                    loadSettingsAndAudit(dojoId)
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSubmitting = false, actionError = error.toMasterMessage("Unable to update dojo settings"))
                    }
                }
        }
    }
}
