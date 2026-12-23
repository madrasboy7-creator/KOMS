package com.koms.app.feature.publicportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.core.notifications.KomsContentSyncBus
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.PublicHomeData
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PublicHomeUiState(
    val resource: AsyncResource<PublicDataResult<PublicHomeData>> = AsyncResource.Loading,
    val isRefreshing: Boolean = false,
) : UiState

sealed interface PublicHomeEvent : UiEvent {
    data object Refresh : PublicHomeEvent
    data object SilentRefresh : PublicHomeEvent
}

@HiltViewModel
class PublicHomeViewModel @Inject constructor(
    private val repository: PublicPortalRepository,
    private val contentSyncBus: KomsContentSyncBus,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PublicHomeUiState())
    val uiState: StateFlow<PublicHomeUiState> = _uiState.asStateFlow()

    init {
        loadHome(showLoading = true, invalidateCache = false)
        viewModelScope.launch {
            contentSyncBus.events.collect { ev ->
                if (ev.contentType in setOf("ALL", "CMS_PAGE", "ANNOUNCEMENT", "EVENT", "CATALOG")) {
                    repository.invalidatePublicCaches()
                    loadHome(showLoading = false, invalidateCache = false)
                }
            }
        }
    }

    fun onEvent(event: PublicHomeEvent) {
        when (event) {
            PublicHomeEvent.Refresh -> loadHome(showLoading = false, invalidateCache = true)
            PublicHomeEvent.SilentRefresh -> loadHome(showLoading = false, invalidateCache = false)
        }
    }

    private fun loadHome(showLoading: Boolean, invalidateCache: Boolean) {
        viewModelScope.launch {
            val hasExisting = _uiState.value.resource is AsyncResource.Success
            _uiState.update {
                it.copy(
                    resource = if (showLoading || !hasExisting) AsyncResource.Loading else it.resource,
                    isRefreshing = !showLoading && hasExisting,
                )
            }
            if (invalidateCache) {
                repository.invalidatePublicCaches()
            }
            repository.loadHome()
                .onSuccess { result ->
                    val deduped = result.data.copy(
                        announcements = result.data.announcements.distinctBy { it.id },
                        upcomingEvents = result.data.upcomingEvents.distinctBy { it.id },
                    )
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            resource = AsyncResource.Success(result.copy(data = deduped)),
                        )
                    }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load public KOMS information"
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            resource = if (hasExisting) it.resource else AsyncResource.Error(message, throwable),
                        )
                    }
                }
        }
    }
}
