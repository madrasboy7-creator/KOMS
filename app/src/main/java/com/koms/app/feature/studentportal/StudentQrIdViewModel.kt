package com.koms.app.feature.studentportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.StudentQrToken
import com.koms.app.domain.model.StudentQrVerificationResult
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentQrIdUiState(
    val resource: AsyncResource<StudentQrToken> = AsyncResource.Loading,
    val isVerifying: Boolean = false,
    val verificationResult: StudentQrVerificationResult? = null,
    val verificationError: String? = null,
) : UiState

sealed interface StudentQrIdEvent : UiEvent {
    data object RefreshQr : StudentQrIdEvent
    data object VerifyCurrentQr : StudentQrIdEvent
}

@HiltViewModel
class StudentQrIdViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentQrIdUiState())
    val uiState: StateFlow<StudentQrIdUiState> = _uiState.asStateFlow()

    init {
        fetchQr()
    }

    fun onEvent(event: StudentQrIdEvent) {
        when (event) {
            StudentQrIdEvent.RefreshQr -> fetchQr()
            StudentQrIdEvent.VerifyCurrentQr -> verifyQr()
        }
    }

    private fun fetchQr() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    resource = AsyncResource.Loading,
                    verificationResult = null,
                    verificationError = null,
                )
            }
            repository.fetchQrId()
                .onSuccess { qr ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(qr)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to retrieve Digital QR ID"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }

    private fun verifyQr() {
        val qr = (_uiState.value.resource as? AsyncResource.Success)?.data ?: return
        if (_uiState.value.isVerifying) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(isVerifying = true, verificationResult = null, verificationError = null)
            }
            repository.verifyQrId(qr.token)
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(isVerifying = false, verificationResult = result)
                    }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to verify QR token"
                    _uiState.update {
                        it.copy(isVerifying = false, verificationError = message)
                    }
                }
        }
    }
}
