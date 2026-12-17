package com.koms.app.feature.studentportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.model.StudentGradingData
import com.koms.app.domain.model.StudentGradingRecord
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentGradingsUiState(
    val resource: AsyncResource<StudentDataResult<StudentGradingData>> = AsyncResource.Loading,
    val selectedRecord: StudentGradingRecord? = null,
) : UiState

sealed interface StudentGradingsEvent : UiEvent {
    data object Refresh : StudentGradingsEvent
    data class SelectRecord(val record: StudentGradingRecord?) : StudentGradingsEvent
}

@HiltViewModel
class StudentGradingsViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentGradingsUiState())
    val uiState: StateFlow<StudentGradingsUiState> = _uiState.asStateFlow()

    init {
        loadGradings()
    }

    fun onEvent(event: StudentGradingsEvent) {
        when (event) {
            StudentGradingsEvent.Refresh -> loadGradings()
            is StudentGradingsEvent.SelectRecord -> {
                _uiState.update { it.copy(selectedRecord = event.record) }
            }
        }
    }

    private fun loadGradings() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadGradings()
                .onSuccess { data ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(data)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load grading history"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }
}
