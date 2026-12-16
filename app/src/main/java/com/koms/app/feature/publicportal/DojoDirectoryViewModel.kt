package com.koms.app.feature.publicportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PublicDojoSummary
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DojoDirectoryContent(
    val items: List<PublicDojoSummary>,
    val total: Int,
    val page: Int,
    val hasMore: Boolean,
    val isFromCache: Boolean,
    val lastSyncedEpochMs: Long?,
    val availableCities: List<String>,
)

data class DojoDirectoryUiState(
    val searchQuery: String = "",
    val selectedCity: String? = null,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
    val resource: AsyncResource<DojoDirectoryContent> = AsyncResource.Loading,
) : UiState

sealed interface DojoDirectoryEvent : UiEvent {
    data class SearchQueryChanged(val query: String) : DojoDirectoryEvent
    data object SubmitSearch : DojoDirectoryEvent
    data class SelectCity(val city: String?) : DojoDirectoryEvent
    data object Refresh : DojoDirectoryEvent
    data object LoadMore : DojoDirectoryEvent
}

@HiltViewModel
class DojoDirectoryViewModel @Inject constructor(
    private val repository: PublicPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DojoDirectoryUiState())
    val uiState: StateFlow<DojoDirectoryUiState> = _uiState.asStateFlow()

    init {
        loadFirstPage()
    }

    fun onEvent(event: DojoDirectoryEvent) {
        when (event) {
            is DojoDirectoryEvent.SearchQueryChanged -> {
                _uiState.update { it.copy(searchQuery = event.query) }
            }
            DojoDirectoryEvent.SubmitSearch -> loadFirstPage()
            is DojoDirectoryEvent.SelectCity -> {
                val nextCity = if (_uiState.value.selectedCity == event.city) null else event.city
                _uiState.update { it.copy(selectedCity = nextCity) }
                loadFirstPage()
            }
            DojoDirectoryEvent.Refresh -> loadFirstPage()
            DojoDirectoryEvent.LoadMore -> loadNextPage()
        }
    }

    private fun loadFirstPage() {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    resource = AsyncResource.Loading,
                    isLoadingMore = false,
                    loadMoreError = null,
                )
            }
            repository.loadDojos(
                query = current.searchQuery.trim().ifBlank { null },
                city = current.selectedCity,
                page = 1,
                limit = PAGE_SIZE,
            ).onSuccess { result ->
                val list = result.data
                val cities = list.items.mapNotNull { it.city?.trim()?.takeIf(String::isNotBlank) }
                    .distinct()
                    .sorted()
                _uiState.update {
                    it.copy(
                        resource = AsyncResource.Success(
                            DojoDirectoryContent(
                                items = list.items,
                                total = list.total,
                                page = list.page,
                                hasMore = list.hasMore,
                                isFromCache = result.isFromCache,
                                lastSyncedEpochMs = result.lastSyncedEpochMs,
                                availableCities = cities,
                            ),
                        ),
                    )
                }
            }.onFailure { throwable ->
                val message = (throwable as? ApiException)?.apiError?.message
                    ?: throwable.message
                    ?: "Unable to load dojo directory"
                _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
            }
        }
    }

    private fun loadNextPage() {
        val current = _uiState.value
        val existing = (current.resource as? AsyncResource.Success)?.data ?: return
        if (!existing.hasMore || current.isLoadingMore) return

        val nextPage = existing.page + 1
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            repository.loadDojos(
                query = current.searchQuery.trim().ifBlank { null },
                city = current.selectedCity,
                page = nextPage,
                limit = PAGE_SIZE,
            ).onSuccess { result ->
                val combined = (existing.items + result.data.items).distinctBy { it.id }
                val cities = (existing.availableCities + combined.mapNotNull {
                    it.city?.trim()?.takeIf(String::isNotBlank)
                }).distinct().sorted()
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        resource = AsyncResource.Success(
                            existing.copy(
                                items = combined,
                                total = result.data.total,
                                page = result.data.page,
                                hasMore = result.data.hasMore,
                                isFromCache = result.isFromCache,
                                lastSyncedEpochMs = result.lastSyncedEpochMs,
                                availableCities = cities,
                            ),
                        ),
                    )
                }
            }.onFailure { throwable ->
                val message = (throwable as? ApiException)?.apiError?.message
                    ?: throwable.message
                    ?: "Unable to load more dojos"
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        loadMoreError = message,
                    )
                }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
