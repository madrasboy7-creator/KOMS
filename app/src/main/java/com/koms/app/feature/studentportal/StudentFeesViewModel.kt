package com.koms.app.feature.studentportal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.export.FeeReceiptPdfData
import com.koms.app.core.export.KomsDocumentExporter
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.model.StudentFeeAssessment
import com.koms.app.domain.model.StudentFeeReceipt
import com.koms.app.domain.model.StudentFeesData
import com.koms.app.domain.model.StudentProfile
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentFeesUiState(
    val resource: AsyncResource<StudentDataResult<StudentFeesData>> = AsyncResource.Loading,
    val selectedFee: StudentFeeAssessment? = null,
    val receipts: List<StudentFeeReceipt> = emptyList(),
    val selectedReceipt: StudentFeeReceipt? = null,
    val profile: StudentProfile? = null,
    val exportError: String? = null,
) : UiState

sealed interface StudentFeesEvent : UiEvent {
    data object Refresh : StudentFeesEvent
    data class SelectFee(val fee: StudentFeeAssessment?) : StudentFeesEvent
    data class SelectReceipt(val receipt: StudentFeeReceipt?) : StudentFeesEvent
}

@HiltViewModel
class StudentFeesViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentFeesUiState())
    val uiState: StateFlow<StudentFeesUiState> = _uiState.asStateFlow()

    init {
        loadAll()
    }

    fun onEvent(event: StudentFeesEvent) {
        when (event) {
            StudentFeesEvent.Refresh -> loadAll()
            is StudentFeesEvent.SelectFee -> _uiState.update { it.copy(selectedFee = event.fee) }
            is StudentFeesEvent.SelectReceipt -> _uiState.update { it.copy(selectedReceipt = event.receipt) }
        }
    }

    fun clearExportError() {
        _uiState.update { it.copy(exportError = null) }
    }

    fun downloadReceiptPdf(context: Context, receipt: StudentFeeReceipt) {
        viewModelScope.launch {
            val detail = receipt.receiptId?.let { id ->
                repository.loadFeeReceiptDetail(id).getOrNull()
            } ?: receipt
            val prof = _uiState.value.profile ?: repository.loadProfile().getOrNull()?.data
            KomsDocumentExporter.generateFeeReceiptPdf(
                context = context,
                receipt = FeeReceiptPdfData(
                    organisationName = prof?.organisationName ?: "OKINAWA SHORIN RYU KARATE DO - INDIA",
                    receiptNumber = detail.receiptNumber,
                    dojoName = prof?.dojoName ?: "KOMS Dojo",
                    dojoAddress = prof?.dojoLocation,
                    studentName = prof?.fullName ?: "KOMS Student",
                    studentId = prof?.membershipNumber ?: detail.assessmentId,
                    feeTypeName = detail.feeTypeName,
                    billingPeriod = detail.billingPeriod,
                    totalAmountInr = detail.cumulativePaidInr,
                    amountPaidInr = detail.amountPaidInr,
                    balanceAfterInr = detail.balanceAfterInr ?: "0.00",
                    paymentMethod = detail.paymentMethod ?: "MANUAL",
                    paymentDate = detail.paymentDate ?: detail.issuedAtIso.take(10),
                    status = detail.status,
                    issuedByName = detail.issuedByName,
                    remarks = detail.notes,
                ),
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf") },
                onFailure = { e -> _uiState.update { it.copy(exportError = e.message ?: "Receipt PDF export failed") } },
            )
        }
    }

    private fun loadAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading, exportError = null) }
            repository.loadFees(page = 1, limit = 50)
                .onSuccess { result -> _uiState.update { it.copy(resource = AsyncResource.Success(result)) } }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load fee status"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
        viewModelScope.launch {
            repository.loadFeeReceipts(page = 1, limit = 50).onSuccess { page ->
                _uiState.update { it.copy(receipts = page.items) }
            }
        }
        viewModelScope.launch {
            repository.loadProfile().onSuccess { res ->
                _uiState.update { it.copy(profile = res.data) }
            }
        }
    }
}
