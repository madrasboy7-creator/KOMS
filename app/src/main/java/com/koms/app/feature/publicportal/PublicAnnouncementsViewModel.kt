package com.koms.app.feature.publicportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.core.notifications.KomsContentSyncBus
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PublicAnnouncement
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PublicAnnouncementsUiState(
    val resource: AsyncResource<PublicDataResult<PaginatedList<PublicAnnouncement>>> = AsyncResource.Loading,
    val selectedAnnouncement: PublicAnnouncement? = null,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
) : UiState

sealed interface PublicAnnouncementsEvent : UiEvent {
    data object Refresh : PublicAnnouncementsEvent
    data object SilentRefresh : PublicAnnouncementsEvent
    data object LoadMore : PublicAnnouncementsEvent
    data class SelectAnnouncement(val announcement: PublicAnnouncement?) : PublicAnnouncementsEvent
    data class PreselectById(val announcementId: String?) : PublicAnnouncementsEvent
}

@HiltViewModel
class PublicAnnouncementsViewModel @Inject constructor(
    private val repository: PublicPortalRepository,
    private val contentSyncBus: KomsContentSyncBus,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PublicAnnouncementsUiState())
    val uiState: StateFlow<PublicAnnouncementsUiState> = _uiState.asStateFlow()

    private var pendingPreselectId: String? = null

    init {
        loadFirstPage(showLoading = true, invalidateCache = false)
        viewModelScope.launch {
            contentSyncBus.events.collect { ev ->
                if (ev.contentType in setOf("ALL", "ANNOUNCEMENT", "CMS_PAGE")) {
                    repository.invalidatePublicCaches()
                    loadFirstPage(showLoading = false, invalidateCache = false)
                }
            }
        }
    }

    fun onEvent(event: PublicAnnouncementsEvent) {
        when (event) {
            PublicAnnouncementsEvent.Refresh -> loadFirstPage(showLoading = false, invalidateCache = true)
            PublicAnnouncementsEvent.SilentRefresh -> loadFirstPage(showLoading = false, invalidateCache = false)
            PublicAnnouncementsEvent.LoadMore -> loadNextPage()
            is PublicAnnouncementsEvent.SelectAnnouncement -> {
                pendingPreselectId = null
                _uiState.update { it.copy(selectedAnnouncement = event.announcement) }
            }
            is PublicAnnouncementsEvent.PreselectById -> {
                val id = event.announcementId?.takeIf { it.isNotBlank() } ?: return
                pendingPreselectId = id
                val currentItems = (_uiState.value.resource as? AsyncResource.Success)?.data?.data?.items.orEmpty()
                val match = currentItems.firstOrNull { it.id == id }
                if (match != null) {
                    pendingPreselectId = null
                    _uiState.update { it.copy(selectedAnnouncement = match) }
                }
            }
        }
    }

    private fun loadFirstPage(showLoading: Boolean, invalidateCache: Boolean) {
        viewModelScope.launch {
            val hasExisting = _uiState.value.resource is AsyncResource.Success
            _uiState.update {
                it.copy(
                    resource = if (showLoading || !hasExisting) AsyncResource.Loading else it.resource,
                    isRefreshing = !showLoading && hasExisting,
                    isLoadingMore = false,
                )
            }
            if (invalidateCache) {
                repository.invalidatePublicCaches()
            }
            repository.loadAnnouncements(page = 1, limit = PAGE_SIZE)
                .onSuccess { result ->
                    val deduped = result.data.items.distinctBy { it.id }
                    val cleanResult = result.copy(data = result.data.copy(items = deduped))
                    val currentSelectedId = _uiState.value.selectedAnnouncement?.id ?: pendingPreselectId
                    val refreshedSelection = currentSelectedId?.let { id -> deduped.firstOrNull { it.id == id } }
                    if (refreshedSelection != null) pendingPreselectId = null
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            resource = AsyncResource.Success(cleanResult),
                            selectedAnnouncement = if (_uiState.value.selectedAnnouncement != null || pendingPreselectId != null) {
                                refreshedSelection
                            } else {
                                null
                            },
                        )
                    }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load public announcements"
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            resource = if (hasExisting) it.resource else AsyncResource.Error(message, throwable),
                        )
                    }
                }
        }
    }

    private fun loadNextPage() {
        val current = _uiState.value
        val existing = (current.resource as? AsyncResource.Success)?.data ?: return
        if (!existing.data.hasMore || current.isLoadingMore) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            repository.loadAnnouncements(page = existing.data.page + 1, limit = PAGE_SIZE)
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

    private companion object {
        const val PAGE_SIZE = 20
    }
}
