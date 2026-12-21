package com.koms.app.feature.publicportal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.DojoCard
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsSectionTitleBar
import com.koms.app.ui.components.PublicBottomTab
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsObsidianBorder
import com.koms.app.ui.theme.KomsObsidianCard

@Composable
fun DojoDirectoryScreen(
    onTabSelected: (PublicBottomTab) -> Unit,
    onDojoSelected: (String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: DojoDirectoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsObsidian,
        bottomBar = {
            KomsBottomNavigation(
                selectedTab = PublicBottomTab.DOJOS,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KomsObsidian)
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dojo Directory",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Approved Karate & Kobudo branches",
                        color = Color(0xFF9AA5B4),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                IconButton(onClick = { viewModel.onEvent(DojoDirectoryEvent.Refresh) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = KomsObsidianCard,
                border = BorderStroke(1.dp, KomsObsidianBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFD0D8E5))
                    BasicTextField(
                        value = state.searchQuery,
                        onValueChange = { viewModel.onEvent(DojoDirectoryEvent.SearchQueryChanged(it)) },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.onEvent(DojoDirectoryEvent.SubmitSearch) }),
                        decorationBox = { inner ->
                            if (state.searchQuery.isBlank()) {
                                Text("Search dojo by name or location...", color = Color(0xFF9AA5B4))
                            }
                            inner()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (state.searchQuery.isNotBlank()) {
                        IconButton(
                            onClick = {
                                viewModel.onEvent(DojoDirectoryEvent.SearchQueryChanged(""))
                                viewModel.onEvent(DojoDirectoryEvent.SubmitSearch)
                            },
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color(0xFF9AA5B4))
                        }
                    }
                }
            }

            val cities = (state.resource as? AsyncResource.Success)?.data?.availableCities.orEmpty()
            if (cities.isNotEmpty() || state.selectedCity != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DarkFilterPill(
                        label = "All Dojos",
                        selected = state.selectedCity == null,
                        isAll = true,
                        onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectCity(null)) },
                    )
                    cities.forEach { city ->
                        DarkFilterPill(
                            label = city,
                            selected = state.selectedCity == city,
                            isAll = false,
                            onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectCity(city)) },
                        )
                    }
                }
            }

            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> KomsLoadingState("Fetching registered dojos...")
                is AsyncResource.Error -> KomsErrorState(
                    message = resource.message,
                    onRetry = { viewModel.onEvent(DojoDirectoryEvent.Refresh) },
                )
                is AsyncResource.Success -> {
                    val content = resource.data
                    if (content.items.isEmpty()) {
                        KomsEmptyState(
                            title = "No dojos found",
                            message = "Try clearing your search or city filter.",
                            icon = Icons.Default.LocationCity,
                            actionLabel = "Clear Filters",
                            onAction = {
                                viewModel.onEvent(DojoDirectoryEvent.SearchQueryChanged(""))
                                viewModel.onEvent(DojoDirectoryEvent.SelectCity(null))
                            },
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
                                        onRefresh = { viewModel.onEvent(DojoDirectoryEvent.Refresh) },
                                    )
                                }
                            }
                            item {
                                KomsSectionTitleBar(
                                    title = "Approved Karate & Kobudo Dojos (${content.total})",
                                    badgeLabel = "Verified",
                                )
                            }
                            items(content.items, key = { it.id }) { dojo ->
                                DojoCard(dojo = dojo, onClick = { onDojoSelected(dojo.id) })
                            }
                            if (content.hasMore) {
                                item {
                                    OutlinedButton(
                                        onClick = { viewModel.onEvent(DojoDirectoryEvent.LoadMore) },
                                        enabled = !state.isLoadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(if (state.isLoadingMore) "Loading more..." else "Load more dojos", color = Color.White)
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
