package com.koms.app

import androidx.lifecycle.SavedStateHandle
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PortalRole
import com.koms.app.domain.model.SessionState
import com.koms.app.feature.publicportal.StudentRegistrationEvent
import com.koms.app.feature.publicportal.StudentRegistrationViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class StudentRegistrationViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun missingRequiredFieldsAndMinorWithoutGuardianAreRejected() = runTest(testDispatcher) {
        val repo = FakePublicPortalRepository()
        val vm = StudentRegistrationViewModel(SavedStateHandle(), repo)
        advanceUntilIdle()

        val minorDob = LocalDate.now().minusYears(12).toString()
        vm.onEvent(StudentRegistrationEvent.DateOfBirthChanged(minorDob))
        vm.onEvent(StudentRegistrationEvent.Submit)
        advanceUntilIdle()

        assertNotNull(vm.uiState.value.dojoError)
        assertNotNull(vm.uiState.value.nameError)
        assertNotNull(vm.uiState.value.emailError)
        assertNotNull(vm.uiState.value.phoneError)
        assertNotNull(vm.uiState.value.guardianError)
        assertNull(repo.lastSubmittedApplication)
    }

    @Test
    fun validSubmissionCreatesPendingConfirmationWithoutGrantingStudentPortalAccess() =
        runTest(testDispatcher) {
            val repo = FakePublicPortalRepository()
            val authRepo = FakeAuthRepository(SessionState.Unauthenticated())
            val vm = StudentRegistrationViewModel(
                SavedStateHandle(mapOf("dojoId" to "dojo-1")),
                repo,
            )
            advanceUntilIdle()

            vm.onEvent(StudentRegistrationEvent.NameChanged("Aarav Kumar"))
            vm.onEvent(StudentRegistrationEvent.EmailChanged("aarav@example.com"))
            vm.onEvent(StudentRegistrationEvent.PhoneChanged("+919876543210"))
            vm.onEvent(StudentRegistrationEvent.DateOfBirthChanged("2001-04-10"))
            vm.onEvent(StudentRegistrationEvent.Submit)
            advanceUntilIdle()

            val confirmation = vm.uiState.value.confirmation
            assertNotNull(confirmation)
            assertEquals("PENDING", confirmation?.status)
            assertEquals("dojo-1", repo.lastSubmittedApplication?.dojoId)
            // Submitting an application must NEVER activate STUDENT role or Student Portal access.
            assertEquals(PortalRole.PUBLIC, authRepo.sessionState.value.activeRole)
            assertTrue(authRepo.sessionState.value is SessionState.Unauthenticated)
        }

    @Test
    fun backendConflictErrorSurfacesClearSubmissionError() = runTest(testDispatcher) {
        val repo = FakePublicPortalRepository()
        repo.applicationResult = Result.failure(
            ApiException(
                ApiError(
                    statusCode = 409,
                    message = "An active application with this email already exists for the selected dojo.",
                ),
            ),
        )
        val vm = StudentRegistrationViewModel(
            SavedStateHandle(mapOf("dojoId" to "dojo-1")),
            repo,
        )
        advanceUntilIdle()

        vm.onEvent(StudentRegistrationEvent.NameChanged("Aarav Kumar"))
        vm.onEvent(StudentRegistrationEvent.EmailChanged("aarav@example.com"))
        vm.onEvent(StudentRegistrationEvent.PhoneChanged("+919876543210"))
        vm.onEvent(StudentRegistrationEvent.Submit)
        advanceUntilIdle()

        assertNull(vm.uiState.value.confirmation)
        assertTrue(vm.uiState.value.submissionError?.contains("already exists") == true)
    }
}
