package com.koms.app.feature.publicportal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.PublicDojoDetail
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DojoDetailsUiState(
    val dojoId: String = "",
    val resource: AsyncResource<PublicDataResult<PublicDojoDetail>> = AsyncResource.Loading,
) : UiState

sealed interface DojoDetailsEvent : UiEvent {
    data object Refresh : DojoDetailsEvent
}

@HiltViewModel
class DojoDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PublicPortalRepository,
) : ViewModel() {

    private val dojoId: String = checkNotNull(savedStateHandle["dojoId"])
    private val _uiState = MutableStateFlow(DojoDetailsUiState(dojoId = dojoId))
    val uiState: StateFlow<DojoDetailsUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
    }

    fun onEvent(event: DojoDetailsEvent) {
        when (event) {
            DojoDetailsEvent.Refresh -> loadDetail()
        }
    }

    private fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadDojoDetail(dojoId)
                .onSuccess { result ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(result)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load dojo details"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }
}
