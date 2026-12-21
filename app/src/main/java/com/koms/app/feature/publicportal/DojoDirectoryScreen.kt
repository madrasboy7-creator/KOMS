package com.koms.app.feature.publicportal

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsWarmGold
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
    val context = LocalContext.current

    fun resolveLastKnownLocation() {
        val loc = readBestLastKnownLocation(context)
        if (loc != null) {
            viewModel.onEvent(DojoDirectoryEvent.SetUserLocation(loc.latitude, loc.longitude))
        } else {
            viewModel.onEvent(
                DojoDirectoryEvent.SetLocationNotice(
                    "Unable to read GPS fix right now. Use area or PIN code search below.",
                ),
            )
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            resolveLastKnownLocation()
        } else {
            viewModel.onEvent(
                DojoDirectoryEvent.SetLocationNotice(
                    "Location permission declined. Search by area, city, or PIN code.",
                ),
            )
        }
    }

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
                                Text("Search dojo by name, area, or PIN...", color = Color(0xFF9AA5B4))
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        val fine = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) {
                            resolveLastKnownLocation()
                        } else {
                            locationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Find Near Me", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                DarkFilterPill(
                    label = "A–Z",
                    selected = state.sortMode == "name_asc",
                    isAll = false,
                    onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectSort("name_asc")) },
                )
                if (state.userLat != null && state.userLng != null) {
                    DarkFilterPill(
                        label = "Nearest",
                        selected = state.sortMode == "nearest",
                        isAll = false,
                        onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectSort("nearest")) },
                    )
                }
                DarkFilterPill(
                    label = "Newest",
                    selected = state.sortMode == "newest",
                    isAll = false,
                    onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectSort("newest")) },
                )
            }

            state.locationNotice?.let { notice ->
                Text(
                    text = notice,
                    color = KomsWarmGold,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }

            val cities = (state.resource as? AsyncResource.Success)?.data?.availableCities.orEmpty()
            val areas = (state.resource as? AsyncResource.Success)?.data?.availableAreas.orEmpty()
            if (cities.isNotEmpty() || state.selectedCity != null || areas.isNotEmpty() || state.selectedArea != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DarkFilterPill(
                        label = "All Dojos",
                        selected = state.selectedCity == null && state.selectedArea == null,
                        isAll = true,
                        onClick = {
                            viewModel.onEvent(DojoDirectoryEvent.SelectCity(null))
                            viewModel.onEvent(DojoDirectoryEvent.SelectArea(null))
                        },
                    )
                    cities.forEach { city ->
                        DarkFilterPill(
                            label = city,
                            selected = state.selectedCity == city,
                            isAll = false,
                            onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectCity(city)) },
                        )
                    }
                    areas.forEach { area ->
                        DarkFilterPill(
                            label = area,
                            selected = state.selectedArea == area,
                            isAll = false,
                            onClick = { viewModel.onEvent(DojoDirectoryEvent.SelectArea(area)) },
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

@SuppressLint("MissingPermission")
private fun readBestLastKnownLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = lm.getProviders(true)
    var best: Location? = null
    for (provider in providers) {
        val candidate = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
        if (best == null || candidate.accuracy < best.accuracy) {
            best = candidate
        }
    }
    return best
}
