package com.koms.app.feature.publicportal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PublicDojoSummary
import com.koms.app.domain.model.StudentApplicationConfirmation
import com.koms.app.domain.model.StudentApplicationSubmission
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Period
import javax.inject.Inject

data class StudentRegistrationUiState(
    val preselectedDojoId: String? = null,
    val availableDojos: List<PublicDojoSummary> = emptyList(),
    val isLoadingDojos: Boolean = true,
    val dojosLoadError: String? = null,
    val selectedDojoId: String = "",
    val selectedDojoName: String = "",
    val applicantName: String = "",
    val applicantEmail: String = "",
    val applicantPhone: String = "",
    val dateOfBirth: String = "",
    val guardianName: String = "",
    val previousExperience: String = "",
    val isMinor: Boolean = false,
    val dojoError: String? = null,
    val nameError: String? = null,
    val emailError: String? = null,
    val phoneError: String? = null,
    val dateOfBirthError: String? = null,
    val guardianError: String? = null,
    val isSubmitting: Boolean = false,
    val submissionError: String? = null,
    val confirmation: StudentApplicationConfirmation? = null,
) : UiState

sealed interface StudentRegistrationEvent : UiEvent {
    data object RetryLoadDojos : StudentRegistrationEvent
    data class SelectDojo(val dojo: PublicDojoSummary) : StudentRegistrationEvent
    data class NameChanged(val value: String) : StudentRegistrationEvent
    data class EmailChanged(val value: String) : StudentRegistrationEvent
    data class PhoneChanged(val value: String) : StudentRegistrationEvent
    data class DateOfBirthChanged(val value: String) : StudentRegistrationEvent
    data class GuardianNameChanged(val value: String) : StudentRegistrationEvent
    data class PreviousExperienceChanged(val value: String) : StudentRegistrationEvent
    data object Submit : StudentRegistrationEvent
}

@HiltViewModel
class StudentRegistrationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PublicPortalRepository,
) : ViewModel() {

    private val initialDojoId: String? = savedStateHandle.get<String>("dojoId")?.takeIf { it.isNotBlank() }

    private val _uiState = MutableStateFlow(
        StudentRegistrationUiState(
            preselectedDojoId = initialDojoId,
            selectedDojoId = initialDojoId.orEmpty(),
        ),
    )
    val uiState: StateFlow<StudentRegistrationUiState> = _uiState.asStateFlow()

    init {
        loadAvailableDojos()
    }

    fun onEvent(event: StudentRegistrationEvent) {
        when (event) {
            StudentRegistrationEvent.RetryLoadDojos -> loadAvailableDojos()
            is StudentRegistrationEvent.SelectDojo -> {
                _uiState.update {
                    it.copy(
                        selectedDojoId = event.dojo.id,
                        selectedDojoName = event.dojo.name,
                        dojoError = null,
                        submissionError = null,
                    )
                }
            }
            is StudentRegistrationEvent.NameChanged -> {
                _uiState.update { it.copy(applicantName = event.value, nameError = null, submissionError = null) }
            }
            is StudentRegistrationEvent.EmailChanged -> {
                _uiState.update { it.copy(applicantEmail = event.value, emailError = null, submissionError = null) }
            }
            is StudentRegistrationEvent.PhoneChanged -> {
                _uiState.update { it.copy(applicantPhone = event.value, phoneError = null, submissionError = null) }
            }
            is StudentRegistrationEvent.DateOfBirthChanged -> {
                val minor = computeIsMinor(event.value.trim())
                _uiState.update {
                    it.copy(
                        dateOfBirth = event.value,
                        isMinor = minor,
                        dateOfBirthError = null,
                        guardianError = if (!minor) null else it.guardianError,
                        submissionError = null,
                    )
                }
            }
            is StudentRegistrationEvent.GuardianNameChanged -> {
                _uiState.update { it.copy(guardianName = event.value, guardianError = null, submissionError = null) }
            }
            is StudentRegistrationEvent.PreviousExperienceChanged -> {
                _uiState.update { it.copy(previousExperience = event.value, submissionError = null) }
            }
            StudentRegistrationEvent.Submit -> submitApplication()
        }
    }

    private fun loadAvailableDojos() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDojos = true, dojosLoadError = null) }
            repository.loadDojos(page = 1, limit = 50)
                .onSuccess { result ->
                    val dojos = result.data.items
                    val matched = initialDojoId?.let { id -> dojos.firstOrNull { it.id == id } }
                    _uiState.update { state ->
                        state.copy(
                            isLoadingDojos = false,
                            availableDojos = dojos,
                            selectedDojoId = matched?.id ?: state.selectedDojoId,
                            selectedDojoName = matched?.name ?: state.selectedDojoName,
                        )
                    }
                    if (initialDojoId != null && matched == null) {
                        repository.loadDojoDetail(initialDojoId).onSuccess { detailResult ->
                            val dojo = detailResult.data.dojo
                            _uiState.update { state ->
                                state.copy(
                                    availableDojos = (listOf(dojo) + state.availableDojos).distinctBy { it.id },
                                    selectedDojoId = dojo.id,
                                    selectedDojoName = dojo.name,
                                )
                            }
                        }
                    }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load dojos"
                    _uiState.update {
                        it.copy(
                            isLoadingDojos = false,
                            dojosLoadError = message,
                        )
                    }
                }
        }
    }

    private fun submitApplication() {
        val current = _uiState.value
        if (current.isSubmitting) return

        val dojoError = if (current.selectedDojoId.isBlank()) "Please select a target dojo" else null
        val trimmedName = current.applicantName.trim()
        val nameError = when {
            trimmedName.isBlank() -> "Applicant full name is required"
            trimmedName.length < 2 -> "Name must be at least 2 characters"
            else -> null
        }

        val trimmedEmail = current.applicantEmail.trim()
        val emailError = when {
            trimmedEmail.isBlank() -> "Email address is required"
            !EMAIL_REGEX.matches(trimmedEmail) -> "Enter a valid email address"
            else -> null
        }

        val trimmedPhone = current.applicantPhone.trim()
        val phoneError = when {
            trimmedPhone.isBlank() -> "Mobile number is required"
            !PHONE_REGEX.matches(trimmedPhone) -> "Enter a valid mobile or phone number"
            else -> null
        }

        val trimmedDob = current.dateOfBirth.trim()
        var dobError: String? = null
        var isMinor = false
        if (trimmedDob.isNotEmpty()) {
            val parsed = runCatching { LocalDate.parse(trimmedDob) }.getOrNull()
            when {
                parsed == null -> dobError = "Use YYYY-MM-DD format (e.g., 2010-05-14)"
                parsed.isAfter(LocalDate.now()) -> dobError = "Date of birth cannot be in the future"
                else -> isMinor = Period.between(parsed, LocalDate.now()).years < 18
            }
        }

        val trimmedGuardian = current.guardianName.trim()
        val guardianError = if (isMinor && trimmedGuardian.isBlank()) {
            "Parent or guardian name is required for applicants under 18"
        } else {
            null
        }

        if (dojoError != null ||
            nameError != null ||
            emailError != null ||
            phoneError != null ||
            dobError != null ||
            guardianError != null
        ) {
            _uiState.update {
                it.copy(
                    dojoError = dojoError,
                    nameError = nameError,
                    emailError = emailError,
                    phoneError = phoneError,
                    dateOfBirthError = dobError,
                    guardianError = guardianError,
                    isMinor = isMinor,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, submissionError = null) }
            repository.submitStudentApplication(
                StudentApplicationSubmission(
                    dojoId = current.selectedDojoId,
                    applicantName = trimmedName,
                    applicantEmail = trimmedEmail.lowercase(),
                    applicantPhone = trimmedPhone,
                    dateOfBirth = trimmedDob.ifBlank { null },
                    guardianName = trimmedGuardian.ifBlank { null },
                    previousExperience = current.previousExperience.trim().ifBlank { null },
                ),
            ).onSuccess { confirmation ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        confirmation = confirmation,
                    )
                }
            }.onFailure { throwable ->
                val message = (throwable as? ApiException)?.apiError?.message
                    ?: throwable.message
                    ?: "Failed to submit application. Please try again."
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        submissionError = message,
                    )
                }
            }
        }
    }

    private fun computeIsMinor(dobInput: String): Boolean {
        if (dobInput.isBlank()) return false
        val parsed = runCatching { LocalDate.parse(dobInput) }.getOrNull() ?: return false
        if (parsed.isAfter(LocalDate.now())) return false
        return Period.between(parsed, LocalDate.now()).years < 18
    }

    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        val PHONE_REGEX = Regex("^[+0-9][0-9\\s\\-()]{6,28}$")
    }
}
