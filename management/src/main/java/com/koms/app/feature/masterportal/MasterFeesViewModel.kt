package com.koms.app.feature.masterportal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.core.export.FeeReceiptPdfData
import com.koms.app.core.export.KomsDocumentExporter
import com.koms.app.domain.model.FeeHistoryEntry
import com.koms.app.domain.model.FeeReceiptDetail
import com.koms.app.domain.model.MasterFeePaymentItem
import com.koms.app.domain.model.MasterFeePaymentOutcome
import com.koms.app.domain.model.MasterFeeType
import com.koms.app.domain.model.MasterFeesOverview
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.MonthlyFeeReportData
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterFeesUiState(
    val statusFilter: String? = null,
    val billingPeriodFilter: String = "",
    val reportMonthFilter: String = "",
    val assessmentsResource: AsyncResource<MasterFeesOverview> = AsyncResource.Loading,
    val feeTypes: List<MasterFeeType> = emptyList(),
    val students: List<MasterStudentSummary> = emptyList(),
    val paymentHistory: List<MasterFeePaymentItem> = emptyList(),
    val selectedHistory: List<FeeHistoryEntry> = emptyList(),
    val selectedReceiptDetail: FeeReceiptDetail? = null,
    val lastPaymentOutcome: MasterFeePaymentOutcome? = null,
    val monthlyReportResource: AsyncResource<MonthlyFeeReportData> = AsyncResource.Idle,
    val actionInFlight: Boolean = false,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterFeesViewModel @Inject constructor(
    private val masterRepository: MasterPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterFeesUiState())
    val uiState: StateFlow<MasterFeesUiState> = _uiState.asStateFlow()

    fun clearMessages() {
        _uiState.update { it.copy(actionMessage = null, actionError = null) }
    }

    fun clearHistory() {
        _uiState.update { it.copy(selectedHistory = emptyList()) }
    }

    fun dismissReceiptDetail() {
        _uiState.update { it.copy(selectedReceiptDetail = null) }
    }

    fun dismissLastPaymentOutcome() {
        _uiState.update { it.copy(lastPaymentOutcome = null) }
    }

    fun updateStatusFilter(dojoId: String, status: String?) {
        _uiState.update { it.copy(statusFilter = status) }
        loadAssessments(dojoId)
    }

    fun updateBillingPeriodFilter(period: String) {
        _uiState.update { it.copy(billingPeriodFilter = period) }
    }

    fun updateReportMonthFilter(month: String) {
        _uiState.update { it.copy(reportMonthFilter = month) }
    }

    fun loadFeesWorkspace(dojoId: String) {
        loadAssessments(dojoId)
        viewModelScope.launch {
            masterRepository.loadFeeTypes(dojoId).onSuccess { types ->
                _uiState.update { it.copy(feeTypes = types) }
            }
        }
        viewModelScope.launch {
            masterRepository.loadStudents(dojoId = dojoId, page = 1, limit = 100).onSuccess { res ->
                _uiState.update { it.copy(students = res.data.items) }
            }
        }
        loadPaymentHistory(dojoId)
    }

    fun loadAssessments(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(assessmentsResource = AsyncResource.Loading) }
            masterRepository.loadFeeAssessments(
                dojoId = dojoId,
                status = _uiState.value.statusFilter,
                billingPeriod = _uiState.value.billingPeriodFilter.trim().takeIf { it.isNotBlank() },
                page = 1,
                limit = 100,
            ).fold(
                onSuccess = { overview -> _uiState.update { it.copy(assessmentsResource = AsyncResource.Success(overview)) } },
                onFailure = { e -> _uiState.update { it.copy(assessmentsResource = AsyncResource.Error(e.toMasterMessage("Unable to load INR fee records"))) } },
            )
        }
    }

    fun loadPaymentHistory(dojoId: String) {
        viewModelScope.launch {
            masterRepository.loadFeePayments(dojoId, page = 1, limit = 100).onSuccess { page ->
                _uiState.update { it.copy(paymentHistory = page.items) }
            }
        }
    }

    fun loadMonthlyReport(dojoId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(monthlyReportResource = AsyncResource.Loading) }
            masterRepository.loadMonthlyFeeReport(
                dojoId = dojoId,
                month = _uiState.value.reportMonthFilter.trim().takeIf { it.isNotBlank() },
            ).fold(
                onSuccess = { report -> _uiState.update { it.copy(monthlyReportResource = AsyncResource.Success(report)) } },
                onFailure = { e -> _uiState.update { it.copy(monthlyReportResource = AsyncResource.Error(e.toMasterMessage("Unable to load fee report"))) } },
            )
        }
    }

    fun createFeeType(
        dojoId: String,
        name: String,
        code: String,
        defaultAmountInr: String,
        billingCycle: String,
        feeCategory: String,
        description: String?,
    ) {
        val numeric = defaultAmountInr.toDoubleOrNull()
        if (name.isBlank() || code.isBlank() || numeric == null || numeric < 0.0) {
            _uiState.update { it.copy(actionError = "Enter valid fee name, code, and non-negative INR amount.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            masterRepository.createFeeType(
                dojoId = dojoId,
                name = name.trim(),
                code = code.trim(),
                defaultAmountInr = String.format("%.2f", numeric),
                billingCycle = billingCycle,
                feeCategory = feeCategory,
                description = description?.trim()?.takeIf { it.isNotBlank() },
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Fee configuration saved.") }
                    loadFeesWorkspace(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to create fee type")) } },
            )
        }
    }

    fun toggleFeeTypeActive(dojoId: String, feeType: MasterFeeType) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null) }
            masterRepository.updateFeeType(
                dojoId = dojoId,
                feeTypeId = feeType.id,
                name = null,
                defaultAmountInr = null,
                billingCycle = null,
                feeCategory = null,
                description = null,
                isActive = !feeType.isActive,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "Fee category status updated.") }
                    loadFeesWorkspace(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to update fee type")) } },
            )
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
        val numeric = amountDueInr.toDoubleOrNull()
        if (membershipId.isBlank() || feeTypeId.isBlank() || billingPeriod.isBlank() || dueDate.isBlank() || numeric == null || numeric <= 0.0) {
            _uiState.update { it.copy(actionError = "Select student, fee category, billing period, due date, and positive INR amount.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            masterRepository.createFeeAssessment(
                dojoId = dojoId,
                membershipId = membershipId,
                feeTypeId = feeTypeId,
                billingPeriod = billingPeriod.trim(),
                billingPeriodStart = dueDate.trim(),
                billingPeriodEnd = dueDate.trim(),
                dueDate = dueDate.trim(),
                amountDueInr = String.format("%.2f", numeric),
                notes = notes?.trim()?.takeIf { it.isNotBlank() },
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionInFlight = false, actionMessage = "INR fee due created.") }
                    loadFeesWorkspace(dojoId)
                },
                onFailure = { e -> _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to assess fee")) } },
            )
        }
    }

    fun recordPayment(
        dojoId: String,
        assessmentId: String,
        amountReceivedInr: String,
        notes: String?,
        waiveRemaining: Boolean,
    ) = recordManualPayment(
        dojoId = dojoId,
        assessmentId = assessmentId,
        amountReceivedInr = amountReceivedInr,
        paymentMethod = "CASH",
        paymentDate = null,
        referenceNote = null,
        notes = notes,
        waiveRemaining = waiveRemaining,
    )

    fun recordManualPayment(
        dojoId: String,
        assessmentId: String,
        amountReceivedInr: String,
        paymentMethod: String,
        paymentDate: String?,
        referenceNote: String?,
        notes: String?,
        waiveRemaining: Boolean,
    ) {
        val numeric = amountReceivedInr.toDoubleOrNull()
        if (numeric == null || numeric < 0.0 || (numeric == 0.0 && !waiveRemaining)) {
            _uiState.update { it.copy(actionError = "Enter a valid positive INR payment or choose Waive Remaining.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            masterRepository.recordManualFeePayment(
                dojoId = dojoId,
                assessmentId = assessmentId,
                amountReceivedInr = String.format("%.2f", numeric),
                notes = notes?.trim()?.takeIf { it.isNotBlank() },
                waiveRemaining = waiveRemaining,
                paymentMethod = paymentMethod,
                paymentDate = paymentDate?.trim()?.takeIf { it.isNotBlank() },
                referenceNote = referenceNote?.trim()?.takeIf { it.isNotBlank() },
            ).fold(
                onSuccess = { outcome ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            lastPaymentOutcome = outcome,
                            actionMessage = "Manual INR payment recorded (${outcome.status}). Receipt: ${outcome.receiptNumber ?: "N/A"}",
                        )
                    }
                    loadFeesWorkspace(dojoId)
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to record manual payment")) }
                },
            )
        }
    }

    fun loadAssessmentHistory(dojoId: String, assessmentId: String) {
        viewModelScope.launch {
            masterRepository.loadFeeHistory(dojoId, assessmentId).fold(
                onSuccess = { list -> _uiState.update { it.copy(selectedHistory = list) } },
                onFailure = { e -> _uiState.update { it.copy(actionError = e.toMasterMessage("Unable to load payment history")) } },
            )
        }
    }

    fun openReceiptDetail(dojoId: String, receiptId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null) }
            masterRepository.loadFeeReceipt(dojoId, receiptId).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(actionInFlight = false, selectedReceiptDetail = detail) }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(actionInFlight = false, actionError = e.toMasterMessage("Unable to load receipt")) }
                },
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
                onFailure = { err -> _uiState.update { it.copy(actionError = err.message ?: "Receipt PDF generation failed") } },
            )
        }
    }

    fun exportMonthlyReportPdf(context: Context, report: MonthlyFeeReportData) {
        viewModelScope.launch {
            val summaryRows = listOf(
                "Total Expected" to "₹${report.totalExpectedInr}",
                "Total Collected" to "₹${report.totalCollectedInr}",
                "Total Pending" to "₹${report.totalOutstandingInr}",
                "Payments / Paid / Partial / Waived" to "${report.paymentCount} / ${report.paidCount} / ${report.partialCount} / ${report.waivedCount}",
            )
            val lines = report.monthlyCollections.map { (m, amt) -> "Month $m : ₹$amt" } +
                report.methodBreakdown.map { (method, amt) -> "Method $method : ₹$amt" }
            KomsDocumentExporter.generateReportPdf(
                context = context,
                fileNamePrefix = "KOMS_Fees_Report",
                title = "DOJO MANUAL INR FEE REPORT",
                subtitle = "Zero payment gateway • Immutable receipt ledger",
                summaryRows = summaryRows,
                tableHeader = "MONTHLY COLLECTIONS & PAYMENT METHODS",
                tableLines = lines,
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf") },
                onFailure = { err -> _uiState.update { it.copy(actionError = err.message ?: "Fee PDF export failed") } },
            )
        }
    }

    fun exportMonthlyReportCsv(context: Context, report: MonthlyFeeReportData) {
        viewModelScope.launch {
            KomsDocumentExporter.writeCsvReportFile(
                context = context,
                fileNamePrefix = "KOMS_Fees_Report",
                csvContent = report.csvContent,
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "text/csv") },
                onFailure = { err -> _uiState.update { it.copy(actionError = err.message ?: "Fee CSV export failed") } },
            )
        }
    }
}
