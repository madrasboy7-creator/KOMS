package com.koms.app.feature.publicportal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.koms.app.core.notifications.KomsContentSyncBus
import com.koms.app.domain.model.PublicCategory
import com.koms.app.domain.model.PublicCmsPage
import com.koms.app.domain.model.PublicCmsSection
import com.koms.app.domain.model.PublicKarateStyle
import com.koms.app.domain.repository.PublicPortalRepository
import com.koms.app.ui.components.KomsRemoteImage
import com.koms.app.ui.theme.KomsObsidianBorder
import com.koms.app.ui.theme.KomsObsidianCard
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

/**
 * Triggers a refresh callback whenever the screen resumes after an initial composition
 * (for example, returning from KOMS Management or reopening an already-mounted screen).
 */
@Composable
fun OnResumeRefreshEffect(onResumeRefresh: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasSeenInitialResume by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (hasSeenInitialResume) {
                    onResumeRefresh()
                } else {
                    hasSeenInitialResume = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/**
 * Fetches published structured CMS pages, categories, and martial arts styles
 * via PublicPortalRepository (with cache expiration & push/resume invalidation).
 * Never renders drafts, HTML, CSS, or JavaScript.
 */
@HiltViewModel
class PublicCmsViewModel @Inject constructor(
    private val repository: PublicPortalRepository,
    private val contentSyncBus: KomsContentSyncBus,
) : ViewModel() {
    private val _homePage = MutableStateFlow<PublicCmsPage?>(null)
    val homePage: StateFlow<PublicCmsPage?> = _homePage.asStateFlow()

    private val _pages = MutableStateFlow<List<PublicCmsPage>>(emptyList())
    val pages: StateFlow<List<PublicCmsPage>> = _pages.asStateFlow()

    private val _categories = MutableStateFlow<List<PublicCategory>>(emptyList())
    val categories: StateFlow<List<PublicCategory>> = _categories.asStateFlow()

    private val _styles = MutableStateFlow<List<PublicKarateStyle>>(emptyList())
    val styles: StateFlow<List<PublicKarateStyle>> = _styles.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    init {
        refresh(force = false)
        viewModelScope.launch {
            contentSyncBus.events.collect { ev ->
                if (ev.contentType in setOf("ALL", "CMS_PAGE", "CATALOG")) {
                    refresh(force = true)
                }
            }
        }
    }

    fun refresh(force: Boolean = false) {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                if (force) {
                    repository.invalidatePublicCaches()
                }
                coroutineScope {
                    val cmsDeferred = async { repository.loadPublishedCms() }
                    val catsDeferred = async { repository.loadCategories() }
                    val stylesDeferred = async { repository.loadStyles() }

                    cmsDeferred.await().onSuccess { res ->
                        _pages.value = res.data
                        _homePage.value = res.data.firstOrNull { it.pageKey.equals("home", ignoreCase = true) }
                    }
                    catsDeferred.await().onSuccess { list ->
                        _categories.value = list
                    }
                    stylesDeferred.await().onSuccess { list ->
                        _styles.value = list
                    }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }
}

@Composable
fun NativeCmsSectionCard(section: PublicCmsSection) {
    val body = section.config["body"].orEmpty()
    val imageUrl = section.config["imageUrl"]?.takeIf { it.isNotBlank() }
    val layout = section.config["layout"]?.uppercase() ?: "TEXT_ONLY"
    if (section.title.isNullOrBlank() && body.isBlank() && imageUrl == null) return

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
        border = BorderStroke(
            1.dp,
            if (section.sectionType == "PROMO_BANNER" || section.sectionType == "CTA") {
                KomsWarmGold.copy(alpha = 0.45f)
            } else {
                KomsObsidianBorder
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        when {
            imageUrl != null && layout == "IMAGE_LEFT" -> {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    KomsRemoteImage(
                        imageUrl = imageUrl,
                        contentDescription = section.title ?: section.sectionKey,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    SectionTextColumn(section.title, section.sectionType, body, Modifier.weight(1f))
                }
            }
            imageUrl != null && layout == "IMAGE_RIGHT" -> {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    SectionTextColumn(section.title, section.sectionType, body, Modifier.weight(1f))
                    KomsRemoteImage(
                        imageUrl = imageUrl,
                        contentDescription = section.title ?: section.sectionKey,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                }
            }
            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (imageUrl != null) {
                        KomsRemoteImage(
                            imageUrl = imageUrl,
                            contentDescription = section.title ?: section.sectionKey,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                        )
                    }
                    SectionTextColumn(
                        title = section.title,
                        sectionType = section.sectionType,
                        body = body,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTextColumn(
    title: String?,
    sectionType: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                color = if (sectionType == "CTA" || sectionType == "PROMO_BANNER") KomsWarmGold else Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (body.isNotBlank()) {
            Text(
                text = body,
                color = Color(0xFFD0D8E5),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun NativeCmsSectionCard(
    title: String?,
    sectionType: String,
    bodyElement: JsonElement?,
) {
    val body = (bodyElement as? JsonPrimitive)?.content.orEmpty()
    NativeCmsSectionCard(
        PublicCmsSection(
            sectionKey = title ?: sectionType,
            sectionType = sectionType,
            title = title,
            config = if (body.isNotBlank()) mapOf("body" to body) else emptyMap(),
        ),
    )
}
