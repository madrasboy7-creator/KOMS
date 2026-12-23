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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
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
import com.koms.app.ui.components.KomsRemoteImage
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTopBar
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale

@Composable
fun EventDetailsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDojo: (String) -> Unit,
    viewModel: EventDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    OnResumeRefreshEffect {
        viewModel.onEvent(EventDetailsEvent.Refresh)
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Event Details",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(EventDetailsEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh event",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(
                    message = "Loading event details...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Error -> {
                KomsErrorState(
                    message = resource.message,
                    onRetry = { viewModel.onEvent(EventDetailsEvent.Refresh) },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Success -> {
                val payload = resource.data
                val event = payload.data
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
                                onRefresh = { viewModel.onEvent(EventDetailsEvent.Refresh) },
                            )
                        }
                    }

                    if (!event.bannerUrl.isNullOrBlank()) {
                        item {
                            KomsRemoteImage(
                                imageUrl = event.bannerUrl,
                                contentDescription = event.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(18.dp)),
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
                                Text(
                                    text = event.eventType.replace('_', ' '),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Hosted by ${event.dojoName ?: "KOMS Organisation"}",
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
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DateRange,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column {
                                        Text("Schedule", style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = "Starts: ${KomsDateFormatter.formatIsoTimestamp(event.startsAtIso)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Text(
                                            text = "Ends: ${KomsDateFormatter.formatIsoTimestamp(event.endsAtIso)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                                if (!event.location.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Column {
                                            Text("Venue", style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                text = event.location.orEmpty(),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                    }
                                }
                                if (event.maxParticipants != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.People,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "Max participants: ${event.maxParticipants}",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!event.description.isNullOrBlank()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("About this Event", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = event.description.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }

                    if (!event.registrationInfo.isNullOrBlank() || !event.contactInfo.isNullOrBlank()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Registration & Contact", style = MaterialTheme.typography.titleMedium)
                                    if (!event.registrationInfo.isNullOrBlank()) {
                                        Text(
                                            text = event.registrationInfo.orEmpty(),
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                    if (!event.contactInfo.isNullOrBlank()) {
                                        Text(
                                            text = "Contact: ${event.contactInfo.orEmpty()}",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    event.dojoId?.takeIf { it.isNotBlank() }?.let { dojoId ->
                        item {
                            KomsSecondaryButton(
                                text = "View Host Dojo Details",
                                onClick = { onNavigateToDojo(dojoId) },
                            )
                        }
                    }
                }
            }
        }
    }
}
