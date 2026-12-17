package com.koms.app.feature.studentportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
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
                        phoneError = null,
                        emailError = null,
                        saveError = null,
                        saveSuccessMessage = null,
                    )
                }
            }
            StudentProfileEvent.CancelEditing -> {
                _uiState.update {
                    it.copy(
                        isEditing = false,
                        phoneError = null,
                        emailError = null,
                        saveError = null,
                    )
                }
            }
            is StudentProfileEvent.PhoneChanged -> {
                _uiState.update { it.copy(editPhone = event.value, phoneError = null, saveError = null) }
            }
            is StudentProfileEvent.EmailChanged -> {
                _uiState.update { it.copy(editEmail = event.value, emailError = null, saveError = null) }
            }
            StudentProfileEvent.SaveChanges -> saveChanges()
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
