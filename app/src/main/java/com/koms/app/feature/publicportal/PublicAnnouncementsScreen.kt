package com.koms.app.feature.publicportal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.AnnouncementCard
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsRemoteImage
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PublicBottomTab
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsWarmGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicAnnouncementsScreen(
    selectedAnnouncementId: String? = null,
    onTabSelected: (PublicBottomTab) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: PublicAnnouncementsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(selectedAnnouncementId) {
        viewModel.onEvent(PublicAnnouncementsEvent.PreselectById(selectedAnnouncementId))
    }

    OnResumeRefreshEffect {
        viewModel.onEvent(PublicAnnouncementsEvent.SilentRefresh)
    }

    Scaffold(
        containerColor = KomsObsidian,
        topBar = {
            KomsTopBar(
                title = "Announcements",
                subtitle = "Official KOMS & Dojo Notices",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(PublicAnnouncementsEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh announcements",
                            tint = Color.White,
                        )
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
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.onEvent(PublicAnnouncementsEvent.Refresh) },
            modifier = Modifier
                .fillMaxSize()
                .background(KomsObsidian)
                .padding(innerPadding),
        ) {
            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> {
                    KomsLoadingState(message = "Loading announcements...")
                }
                is AsyncResource.Error -> {
                    KomsErrorState(
                        message = resource.message,
                        onRetry = { viewModel.onEvent(PublicAnnouncementsEvent.Refresh) },
                    )
                }
                is AsyncResource.Success -> {
                    val payload = resource.data
                    val items = payload.data.items
                    if (items.isEmpty()) {
                        KomsEmptyState(
                            title = "No active public announcements",
                            message = "Published announcements will appear here automatically when live.",
                            icon = Icons.Default.Campaign,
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
                                        onRefresh = { viewModel.onEvent(PublicAnnouncementsEvent.Refresh) },
                                    )
                                }
                            }
                            items(items, key = { it.id }) { ann ->
                                AnnouncementCard(
                                    announcement = ann,
                                    onClick = { viewModel.onEvent(PublicAnnouncementsEvent.SelectAnnouncement(ann)) },
                                )
                            }
                            if (payload.data.hasMore) {
                                item {
                                    OutlinedButton(
                                        onClick = { viewModel.onEvent(PublicAnnouncementsEvent.LoadMore) },
                                        enabled = !state.isLoadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(if (state.isLoadingMore) "Loading more..." else "Load more announcements")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedAnnouncement?.let { selected ->
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(PublicAnnouncementsEvent.SelectAnnouncement(null)) },
            title = { Text(selected.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!selected.coverImageUrl.isNullOrBlank()) {
                        KomsRemoteImage(
                            imageUrl = selected.coverImageUrl,
                            contentDescription = selected.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    }
                    Text(
                        text = selected.dojoName ?: "KOMS Organisation",
                        style = MaterialTheme.typography.labelMedium,
                        color = KomsWarmGold,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!selected.shortDescription.isNullOrBlank()) {
                        Text(
                            text = selected.shortDescription!!,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = selected.body,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Published: ${KomsDateFormatter.formatIsoTimestamp(selected.publishedAtIso)}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    selected.expiresAtIso?.let { exp ->
                        Text(
                            text = "Expires: ${KomsDateFormatter.formatIsoTimestamp(exp)}",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.onEvent(PublicAnnouncementsEvent.SelectAnnouncement(null)) }) {
                    Text("Close")
                }
            },
        )
    }
}
