package com.koms.app.feature.publicportal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TempleBuddhist
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.AnnouncementCard
import com.koms.app.ui.components.DojoCard
import com.koms.app.ui.components.EventCard
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsMartialHeroHeader
import com.koms.app.ui.components.KomsSectionTitleBar
import com.koms.app.ui.components.PublicBottomTab
import com.koms.app.ui.components.TournamentCard
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsObsidianBorder
import com.koms.app.ui.theme.KomsObsidianCard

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
    cmsViewModel: PublicCmsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cmsHome by cmsViewModel.homePage.collectAsStateWithLifecycle()
    var selectedCity by remember { mutableStateOf<String?>(null) }
    val heroTitle = cmsHome?.title?.takeIf { it.isNotBlank() } ?: "KOMS"
    val heroSubtitle = cmsHome?.subtitle?.takeIf { it.isNotBlank() } ?: "KARATE ORGANIZATION SYSTEM"
    val heroMotto = (cmsHome?.config?.get("motto") as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
        ?: "Discipline · Strength · Internal Peace"

    Scaffold(
        containerColor = KomsObsidian,
        bottomBar = {
            KomsBottomNavigation(
                selectedTab = PublicBottomTab.HOME,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KomsObsidian)
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            KomsMartialHeroHeader(
                title = heroTitle,
                subtitle = heroSubtitle,
                motto = heroMotto,
                onLoginClick = onNavigateToLogin,
            )

            // Search bar matching reference design
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = KomsObsidianCard,
                border = BorderStroke(1.dp, KomsObsidianBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clickable(onClick = onNavigateToDojos),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Color(0xFFD0D8E5),
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Search dojo by name or location...",
                        color = Color(0xFF9AA5B4),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(KomsObsidianBorder),
                    )
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Filter dojos",
                        tint = Color(0xFFD0D8E5),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            androidx.compose.material3.Button(
                onClick = onNavigateToDojos,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = com.koms.app.ui.theme.KomsAccentCrimson,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .height(46.dp),
            ) {
                Text(
                    text = "FIND A DOJO",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                )
            }

            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> {
                    KomsLoadingState(message = "Loading KOMS public portal...")
                }
                is AsyncResource.Error -> {
                    KomsErrorState(
                        title = "Server unreachable",
                        message = resource.message,
                        onRetry = { viewModel.onEvent(PublicHomeEvent.Refresh) },
                    )
                }
                is AsyncResource.Success -> {
                    val payload = resource.data
                    val home = payload.data
                    val cities = home.featuredDojos
                        .mapNotNull { it.city?.takeIf { c -> c.isNotBlank() } }
                        .distinct()
                    val displayedDojos = if (selectedCity == null) {
                        home.featuredDojos
                    } else {
                        home.featuredDojos.filter { it.city.equals(selectedCity, ignoreCase = true) }
                    }

                    // Pill strip matching reference
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DarkFilterPill(
                            label = "All Dojos",
                            selected = selectedCity == null,
                            isAll = true,
                            onClick = { selectedCity = null },
                        )
                        cities.forEach { city ->
                            DarkFilterPill(
                                label = city,
                                selected = selectedCity == city,
                                isAll = false,
                                onClick = { selectedCity = city },
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (payload.isFromCache) {
                            item {
                                KomsCachedDataBanner(
                                    lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                    onRefresh = { viewModel.onEvent(PublicHomeEvent.Refresh) },
                                )
                            }
                        }

                        if (cmsHome != null && cmsHome!!.sections.isNotEmpty()) {
                            items(cmsHome!!.sections, key = { "cms_${it.sectionKey}" }) { sec ->
                                NativeCmsSectionCard(
                                    title = sec.title,
                                    sectionType = sec.sectionType,
                                    bodyElement = sec.config["body"],
                                )
                            }
                        }

                        if (displayedDojos.isNotEmpty()) {
                            item {
                                KomsSectionTitleBar(
                                    title = "Approved Karate & Kobudo Dojos (${displayedDojos.size})",
                                    badgeLabel = "Verified",
                                )
                            }
                            items(displayedDojos, key = { "dojo_${it.id}" }) { dojo ->
                                DojoCard(
                                    dojo = dojo,
                                    onClick = { onNavigateToDojoDetail(dojo.id) },
                                    onEnrollClick = onNavigateToRegistration,
                                )
                            }
                        }

                        if (home.announcements.isNotEmpty()) {
                            item {
                                KomsSectionTitleBar(title = "Public Announcements", badgeLabel = null)
                            }
                            items(home.announcements, key = { "ann_${it.id}" }) { ann ->
                                AnnouncementCard(announcement = ann)
                            }
                        }

                        if (home.upcomingEvents.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    KomsSectionTitleBar(
                                        title = "Upcoming Events (${home.upcomingEvents.size})",
                                        badgeLabel = null,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = onNavigateToEvents) {
                                        Text("View all", color = KomsAccentCrimson)
                                    }
                                }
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    KomsSectionTitleBar(
                                        title = "Tournaments (${home.upcomingTournaments.size})",
                                        badgeLabel = null,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = onNavigateToTournaments) {
                                        Text("View all", color = KomsAccentCrimson)
                                    }
                                }
                            }
                            items(home.upcomingTournaments, key = { "tourn_${it.id}" }) { t ->
                                TournamentCard(
                                    tournament = t,
                                    onClick = { onNavigateToTournamentDetail(t.id) },
                                )
                            }
                        }

                        if (displayedDojos.isEmpty() && home.upcomingEvents.isEmpty() && home.upcomingTournaments.isEmpty()) {
                            item {
                                KomsEmptyState(
                                    title = "No public listings published yet",
                                    message = "Approved dojos, events, and tournaments will appear here.",
                                    modifier = Modifier.height(220.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DarkFilterPill(
    label: String,
    selected: Boolean,
    isAll: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) KomsAccentCrimson else KomsObsidianCard,
        border = if (selected) null else BorderStroke(1.dp, KomsObsidianBorder),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (isAll) Icons.Default.TempleBuddhist else Icons.Default.LocationOn,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}
