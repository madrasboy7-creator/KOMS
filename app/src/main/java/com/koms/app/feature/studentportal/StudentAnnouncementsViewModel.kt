package com.koms.app.feature.studentportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.StudentAnnouncement
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentAnnouncementsUiState(
    val resource: AsyncResource<StudentDataResult<PaginatedList<StudentAnnouncement>>> = AsyncResource.Loading,
    val selectedAnnouncement: StudentAnnouncement? = null,
    val isLoadingMore: Boolean = false,
) : UiState

sealed interface StudentAnnouncementsEvent : UiEvent {
    data object Refresh : StudentAnnouncementsEvent
    data object LoadMore : StudentAnnouncementsEvent
    data class SelectAnnouncement(val announcement: StudentAnnouncement?) : StudentAnnouncementsEvent
}

@HiltViewModel
class StudentAnnouncementsViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentAnnouncementsUiState())
    val uiState: StateFlow<StudentAnnouncementsUiState> = _uiState.asStateFlow()

    init {
        loadFirstPage()
    }

    fun onEvent(event: StudentAnnouncementsEvent) {
        when (event) {
            StudentAnnouncementsEvent.Refresh -> loadFirstPage()
            StudentAnnouncementsEvent.LoadMore -> loadNextPage()
            is StudentAnnouncementsEvent.SelectAnnouncement -> {
                _uiState.update { it.copy(selectedAnnouncement = event.announcement) }
            }
        }
    }

    private fun loadFirstPage() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading, isLoadingMore = false) }
            repository.loadAnnouncements(page = 1, limit = 20)
                .onSuccess { data ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(data)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load announcements"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }

    private fun loadNextPage() {
        val current = _uiState.value
        val existing = (current.resource as? AsyncResource.Success)?.data ?: return
        if (!existing.data.hasMore || current.isLoadingMore) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.loadAnnouncements(page = existing.data.page + 1, limit = 20)
                .onSuccess { next ->
                    val combined = (existing.data.items + next.data.items).distinctBy { it.id }
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            resource = AsyncResource.Success(
                                next.copy(data = next.data.copy(items = combined)),
                            ),
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingMore = false) }
                }
        }
    }
}
