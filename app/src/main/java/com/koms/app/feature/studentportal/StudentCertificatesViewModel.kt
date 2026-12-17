package com.koms.app.feature.studentportal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.StudentCertificate
import com.koms.app.domain.model.StudentCertificateFile
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentCertificatesUiState(
    val resource: AsyncResource<StudentDataResult<PaginatedList<StudentCertificate>>> = AsyncResource.Loading,
) : UiState

sealed interface StudentCertificatesEvent : UiEvent {
    data object Refresh : StudentCertificatesEvent
}

@HiltViewModel
class StudentCertificatesViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentCertificatesUiState())
    val uiState: StateFlow<StudentCertificatesUiState> = _uiState.asStateFlow()

    init {
        loadCertificates()
    }

    fun onEvent(event: StudentCertificatesEvent) {
        when (event) {
            StudentCertificatesEvent.Refresh -> loadCertificates()
        }
    }

    private fun loadCertificates() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadCertificates(page = 1, limit = 50)
                .onSuccess { data ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(data)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load certificates"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }
}

data class CertificatePreviewUiState(
    val resource: AsyncResource<StudentDataResult<StudentCertificate>> = AsyncResource.Loading,
    val isFetchingFile: Boolean = false,
    val downloadedFile: StudentCertificateFile? = null,
    val fileError: String? = null,
) : UiState

sealed interface CertificatePreviewEvent : UiEvent {
    data object Refresh : CertificatePreviewEvent
    data object RequestAuthorisedFile : CertificatePreviewEvent
    data object ClearFileIntent : CertificatePreviewEvent
}

@HiltViewModel
class CertificatePreviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val certificateId: String = checkNotNull(savedStateHandle["certificateId"])
    private val _uiState = MutableStateFlow(CertificatePreviewUiState())
    val uiState: StateFlow<CertificatePreviewUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
    }

    fun onEvent(event: CertificatePreviewEvent) {
        when (event) {
            CertificatePreviewEvent.Refresh -> loadDetail()
            CertificatePreviewEvent.RequestAuthorisedFile -> fetchFile()
            CertificatePreviewEvent.ClearFileIntent -> {
                _uiState.update { it.copy(downloadedFile = null) }
            }
        }
    }

    private fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadCertificateDetail(certificateId)
                .onSuccess { data ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(data)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load certificate"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }

    private fun fetchFile() {
        if (_uiState.value.isFetchingFile) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingFile = true, fileError = null) }
            repository.fetchCertificateFile(certificateId)
                .onSuccess { file ->
                    _uiState.update { it.copy(isFetchingFile = false, downloadedFile = file) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to retrieve certificate file"
                    _uiState.update { it.copy(isFetchingFile = false, fileError = message) }
                }
        }
    }
}
