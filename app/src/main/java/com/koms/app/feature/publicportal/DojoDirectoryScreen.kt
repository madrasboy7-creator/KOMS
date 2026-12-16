package com.koms.app.feature.publicportal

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.DojoCard
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PublicBottomTab

@Composable
fun DojoDirectoryScreen(
    onTabSelected: (PublicBottomTab) -> Unit,
    onDojoSelected: (String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: DojoDirectoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Directory",
                subtitle = "Registered KOMS branches",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onEvent(DojoDirectoryEvent.Refresh) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh dojos",
                        )
                    }
                },
            )
        },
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
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KomsTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.onEvent(DojoDirectoryEvent.SearchQueryChanged(it)) },
                    label = "Search dojos",
                    placeholder = "Name, code, city, or state",
                    leadingIcon = Icons.Default.Search,
                    trailingIcon = {
                        if (state.searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    viewModel.onEvent(DojoDirectoryEvent.SearchQueryChanged(""))
                                    viewModel.onEvent(DojoDirectoryEvent.SubmitSearch)
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { viewModel.onEvent(DojoDirectoryEvent.SubmitSearch) },
                    ),
                )

                val cities = (state.resource as? AsyncResource.Success)?.data?.availableCities.orEmpty()
                if (cities.isNotEmpty() || state.selectedCity != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = state.selectedCity == null,
                            onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectCity(null)) },
                            label = { Text("All Cities") },
                        )
                        cities.forEach { city ->
                            FilterChip(
                                selected = state.selectedCity == city,
                                onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectCity(city)) },
                                label = { Text(city) },
                            )
                        }
                    }
                }
            }

            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> {
                    KomsLoadingState(message = "Fetching registered dojos...")
                }
                is AsyncResource.Error -> {
                    KomsErrorState(
                        message = resource.message,
                        onRetry = { viewModel.onEvent(DojoDirectoryEvent.Refresh) },
                    )
                }
                is AsyncResource.Success -> {
                    val content = resource.data
                    if (content.items.isEmpty()) {
                        KomsEmptyState(
                            title = "No dojos found",
                            message = if (state.searchQuery.isNotBlank() || state.selectedCity != null) {
                                "Try clearing your search or city filter to view all registered dojos."
                            } else {
                                "No active dojos are currently published."
                            },
                            icon = Icons.Default.LocationCity,
                            actionLabel = if (state.searchQuery.isNotBlank() || state.selectedCity != null) {
                                "Clear Filters"
                            } else {
                                null
                            },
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
                                Text(
                                    text = "${content.total} dojo(s) available",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            items(content.items, key = { it.id }) { dojo ->
                                DojoCard(
                                    dojo = dojo,
                                    onClick = { onDojoSelected(dojo.id) },
                                )
                            }

                            if (content.hasMore) {
                                item {
                                    OutlinedButton(
                                        onClick = { viewModel.onEvent(DojoDirectoryEvent.LoadMore) },
                                        enabled = !state.isLoadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(if (state.isLoadingMore) "Loading more..." else "Load more dojos")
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
