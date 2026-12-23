package com.koms.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.KomsAppConfig
import com.koms.app.core.common.UiEvent
import com.koms.app.core.common.UiState
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val identifier: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val rememberSession: Boolean = true,
    val identifierError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isForgotPasswordOpen: Boolean = false,
    val forgotPasswordEmail: String = "",
    val forgotPasswordError: String? = null,
    val isForgotPasswordLoading: Boolean = false,
    val forgotPasswordSuccessMessage: String? = null,
    val authenticatedSession: AuthenticatedSession? = null,
    val appTitle: String = "Welcome to KOMS",
    val appSubtitle: String = "Karate Organisation Management System\nSign in with your verified member or instructor account.",
) : UiState

sealed interface LoginEvent : UiEvent {
    data class IdentifierChanged(val value: String) : LoginEvent
    data class PasswordChanged(val value: String) : LoginEvent
    data object TogglePasswordVisibility : LoginEvent
    data class RememberSessionChanged(val remember: Boolean) : LoginEvent
    data object SubmitLogin : LoginEvent
    data object DismissError : LoginEvent
    data object OpenForgotPassword : LoginEvent
    data object CloseForgotPassword : LoginEvent
    data class ForgotPasswordEmailChanged(val value: String) : LoginEvent
    data object SubmitForgotPassword : LoginEvent
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val appConfig: KomsAppConfig,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(
            appTitle = appConfig.appTitle,
            appSubtitle = appConfig.appSubtitle,
        ),
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEvent(event: LoginEvent) {
        when (event) {
            is LoginEvent.IdentifierChanged -> {
                _uiState.update {
                    it.copy(
                        identifier = event.value,
                        identifierError = null,
                        errorMessage = null,
                    )
                }
            }
            is LoginEvent.PasswordChanged -> {
                _uiState.update {
                    it.copy(
                        password = event.value,
                        passwordError = null,
                        errorMessage = null,
                    )
                }
            }
            LoginEvent.TogglePasswordVisibility -> {
                _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            }
            is LoginEvent.RememberSessionChanged -> {
                _uiState.update { it.copy(rememberSession = event.remember) }
            }
            LoginEvent.DismissError -> {
                _uiState.update { it.copy(errorMessage = null) }
            }
            LoginEvent.SubmitLogin -> submitLogin()
            LoginEvent.OpenForgotPassword -> {
                _uiState.update {
                    it.copy(
                        isForgotPasswordOpen = true,
                        forgotPasswordEmail = if (it.identifier.contains("@")) it.identifier else "",
                        forgotPasswordError = null,
                        forgotPasswordSuccessMessage = null,
                    )
                }
            }
            LoginEvent.CloseForgotPassword -> {
                _uiState.update {
                    it.copy(
                        isForgotPasswordOpen = false,
                        forgotPasswordError = null,
                    )
                }
            }
            is LoginEvent.ForgotPasswordEmailChanged -> {
                _uiState.update {
                    it.copy(
                        forgotPasswordEmail = event.value,
                        forgotPasswordError = null,
                    )
                }
            }
            LoginEvent.SubmitForgotPassword -> submitForgotPassword()
        }
    }

    private fun submitLogin() {
        val current = _uiState.value
        if (current.isLoading) return

        val trimmedId = current.identifier.trim()
        val idError = when {
            trimmedId.isBlank() -> "Enter your Login ID, registered email, or mobile number"
            trimmedId.contains("@") && !EMAIL_REGEX.matches(trimmedId) -> "Enter a valid email address"
            !trimmedId.contains("@") && trimmedId.length < 6 -> "Enter a valid Login ID, mobile number, or email"
            else -> null
        }

        val pwdError = when {
            current.password.isEmpty() -> "Enter your password"
            current.password.length < 6 -> "Password must be at least 6 characters"
            else -> null
        }

        if (idError != null || pwdError != null) {
            _uiState.update {
                it.copy(
                    identifierError = idError,
                    passwordError = pwdError,
                )
            }
            return
        }

        authRepository.clearNotice()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = authRepository.login(
                identifier = trimmedId,
                password = current.password,
                rememberMe = current.rememberSession,
            )
            result.onSuccess { session ->
                if (session.portalRole !in appConfig.allowedRoles) {
                    authRepository.logout()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = appConfig.rejectedRoleMessage,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authenticatedSession = session,
                        )
                    }
                }
            }.onFailure { throwable ->
                val message = (throwable as? ApiException)?.apiError?.message
                    ?: throwable.message
                    ?: "Unable to sign in. Please try again."
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = message,
                    )
                }
            }
        }
    }

    private fun submitForgotPassword() {
        val current = _uiState.value
        if (current.isForgotPasswordLoading) return

        val email = current.forgotPasswordEmail.trim()
        if (!EMAIL_REGEX.matches(email)) {
            _uiState.update {
                it.copy(forgotPasswordError = "Please enter a valid registered email address")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isForgotPasswordLoading = true, forgotPasswordError = null) }
            authRepository.forgotPassword(email)
                .onSuccess { message ->
                    _uiState.update {
                        it.copy(
                            isForgotPasswordLoading = false,
                            isForgotPasswordOpen = false,
                            forgotPasswordSuccessMessage = message,
                        )
                    }
                }
                .onFailure { throwable ->
                    val message = (throwable as? ApiException)?.apiError?.message
                        ?: throwable.message
                        ?: "Unable to send password reset instructions"
                    _uiState.update {
                        it.copy(
                            isForgotPasswordLoading = false,
                            forgotPasswordError = message,
                        )
                    }
                }
        }
    }

    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
