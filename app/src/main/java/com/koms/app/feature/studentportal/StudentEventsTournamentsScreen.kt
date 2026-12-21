package com.koms.app.feature.studentportal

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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.StudentEventRegistration
import com.koms.app.domain.model.StudentTournamentParticipation
import com.koms.app.domain.repository.StudentPortalRepository
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTopBar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudentEventsTournamentsContent(
    val tournaments: List<StudentTournamentParticipation>,
    val events: List<StudentEventRegistration>,
)

@HiltViewModel
class StudentEventsTournamentsViewModel @Inject constructor(
    private val repository: StudentPortalRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<AsyncResource<StudentEventsTournamentsContent>>(AsyncResource.Loading)
    val uiState: StateFlow<AsyncResource<StudentEventsTournamentsContent>> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = AsyncResource.Loading
            val tDeferred = async { repository.loadTournaments() }
            val eDeferred = async { repository.loadEvents() }
            val tRes = tDeferred.await()
            val eRes = eDeferred.await()
            if (tRes.isFailure && eRes.isFailure) {
                val err = tRes.exceptionOrNull() ?: eRes.exceptionOrNull()
                val msg = (err as? ApiException)?.apiError?.message ?: err?.message ?: "Unable to load events & tournaments"
                _uiState.value = AsyncResource.Error(msg, err)
            } else {
                _uiState.value = AsyncResource.Success(
                    StudentEventsTournamentsContent(
                        tournaments = tRes.getOrDefault(emptyList()),
                        events = eRes.getOrDefault(emptyList()),
                    ),
                )
            }
        }
    }
}

@Composable
fun StudentEventsTournamentsScreen(
    onNavigateBack: () -> Unit,
    viewModel: StudentEventsTournamentsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "My Events & Tournaments",
                subtitle = "Personal registrations & 5-judge results",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh")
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
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Tournaments") },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Events") },
                )
            }

            when (val res = state) {
                AsyncResource.Idle, AsyncResource.Loading -> KomsLoadingState("Loading your participations...")
                is AsyncResource.Error -> KomsErrorState(message = res.message, onRetry = { viewModel.refresh() })
                is AsyncResource.Success -> {
                    val data = res.data
                    if (selectedTab == 0) {
                        if (data.tournaments.isEmpty()) {
                            KomsEmptyState(
                                icon = Icons.Default.EmojiEvents,
                                title = "No tournament entries yet",
                                message = "Your Kata, Kumite, and Kobudo tournament registrations and 5-judge scores will appear here.",
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(data.tournaments, key = { it.participantId }) { item ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = item.tournamentTitle,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                AssistChip(onClick = {}, label = { Text(item.participationStatus) })
                                            }
                                            Text(
                                                text = buildString {
                                                    append(item.divisionName)
                                                    append(" • ")
                                                    append(item.categoryType)
                                                    if (!item.kobudoEquipment.isNullOrBlank()) {
                                                        append(" (${item.kobudoEquipment})")
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                text = "${item.tournamentDate} • ${item.venue ?: "Official Venue"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            item.result?.let { result ->
                                                Text(
                                                    text = "Final Score: ${result.finalScore} (${result.judgeCount} judges)" +
                                                        (result.placementRank?.let { " • Rank #$it" } ?: ""),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (data.events.isEmpty()) {
                            KomsEmptyState(
                                icon = Icons.Default.Event,
                                title = "No event registrations yet",
                                message = "Your registered dojo seminars, camps, and organisation events will appear here.",
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(data.events, key = { it.registrationId }) { event ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = event.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                AssistChip(onClick = {}, label = { Text(event.status) })
                                            }
                                            Text(
                                                text = "${event.eventType} • ${event.location ?: "Dojo Venue"}",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                text = "Starts: ${KomsDateFormatter.formatIsoTimestamp(event.startsAtIso)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
}
