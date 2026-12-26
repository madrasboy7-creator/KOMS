package com.koms.app.feature.seniorportal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.export.FeeReceiptPdfData
import com.koms.app.core.export.KomsDocumentExporter
import com.koms.app.domain.model.AttendanceDashboardData
import com.koms.app.domain.model.FeeReceiptDetail
import com.koms.app.domain.model.MasterAnnouncement
import com.koms.app.domain.model.MasterApplication
import com.koms.app.domain.model.MasterAttendanceReportData
import com.koms.app.domain.model.MasterAttendanceSession
import com.koms.app.domain.model.MasterAttendanceSessionDetail
import com.koms.app.domain.model.MasterDojoSettings
import com.koms.app.domain.model.MasterEvent
import com.koms.app.domain.model.MasterEventRegistration
import com.koms.app.domain.model.MasterFeePaymentItem
import com.koms.app.domain.model.MasterFeePaymentOutcome
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MasterTournamentDetail
import com.koms.app.domain.model.MasterTournamentSummary
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.QrCheckInOutcome
import com.koms.app.domain.model.SeniorFeesOverview
import com.koms.app.domain.model.SeniorGradingsOverview
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.domain.model.TrainingBatch
import com.koms.app.domain.repository.SeniorPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SeniorOperationsUiState(
    val applications: AsyncResource<PaginatedList<MasterApplication>> = AsyncResource.Loading,
    val selectedAppStatus: String? = "PENDING",
    val students: AsyncResource<PaginatedList<MasterStudentSummary>> = AsyncResource.Loading,
    val studentQuery: String = "",
    val selectedStudentStatus: String? = null,
    val selectedBatchFilterId: String? = null,
    val selectedStudentDetail: MasterStudentDetail? = null,
    val batches: List<TrainingBatch> = emptyList(),
    val attendanceDashboard: AttendanceDashboardData? = null,
    val attendanceReport: AsyncResource<MasterAttendanceReportData> = AsyncResource.Idle,
    val sessions: AsyncResource<PaginatedList<MasterAttendanceSession>> = AsyncResource.Loading,
    val sessionDetail: AsyncResource<MasterAttendanceSessionDetail> = AsyncResource.Loading,
    val lastQrOutcome: QrCheckInOutcome? = null,
    val fees: AsyncResource<SeniorFeesOverview> = AsyncResource.Loading,
    val selectedFeeStatus: String? = null,
    val paymentHistory: List<MasterFeePaymentItem> = emptyList(),
    val selectedReceiptDetail: FeeReceiptDetail? = null,
    val lastPaymentOutcome: MasterFeePaymentOutcome? = null,
    val gradings: AsyncResource<SeniorGradingsOverview> = AsyncResource.Loading,
    val events: AsyncResource<List<MasterEvent>> = AsyncResource.Loading,
    val eventRegistrations: List<MasterEventRegistration> = emptyList(),
    val selectedEventTitle: String? = null,
    val tournaments: AsyncResource<List<MasterTournamentSummary>> = AsyncResource.Loading,
    val tournamentDetail: AsyncResource<MasterTournamentDetail> = AsyncResource.Loading,
    val announcements: AsyncResource<List<MasterAnnouncement>> = AsyncResource.Loading,
    val settings: AsyncResource<MasterDojoSettings> = AsyncResource.Loading,
    val actionInFlight: Boolean = false,
    val actionMessage: String? = null,
    val errorMessage: String? = null,
    val permissionRevoked: Boolean = false,
)

@HiltViewModel
class SeniorOperationsViewModel @Inject constructor(
    private val seniorRepository: SeniorPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SeniorOperationsUiState())
    val uiState: StateFlow<SeniorOperationsUiState> = _uiState.asStateFlow()

    fun clearFeedback() {
        _uiState.update { it.copy(actionMessage = null, errorMessage = null) }
    }

    fun clearStudentDetail() {
        _uiState.update { it.copy(selectedStudentDetail = null) }
    }

    fun clearEventRegistrations() {
        _uiState.update { it.copy(selectedEventTitle = null, eventRegistrations = emptyList()) }
    }

    private fun handleError(throwable: Throwable, fallback: String): String {
        if (throwable.isPermissionForbidden()) {
            _uiState.update { it.copy(permissionRevoked = true) }
        }
        return throwable.toSeniorMessage(fallback)
    }

    // --- APPLICATIONS ---

    fun loadApplications(dojoId: String, status: String? = _uiState.value.selectedAppStatus) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedAppStatus = status, applications = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadApplications(dojoId, status).fold(
                onSuccess = { list -> _uiState.update { it.copy(applications = AsyncResource.Success(list)) } },
                onFailure = { e -> _uiState.update { it.copy(applications = AsyncResource.Error(handleError(e, "Unable to load applications"))) } },
            )
        }
    }

    fun approveApplication(dojoId: String, applicationId: String, reviewNotes: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.approveApplication(dojoId, applicationId, reviewNotes?.takeIf { it.isNotBlank() }).fold(
                onSuccess = { res ->
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = res.message) }
                    loadApplications(dojoId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to approve application")) }
                },
            )
        }
    }

    fun requestCorrection(dojoId: String, applicationId: String, notes: String) {
        if (notes.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter correction notes for the applicant.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.requestCorrection(dojoId, applicationId, notes.trim()).fold(
                onSuccess = { res ->
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = res.message) }
                    loadApplications(dojoId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to request correction")) }
                },
            )
        }
    }

    fun rejectApplication(dojoId: String, applicationId: String, reason: String) {
        if (reason.isBlank()) {
            _uiState.update { it.copy(errorMessage = "A rejection reason is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.rejectApplication(dojoId, applicationId, reason.trim()).fold(
                onSuccess = { res ->
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = res.message) }
                    loadApplications(dojoId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to reject application")) }
                },
            )
        }
    }

    // --- STUDENTS (READ-ONLY) ---

    fun updateStudentQuery(query: String) {
        _uiState.update { it.copy(studentQuery = query) }
    }

    fun updateStudentFilters(dojoId: String, status: String?, batchId: String?) {
        _uiState.update { it.copy(selectedStudentStatus = status, selectedBatchFilterId = batchId) }
        loadStudents(dojoId)
    }

    fun loadBatches(dojoId: String) {
        viewModelScope.launch {
            seniorRepository.loadBatches(dojoId).onSuccess { items ->
                _uiState.update { it.copy(batches = items) }
            }
        }
    }

    fun loadStudents(dojoId: String) {
        viewModelScope.launch {
            if (_uiState.value.batches.isEmpty()) {
                loadBatches(dojoId)
            }
            _uiState.update { it.copy(students = AsyncResource.Loading, permissionRevoked = false) }
            val current = _uiState.value
            seniorRepository.loadStudents(
                dojoId = dojoId,
                query = current.studentQuery.takeIf { it.isNotBlank() },
                status = current.selectedStudentStatus,
                batchId = current.selectedBatchFilterId,
                page = 1,
                limit = 100,
            ).fold(
                onSuccess = { list -> _uiState.update { it.copy(students = AsyncResource.Success(list)) } },
                onFailure = { e -> _uiState.update { it.copy(students = AsyncResource.Error(handleError(e, "Unable to load students"))) } },
            )
        }
    }

    fun openStudentDetail(dojoId: String, membershipId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.loadStudentDetail(dojoId, membershipId).fold(
                onSuccess = { detail -> _uiState.update { it.copy(actionInFlight = false, selectedStudentDetail = detail) } },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to load student details")) } },
            )
        }
    }

    fun updateStudentBiodata(dojoId: String, membershipId: String, input: StudentBiodataInput) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.updateStudentBiodata(dojoId, membershipId, input).fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            selectedStudentDetail = updated,
                            actionMessage = "Student biodata updated.",
                        )
                    }
                    loadStudents(dojoId)
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to update student biodata"))
                    }
                },
            )
        }
    }

    // --- ATTENDANCE & QR CHECK-IN ---

    fun loadAttendanceSessions(dojoId: String) {
        viewModelScope.launch {
            if (_uiState.value.batches.isEmpty()) loadBatches(dojoId)
            seniorRepository.loadAttendanceDashboard(dojoId).onSuccess { dash ->
                _uiState.update { it.copy(attendanceDashboard = dash) }
            }
            _uiState.update { it.copy(sessions = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadAttendanceSessions(dojoId, batchId = _uiState.value.selectedBatchFilterId).fold(
                onSuccess = { list -> _uiState.update { it.copy(sessions = AsyncResource.Success(list)) } },
                onFailure = { e -> _uiState.update { it.copy(sessions = AsyncResource.Error(handleError(e, "Unable to load attendance sessions"))) } },
            )
        }
    }

    fun createAttendanceSession(
        dojoId: String,
        title: String,
        dateIso: String,
        startTime: String?,
        endTime: String?,
        trainingBatchId: String? = null,
    ) {
        if (title.isBlank() || dateIso.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Session title and date (YYYY-MM-DD) are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.createAttendanceSession(
                dojoId = dojoId,
                sessionTitle = title.trim(),
                sessionDate = dateIso.trim(),
                startTime = startTime?.takeIf { it.isNotBlank() },
                endTime = endTime?.takeIf { it.isNotBlank() },
                trainingBatchId = trainingBatchId,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Training session created.") }
                    loadAttendanceSessions(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to create session")) } },
            )
        }
    }

    fun loadAttendanceSessionDetail(dojoId: String, sessionId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(sessionDetail = AsyncResource.Loading, lastQrOutcome = null, permissionRevoked = false) }
            seniorRepository.loadAttendanceSessionDetail(dojoId, sessionId).fold(
                onSuccess = { detail -> _uiState.update { it.copy(sessionDetail = AsyncResource.Success(detail)) } },
                onFailure = { e -> _uiState.update { it.copy(sessionDetail = AsyncResource.Error(handleError(e, "Unable to load session roster"))) } },
            )
        }
    }

    fun markSingleAttendance(dojoId: String, sessionId: String, membershipId: String, status: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.markAttendance(dojoId, sessionId, listOf(membershipId to status)).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Attendance saved ($status)") }
                    loadAttendanceSessionDetail(dojoId, sessionId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to mark attendance")) } },
            )
        }
    }

    fun processQrCheckIn(dojoId: String, sessionId: String, token: String) {
        if (_uiState.value.actionInFlight || token.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.submitQrCheckIn(dojoId, sessionId, token.trim()).fold(
                onSuccess = { outcome ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            lastQrOutcome = outcome,
                            actionMessage = "${outcome.studentName} verified PRESENT",
                        )
                    }
                    loadAttendanceSessionDetail(dojoId, sessionId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "QR check-in rejected")) }
                },
            )
        }
    }

    fun markAllPresent(dojoId: String, sessionId: String) {
        val roster = (_uiState.value.sessionDetail as? AsyncResource.Success)?.data?.roster.orEmpty()
        if (roster.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.markAttendance(dojoId, sessionId, roster.map { it.membershipId to "PRESENT" }).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Marked/queued ${roster.size} students PRESENT") }
                    loadAttendanceSessionDetail(dojoId, sessionId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Bulk attendance failed")) } },
            )
        }
    }

    fun loadAttendanceReport(dojoId: String, period: String = "MONTHLY", from: String? = null, to: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(attendanceReport = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadAttendanceReport(dojoId, period, from?.takeIf { it.isNotBlank() }, to?.takeIf { it.isNotBlank() }).fold(
                onSuccess = { report -> _uiState.update { it.copy(attendanceReport = AsyncResource.Success(report)) } },
                onFailure = { e -> _uiState.update { it.copy(attendanceReport = AsyncResource.Error(handleError(e, "Unable to load attendance report"))) } },
            )
        }
    }

    fun exportAttendanceReportPdf(context: Context, report: MasterAttendanceReportData) {
        viewModelScope.launch {
            KomsDocumentExporter.generateReportPdf(
                context = context,
                fileNamePrefix = "KOMS_Senior_Attendance_${report.period}",
                title = "DOJO ATTENDANCE REPORT (${report.period})",
                subtitle = "Excludes approved leave",
                summaryRows = listOf(
                    "Attendance % (Excl. Leave)" to "${report.overall.attendancePercentage}%",
                    "Present / Late / Absent / Leave" to "${report.overall.presentCount} / ${report.overall.lateCount} / ${report.overall.absentCount} / ${report.overall.excusedCount}",
                ),
                tableHeader = "STUDENT ATTENDANCE SUMMARY",
                tableLines = report.studentBreakdown.take(28).map { st ->
                    "${st.label} (${st.sublabel ?: ""}) — P:${st.presentCount} L:${st.lateCount} A:${st.absentCount} Lv:${st.excusedCount} (${st.attendancePercentage}%)"
                },
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf") },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.message ?: "PDF export failed") } },
            )
        }
    }

    fun exportAttendanceReportCsv(context: Context, report: MasterAttendanceReportData) {
        viewModelScope.launch {
            KomsDocumentExporter.writeCsvReportFile(context, "KOMS_Senior_Attendance_${report.period}", report.csvContent).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "text/csv") },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.message ?: "CSV export failed") } },
            )
        }
    }

    // --- MANUAL FEE MANAGEMENT (INR) ---

    fun updateFeeStatusFilter(dojoId: String, status: String?) {
        _uiState.update { it.copy(selectedFeeStatus = status) }
        loadFees(dojoId)
    }

    fun loadFees(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(fees = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadFeeAssessments(dojoId, status = _uiState.value.selectedFeeStatus, page = 1, limit = 100).fold(
                onSuccess = { overview -> _uiState.update { it.copy(fees = AsyncResource.Success(overview)) } },
                onFailure = { e -> _uiState.update { it.copy(fees = AsyncResource.Error(handleError(e, "Unable to load fees"))) } },
            )
        }
        viewModelScope.launch {
            seniorRepository.loadFeePayments(dojoId, page = 1, limit = 50).onSuccess { res ->
                _uiState.update { it.copy(paymentHistory = res.items) }
            }
        }
    }

    fun createFeeType(dojoId: String, name: String, code: String, defaultAmountInr: String, billingCycle: String, feeCategory: String) {
        val numeric = defaultAmountInr.toDoubleOrNull()
        if (name.isBlank() || code.isBlank() || numeric == null || numeric < 0.0) {
            _uiState.update { it.copy(errorMessage = "Enter valid fee name, code, and INR amount.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.createFeeType(dojoId, name.trim(), code.trim(), String.format("%.2f", numeric), billingCycle, feeCategory).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Fee category saved.") }
                    loadFees(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to configure fee category")) } },
            )
        }
    }

    fun createFeeAssessment(
        dojoId: String,
        membershipId: String,
        feeTypeId: String,
        billingPeriod: String,
        dueDate: String,
        amountDueInr: String,
    ) {
        val numeric = amountDueInr.toDoubleOrNull()
        if (membershipId.isBlank() || feeTypeId.isBlank() || billingPeriod.isBlank() || dueDate.isBlank() || numeric == null || numeric <= 0.0) {
            _uiState.update { it.copy(errorMessage = "Enter a valid student, fee type, period, due date, and positive INR amount.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.createFeeAssessment(
                dojoId = dojoId,
                membershipId = membershipId,
                feeTypeId = feeTypeId,
                billingPeriod = billingPeriod.trim(),
                billingPeriodStart = dueDate.trim(),
                billingPeriodEnd = dueDate.trim(),
                dueDate = dueDate.trim(),
                amountDueInr = String.format("%.2f", numeric),
                notes = "Assessed by Senior Instructor",
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "INR fee assessment recorded.") }
                    loadFees(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to create assessment")) } },
            )
        }
    }

    fun dismissLastPaymentOutcome() {
        _uiState.update { it.copy(lastPaymentOutcome = null) }
    }

    fun dismissReceiptDetail() {
        _uiState.update { it.copy(selectedReceiptDetail = null) }
    }

    fun openReceiptDetail(dojoId: String, receiptId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.loadFeeReceipt(dojoId, receiptId).fold(
                onSuccess = { detail -> _uiState.update { it.copy(actionInFlight = false, selectedReceiptDetail = detail) } },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to load receipt")) } },
            )
        }
    }

    fun exportReceiptPdf(context: Context, detail: FeeReceiptDetail) {
        viewModelScope.launch {
            KomsDocumentExporter.generateFeeReceiptPdf(
                context = context,
                receipt = FeeReceiptPdfData(
                    receiptNumber = detail.receiptNumber,
                    dojoName = detail.dojoName,
                    dojoAddress = detail.dojoAddress,
                    studentName = detail.studentName,
                    studentId = detail.membershipNumber,
                    feeTypeName = detail.feeTypeName,
                    billingPeriod = detail.billingPeriod,
                    totalAmountInr = detail.totalAmountInr,
                    amountPaidInr = detail.amountPaidInr,
                    balanceAfterInr = detail.balanceAfterInr,
                    paymentMethod = detail.paymentMethod,
                    paymentDate = detail.paymentDate,
                    status = detail.assessmentStatus,
                    issuedByName = detail.issuedByName,
                    remarks = detail.remarks,
                ),
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf") },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.message ?: "Receipt PDF export failed") } },
            )
        }
    }

    fun recordManualPayment(
        dojoId: String,
        assessmentId: String,
        amountInr: String,
        notes: String?,
        waiveRemaining: Boolean,
        paymentMethod: String = "CASH",
        paymentDate: String? = null,
        referenceNote: String? = null,
    ) {
        val numeric = amountInr.toDoubleOrNull()
        if (numeric == null || numeric < 0.0 || (numeric == 0.0 && !waiveRemaining)) {
            _uiState.update { it.copy(errorMessage = "Enter a valid INR amount received.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.recordManualFeePayment(
                dojoId = dojoId,
                assessmentId = assessmentId,
                amountReceivedInr = String.format("%.2f", numeric),
                notes = notes,
                waiveRemaining = waiveRemaining,
                paymentMethod = paymentMethod,
                paymentDate = paymentDate?.takeIf { it.isNotBlank() },
                referenceNote = referenceNote?.takeIf { it.isNotBlank() },
            ).fold(
                onSuccess = { outcome ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            lastPaymentOutcome = outcome,
                            actionMessage = "Manual fee updated (${outcome.status}). Receipt: ${outcome.receiptNumber ?: "N/A"}",
                        )
                    }
                    loadFees(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to record payment")) } },
            )
        }
    }

    // --- GRADINGS ---

    fun loadGradings(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(gradings = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadGradings(dojoId).fold(
                onSuccess = { data -> _uiState.update { it.copy(gradings = AsyncResource.Success(data)) } },
                onFailure = { e -> _uiState.update { it.copy(gradings = AsyncResource.Error(handleError(e, "Unable to load grading records"))) } },
            )
        }
    }

    fun recordGrading(dojoId: String, membershipId: String, toBeltRankId: String, gradingDate: String, passed: Boolean, remarks: String?) {
        if (membershipId.isBlank() || toBeltRankId.isBlank() || gradingDate.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Student, target belt, and grading date are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.recordGrading(dojoId, membershipId, toBeltRankId, gradingDate.trim(), passed, remarks).fold(
                onSuccess = { didPass ->
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = if (didPass) "Grading PASSED & recorded." else "Grading recorded.") }
                    loadGradings(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to record grading")) } },
            )
        }
    }

    // --- EVENTS ---

    fun loadEvents(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(events = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadEvents(dojoId).fold(
                onSuccess = { list -> _uiState.update { it.copy(events = AsyncResource.Success(list)) } },
                onFailure = { e -> _uiState.update { it.copy(events = AsyncResource.Error(handleError(e, "Unable to load dojo events"))) } },
            )
        }
    }

    fun loadEventRegistrations(dojoId: String, eventId: String, eventTitle: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.loadEventRegistrations(dojoId, eventId).fold(
                onSuccess = { regs -> _uiState.update { it.copy(actionInFlight = false, selectedEventTitle = eventTitle, eventRegistrations = regs) } },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to load participants")) } },
            )
        }
    }

    fun createEvent(
        dojoId: String,
        title: String,
        eventType: String,
        location: String?,
        startsAt: String,
        endsAt: String,
        isPublic: Boolean,
    ) {
        if (title.isBlank() || startsAt.isBlank() || endsAt.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Event title, start date/time, and end date/time are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.createEvent(
                dojoId = dojoId,
                title = title.trim(),
                description = null,
                eventType = eventType,
                location = location?.takeIf { it.isNotBlank() },
                startsAt = startsAt.trim(),
                endsAt = endsAt.trim(),
                isPublic = isPublic,
                maxParticipants = null,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Dojo event created.") }
                    loadEvents(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to create event")) } },
            )
        }
    }

    fun toggleEventVisibility(dojoId: String, eventId: String, isPublic: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.toggleEventVisibility(dojoId, eventId, isPublic).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = if (isPublic) "Event published to Public Portal" else "Event set to dojo-only") }
                    loadEvents(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to update event")) } },
            )
        }
    }

    // --- TOURNAMENTS (5-JUDGE SCORING) ---

    fun loadTournaments(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(tournaments = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadTournaments(dojoId).fold(
                onSuccess = { list -> _uiState.update { it.copy(tournaments = AsyncResource.Success(list)) } },
                onFailure = { e -> _uiState.update { it.copy(tournaments = AsyncResource.Error(handleError(e, "Unable to load tournaments"))) } },
            )
        }
    }

    fun loadTournamentDetail(dojoId: String, tournamentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(tournamentDetail = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadTournamentDetail(dojoId, tournamentId).fold(
                onSuccess = { detail -> _uiState.update { it.copy(tournamentDetail = AsyncResource.Success(detail)) } },
                onFailure = { e -> _uiState.update { it.copy(tournamentDetail = AsyncResource.Error(handleError(e, "Unable to load tournament details"))) } },
            )
        }
    }

    fun submitJudgeScore(dojoId: String, tournamentId: String, categoryId: String, participantId: String, rawScoreInput: String) {
        val score = rawScoreInput.toDoubleOrNull()
        if (score == null || score < 1.0 || score > 10.0) {
            _uiState.update { it.copy(errorMessage = "Judge score must be between 1.0 and 10.0.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.submitJudgeScore(dojoId, tournamentId, categoryId, participantId, score).fold(
                onSuccess = { calc ->
                    val suffix = calc?.let { " • Middle-3 Final: ${it.finalScore}" } ?: ""
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Score $score submitted$suffix") }
                    loadTournamentDetail(dojoId, tournamentId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Judge score rejected")) } },
            )
        }
    }

    // --- ANNOUNCEMENTS & SETTINGS ---

    fun loadAnnouncements(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(announcements = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadAnnouncements(dojoId).fold(
                onSuccess = { list -> _uiState.update { it.copy(announcements = AsyncResource.Success(list)) } },
                onFailure = { e -> _uiState.update { it.copy(announcements = AsyncResource.Error(handleError(e, "Unable to load announcements"))) } },
            )
        }
    }

    fun publishAnnouncement(dojoId: String, title: String, body: String, isPublic: Boolean, targetRole: String?) {
        if (title.isBlank() || body.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Announcement title and message body are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, errorMessage = null) }
            seniorRepository.createAnnouncement(dojoId, title.trim(), body.trim(), isPublic, targetRole).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Announcement published.") }
                    loadAnnouncements(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, errorMessage = handleError(e, "Unable to publish announcement")) } },
            )
        }
    }

    fun loadSettings(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(settings = AsyncResource.Loading, permissionRevoked = false) }
            seniorRepository.loadDojoSettings(dojoId).fold(
                onSuccess = { data -> _uiState.update { it.copy(settings = AsyncResource.Success(data)) } },
                onFailure = { e -> _uiState.update { it.copy(settings = AsyncResource.Error(handleError(e, "Unable to load dojo settings"))) } },
            )
        }
    }
}
