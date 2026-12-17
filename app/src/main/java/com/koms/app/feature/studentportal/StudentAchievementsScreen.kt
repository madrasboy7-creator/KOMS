package com.koms.app.feature.studentportal

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.AchievementCard
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTopBar

@Composable
fun StudentAchievementsScreen(
    onNavigateBack: () -> Unit,
    viewModel: StudentAchievementsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Achievements",
                subtitle = "Officially awarded honours",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(StudentAchievementsEvent.Refresh) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh achievements")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.categories.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.selectedCategory == null,
                        onClick = { viewModel.onEvent(StudentAchievementsEvent.SelectCategory(null)) },
                        label = { Text("All") },
                    )
                    state.categories.forEach { category ->
                        FilterChip(
                            selected = state.selectedCategory == category,
                            onClick = {
                                viewModel.onEvent(StudentAchievementsEvent.SelectCategory(category))
                            },
                            label = { Text(category) },
                        )
                    }
                }
            }

            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> {
                    KomsLoadingState(message = "Loading achievements...")
                }
                is AsyncResource.Error -> {
                    KomsErrorState(
                        message = resource.message,
                        onRetry = { viewModel.onEvent(StudentAchievementsEvent.Refresh) },
                    )
                }
                is AsyncResource.Success -> {
                    val payload = resource.data
                    if (payload.data.items.isEmpty()) {
                        KomsEmptyState(
                            title = "No achievements recorded yet",
                            message = "Official achievements awarded by your dojo or organisation will appear here.",
                            icon = Icons.Default.EmojiEvents,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (payload.isFromCache) {
                                item {
                                    KomsCachedDataBanner(
                                        lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                        onRefresh = { viewModel.onEvent(StudentAchievementsEvent.Refresh) },
                                    )
                                }
                            }
                            items(payload.data.items, key = { it.id }) { item ->
                                AchievementCard(
                                    achievement = item,
                                    onClick = {
                                        viewModel.onEvent(StudentAchievementsEvent.SelectAchievement(item))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedAchievement?.let { achievement ->
        AlertDialog(
            onDismissRequest = {
                viewModel.onEvent(StudentAchievementsEvent.SelectAchievement(null))
            },
            title = { Text(achievement.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    achievement.category?.let { Text("Category: $it") }
                    Text("Awarded at: ${achievement.dojoName}")
                    Text("Date: ${KomsDateFormatter.formatIsoTimestamp(achievement.awardedAtIso)}")
                    achievement.description?.let { Text(it) }
                    achievement.notes?.let { Text("Notes: $it") }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.onEvent(StudentAchievementsEvent.SelectAchievement(null)) },
                ) {
                    Text("Close")
                }
            },
        )
    }
}
