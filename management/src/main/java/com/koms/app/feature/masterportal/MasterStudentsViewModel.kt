package com.koms.app.feature.masterportal

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiState
import com.koms.app.core.export.KomsDocumentExporter
import com.koms.app.core.export.StudentIdCardData
import com.koms.app.core.media.KomsMediaUploadHelper
import com.koms.app.core.network.KomsApiService
import com.koms.app.domain.model.MasterDataResult
import com.koms.app.domain.model.MasterStudentCreatedResult
import com.koms.app.domain.model.MasterStudentDetail
import com.koms.app.domain.model.MasterStudentFormMetadata
import com.koms.app.domain.model.MasterStudentSummary
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.StudentBiodataInput
import com.koms.app.domain.repository.MasterPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MasterStudentsUiState(
    val query: String = "",
    val statusFilter: String? = null,
    val beltRankFilterId: String? = null,
    val batchFilterId: String? = null,
    val formMetadata: MasterStudentFormMetadata? = null,
    val studentsResource: AsyncResource<MasterDataResult<PaginatedList<MasterStudentSummary>>> = AsyncResource.Loading,
    val detailResource: AsyncResource<MasterStudentDetail> = AsyncResource.Idle,
    val actionInFlight: Boolean = false,
    val isUploadingMedia: Boolean = false,
    val createdStudentResult: MasterStudentCreatedResult? = null,
    val actionMessage: String? = null,
    val actionError: String? = null,
) : UiState

@HiltViewModel
class MasterStudentsViewModel @Inject constructor(
    private val masterRepository: MasterPortalRepository,
    private val apiService: KomsApiService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MasterStudentsUiState())
    val uiState: StateFlow<MasterStudentsUiState> = _uiState.asStateFlow()

    fun updateQuery(value: String) {
        _uiState.update { it.copy(query = value) }
    }

    fun updateStatusFilter(dojoId: String, status: String?) {
        _uiState.update { it.copy(statusFilter = status) }
        loadStudents(dojoId)
    }

    fun updateBeltFilter(dojoId: String, beltRankId: String?) {
        _uiState.update { it.copy(beltRankFilterId = beltRankId) }
        loadStudents(dojoId)
    }

    fun updateBatchFilter(dojoId: String, batchId: String?) {
        _uiState.update { it.copy(batchFilterId = batchId) }
        loadStudents(dojoId)
    }

    fun clearAllFilters(dojoId: String) {
        _uiState.update {
            it.copy(
                query = "",
                statusFilter = null,
                beltRankFilterId = null,
                batchFilterId = null,
            )
        }
        loadStudents(dojoId)
    }

    fun clearMessages() {
        _uiState.update { it.copy(actionMessage = null, actionError = null) }
    }

    fun dismissCreatedStudentResult() {
        _uiState.update { it.copy(createdStudentResult = null) }
    }

    fun loadFormMetadata(dojoId: String) {
        viewModelScope.launch {
            masterRepository.loadStudentFormMetadata(dojoId).onSuccess { meta ->
                _uiState.update { it.copy(formMetadata = meta) }
            }
        }
    }

    fun loadStudents(dojoId: String) {
        viewModelScope.launch {
            if (_uiState.value.formMetadata == null) {
                loadFormMetadata(dojoId)
            }
            _uiState.update { it.copy(studentsResource = AsyncResource.Loading) }
            val current = _uiState.value
            masterRepository.loadStudents(
                dojoId = dojoId,
                query = current.query.takeIf { it.isNotBlank() },
                status = current.statusFilter,
                beltRankId = current.beltRankFilterId,
                batchId = current.batchFilterId,
                page = 1,
                limit = 100,
            ).fold(
                onSuccess = { result ->
                    _uiState.update { it.copy(studentsResource = AsyncResource.Success(result)) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(studentsResource = AsyncResource.Error(error.toMasterMessage("Unable to load students")))
                    }
                },
            )
        }
    }

    fun createStudent(dojoId: String, input: StudentBiodataInput, onCreated: () -> Unit = {}) {
        if (input.fullName.isNullOrBlank()) {
            _uiState.update { it.copy(actionError = "Student full name is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null, actionMessage = null) }
            masterRepository.createStudent(dojoId, input).fold(
                onSuccess = { created ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            createdStudentResult = created,
                            actionMessage = "Student ${created.membershipNumber} registered successfully.",
                        )
                    }
                    onCreated()
                    loadStudents(dojoId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            actionError = error.toMasterMessage("Unable to register student"),
                        )
                    }
                },
            )
        }
    }

    fun loadStudentDetail(dojoId: String, membershipId: String) {
        viewModelScope.launch {
            if (_uiState.value.formMetadata == null) {
                loadFormMetadata(dojoId)
            }
            _uiState.update { it.copy(detailResource = AsyncResource.Loading) }
            masterRepository.loadStudentDetail(dojoId, membershipId).fold(
                onSuccess = { detail ->
                    _uiState.update { it.copy(detailResource = AsyncResource.Success(detail)) }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(detailResource = AsyncResource.Error(error.toMasterMessage("Unable to load student profile")))
                    }
                },
            )
        }
    }

    fun updateFullProfile(
        dojoId: String,
        membershipId: String,
        input: StudentBiodataInput,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionMessage = null, actionError = null) }
            masterRepository.updateStudentFullProfile(dojoId, membershipId, input).fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            detailResource = AsyncResource.Success(updated),
                            actionMessage = "Student profile updated.",
                        )
                    }
                    onSaved()
                    loadStudents(dojoId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            actionError = error.toMasterMessage("Failed to update student profile"),
                        )
                    }
                },
            )
        }
    }

    fun updateStudentStatus(dojoId: String, membershipId: String, status: String, reason: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionMessage = null, actionError = null) }
            masterRepository.updateStudentStatus(dojoId, membershipId, status, reason?.takeIf { it.isNotBlank() }).fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            detailResource = AsyncResource.Success(updated),
                            actionMessage = "Student status updated to ${updated.status}.",
                        )
                    }
                    loadStudents(dojoId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            actionError = error.toMasterMessage("Failed to update status"),
                        )
                    }
                },
            )
        }
    }

    fun uploadAndAttachPhoto(context: Context, dojoId: String, membershipId: String, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true, actionError = null, actionMessage = null) }
            val picked = KomsMediaUploadHelper.readAndValidatePickedMedia(context, uri, allowPdf = false)
            if (picked.isFailure) {
                _uiState.update {
                    it.copy(
                        isUploadingMedia = false,
                        actionError = picked.exceptionOrNull()?.message ?: "Invalid photo",
                    )
                }
                return@launch
            }
            val uploaded = KomsMediaUploadHelper.uploadToSupabaseMedia(
                apiService = apiService,
                bucketName = "koms-private",
                folder = "students/$dojoId/photos",
                dojoId = dojoId,
                visibility = "PRIVATE",
                payload = picked.getOrThrow(),
            )
            if (uploaded.isFailure) {
                _uiState.update {
                    it.copy(
                        isUploadingMedia = false,
                        actionError = uploaded.exceptionOrNull()?.message ?: "Photo upload failed",
                    )
                }
                return@launch
            }
            val mediaRef = uploaded.getOrThrow()
            masterRepository.updateStudentFullProfile(
                dojoId = dojoId,
                membershipId = membershipId,
                input = StudentBiodataInput(
                    photoUrl = mediaRef.resolvedUrl,
                    photoMediaId = mediaRef.mediaId,
                ),
            ).fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            isUploadingMedia = false,
                            detailResource = AsyncResource.Success(updated),
                            actionMessage = "Student passport photo updated.",
                        )
                    }
                    loadStudents(dojoId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isUploadingMedia = false,
                            actionError = error.toMasterMessage("Photo saved to storage, failed attaching profile"),
                        )
                    }
                },
            )
        }
    }

    fun uploadAndAttachDocument(
        context: Context,
        dojoId: String,
        membershipId: String,
        documentType: String,
        title: String,
        uri: Uri,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingMedia = true, actionError = null, actionMessage = null) }
            val picked = KomsMediaUploadHelper.readAndValidatePickedMedia(context, uri, allowPdf = true)
            if (picked.isFailure) {
                _uiState.update {
                    it.copy(
                        isUploadingMedia = false,
                        actionError = picked.exceptionOrNull()?.message ?: "Invalid document file",
                    )
                }
                return@launch
            }
            val payload = picked.getOrThrow()
            val uploaded = KomsMediaUploadHelper.uploadToSupabaseMedia(
                apiService = apiService,
                bucketName = "koms-private",
                folder = "students/$dojoId/docs",
                dojoId = dojoId,
                visibility = "PRIVATE",
                payload = payload,
            )
            if (uploaded.isFailure) {
                _uiState.update {
                    it.copy(
                        isUploadingMedia = false,
                        actionError = uploaded.exceptionOrNull()?.message ?: "Document upload failed",
                    )
                }
                return@launch
            }
            val mediaRef = uploaded.getOrThrow()
            masterRepository.addStudentDocument(
                dojoId = dojoId,
                membershipId = membershipId,
                documentType = documentType,
                title = title.ifBlank { payload.fileName },
                mediaObjectId = mediaRef.mediaId,
                fileUrl = mediaRef.resolvedUrl,
            ).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isUploadingMedia = false,
                            actionMessage = "Document uploaded and attached.",
                        )
                    }
                    loadStudentDetail(dojoId, membershipId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isUploadingMedia = false,
                            actionError = error.toMasterMessage("Failed to record uploaded document"),
                        )
                    }
                },
            )
        }
    }

    fun deleteDocument(dojoId: String, membershipId: String, documentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionInFlight = true, actionError = null) }
            masterRepository.deleteStudentDocument(dojoId, membershipId, documentId).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(actionInFlight = false, actionMessage = "Document removed.")
                    }
                    loadStudentDetail(dojoId, membershipId)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            actionInFlight = false,
                            actionError = error.toMasterMessage("Unable to delete document"),
                        )
                    }
                },
            )
        }
    }

    fun exportStudentProfilePdf(context: Context, detail: MasterStudentDetail) {
        viewModelScope.launch {
            val personalRows = listOf(
                "Student ID" to detail.membershipNumber,
                "Full Name" to detail.fullName,
                "DOB / Age" to "${detail.dateOfBirth ?: "—"} (${detail.ageYears?.let { "$it yrs" } ?: "—"})",
                "Gender / Blood Group" to "${detail.gender ?: "—"} / ${detail.bloodGroup ?: "—"}",
                "Father / Mother" to "${detail.fatherName ?: "—"} / ${detail.motherName ?: "—"}",
                "Primary WhatsApp" to (detail.primaryWhatsapp ?: detail.phone ?: "—"),
                "Alternate Mobile" to (detail.alternatePhone ?: "—"),
                "Email" to detail.email,
                "Residential Address" to (detail.residentialAddress ?: "—"),
            )
            val karateRows = listOf(
                "Dojo & Branch" to "${detail.dojoName ?: "Dojo"} (${detail.branchCode ?: detail.dojoCode ?: "—"})",
                "Assigned Master" to (detail.assignedMasterName ?: "—"),
                "Assigned Senior" to (detail.assignedSeniorName ?: "—"),
                "Karate Style" to (detail.karateStyleName ?: "—"),
                "Belt / Dan-Kyu" to "${detail.currentBeltName ?: "Unranked"} ${detail.danKyuGrade?.let { "($it)" } ?: ""}".trim(),
                "Previous / Next Grading" to "${detail.previousGradingDate ?: "—"} / ${detail.nextGradingEligibleDate ?: "—"}",
                "Training Batch" to (detail.trainingBatchName ?: "Unassigned"),
                "Date of Joining / Status" to "${detail.dateOfJoining ?: detail.joinedAtIso.take(10)} • ${detail.status}",
            )
            val summaryRows = listOf(
                "Attendance (Excl. Leave)" to "${detail.attendancePercentage}% (${detail.presentAttendanceCount}/${detail.eligibleAttendanceSessions} eligible)",
                "Present / Late / Absent / Leave" to "${detail.exactPresentCount} / ${detail.lateCount} / ${detail.absentCount} / ${detail.excusedCount}",
                "Fee Assessments" to "${detail.fees.size} records",
                "Completed Receipts" to "${detail.paymentHistory.size} payments",
            )
            KomsDocumentExporter.generateStudentProfilePdf(
                context = context,
                studentName = detail.fullName,
                studentId = detail.membershipNumber,
                dojoName = detail.dojoName ?: "KOMS Dojo",
                personalRows = personalRows,
                karateRows = karateRows,
                academicSummaryRows = summaryRows,
            ).fold(
                onSuccess = { file ->
                    KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf")
                },
                onFailure = { err ->
                    _uiState.update { it.copy(actionError = err.message ?: "Failed to export profile PDF") }
                },
            )
        }
    }

    fun exportStudentIdCardPdf(context: Context, detail: MasterStudentDetail) {
        viewModelScope.launch {
            KomsDocumentExporter.generateStudentIdCardPdf(
                context = context,
                card = StudentIdCardData(
                    dojoName = detail.dojoName ?: "KOMS Dojo",
                    branchCode = detail.branchCode ?: detail.dojoCode ?: "KOMS",
                    studentId = detail.membershipNumber,
                    fullName = detail.fullName,
                    dateOfBirth = detail.dateOfBirth,
                    bloodGroup = detail.bloodGroup,
                    beltRank = detail.currentBeltName,
                    validStatus = detail.status,
                    emergencyContact = detail.emergencyContact ?: detail.primaryWhatsapp ?: detail.phone,
                    qrPayload = "KOMS-ID|${detail.membershipId}|${detail.membershipNumber}",
                ),
            ).fold(
                onSuccess = { file ->
                    KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf")
                },
                onFailure = { err ->
                    _uiState.update { it.copy(actionError = err.message ?: "Failed to generate ID card PDF") }
                },
            )
        }
    }
}
