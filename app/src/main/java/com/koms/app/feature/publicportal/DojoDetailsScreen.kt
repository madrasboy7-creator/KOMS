package com.koms.app.feature.publicportal

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.EventCard
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsTopBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DojoDetailsScreen(
    onNavigateBack: () -> Unit,
    onApplyForRegistration: (dojoId: String) -> Unit,
    onEventSelected: (eventId: String) -> Unit,
    viewModel: DojoDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Details",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(DojoDetailsEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh dojo details",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(
                    message = "Loading dojo profile...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Error -> {
                KomsErrorState(
                    message = resource.message,
                    onRetry = { viewModel.onEvent(DojoDetailsEvent.Refresh) },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Success -> {
                val payload = resource.data
                val detail = payload.data
                val dojo = detail.dojo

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
                                onRefresh = { viewModel.onEvent(DojoDetailsEvent.Refresh) },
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
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SportsMartialArts,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = dojo.name,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = "${dojo.organisationName} • Branch Code ${dojo.code}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                KomsPrimaryButton(
                                    text = "Apply for Student Registration",
                                    onClick = { onApplyForRegistration(dojo.id) },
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
                                Text(
                                    text = "Location",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            dojo.address?.takeIf { it.isNotBlank() },
                                            dojo.formattedLocation.takeIf { it.isNotBlank() },
                                        ).joinToString("\n").ifBlank { dojo.country },
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                val context = LocalContext.current
                                val mapQuery = if (!dojo.googleMapsUrl.isNullOrBlank()) {
                                    dojo.googleMapsUrl
                                } else if (dojo.latitude != null && dojo.longitude != null) {
                                    "geo:${dojo.latitude},${dojo.longitude}?q=${dojo.latitude},${dojo.longitude}(${Uri.encode(dojo.name)})"
                                } else {
                                    val addressQuery = listOfNotNull(dojo.name, dojo.address, dojo.formattedLocation)
                                        .filter { it.isNotBlank() }
                                        .joinToString(", ")
                                    "geo:0,0?q=${Uri.encode(addressQuery)}"
                                }
                                detail.contactNumber?.takeIf { it.isNotBlank() }?.let { phone ->
                                    Text("Contact: $phone", style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    text = if (dojo.approvalStatus.equals("PENDING", ignoreCase = true)) {
                                        "Approval Status: Pending Grand Master Approval"
                                    } else {
                                        "Approval Status: ${dojo.approvalStatus}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapQuery)))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(imageVector = Icons.Default.Directions, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open in Google Maps")
                                }
                            }
                        }
                    }

                    detail.master?.let { master ->
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "Chief Instructor / Master",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                    Text(
                                        text = master.fullName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    master.rank?.takeIf { it.isNotBlank() }?.let {
                                        Text("Rank: $it", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    master.experienceYears?.let {
                                        Text("Experience: $it years", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    master.age?.let {
                                        Text("Age: $it", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    master.trainedUnder?.takeIf { it.isNotBlank() }?.let {
                                        Text("Trained under: $it", style = MaterialTheme.typography.bodySmall)
                                    }
                                    master.professionalWork?.takeIf { it.isNotBlank() }?.let {
                                        Text("Profession: $it", style = MaterialTheme.typography.bodySmall)
                                    }
                                    master.achievements?.takeIf { it.isNotBlank() }?.let {
                                        Text("Achievements: $it", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    if (detail.instructors.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "Instructors",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    detail.instructors.forEach { inst ->
                                        Text(
                                            text = buildString {
                                                append(inst.fullName)
                                                if (inst.isPrimary) append(" (Primary)")
                                                inst.beltRank?.let { append(" • $it") }
                                                inst.experienceYears?.let { append(" • ${it}y") }
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!dojo.trainingInfo.isNullOrBlank() || dojo.entryFeeInr != null || dojo.monthlyFeeInr != null) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "Training & Published Fees",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                    dojo.trainingInfo?.takeIf { it.isNotBlank() }?.let {
                                        Text("Schedule: $it", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    dojo.entryFeeInr?.let {
                                        Text("Entry Fee: ₹${it.toInt()}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    dojo.monthlyFeeInr?.let {
                                        Text("Monthly Fee: ₹${it.toInt()}", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }

                    if (dojo.karateStyles.isNotEmpty()) {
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
                                    Text(
                                        text = "Karate Styles Taught",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        dojo.karateStyles.forEach { style ->
                                            AssistChip(
                                                onClick = {},
                                                label = { Text("${style.name} (${style.code})") },
                                            )
                                        }
                                    }
                                    dojo.karateStyles.firstOrNull { !it.description.isNullOrBlank() }?.let {
                                        Text(
                                            text = it.description.orEmpty(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Upcoming Public Events",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }

                    if (detail.upcomingEvents.isEmpty()) {
                        item {
                            Text(
                                text = "No upcoming public events are scheduled for this dojo right now.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(detail.upcomingEvents, key = { it.id }) { event ->
                            EventCard(
                                event = event,
                                onClick = { onEventSelected(event.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}
