package com.koms.app.feature.studentportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.AttendanceFilterStatus
import com.koms.app.domain.model.StudentAttendanceData
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentAttendanceUiState(
    val selectedStatus: AttendanceFilterStatus = AttendanceFilterStatus.ALL,
    val selectedMonth: String? = null,
    val fromDate: String = "",
    val toDate: String = "",
    val dateFilterError: String? = null,
    val isLoadingMore: Boolean = false,
    val resource: AsyncResource<StudentDataResult<StudentAttendanceData>> = AsyncResource.Loading,
) : UiState

sealed interface StudentAttendanceEvent : UiEvent {
    data class SelectStatus(val status: AttendanceFilterStatus) : StudentAttendanceEvent
    data class SelectMonth(val month: String?) : StudentAttendanceEvent
    data class FromDateChanged(val value: String) : StudentAttendanceEvent
    data class ToDateChanged(val value: String) : StudentAttendanceEvent
    data object ApplyDateFilter : StudentAttendanceEvent
    data object ClearFilters : StudentAttendanceEvent
    data object Refresh : StudentAttendanceEvent
    data object LoadMore : StudentAttendanceEvent
}

@HiltViewModel
class StudentAttendanceViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentAttendanceUiState())
    val uiState: StateFlow<StudentAttendanceUiState> = _uiState.asStateFlow()

    init {
        loadFirstPage()
    }

    fun onEvent(event: StudentAttendanceEvent) {
        when (event) {
            is StudentAttendanceEvent.SelectStatus -> {
                if (_uiState.value.selectedStatus != event.status) {
                    _uiState.update { it.copy(selectedStatus = event.status) }
                    loadFirstPage()
                }
            }
            is StudentAttendanceEvent.SelectMonth -> {
                val next = if (_uiState.value.selectedMonth == event.month) null else event.month
                _uiState.update { it.copy(selectedMonth = next) }
                loadFirstPage()
            }
            is StudentAttendanceEvent.FromDateChanged -> {
                _uiState.update { it.copy(fromDate = event.value, dateFilterError = null) }
            }
            is StudentAttendanceEvent.ToDateChanged -> {
                _uiState.update { it.copy(toDate = event.value, dateFilterError = null) }
            }
            StudentAttendanceEvent.ApplyDateFilter -> {
                val from = _uiState.value.fromDate.trim()
                val to = _uiState.value.toDate.trim()
                if ((from.isNotEmpty() && !DATE_REGEX.matches(from)) ||
                    (to.isNotEmpty() && !DATE_REGEX.matches(to))
                ) {
                    _uiState.update { it.copy(dateFilterError = "Use YYYY-MM-DD date format") }
                    return
                }
                loadFirstPage()
            }
            StudentAttendanceEvent.ClearFilters -> {
                _uiState.update {
                    it.copy(
                        selectedStatus = AttendanceFilterStatus.ALL,
                        selectedMonth = null,
                        fromDate = "",
                        toDate = "",
                        dateFilterError = null,
                    )
                }
                loadFirstPage()
            }
            StudentAttendanceEvent.Refresh -> loadFirstPage()
            StudentAttendanceEvent.LoadMore -> loadNextPage()
        }
    }

    private fun loadFirstPage() {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading, isLoadingMore = false) }
            repository.loadAttendance(
                status = current.selectedStatus,
                month = current.selectedMonth,
                from = current.fromDate.trim().ifBlank { null },
                to = current.toDate.trim().ifBlank { null },
                page = 1,
                limit = PAGE_SIZE,
            ).onSuccess { data ->
                _uiState.update { it.copy(resource = AsyncResource.Success(data)) }
            }.onFailure { throwable ->
                val message = (throwable as? ApiException)?.apiError?.message
                    ?: throwable.message
                    ?: "Unable to load attendance"
                _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
            }
        }
    }

    private fun loadNextPage() {
        val current = _uiState.value
        val existing = (current.resource as? AsyncResource.Success)?.data ?: return
        if (!existing.data.records.hasMore || current.isLoadingMore) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.loadAttendance(
                status = current.selectedStatus,
                month = current.selectedMonth,
                from = current.fromDate.trim().ifBlank { null },
                to = current.toDate.trim().ifBlank { null },
                page = existing.data.records.page + 1,
                limit = PAGE_SIZE,
            ).onSuccess { next ->
                val combined = (existing.data.records.items + next.data.records.items).distinctBy { it.id }
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        resource = AsyncResource.Success(
                            next.copy(
                                data = next.data.copy(
                                    records = next.data.records.copy(items = combined),
                                ),
                            ),
                        ),
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
        val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    }
}
