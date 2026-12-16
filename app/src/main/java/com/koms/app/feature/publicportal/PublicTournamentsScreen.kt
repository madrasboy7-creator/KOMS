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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.TimeframeFilter
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PublicBottomTab
import com.koms.app.ui.components.TournamentCard

@Composable
fun PublicTournamentsScreen(
    onTabSelected: (PublicBottomTab) -> Unit,
    onTournamentSelected: (String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: PublicTournamentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Tournaments",
                subtitle = "Published schedules & divisions",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(PublicTournamentsEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh tournaments",
                        )
                    }
                },
            )
        },
        bottomBar = {
            KomsBottomNavigation(
                selectedTab = PublicBottomTab.TOURNAMENTS,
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
                        onClick = {
                            viewModel.onEvent(PublicTournamentsEvent.SelectTimeframe(filter))
                        },
                        label = { Text(filter.label) },
                    )
                }
            }

            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> {
                    KomsLoadingState(message = "Loading public tournaments...")
                }
                is AsyncResource.Error -> {
                    KomsErrorState(
                        message = resource.message,
                        onRetry = { viewModel.onEvent(PublicTournamentsEvent.Refresh) },
                    )
                }
                is AsyncResource.Success -> {
                    val content = resource.data
                    if (content.items.isEmpty()) {
                        KomsEmptyState(
                            title = "No ${state.timeframe.label.lowercase()} tournaments",
                            message = "Published organisation and dojo tournaments will appear here.",
                            icon = Icons.Default.EmojiEvents,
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
                                        onRefresh = {
                                            viewModel.onEvent(PublicTournamentsEvent.Refresh)
                                        },
                                    )
                                }
                            }
                            items(content.items, key = { it.id }) { tournament ->
                                TournamentCard(
                                    tournament = tournament,
                                    onClick = { onTournamentSelected(tournament.id) },
                                )
                            }
                            if (content.hasMore) {
                                item {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.onEvent(PublicTournamentsEvent.LoadMore)
                                        },
                                        enabled = !state.isLoadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            if (state.isLoadingMore) {
                                                "Loading more..."
                                            } else {
                                                "Load more tournaments"
                                            },
                                        )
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
