package com.koms.app

import com.koms.app.core.common.KomsAppConfig
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.AuthenticatedSession
import com.koms.app.domain.model.PortalRole
import com.koms.app.feature.auth.LoginEvent
import com.koms.app.feature.auth.LoginViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val testAppConfig = KomsAppConfig(
        apiBaseUrl = "http://localhost/",
        isDebug = true,
        appTitle = "Welcome to KOMS",
        appSubtitle = "Sign in",
        allowedRoles = setOf(PortalRole.STUDENT, PortalRole.SENIOR, PortalRole.GRAND_MASTER, PortalRole.MASTER),
        rejectedRoleMessage = "Role not allowed",
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun invalidInputsProduceFieldValidationErrors() = runTest(testDispatcher) {
        val authRepo = FakeAuthRepository()
        val viewModel = LoginViewModel(authRepo, testAppConfig)

        viewModel.onEvent(LoginEvent.IdentifierChanged("bad@"))
        viewModel.onEvent(LoginEvent.PasswordChanged("123"))
        viewModel.onEvent(LoginEvent.SubmitLogin)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.identifierError)
        assertNotNull(viewModel.uiState.value.passwordError)
        assertNull(viewModel.uiState.value.authenticatedSession)
    }

    @Test
    fun validCredentialsResolveAuthenticatedSession() = runTest(testDispatcher) {
        val authRepo = FakeAuthRepository()
        val expected = AuthenticatedSession(
            userId = "u-1",
            fullName = "Master Arjun",
            email = "arjun@koms.org",
            phone = null,
            portalRole = PortalRole.MASTER,
            organisationId = "org-1",
            organisationName = "KOMS",
            dojoId = "dojo-1",
            dojoName = "Honbu",
            permissions = emptyList(),
            assignments = emptyList(),
        )
        authRepo.loginResult = Result.success(expected)

        val viewModel = LoginViewModel(authRepo, testAppConfig)
        viewModel.onEvent(LoginEvent.IdentifierChanged("arjun@koms.org"))
        viewModel.onEvent(LoginEvent.PasswordChanged("Password123!"))
        viewModel.onEvent(LoginEvent.SubmitLogin)
        advanceUntilIdle()

        assertEquals(expected, viewModel.uiState.value.authenticatedSession)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun serverErrorUpdatesErrorMessage() = runTest(testDispatcher) {
        val authRepo = FakeAuthRepository()
        authRepo.loginResult = Result.failure(
            ApiException(ApiError(statusCode = 401, message = "Invalid credentials")),
        )

        val viewModel = LoginViewModel(authRepo, testAppConfig)
        viewModel.onEvent(LoginEvent.IdentifierChanged("arjun@koms.org"))
        viewModel.onEvent(LoginEvent.PasswordChanged("WrongPass123"))
        viewModel.onEvent(LoginEvent.SubmitLogin)
        advanceUntilIdle()

        assertEquals("Invalid credentials", viewModel.uiState.value.errorMessage)
        assertNull(viewModel.uiState.value.authenticatedSession)
    }
}
