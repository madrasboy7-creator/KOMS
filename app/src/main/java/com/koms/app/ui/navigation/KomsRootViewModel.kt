package com.koms.app.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.data.local.SessionPreferencesRepository
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class KomsRootUiState(
    val sessionState: SessionState = SessionState.Restoring,
    val activePortal: PortalRole = PortalRole.PUBLIC,
    val startDestination: KomsRoute = KomsRoute.PublicPortal,
    val lastPreferredPortalHint: PortalRole = PortalRole.PUBLIC,
) : UiState

sealed interface KomsRootEvent : UiEvent {
    data object SignOutRequested : KomsRootEvent
    data object DismissSessionNotice : KomsRootEvent
}

@HiltViewModel
class KomsRootViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionPreferences: SessionPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(KomsRootUiState())
    val uiState: StateFlow<KomsRootUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionPreferences.activePortal.collect { hintRole ->
                // Stored DataStore preference is strictly non-authoritative UI metadata.
                _uiState.update { it.copy(lastPreferredPortalHint = hintRole) }
            }
        }
        viewModelScope.launch {
            authRepository.sessionState.collect { session ->
                val authoritativeRole = session.activeRole
                _uiState.update {
                    it.copy(
                        sessionState = session,
                        activePortal = authoritativeRole,
                        startDestination = PortalDestinationResolver.resolveStartDestination(
                            authoritativeRole,
                        ),
                    )
                }
            }
        }
        viewModelScope.launch {
            authRepository.restoreSession()
        }
    }

    fun onEvent(event: KomsRootEvent) {
        when (event) {
            KomsRootEvent.SignOutRequested -> {
                viewModelScope.launch {
                    authRepository.logout()
                }
            }
            KomsRootEvent.DismissSessionNotice -> {
                authRepository.clearNotice()
            }
        }
    }
}
