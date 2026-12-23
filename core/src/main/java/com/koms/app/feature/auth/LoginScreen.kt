package com.koms.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.ui.components.KomsBrandMark
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import com.koms.app.ui.theme.KomsWarningContainer
import com.koms.app.ui.theme.KomsWarningContent

@Composable
fun LoginScreen(
    sessionNotice: String?,
    onNavigateBackToPublic: (() -> Unit)?,
    onAuthenticated: (AuthenticatedSession) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.authenticatedSession) {
        state.authenticatedSession?.let { session ->
            onAuthenticated(session)
        }
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Member Sign In",
                onNavigateBack = onNavigateBackToPublic,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KomsBrandMark(sizeDp = 72)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = state.appTitle,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = state.appSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (!sessionNotice.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = KomsWarningContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = sessionNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = KomsWarningContent,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (!state.forgotPasswordSuccessMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = KomsSuccessContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.forgotPasswordSuccessMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KomsSuccess,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            KomsTextField(
                value = state.identifier,
                onValueChange = { viewModel.onEvent(LoginEvent.IdentifierChanged(it)) },
                label = "Login ID / Email / Mobile",
                placeholder = "MASTER-KOMS-000001 or member@koms.org",
                leadingIcon = Icons.Default.Person,
                errorMessage = state.identifierError,
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            KomsTextField(
                value = state.password,
                onValueChange = { viewModel.onEvent(LoginEvent.PasswordChanged(it)) },
                label = "Password",
                leadingIcon = Icons.Default.Lock,
                trailingIcon = {
                    IconButton(
                        onClick = { viewModel.onEvent(LoginEvent.TogglePasswordVisibility) },
                    ) {
                        Icon(
                            imageVector = if (state.isPasswordVisible) {
                                Icons.Default.VisibilityOff
                            } else {
                                Icons.Default.Visibility
                            },
                            contentDescription = if (state.isPasswordVisible) {
                                "Hide password"
                            } else {
                                "Show password"
                            },
                        )
                    }
                },
                errorMessage = state.passwordError,
                enabled = !state.isLoading,
                visualTransformation = if (state.isPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { viewModel.onEvent(LoginEvent.SubmitLogin) },
                ),
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = state.rememberSession,
                        onCheckedChange = {
                            viewModel.onEvent(LoginEvent.RememberSessionChanged(it))
                        },
                        enabled = !state.isLoading,
                    )
                    Text(
                        text = "Remember session",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(
                    onClick = { viewModel.onEvent(LoginEvent.OpenForgotPassword) },
                    enabled = !state.isLoading,
                ) {
                    Text("Forgot password?")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            KomsPrimaryButton(
                text = if (state.isLoading) "Signing in..." else "Sign In",
                onClick = { viewModel.onEvent(LoginEvent.SubmitLogin) },
                isLoading = state.isLoading,
            )
            if (onNavigateBackToPublic != null) {
                Spacer(modifier = Modifier.height(12.dp))
                KomsSecondaryButton(
                    text = "Back to Public Portal",
                    onClick = onNavigateBackToPublic,
                    enabled = !state.isLoading,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "New student? Apply through the Public Portal — membership activates once approved by your Dojo Master.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Normal,
                )
            }
        }
    }

    if (state.isForgotPasswordOpen) {
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(LoginEvent.CloseForgotPassword) },
            title = { Text("Reset Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your registered email address to receive password recovery instructions.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    KomsTextField(
                        value = state.forgotPasswordEmail,
                        onValueChange = {
                            viewModel.onEvent(LoginEvent.ForgotPasswordEmailChanged(it))
                        },
                        label = "Email address",
                        errorMessage = state.forgotPasswordError,
                        enabled = !state.isForgotPasswordLoading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.onEvent(LoginEvent.SubmitForgotPassword) },
                    enabled = !state.isForgotPasswordLoading,
                ) {
                    Text(if (state.isForgotPasswordLoading) "Sending..." else "Send Reset")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.onEvent(LoginEvent.CloseForgotPassword) },
                    enabled = !state.isForgotPasswordLoading,
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}
