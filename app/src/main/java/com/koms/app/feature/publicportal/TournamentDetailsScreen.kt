package com.koms.app.feature.publicportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTopBar

@Composable
fun TournamentDetailsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHostDojo: (String) -> Unit,
    viewModel: TournamentDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Tournament Details",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(TournamentDetailsEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh tournament",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(
                    message = "Loading tournament details...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Error -> {
                KomsErrorState(
                    message = resource.message,
                    onRetry = { viewModel.onEvent(TournamentDetailsEvent.Refresh) },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Success -> {
                val payload = resource.data
                val tournament = payload.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (payload.isFromCache) {
                        item {
                            KomsCachedDataBanner(
                                lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                onRefresh = { viewModel.onEvent(TournamentDetailsEvent.Refresh) },
                            )
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = tournament.status,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = tournament.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Host: ${tournament.hostDojoName ?: "KOMS Organisation"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DateRange,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = "Date: ${KomsDateFormatter.formatIsoDate(tournament.tournamentDateIso)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (!tournament.venue.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "Venue: ${tournament.venue}",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                                if (!tournament.description.isNullOrBlank()) {
                                    Text(
                                        text = tournament.description.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Published Divisions",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }

                    if (tournament.categories.isEmpty()) {
                        item {
                            Text(
                                text = "Public division categories will be published closer to the tournament date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(tournament.categories, key = { it.id }) { category ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = category.divisionName,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    val typeLabel = buildString {
                                        append(category.categoryType)
                                        if (!category.kobudoEquipment.isNullOrBlank()) {
                                            append(" • ${category.kobudoEquipment}")
                                        }
                                    }
                                    Text(
                                        text = typeLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    val groupMeta = listOfNotNull(
                                        category.ageGroup?.let { "Age: $it" },
                                        category.beltGroup?.let { "Belt: $it" },
                                    ).joinToString(" • ")
                                    if (groupMeta.isNotBlank()) {
                                        Text(
                                            text = groupMeta,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    tournament.hostDojoId?.takeIf { it.isNotBlank() }?.let { hostDojoId ->
                        item {
                            KomsSecondaryButton(
                                text = "View Host Dojo Details",
                                onClick = { onNavigateToHostDojo(hostDojoId) },
                            )
                        }
                    }
                }
            }
        }
    }
}
