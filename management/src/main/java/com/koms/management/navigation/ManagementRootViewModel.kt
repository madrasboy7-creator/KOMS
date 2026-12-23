package com.koms.management.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.KomsAppConfig
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.RegisterDeviceTokenRequestDto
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

data class ManagementRootUiState(
    val sessionState: SessionState = SessionState.Restoring,
    val activePortal: PortalRole = PortalRole.PUBLIC,
    val startDestination: ManagementRoute = ManagementRoute.Login,
    val isChangingPassword: Boolean = false,
    val changePasswordError: String? = null,
    val roleRejectionNotice: String? = null,
) : UiState

sealed interface ManagementRootEvent : UiEvent {
    data object SignOutRequested : ManagementRootEvent
    data object DismissSessionNotice : ManagementRootEvent
    data class ChangeTemporaryPassword(val currentPassword: String, val newPassword: String) : ManagementRootEvent
}

@HiltViewModel
class ManagementRootViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val appConfig: KomsAppConfig,
) : ViewModel() {

    @Inject
    internal lateinit var apiService: KomsApiService

    private val _uiState = MutableStateFlow(ManagementRootUiState())
    val uiState: StateFlow<ManagementRootUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.sessionState.collect { session ->
                if (session is SessionState.Authenticated && session.session.portalRole !in appConfig.allowedRoles) {
                    authRepository.logout()
                    _uiState.update {
                        it.copy(
                            sessionState = SessionState.Unauthenticated(notice = appConfig.rejectedRoleMessage),
                            activePortal = PortalRole.PUBLIC,
                            startDestination = ManagementRoute.Login,
                            roleRejectionNotice = appConfig.rejectedRoleMessage,
                        )
                    }
                    return@collect
                }
                val authoritativeRole = session.activeRole
                _uiState.update {
                    it.copy(
                        sessionState = session,
                        activePortal = authoritativeRole,
                        startDestination = ManagementDestinationResolver.resolveStartDestination(authoritativeRole),
                        roleRejectionNotice = if (session is SessionState.Authenticated) null else it.roleRejectionNotice,
                    )
                }
                if (session is SessionState.Authenticated) {
                    syncFcmTokenSafely()
                }
            }
        }
        viewModelScope.launch {
            authRepository.restoreSession()
        }
    }

    private fun syncFcmTokenSafely() {
        if (!::apiService.isInitialized) return
        val svc = apiService
        runCatching {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        viewModelScope.launch {
                            runCatching {
                                svc.registerDeviceToken(
                                    RegisterDeviceTokenRequestDto(fcmToken = token, platform = "ANDROID"),
                                )
                            }
                        }
                    }
                }
        }
    }

    fun onEvent(event: ManagementRootEvent) {
        when (event) {
            ManagementRootEvent.SignOutRequested -> {
                viewModelScope.launch {
                    authRepository.logout()
                }
            }
            ManagementRootEvent.DismissSessionNotice -> {
                authRepository.clearNotice()
                _uiState.update { it.copy(roleRejectionNotice = null) }
            }
            is ManagementRootEvent.ChangeTemporaryPassword -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isChangingPassword = true, changePasswordError = null) }
                    authRepository.changePassword(event.currentPassword, event.newPassword)
                        .onSuccess {
                            _uiState.update { it.copy(isChangingPassword = false, changePasswordError = null) }
                        }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    isChangingPassword = false,
                                    changePasswordError = err.message ?: "Unable to update password",
                                )
                            }
                        }
                }
            }
        }
    }
}
