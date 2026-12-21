package com.koms.app.feature.publicportal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.PublicPublishedCmsPageDto
import com.koms.app.ui.theme.KomsObsidianBorder
import com.koms.app.ui.theme.KomsObsidianCard
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

/**
 * Fetches published structured CMS configuration from GET /api/v1/public/cms.
 * Never renders drafts, HTML, CSS, or JavaScript.
 */
@HiltViewModel
class PublicCmsViewModel @Inject constructor(
    private val apiService: KomsApiService,
) : ViewModel() {
    private val _homePage = MutableStateFlow<PublicPublishedCmsPageDto?>(null)
    val homePage: StateFlow<PublicPublishedCmsPageDto?> = _homePage.asStateFlow()

    private val _pages = MutableStateFlow<List<PublicPublishedCmsPageDto>>(emptyList())
    val pages: StateFlow<List<PublicPublishedCmsPageDto>> = _pages.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching { apiService.getPublicPublishedCms() }
                .onSuccess { res ->
                    _pages.value = res.pages
                    _homePage.value = res.pages.firstOrNull { it.pageKey == "home" }
                }
        }
    }
}

@Composable
fun NativeCmsSectionCard(
    title: String?,
    sectionType: String,
    bodyElement: kotlinx.serialization.json.JsonElement?,
) {
    val body = (bodyElement as? JsonPrimitive)?.content.orEmpty()
    if (title.isNullOrBlank() && body.isBlank()) return
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
        border = BorderStroke(1.dp, KomsObsidianBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    color = if (sectionType == "CTA") KomsWarmGold else Color.White,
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
}
