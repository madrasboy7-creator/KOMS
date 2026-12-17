package com.koms.app.feature.studentportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.model.StudentNotification
import com.koms.app.domain.model.StudentNotificationsData
import com.koms.app.domain.repository.StudentPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentNotificationsUiState(
    val unreadOnly: Boolean = false,
    val selectedNotification: StudentNotification? = null,
    val isMarkingAllRead: Boolean = false,
    val resource: AsyncResource<StudentDataResult<StudentNotificationsData>> = AsyncResource.Loading,
) : UiState

sealed interface StudentNotificationsEvent : UiEvent {
    data class ToggleUnreadOnly(val unreadOnly: Boolean) : StudentNotificationsEvent
    data class OpenNotification(val notification: StudentNotification) : StudentNotificationsEvent
    data object CloseNotification : StudentNotificationsEvent
    data object MarkAllRead : StudentNotificationsEvent
    data object Refresh : StudentNotificationsEvent
}

@HiltViewModel
class StudentNotificationsViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentNotificationsUiState())
    val uiState: StateFlow<StudentNotificationsUiState> = _uiState.asStateFlow()

    init {
        loadNotifications()
    }

    fun onEvent(event: StudentNotificationsEvent) {
        when (event) {
            is StudentNotificationsEvent.ToggleUnreadOnly -> {
                if (_uiState.value.unreadOnly != event.unreadOnly) {
                    _uiState.update { it.copy(unreadOnly = event.unreadOnly) }
                    loadNotifications()
                }
            }
            is StudentNotificationsEvent.OpenNotification -> openAndMarkRead(event.notification)
            StudentNotificationsEvent.CloseNotification -> {
                _uiState.update { it.copy(selectedNotification = null) }
            }
            StudentNotificationsEvent.MarkAllRead -> markAllRead()
            StudentNotificationsEvent.Refresh -> loadNotifications()
        }
    }

    private fun loadNotifications() {
        val unreadOnly = _uiState.value.unreadOnly
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadNotifications(unreadOnly = unreadOnly, page = 1, limit = 50)
                .onSuccess { data ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(data)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load notifications"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }

    private fun openAndMarkRead(notification: StudentNotification) {
        _uiState.update { it.copy(selectedNotification = notification) }
        if (notification.isRead) return

        viewModelScope.launch {
            repository.markNotificationRead(notification.id).onSuccess { updated ->
                _uiState.update { state ->
                    val current = (state.resource as? AsyncResource.Success)?.data
                    val updatedResource = current?.let { result ->
                        val updatedItems = result.data.notifications.items.map { item ->
                            if (item.id == updated.id) updated else item
                        }
                        AsyncResource.Success(
                            result.copy(
                                data = result.data.copy(
                                    unreadCount = (result.data.unreadCount - 1).coerceAtLeast(0),
                                    notifications = result.data.notifications.copy(items = updatedItems),
                                ),
                            ),
                        )
                    } ?: state.resource
                    state.copy(
                        selectedNotification = updated,
                        resource = updatedResource,
                    )
                }
            }
        }
    }

    private fun markAllRead() {
        if (_uiState.value.isMarkingAllRead) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMarkingAllRead = true) }
            repository.markAllNotificationsRead()
                .onSuccess {
                    _uiState.update { it.copy(isMarkingAllRead = false) }
                    loadNotifications()
                }
                .onFailure {
                    _uiState.update { it.copy(isMarkingAllRead = false) }
                }
        }
    }
}
