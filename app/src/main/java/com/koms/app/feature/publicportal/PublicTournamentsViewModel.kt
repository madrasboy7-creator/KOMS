package com.koms.app.feature.publicportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PublicTournament
import com.koms.app.domain.model.TimeframeFilter
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PublicTournamentsContent(
    val items: List<PublicTournament>,
    val page: Int,
    val total: Int,
    val hasMore: Boolean,
    val isFromCache: Boolean,
    val lastSyncedEpochMs: Long?,
)

data class PublicTournamentsUiState(
    val timeframe: TimeframeFilter = TimeframeFilter.UPCOMING,
    val isLoadingMore: Boolean = false,
    val resource: AsyncResource<PublicTournamentsContent> = AsyncResource.Loading,
) : UiState

sealed interface PublicTournamentsEvent : UiEvent {
    data class SelectTimeframe(val timeframe: TimeframeFilter) : PublicTournamentsEvent
    data object Refresh : PublicTournamentsEvent
    data object LoadMore : PublicTournamentsEvent
}

@HiltViewModel
class PublicTournamentsViewModel @Inject constructor(
    private val repository: PublicPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PublicTournamentsUiState())
    val uiState: StateFlow<PublicTournamentsUiState> = _uiState.asStateFlow()

    init {
        loadFirstPage()
    }

    fun onEvent(event: PublicTournamentsEvent) {
        when (event) {
            is PublicTournamentsEvent.SelectTimeframe -> {
                if (_uiState.value.timeframe != event.timeframe) {
                    _uiState.update { it.copy(timeframe = event.timeframe) }
                    loadFirstPage()
                }
            }
            PublicTournamentsEvent.Refresh -> loadFirstPage()
            PublicTournamentsEvent.LoadMore -> loadNextPage()
        }
    }

    private fun loadFirstPage() {
        val timeframe = _uiState.value.timeframe
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading, isLoadingMore = false) }
            repository.loadTournaments(timeframe = timeframe, page = 1, limit = PAGE_SIZE)
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(
                            resource = AsyncResource.Success(
                                PublicTournamentsContent(
                                    items = result.data.items,
                                    page = result.data.page,
                                    total = result.data.total,
                                    hasMore = result.data.hasMore,
                                    isFromCache = result.isFromCache,
                                    lastSyncedEpochMs = result.lastSyncedEpochMs,
                                ),
                            ),
                        )
                    }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load public tournaments"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }

    private fun loadNextPage() {
        val current = _uiState.value
        val existing = (current.resource as? AsyncResource.Success)?.data ?: return
        if (!existing.hasMore || current.isLoadingMore) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.loadTournaments(
                timeframe = current.timeframe,
                page = existing.page + 1,
                limit = PAGE_SIZE,
            ).onSuccess { result ->
                val combined = (existing.items + result.data.items).distinctBy { it.id }
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        resource = AsyncResource.Success(
                            existing.copy(
                                items = combined,
                                page = result.data.page,
                                total = result.data.total,
                                hasMore = result.data.hasMore,
                                isFromCache = result.isFromCache,
                                lastSyncedEpochMs = result.lastSyncedEpochMs,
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
    }
}
