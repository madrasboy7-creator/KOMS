package com.koms.app.feature.studentportal

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.export.KomsDocumentExporter
import com.koms.app.core.export.StudentIdCardData
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.model.StudentProfile
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentProfileUiState(
    val resource: AsyncResource<StudentDataResult<StudentProfile>> = AsyncResource.Loading,
    val isEditing: Boolean = false,
    val editPhone: String = "",
    val editEmail: String = "",
    val editPrimaryWhatsapp: String = "",
    val editAlternatePhone: String = "",
    val editResidentialAddress: String = "",
    val phoneError: String? = null,
    val emailError: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val saveSuccessMessage: String? = null,
) : UiState

sealed interface StudentProfileEvent : UiEvent {
    data object Refresh : StudentProfileEvent
    data object StartEditing : StudentProfileEvent
    data object CancelEditing : StudentProfileEvent
    data class PhoneChanged(val value: String) : StudentProfileEvent
    data class EmailChanged(val value: String) : StudentProfileEvent
    data class PrimaryWhatsappChanged(val value: String) : StudentProfileEvent
    data class AlternatePhoneChanged(val value: String) : StudentProfileEvent
    data class ResidentialAddressChanged(val value: String) : StudentProfileEvent
    data object SaveChanges : StudentProfileEvent
}

@HiltViewModel
class StudentProfileViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentProfileUiState())
    val uiState: StateFlow<StudentProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    fun onEvent(event: StudentProfileEvent) {
        when (event) {
            StudentProfileEvent.Refresh -> loadProfile()
            StudentProfileEvent.StartEditing -> {
                val profile = (_uiState.value.resource as? AsyncResource.Success)?.data?.data ?: return
                _uiState.update {
                    it.copy(
                        isEditing = true,
                        editPhone = profile.phone.orEmpty(),
                        editEmail = profile.email,
                        editPrimaryWhatsapp = profile.primaryWhatsapp.orEmpty(),
                        editAlternatePhone = profile.alternatePhone.orEmpty(),
                        editResidentialAddress = profile.residentialAddress.orEmpty(),
                        phoneError = null,
                        emailError = null,
                        saveError = null,
                        saveSuccessMessage = null,
                    )
                }
            }
            StudentProfileEvent.CancelEditing -> _uiState.update {
                it.copy(isEditing = false, phoneError = null, emailError = null, saveError = null)
            }
            is StudentProfileEvent.PhoneChanged -> _uiState.update { it.copy(editPhone = event.value, phoneError = null) }
            is StudentProfileEvent.EmailChanged -> _uiState.update { it.copy(editEmail = event.value, emailError = null) }
            is StudentProfileEvent.PrimaryWhatsappChanged -> _uiState.update { it.copy(editPrimaryWhatsapp = event.value) }
            is StudentProfileEvent.AlternatePhoneChanged -> _uiState.update { it.copy(editAlternatePhone = event.value) }
            is StudentProfileEvent.ResidentialAddressChanged -> _uiState.update { it.copy(editResidentialAddress = event.value) }
            StudentProfileEvent.SaveChanges -> saveChanges()
        }
    }

    fun exportProfilePdf(context: Context, profile: StudentProfile) {
        viewModelScope.launch {
            val personalRows = listOf(
                "Student ID" to profile.membershipNumber,
                "Full Name" to profile.fullName,
                "DOB / Age" to "${profile.dateOfBirth ?: "—"} (${profile.ageYears?.let { "$it yrs" } ?: "—"})",
                "Gender / Blood Group" to "${profile.gender ?: "—"} / ${profile.bloodGroup ?: "—"}",
                "Father / Mother" to "${profile.fatherName ?: "—"} / ${profile.motherName ?: "—"}",
                "Primary WhatsApp" to (profile.primaryWhatsapp ?: profile.phone ?: "—"),
                "Alternate Mobile" to (profile.alternatePhone ?: "—"),
                "Email" to profile.email,
                "Residential Address" to (profile.residentialAddress ?: "—"),
            )
            val karateRows = listOf(
                "Dojo & Branch" to "${profile.dojoName} (${profile.branchCode ?: profile.dojoCode})",
                "Assigned Master" to (profile.assignedMasterName ?: "—"),
                "Assigned Senior" to (profile.assignedSeniorName ?: "—"),
                "Karate Style" to (profile.karateStyleName ?: "—"),
                "Belt / Dan-Kyu" to "${profile.currentBeltRank?.name ?: "Unranked"} ${profile.danKyuGrade?.let { "($it)" } ?: ""}".trim(),
                "Prev / Next Grading" to "${profile.previousGradingDate ?: "—"} / ${profile.nextGradingEligibleDate ?: "—"}",
                "Training Batch" to (profile.trainingBatchName ?: "—"),
                "Date of Joining" to (profile.dateOfJoining ?: profile.joinedAtIso.take(10)),
            )
            KomsDocumentExporter.generateStudentProfilePdf(
                context = context,
                studentName = profile.fullName,
                studentId = profile.membershipNumber,
                dojoName = profile.dojoName,
                personalRows = personalRows,
                karateRows = karateRows,
                academicSummaryRows = listOf("Status" to profile.membershipStatus),
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf") },
                onFailure = { e -> _uiState.update { it.copy(saveError = e.message ?: "PDF export failed") } },
            )
        }
    }

    fun exportIdCardPdf(context: Context, profile: StudentProfile) {
        viewModelScope.launch {
            KomsDocumentExporter.generateStudentIdCardPdf(
                context = context,
                card = StudentIdCardData(
                    organisationName = profile.organisationName,
                    dojoName = profile.dojoName,
                    branchCode = profile.branchCode ?: profile.dojoCode,
                    studentId = profile.membershipNumber,
                    fullName = profile.fullName,
                    dateOfBirth = profile.dateOfBirth,
                    bloodGroup = profile.bloodGroup,
                    beltRank = profile.currentBeltRank?.name,
                    validStatus = profile.membershipStatus,
                    emergencyContact = profile.primaryWhatsapp ?: profile.phone ?: profile.guardianName,
                    qrPayload = "KOMS-ID|${profile.membershipId}|${profile.membershipNumber}",
                ),
            ).fold(
                onSuccess = { file -> KomsDocumentExporter.shareOrOpenExportedFile(context, file, "application/pdf") },
                onFailure = { e -> _uiState.update { it.copy(saveError = e.message ?: "ID card PDF export failed") } },
            )
        }
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadProfile()
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            resource = AsyncResource.Success(result),
                            editPhone = result.data.phone.orEmpty(),
                            editEmail = result.data.email,
                            editPrimaryWhatsapp = result.data.primaryWhatsapp.orEmpty(),
                            editAlternatePhone = result.data.alternatePhone.orEmpty(),
                            editResidentialAddress = result.data.residentialAddress.orEmpty(),
                        )
                    }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load profile"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }

    private fun saveChanges() {
        val current = _uiState.value
        if (current.isSaving) return

        val trimmedPhone = current.editPhone.trim()
        val trimmedEmail = current.editEmail.trim()

        val phoneErr = if (trimmedPhone.isNotEmpty() && !PHONE_REGEX.matches(trimmedPhone)) {
            "Enter a valid phone number"
        } else {
            null
        }
        val emailErr = if (trimmedEmail.isBlank() || !EMAIL_REGEX.matches(trimmedEmail)) {
            "Enter a valid email address"
        } else {
            null
        }

        if (phoneErr != null || emailErr != null) {
            _uiState.update { it.copy(phoneError = phoneErr, emailError = emailErr) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveError = null, saveSuccessMessage = null) }
            repository.updateProfile(
                phone = trimmedPhone.ifBlank { null },
                email = trimmedEmail,
                primaryWhatsapp = current.editPrimaryWhatsapp.trim().ifBlank { null },
                alternatePhone = current.editAlternatePhone.trim().ifBlank { null },
                residentialAddress = current.editResidentialAddress.trim().ifBlank { null },
            ).onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        isEditing = false,
                        resource = AsyncResource.Success(
                            StudentDataResult(
                                data = updated,
                                isFromCache = false,
                                lastSyncedEpochMs = System.currentTimeMillis(),
                            ),
                        ),
                        saveSuccessMessage = "Profile contact details updated.",
                    )
                }
            }.onFailure { throwable ->
                val message = (throwable as? ApiException)?.apiError?.message
                    ?: throwable.message
                    ?: "Failed to update profile"
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = message,
                    )
                }
            }
        }
    }

    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        val PHONE_REGEX = Regex("^[+0-9][0-9\\s\\-()]{6,28}$")
    }
}
