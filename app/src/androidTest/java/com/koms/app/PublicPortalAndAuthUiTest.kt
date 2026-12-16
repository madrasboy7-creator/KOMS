package com.koms.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.SessionState
import com.koms.app.domain.repository.AuthRepository
import com.koms.app.feature.auth.LoginScreen
import com.koms.app.feature.auth.LoginViewModel
import com.koms.app.feature.publicportal.RegistrationConfirmationScreen
import com.koms.app.ui.theme.KomsTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PublicPortalAndAuthUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginScreenShowsValidationErrorsOnEmptySubmitAndPasswordToggleWorks() {
        val fakeAuthRepo = object : AuthRepository {
            private val _state = MutableStateFlow<SessionState>(SessionState.Unauthenticated())
            override val sessionState: StateFlow<SessionState> = _state.asStateFlow()
            override suspend fun restoreSession() = Unit
            override suspend fun login(
                identifier: String,
                password: String,
                rememberMe: Boolean,
            ): Result<AuthenticatedSession> = Result.failure(IllegalStateException("Invalid"))
            override suspend fun forgotPassword(email: String) = Result.success("Sent")
            override suspend fun logout() = Unit
            override fun clearNotice() = Unit
        }

        var navigatedBack = false
        val vm = LoginViewModel(fakeAuthRepo)

        composeRule.setContent {
            KomsTheme {
                LoginScreen(
                    sessionNotice = "Your session has expired. Please sign in again.",
                    onNavigateBackToPublic = { navigatedBack = true },
                    onAuthenticated = {},
                    viewModel = vm,
                )
            }
        }

        composeRule.onNodeWithText("Welcome to KOMS").assertIsDisplayed()
        composeRule.onNodeWithText("Your session has expired. Please sign in again.").assertIsDisplayed()

        composeRule.onNodeWithText("Sign In").performScrollTo().performClick()
        composeRule.onNodeWithText("Enter your registered email or mobile number")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Enter your password")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithText("Password").performScrollTo().performTextInput("Secret123")
        composeRule.onNodeWithContentDescription("Show password").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Hide password").assertIsDisplayed()

        composeRule.onNodeWithText("Back to Public Portal").performScrollTo().performClick()
        assertTrue(navigatedBack)
    }

    @Test
    fun registrationConfirmationDisplaysPendingStatusAndReferenceCode() {
        composeRule.setContent {
            KomsTheme {
                RegistrationConfirmationScreen(
                    referenceCode = "KOMS-APP-ABCD1234",
                    dojoName = "Chennai Honbu Dojo",
                    applicantName = "Aarav Kumar",
                    applicantEmail = "aarav@example.com",
                    status = "PENDING",
                    submittedAtIso = "2026-12-16T10:00:00Z",
                    message = "Application submitted and pending Dojo Master review.",
                    onDoneToPublicHome = {},
                    onBrowseDojos = {},
                )
            }
        }

        composeRule.onNodeWithText("Registration Application Submitted").assertIsDisplayed()
        composeRule.onNodeWithText("Status: PENDING").assertIsDisplayed()
        composeRule.onNodeWithText("KOMS-APP-ABCD1234").assertIsDisplayed()
        composeRule.onNodeWithText("Chennai Honbu Dojo").assertIsDisplayed()
    }
}
