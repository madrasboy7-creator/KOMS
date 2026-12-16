package com.koms.app

import androidx.lifecycle.SavedStateHandle
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.TimeframeFilter
import com.koms.app.feature.publicportal.DojoDetailsViewModel
import com.koms.app.feature.publicportal.DojoDirectoryEvent
import com.koms.app.feature.publicportal.DojoDirectoryViewModel
import com.koms.app.feature.publicportal.PublicEventsEvent
import com.koms.app.feature.publicportal.PublicEventsViewModel
import com.koms.app.feature.publicportal.PublicHomeEvent
import com.koms.app.feature.publicportal.PublicHomeViewModel
import com.koms.app.feature.publicportal.PublicTournamentsEvent
import com.koms.app.feature.publicportal.PublicTournamentsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PublicPortalViewModelsTest {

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
    fun publicHomeLoadsSuccessAndSupportsErrorRetry() = runTest(testDispatcher) {
        val repo = FakePublicPortalRepository()
        repo.homeResult = Result.failure(ApiException(ApiError(null, "Offline", isNetworkError = true)))

        val vm = PublicHomeViewModel(repo)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.resource is AsyncResource.Error)

        repo.homeResult = FakePublicPortalRepository().homeResult
        vm.onEvent(PublicHomeEvent.Refresh)
        advanceUntilIdle()
        val success = vm.uiState.value.resource
        assertTrue(success is AsyncResource.Success)
        assertEquals(1, (success as AsyncResource.Success).data.data.featuredDojos.size)
    }

    @Test
    fun dojoDirectoryHandlesEmptyAndLoadedStates() = runTest(testDispatcher) {
        val repo = FakePublicPortalRepository()
        repo.dojosResult = Result.success(
            PublicDataResult(PaginatedList(emptyList(), 1, 20, 0, false), isFromCache = false),
        )

        val vm = DojoDirectoryViewModel(repo)
        advanceUntilIdle()
        val emptySuccess = vm.uiState.value.resource as AsyncResource.Success
        assertTrue(emptySuccess.data.items.isEmpty())

        repo.dojosResult = FakePublicPortalRepository().dojosResult
        vm.onEvent(DojoDirectoryEvent.Refresh)
        advanceUntilIdle()
        val populated = vm.uiState.value.resource as AsyncResource.Success
        assertEquals("Chennai Honbu Dojo", populated.data.items.first().name)
    }

    @Test
    fun dojoDetailsLoadsRequestedDojoAndUpcomingEvents() = runTest(testDispatcher) {
        val repo = FakePublicPortalRepository()
        val vm = DojoDetailsViewModel(SavedStateHandle(mapOf("dojoId" to "dojo-1")), repo)
        advanceUntilIdle()

        val success = vm.uiState.value.resource as AsyncResource.Success
        assertEquals("Chennai Honbu Dojo", success.data.data.dojo.name)
        assertEquals(1, success.data.data.upcomingEvents.size)
    }

    @Test
    fun publicEventsAndTournamentsSupportTimeframeFiltering() = runTest(testDispatcher) {
        val repo = FakePublicPortalRepository()
        val eventsVm = PublicEventsViewModel(repo)
        val tournamentsVm = PublicTournamentsViewModel(repo)
        advanceUntilIdle()

        assertTrue(eventsVm.uiState.value.resource is AsyncResource.Success)
        assertTrue(tournamentsVm.uiState.value.resource is AsyncResource.Success)

        eventsVm.onEvent(PublicEventsEvent.SelectTimeframe(TimeframeFilter.PAST))
        tournamentsVm.onEvent(PublicTournamentsEvent.SelectTimeframe(TimeframeFilter.ALL))
        advanceUntilIdle()

        assertEquals(TimeframeFilter.PAST, eventsVm.uiState.value.timeframe)
        assertEquals(TimeframeFilter.ALL, tournamentsVm.uiState.value.timeframe)
    }
}
