package com.koms.app

import com.koms.app.data.local.SessionPreferencesRepository
import com.koms.app.domain.model.PortalRole
import com.koms.app.ui.navigation.KomsRootEvent
import com.koms.app.ui.navigation.KomsRootViewModel
import com.koms.app.ui.navigation.KomsRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KomsRootViewModelTest {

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
    fun initialStateDefaultsToPublicPortalAndResetsOnSignOut() = runTest(testDispatcher) {
        val fakeRepo = InMemorySessionPreferencesRepository(PortalRole.MASTER)
        val viewModel = KomsRootViewModel(fakeRepo)

        advanceUntilIdle()
        assertEquals(PortalRole.MASTER, viewModel.uiState.value.activePortal)
        assertEquals(KomsRoute.MasterPortal, viewModel.uiState.value.startDestination)

        viewModel.onEvent(KomsRootEvent.SignOutRequested)
        advanceUntilIdle()

        assertEquals(PortalRole.PUBLIC, viewModel.uiState.value.activePortal)
        assertEquals(KomsRoute.PublicPortal, viewModel.uiState.value.startDestination)
    }

    private class InMemorySessionPreferencesRepository(
        initialRole: PortalRole,
    ) : SessionPreferencesRepository {
        private val state = MutableStateFlow(initialRole)
        override val activePortal: Flow<PortalRole> = state

        override suspend fun setActivePortal(role: PortalRole) {
            state.value = role
        }

        override suspend fun clearSessionPreferences() {
            state.value = PortalRole.PUBLIC
        }
    }
}
