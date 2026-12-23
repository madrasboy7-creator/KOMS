package com.koms.app.feature.publicportal

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.common.AsyncResource
import com.koms.app.core.network.ApiException
import com.koms.app.domain.model.PublicGalleryItem
import com.koms.app.domain.repository.PublicPortalRepository
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PublicBottomTab
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsObsidianBorder
import com.koms.app.ui.theme.KomsObsidianCard
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import javax.inject.Inject

private val MutedText = Color(0xFF9AA5B4)

@HiltViewModel
class PublicGalleryViewModel @Inject constructor(
    private val repository: PublicPortalRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow<AsyncResource<List<PublicGalleryItem>>>(AsyncResource.Loading)
    val uiState: StateFlow<AsyncResource<List<PublicGalleryItem>>> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = AsyncResource.Loading
            repository.loadGallery(page = 1, limit = 40)
                .onSuccess { res ->
                    _uiState.value = AsyncResource.Success(res.data.items)
                }
                .onFailure { err ->
                    val msg = (err as? ApiException)?.apiError?.message
                        ?: err.message
                        ?: "Unable to load gallery"
                    _uiState.value = AsyncResource.Error(msg, err)
                }
        }
    }
}

@Composable
fun PublicGalleryScreen(
    onTabSelected: (PublicBottomTab) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: PublicGalleryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = KomsObsidian,
        topBar = {
            KomsTopBar(
                title = "Gallery",
                subtitle = "Published Dojo & Organisation Media",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh gallery",
                            tint = Color.White,
                        )
                    }
                },
            )
        },
        bottomBar = {
            KomsBottomNavigation(
                selectedTab = PublicBottomTab.GALLERY,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (val res = state) {
                is AsyncResource.Idle, is AsyncResource.Loading -> KomsLoadingState(message = "Loading gallery...")
                is AsyncResource.Error -> KomsErrorState(
                    message = res.message,
                    onRetry = { viewModel.refresh() },
                )
                is AsyncResource.Success -> {
                    val items = res.data
                    if (items.isEmpty()) {
                        KomsEmptyState(
                            icon = Icons.Default.PhotoLibrary,
                            title = "No public photos yet",
                            message = "Photos published by the Grand Master will appear here.",
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(items, key = { it.id }) { item ->
                                GalleryPhotoCard(item = item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryPhotoCard(item: PublicGalleryItem) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = item.imageUrl) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                URL(item.imageUrl).openStream().use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
        border = BorderStroke(1.dp, KomsObsidianBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(KomsObsidian),
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                item.dojoName?.takeIf { it.isNotBlank() }?.let { dojoName ->
                    Text(
                        text = dojoName,
                        color = KomsWarmGold,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = item.createdAtIso.take(10),
                    color = MutedText,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
