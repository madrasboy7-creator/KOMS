package com.koms.app.feature.publicportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.TimeframeFilter
import com.koms.app.ui.components.EventCard
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PublicBottomTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicEventsScreen(
    onTabSelected: (PublicBottomTab) -> Unit,
    onEventSelected: (String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: PublicEventsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    OnResumeRefreshEffect {
        viewModel.onEvent(PublicEventsEvent.SilentRefresh)
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Public Events",
                subtitle = "Seminars, camps & open sessions",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(PublicEventsEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh events",
                        )
                    }
                },
            )
        },
        bottomBar = {
            KomsBottomNavigation(
                selectedTab = PublicBottomTab.EVENTS,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TimeframeFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.timeframe == filter,
                        onClick = { viewModel.onEvent(PublicEventsEvent.SelectTimeframe(filter)) },
                        label = { Text(filter.label) },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.onEvent(PublicEventsEvent.Refresh) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> {
                    KomsLoadingState(message = "Loading public events...")
                }
                is AsyncResource.Error -> {
                    KomsErrorState(
                        message = resource.message,
                        onRetry = { viewModel.onEvent(PublicEventsEvent.Refresh) },
                    )
                }
                is AsyncResource.Success -> {
                    val content = resource.data
                    if (content.items.isEmpty()) {
                        KomsEmptyState(
                            title = "No ${state.timeframe.label.lowercase()} events",
                            message = "Publicly visible events for this filter will appear here once published.",
                            icon = Icons.Default.Event,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (content.isFromCache) {
                                item {
                                    KomsCachedDataBanner(
                                        lastSyncedEpochMs = content.lastSyncedEpochMs,
                                        onRefresh = { viewModel.onEvent(PublicEventsEvent.Refresh) },
                                    )
                                }
                            }
                            items(content.items, key = { it.id }) { event ->
                                EventCard(
                                    event = event,
                                    onClick = { onEventSelected(event.id) },
                                )
                            }
                            if (content.hasMore) {
                                item {
                                    OutlinedButton(
                                        onClick = { viewModel.onEvent(PublicEventsEvent.LoadMore) },
                                        enabled = !state.isLoadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(if (state.isLoadingMore) "Loading more..." else "Load more events")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
