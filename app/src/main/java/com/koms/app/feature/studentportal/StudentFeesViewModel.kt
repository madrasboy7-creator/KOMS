package com.koms.app.feature.studentportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.model.StudentFeeAssessment
import com.koms.app.domain.model.StudentFeesData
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
) : UiState

sealed interface StudentFeesEvent : UiEvent {
    data object Refresh : StudentFeesEvent
    data class SelectFee(val fee: StudentFeeAssessment?) : StudentFeesEvent
}

@HiltViewModel
class StudentFeesViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentFeesUiState())
    val uiState: StateFlow<StudentFeesUiState> = _uiState.asStateFlow()

    init {
        loadFees()
    }

    fun onEvent(event: StudentFeesEvent) {
        when (event) {
            StudentFeesEvent.Refresh -> loadFees()
            is StudentFeesEvent.SelectFee -> {
                _uiState.update { it.copy(selectedFee = event.fee) }
            }
        }
    }

    private fun loadFees() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadFees(page = 1, limit = 50)
                .onSuccess { data ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(data)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load fee history"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }
}
