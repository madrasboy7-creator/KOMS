package com.koms.app.feature.masterportal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.core.export.KomsDocumentExporter
import com.koms.app.domain.model.AttendanceDashboardData
import com.koms.app.domain.model.AttendanceSessionHistoryEntry
import com.koms.app.domain.model.MasterAttendanceReportData
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.model.TrainingBatch
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class MasterAttendanceUiState(
    val selectedDateFilter: String = "",
    val selectedBatchFilterId: String? = null,
    val selectedReportPeriod: String = "MONTHLY",
    val reportFromDate: String = "",
    val reportToDate: String = "",
    val dashboardData: AttendanceDashboardData? = null,
    val batches: List<TrainingBatch> = emptyList(),
    val pendingOfflineSyncCount: Int = 0,
    val sessionsResource: AsyncResource<MasterDataResult<PaginatedList<MasterAttendanceSession>>> = AsyncResource.Loading,
    val sessionDetailResource: AsyncResource<MasterAttendanceSessionDetail> = AsyncResource.Idle,
    val sessionHistory: List<AttendanceSessionHistoryEntry> = emptyList(),
    val reportResource: AsyncResource<MasterAttendanceReportData> = AsyncResource.Idle,
    val actionInFlight: Boolean = false,
    val lastQrOutcome: QrCheckInOutcome? = null,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterAttendanceViewModel @Inject constructor(
    private val masterRepository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterAttendanceUiState())
    val uiState: StateFlow<MasterAttendanceUiState> = _uiState.asStateFlow()

    private var pendingObserverJob: Job? = null

    fun observePendingQueue(dojoId: String) {
        pendingObserverJob?.cancel()
        pendingObserverJob = viewModelScope.launch {
            masterRepository.observePendingAttendanceForDojo(dojoId).collect { count ->
                _uiState.update { it.copy(pendingOfflineSyncCount = count) }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(actionMessage = null, actionError = null) }
    }

    fun updateDateFilter(value: String) {
        _uiState.update { it.copy(selectedDateFilter = value) }
    }

    fun selectBatchFilter(dojoId: String, batchId: String?) {
        _uiState.update { it.copy(selectedBatchFilterId = batchId) }
        loadAttendanceWorkspace(dojoId)
    }

    fun updateReportParams(dojoId: String, period: String, from: String, to: String) {
        _uiState.update {
            it.copy(
                selectedReportPeriod = period,
                reportFromDate = from,
                reportToDate = to,
            )
        }
        loadReport(dojoId)
    }

    fun loadAttendanceWorkspace(dojoId: String) {
        observePendingQueue(dojoId)
        viewModelScope.launch {
            masterRepository.loadTrainingBatches(dojoId).onSuccess { batches ->
                _uiState.update { it.copy(batches = batches) }
            }
        }
        viewModelScope.launch {
            val today = _uiState.value.selectedDateFilter.trim().takeIf { it.isNotBlank() }
                ?: LocalDate.now().toString()
            masterRepository.loadAttendanceDashboard(
                dojoId = dojoId,
                date = today,
                batchId = _uiState.value.selectedBatchFilterId,
            ).onSuccess { dash ->
                _uiState.update { it.copy(dashboardData = dash) }
            }
        }
        loadSessions(dojoId)
    }

    fun loadSessions(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(sessionsResource = AsyncResource.Loading) }
            masterRepository.loadAttendanceSessions(
                dojoId = dojoId,
                date = _uiState.value.selectedDateFilter.trim().takeIf { it.isNotBlank() },
                batchId = _uiState.value.selectedBatchFilterId,
                page = 1,
                limit = 50,
            ).fold(
                onSuccess = { res -> _uiState.update { it.copy(sessionsResource = AsyncResource.Success(res)) } },
                onFailure = { e -> _uiState.update { it.copy(sessionsResource = AsyncResource.Error(e.toMasterMessage("Unable to load sessions"))) } },
            )
        }
    }

    fun createSession(
        dojoId: String,
        title: String,
        sessionDate: String,
        startTime: String?,
        endTime: String?,
        trainingBatchId: String?,
    ) {
        if (title.isBlank() || sessionDate.isBlank()) {
            _uiState.update { it.copy(actionError = "Session title and date (YYYY-MM-DD) are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            masterRepository.createAttendanceSession(
                dojoId = dojoId,
                sessionTitle = title.trim(),
                sessionDate = sessionDate.trim(),
                startTime = startTime?.trim()?.takeIf { it.isNotBlank() },
                endTime = endTime?.trim()?.takeIf { it.isNotBlank() },
                trainingBatchId = trainingBatchId,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Attendance session created.") }
                    loadAttendanceWorkspace(dojoId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to create session")) }
                },
            )
        }
    }

    fun createBatch(
        dojoId: String,
        name: String,
        code: String,
        scheduleSummary: String?,
        startTime: String?,
        endTime: String?,
        instructorName: String?,
        maxCapacityText: String,
    ) {
        if (name.isBlank() || code.isBlank()) {
            _uiState.update { it.copy(actionError = "Batch name and code are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            masterRepository.createTrainingBatch(
                dojoId = dojoId,
                name = name.trim(),
                code = code.trim(),
                scheduleSummary = scheduleSummary?.trim()?.takeIf { it.isNotBlank() },
                startTime = startTime?.trim()?.takeIf { it.isNotBlank() },
                endTime = endTime?.trim()?.takeIf { it.isNotBlank() },
                instructorName = instructorName?.trim()?.takeIf { it.isNotBlank() },
                maxCapacity = maxCapacityText.trim().toIntOrNull(),
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Training batch created.") }
                    loadAttendanceWorkspace(dojoId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to create batch")) }
                },
            )
        }
    }

    fun toggleBatchActive(dojoId: String, batch: TrainingBatch) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null) }
            masterRepository.updateTrainingBatch(
                dojoId = dojoId,
                batchId = batch.id,
                name = null,
                scheduleSummary = null,
                startTime = null,
                endTime = null,
                instructorName = null,
                maxCapacity = null,
                isActive = !batch.isActive,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Batch status updated.") }
                    loadAttendanceWorkspace(dojoId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to update batch")) }
                },
            )
        }
    }

    fun loadSessionDetail(dojoId: String, sessionId: String) {
        observePendingQueue(dojoId)
        viewModelScope.launch {
            _uiState.update { it.copy(sessionDetailResource = AsyncResource.Loading, lastQrOutcome = null) }
            masterRepository.loadAttendanceSessionDetail(dojoId, sessionId).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(sessionDetailResource = AsyncResource.Success(detail)) }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(sessionDetailResource = AsyncResource.Error(e.toMasterMessage("Unable to load session roster"))) }
                },
            )
        }
    }

    fun loadSessionHistory(dojoId: String, sessionId: String) {
        viewModelScope.launch {
            masterRepository.loadAttendanceSessionHistory(dojoId, sessionId).fold(
                onSuccess = { items -> _uiState.update { it.copy(sessionHistory = items) } },
                onFailure = { e -> _uiState.update { it.copy(actionError = e.toMasterMessage("Unable to load audit trail")) } },
            )
        }
    }

    fun markSingleAttendance(dojoId: String, sessionId: String, membershipId: String, status: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            masterRepository.markAttendance(
                dojoId = dojoId,
                sessionId = sessionId,
                entries = listOf(Triple(membershipId, status, null)),
            ).fold(
                onSuccess = { updated ->
                    val queuedMsg = if (updated.queuedOfflineCount > 0) {
                        "Saved offline (${updated.queuedOfflineCount} pending sync)"
                    } else {
                        "Attendance saved ($status)"
                    }
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            sessionDetailResource = AsyncResource.Success(updated),
                            actionMessage = queuedMsg,
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to mark attendance")) }
                },
            )
        }
    }

    fun markAllPresent(dojoId: String, sessionId: String) {
        val roster = (_uiState.value.sessionDetailResource as? AsyncResource.Success)?.data?.roster.orEmpty()
        if (roster.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            val entries = roster.map { Triple(it.membershipId, "PRESENT", "Bulk mark present") }
            masterRepository.markAttendance(dojoId, sessionId, entries).fold(
                onSuccess = { updated ->
                    val queuedMsg = if (updated.queuedOfflineCount > 0) {
                        "All ${roster.size} queued offline for safe sync"
                    } else {
                        "All ${roster.size} students marked PRESENT"
                    }
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            sessionDetailResource = AsyncResource.Success(updated),
                            actionMessage = queuedMsg,
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Bulk attendance update failed")) }
                },
            )
        }
    }

    fun retryOfflineSync(dojoId: String, sessionId: String? = null) {
        viewModelScope.launch {
            masterRepository.retryPendingAttendanceSync()
            _uiState.update { it.copy(actionMessage = "Offline attendance synchronization triggered.") }
            if (sessionId != null) {
                loadSessionDetail(dojoId, sessionId)
            } else {
                loadAttendanceWorkspace(dojoId)
            }
        }
    }

    fun submitQrCheckIn(dojoId: String, sessionId: String, token: String) {
        if (_uiState.value.actionInFlight || token.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            masterRepository.qrCheckIn(dojoId, sessionId, token.trim()).fold(
                onSuccess = { outcome ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            lastQrOutcome = outcome,
                            actionMessage = "${outcome.studentName} verified PRESENT",
                        )
                    }
                    loadSessionDetail(dojoId, sessionId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("QR verification failed")) }
                },
            )
        }
    }

    fun loadReport(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(reportResource = AsyncResource.Loading) }
            val current = _uiState.value
            masterRepository.loadAttendanceReport(
                dojoId = dojoId,
                period = current.selectedReportPeriod,
                from = current.reportFromDate.trim().takeIf { it.isNotBlank() },
                to = current.reportToDate.trim().takeIf { it.isNotBlank() },
                batchId = current.selectedBatchFilterId,
                membershipId = null,
            ).fold(
                onSuccess = { report -> _uiState.update { it.copy(reportResource = AsyncResource.Success(report)) } },
                onFailure = { e -> _uiState.update { it.copy(reportResource = AsyncResource.Error(e.toMasterMessage("Unable to build attendance report"))) } },
            )
        }
    }

    fun exportReportPdf(context: Context, report: MasterAttendanceReportData) {
        viewModelScope.launch {
            val summaryRows = listOf(
                "Period View" to report.period,
                "Attendance % (Excl. Leave)" to "${report.overall.attendancePercentage}%",
                "Total Records / Eligible" to "${report.overall.totalSessions} / ${report.overall.eligibleSessions}",
                "Present / Late / Absent / Leave" to "${report.overall.presentCount} / ${report.overall.lateCount} / ${report.overall.absentCount} / ${report.overall.excusedCount}",
            )
            val lines = report.studentBreakdown.take(28).map { st ->
                "${st.label} (${st.sublabel ?: ""}) — P:${st.presentCount} L:${st.lateCount} A:${st.absentCount} Leave:${st.excusedCount} (${st.attendancePercentage}%)"
            }
            KomsDocumentExporter.generateReportPdf(
                context = context,
                fileNamePrefix = "KOMS_Attendance_${report.period}",
                title = "DOJO ATTENDANCE REPORT (${report.period})",
                subtitle = "Attendance % calculated excluding approved leave",
                summaryRows = summaryRows,
                tableHeader = "STUDENT ATTENDANCE BREAKDOWN",
                tableLines = lines,
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf") },
                onFailure = { e -> _uiState.update { it.copy(actionError = e.message ?: "PDF export failed") } },
            )
        }
    }

    fun exportReportCsv(context: Context, report: MasterAttendanceReportData) {
        viewModelScope.launch {
            KomsDocumentExporter.writeCsvReportFile(
                context = context,
                fileNamePrefix = "KOMS_Attendance_${report.period}",
                csvContent = report.csvContent,
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "text/csv") },
                onFailure = { e -> _uiState.update { it.copy(actionError = e.message ?: "CSV export failed") } },
            )
        }
    }
}
