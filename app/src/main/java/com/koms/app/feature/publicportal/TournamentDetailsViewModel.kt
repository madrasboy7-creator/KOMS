package com.koms.app.feature.publicportal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.PublicTournament
import com.koms.app.domain.repository.PublicPortalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TournamentDetailsUiState(
    val resource: AsyncResource<PublicDataResult<PublicTournament>> = AsyncResource.Loading,
) : UiState

sealed interface TournamentDetailsEvent : UiEvent {
    data object Refresh : TournamentDetailsEvent
}

@HiltViewModel
class TournamentDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PublicPortalRepository,
) : ViewModel() {

    private val tournamentId: String = checkNotNull(savedStateHandle["tournamentId"])
    private val _uiState = MutableStateFlow(TournamentDetailsUiState())
    val uiState: StateFlow<TournamentDetailsUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
    }

    fun onEvent(event: TournamentDetailsEvent) {
        when (event) {
            TournamentDetailsEvent.Refresh -> loadDetail()
        }
    }

    private fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(resource = AsyncResource.Loading) }
            repository.loadTournamentDetail(tournamentId)
                .onSuccess { result ->
                    _uiState.update { it.copy(resource = AsyncResource.Success(result)) }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to load tournament details"
                    _uiState.update { it.copy(resource = AsyncResource.Error(message, throwable)) }
                }
        }
    }
}
