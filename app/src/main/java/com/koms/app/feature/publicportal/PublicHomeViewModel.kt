package com.koms.app.feature.publicportal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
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
) : UiState

sealed interface PublicHomeEvent : UiEvent {
    data object Refresh : PublicHomeEvent
}

@HiltViewModel
class PublicHomeViewModel @Inject constructor(
    private val repository: PublicPortalRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PublicHomeUiState())
    val uiState: StateFlow<PublicHomeUiState> = _uiState.asStateFlow()

    init {
        loadHome()
    }

    fun onEvent(event: PublicHomeEvent) {
        when (event) {
            PublicHomeEvent.Refresh -> loadHome()
        }
    }

    private fun loadHome() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadHome()
                .onSuccess { result ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(result)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load public KOMS information"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }
}
