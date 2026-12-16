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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AppRegistration
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.AnnouncementCard
import com.koms.app.ui.components.DojoCard
import com.koms.app.ui.components.EventCard
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsBrandMark
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PublicBottomTab
import com.koms.app.ui.components.TournamentCard

@Composable
fun PublicHomeScreen(
    onTabSelected: (PublicBottomTab) -> Unit,
    onNavigateToDojos: () -> Unit,
    onNavigateToDojoDetail: (String) -> Unit,
    onNavigateToEvents: () -> Unit,
    onNavigateToEventDetail: (String) -> Unit,
    onNavigateToTournaments: () -> Unit,
    onNavigateToTournamentDetail: (String) -> Unit,
    onNavigateToRegistration: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: PublicHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "KOMS",
                subtitle = "Karate Organisation Management",
                actions = {
                    IconButton(onClick = { viewModel.onEvent(PublicHomeEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh public home",
                        )
                    }
                    TextButton(onClick = onNavigateToLogin) {
                        Text("Sign In")
                    }
                },
            )
        },
        bottomBar = {
            KomsBottomNavigation(
                selectedTab = PublicBottomTab.HOME,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(
                    message = "Loading KOMS public portal...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    WelcomeHeroCard(
                        orgName = "Karate Organisation Management System",
                        orgIntro = "Explore registered dojos, public events, and tournaments, or submit a student registration application.",
                        onRegisterClick = onNavigateToRegistration,
                        onLoginClick = onNavigateToLogin,
                    )
                    QuickActionsGrid(
                        onBrowseDojos = onNavigateToDojos,
                        onUpcomingEvents = onNavigateToEvents,
                        onTournaments = onNavigateToTournaments,
                        onRegister = onNavigateToRegistration,
                    )
                    KomsErrorState(
                        title = "Server unreachable",
                        message = resource.message,
                        onRetry = { viewModel.onEvent(PublicHomeEvent.Refresh) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            is AsyncResource.Success -> {
                val payload = resource.data
                val home = payload.data
                val primaryOrg = home.organisations.firstOrNull()
                val introText = primaryOrg?.let { org ->
                    val styleNames = org.karateStyles.joinToString(", ") { it.name }
                    if (styleNames.isNotBlank()) {
                        "Official portal for ${org.name}. Recognised styles: $styleNames."
                    } else {
                        "Official public portal for ${org.name}."
                    }
                } ?: "Explore affiliated dojos, upcoming public seminars, tournaments, and student registration."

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
                                onRefresh = { viewModel.onEvent(PublicHomeEvent.Refresh) },
                            )
                        }
                    }

                    item {
                        WelcomeHeroCard(
                            orgName = primaryOrg?.name ?: "KOMS Public Portal",
                            orgIntro = introText,
                            onRegisterClick = onNavigateToRegistration,
                            onLoginClick = onNavigateToLogin,
                        )
                    }

                    item {
                        QuickActionsGrid(
                            onBrowseDojos = onNavigateToDojos,
                            onUpcomingEvents = onNavigateToEvents,
                            onTournaments = onNavigateToTournaments,
                            onRegister = onNavigateToRegistration,
                        )
                    }

                    if (home.announcements.isNotEmpty()) {
                        item {
                            SectionHeader(title = "Public Announcements")
                        }
                        items(home.announcements, key = { "ann_${it.id}" }) { announcement ->
                            AnnouncementCard(announcement = announcement)
                        }
                    }

                    if (home.featuredDojos.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Affiliated Dojos",
                                actionLabel = "View all",
                                onAction = onNavigateToDojos,
                            )
                        }
                        items(home.featuredDojos, key = { "dojo_${it.id}" }) { dojo ->
                            DojoCard(
                                dojo = dojo,
                                onClick = { onNavigateToDojoDetail(dojo.id) },
                            )
                        }
                    }

                    if (home.upcomingEvents.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Upcoming Events",
                                actionLabel = "All events",
                                onAction = onNavigateToEvents,
                            )
                        }
                        items(home.upcomingEvents, key = { "event_${it.id}" }) { event ->
                            EventCard(
                                event = event,
                                onClick = { onNavigateToEventDetail(event.id) },
                            )
                        }
                    }

                    if (home.upcomingTournaments.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Upcoming Tournaments",
                                actionLabel = "All tournaments",
                                onAction = onNavigateToTournaments,
                            )
                        }
                        items(home.upcomingTournaments, key = { "tourn_${it.id}" }) { tournament ->
                            TournamentCard(
                                tournament = tournament,
                                onClick = { onNavigateToTournamentDetail(tournament.id) },
                            )
                        }
                    }

                    if (home.featuredDojos.isEmpty() &&
                        home.upcomingEvents.isEmpty() &&
                        home.upcomingTournaments.isEmpty() &&
                        home.announcements.isEmpty()
                    ) {
                        item {
                            KomsEmptyState(
                                title = "No public listings published yet",
                                message = "Public dojos, events, and tournaments published by your karate organisation will appear here.",
                                modifier = Modifier.height(220.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeHeroCard(
    orgName: String,
    orgIntro: String,
    onRegisterClick: () -> Unit,
    onLoginClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                KomsBrandMark(sizeDp = 54)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = orgName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "Public Discovery & Registration",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = orgIntro,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(modifier = Modifier.height(16.dp))
            KomsPrimaryButton(
                text = "Apply for Student Registration",
                onClick = onRegisterClick,
            )
            Spacer(modifier = Modifier.height(8.dp))
            KomsSecondaryButton(
                text = "Existing Member? Sign In",
                onClick = onLoginClick,
            )
        }
    }
}

@Composable
private fun QuickActionsGrid(
    onBrowseDojos: () -> Unit,
    onUpcomingEvents: () -> Unit,
    onTournaments: () -> Unit,
    onRegister: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickActionTile(
                title = "Browse Dojos",
                subtitle = "Locations & styles",
                icon = Icons.Default.LocationCity,
                onClick = onBrowseDojos,
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                title = "Public Events",
                subtitle = "Seminars & camps",
                icon = Icons.Default.Event,
                onClick = onUpcomingEvents,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickActionTile(
                title = "Tournaments",
                subtitle = "Schedules & divisions",
                icon = Icons.Default.EmojiEvents,
                onClick = onTournaments,
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                title = "New Student",
                subtitle = "Submit application",
                icon = Icons.Default.AppRegistration,
                onClick = onRegister,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
