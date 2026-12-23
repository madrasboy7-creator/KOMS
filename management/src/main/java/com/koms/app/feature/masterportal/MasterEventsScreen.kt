package com.koms.app.feature.masterportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer

@Composable
fun MasterEventsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterEventsTournamentsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadEvents(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var participantsEventTitle by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf("SEMINAR") }
    var location by remember { mutableStateOf("") }
    var startsAt by remember { mutableStateOf("2026-12-25T09:00:00Z") }
    var endsAt by remember { mutableStateOf("2026-12-25T17:00:00Z") }
    var isPublic by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Events Management",
                subtitle = "Dojo seminars, camps & draft/publish control",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Create event")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            state.actionMessage?.let { msg ->
                Surface(
                    color = KomsSuccessContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(msg, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                }
            }
            state.actionError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }

            when (val resource = state.eventsResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading events...")
                is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadEvents(dojoId) })
                is AsyncResource.Success -> {
                    if (resource.data.isEmpty()) {
                        KomsEmptyState(
                            title = "No dojo events",
                            message = "Tap + to create a training camp, seminar or grading event.",
                            icon = Icons.Default.Event,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(resource.data, key = { it.id }) { ev ->
                                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                ev.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            MasterStatusBadge(if (ev.isPublic) "PUBLISHED" else "DRAFT")
                                        }
                                        Text("${ev.eventType} • ${ev.location ?: "Dojo"}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "Starts: ${KomsDateFormatter.formatIsoTimestamp(ev.startsAtIso)} • ${ev.registrationCount} registered",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text("Visible on Public Portal", style = MaterialTheme.typography.bodySmall)
                                            Switch(
                                                checked = ev.isPublic,
                                                onCheckedChange = { pub -> viewModel.toggleEventVisibility(dojoId, ev.id, pub) },
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                participantsEventTitle = ev.title
                                                viewModel.loadEventRegistrations(dojoId, ev.id)
                                            },
                                        ) {
                                            Text("View Participants (${ev.registrationCount})")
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

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Dojo Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(title, { title = it }, "Title *")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SEMINAR", "CAMP", "SPECIAL_TRAINING").forEach { type ->
                            FilterChip(
                                selected = eventType == type,
                                onClick = { eventType = type },
                                label = { Text(type) },
                            )
                        }
                    }
                    KomsTextField(location, { location = it }, "Venue / Location")
                    KomsTextField(startsAt, { startsAt = it }, "Starts At (ISO 8601) *")
                    KomsTextField(endsAt, { endsAt = it }, "Ends At (ISO 8601) *")
                    KomsTextField(description, { description = it }, "Description")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPublic, onCheckedChange = { isPublic = it })
                        Text("Publish to Public Portal immediately")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        viewModel.createEvent(dojoId, title, eventType, location, startsAt, endsAt, isPublic, description)
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    participantsEventTitle?.let { eventName ->
        AlertDialog(
            onDismissRequest = { participantsEventTitle = null },
            title = { Text("Participants: $eventName") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.eventRegistrations.isEmpty()) {
                        Text("No participants registered for this event yet.")
                    } else {
                        state.eventRegistrations.forEach { reg ->
                            Text(
                                "${reg.studentName} (${reg.membershipNumber}) • ${reg.status}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { participantsEventTitle = null }) { Text("Close") }
            },
        )
    }
}
