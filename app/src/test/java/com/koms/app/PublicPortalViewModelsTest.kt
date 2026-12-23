package com.koms.app

import androidx.lifecycle.SavedStateHandle
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.network.ApiError
import com.koms.app.core.network.ApiException
import com.koms.app.core.notifications.ContentSyncEvent
import com.koms.app.core.notifications.KomsContentSyncBus
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PublicAnnouncement
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.TimeframeFilter
import com.koms.app.feature.publicportal.DojoDetailsViewModel
import com.koms.app.feature.publicportal.DojoDirectoryEvent
import com.koms.app.feature.publicportal.DojoDirectoryViewModel
import com.koms.app.feature.publicportal.PublicAnnouncementsEvent
import com.koms.app.feature.publicportal.PublicAnnouncementsViewModel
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

        val vm = PublicHomeViewModel(repo, KomsContentSyncBus())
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
        val eventsVm = PublicEventsViewModel(repo, KomsContentSyncBus())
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

    @Test
    fun publicAnnouncementsDeduplicatesAndRefreshesOnFcmSyncAndUnpublish() = runTest(testDispatcher) {
        val repo = FakePublicPortalRepository()
        val syncBus = KomsContentSyncBus()
        val duplicate = repo.sampleAnnouncement
        repo.announcementsResult = Result.success(
            PublicDataResult(
                PaginatedList(listOf(duplicate, duplicate), 1, 20, 2, false),
                isFromCache = false,
            ),
        )
        val vm = PublicAnnouncementsViewModel(repo, syncBus)
        advanceUntilIdle()

        val initial = vm.uiState.value.resource as AsyncResource.Success
        assertEquals(1, initial.data.data.items.size)

        // Update announcement on backend & emit FCM topic sync event
        val updated = duplicate.copy(title = "KOMS LIVE SYNC TEST - EDITED", shortDescription = "Updated live")
        repo.announcementsResult = Result.success(
            PublicDataResult(PaginatedList(listOf(updated), 1, 20, 1, false), isFromCache = false),
        )
        syncBus.emit(ContentSyncEvent(contentType = "ANNOUNCEMENT", action = "UPDATED", entityId = duplicate.id))
        advanceUntilIdle()

        assertEquals(1, repo.invalidateCount)
        val editedState = vm.uiState.value.resource as AsyncResource.Success
        assertEquals("KOMS LIVE SYNC TEST - EDITED", editedState.data.data.items.first().title)

        // Unpublish announcement and manual pull-to-refresh
        repo.announcementsResult = Result.success(
            PublicDataResult(PaginatedList(emptyList<PublicAnnouncement>(), 1, 20, 0, false), isFromCache = false),
        )
        vm.onEvent(PublicAnnouncementsEvent.Refresh)
        advanceUntilIdle()

        val emptyState = vm.uiState.value.resource as AsyncResource.Success
        assertTrue(emptyState.data.data.items.isEmpty())
    }
}
