package com.koms.app.feature.publicportal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.core.notifications.KomsContentSyncBus
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.PublicEvent
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EventDetailsUiState(
    val resource: AsyncResource<PublicDataResult<PublicEvent>> = AsyncResource.Loading,
) : UiState

sealed interface EventDetailsEvent : UiEvent {
    data object Refresh : EventDetailsEvent
}

@HiltViewModel
class EventDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PublicPortalRepository,
    private val contentSyncBus: KomsContentSyncBus,
) : ViewModel() {

    private val eventId: String = checkNotNull(savedStateHandle["eventId"])
    private val _uiState = MutableStateFlow(EventDetailsUiState())
    val uiState: StateFlow<EventDetailsUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
        viewModelScope.launch {
            contentSyncBus.events.collect { ev ->
                if (ev.contentType in setOf("ALL", "EVENT") && (ev.entityId == null || ev.entityId == eventId)) {
                    repository.invalidatePublicCaches()
                    loadDetail()
                }
            }
        }
    }

    fun onEvent(event: EventDetailsEvent) {
        when (event) {
            EventDetailsEvent.Refresh -> loadDetail()
        }
    }

    private fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadEventDetail(eventId)
                .onSuccess { result ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(result)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load event details"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }
}
