package com.koms.app.feature.grandmaster.cms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.CmsRevisionItemDto
import com.koms.app.core.network.CmsSectionInputRequestDto
import com.koms.app.core.network.GmMediaItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.PublishCmsPageRequestDto
import com.koms.app.core.network.RegisterGmMediaRequestDto
import com.koms.app.core.network.SaveCmsDraftRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

data class EditableCmsSection(
    val sectionKey: String,
    val sectionType: String,
    val title: String,
    val body: String,
    val isVisible: Boolean,
)

data class GmCmsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val pageKeys: List<String> = listOf("home", "about", "contact", "footer", "navigation", "dojo_directory", "events", "tournaments", "gallery"),
    val selectedPageKey: String = "home",
    val title: String = "",
    val subtitle: String = "",
    val motto: String = "",
    val status: String = "DRAFT",
    val version: Int = 0,
    val sections: List<EditableCmsSection> = emptyList(),
    val revisions: List<CmsRevisionItemDto> = emptyList(),
    val mediaItems: List<GmMediaItemDto> = emptyList(),
    val message: String? = null,
    val error: String? = null,
    val showPreview: Boolean = false,
)

@HiltViewModel
class GrandMasterCmsViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmCmsUiState())
    val uiState: StateFlow<GmCmsUiState> = _uiState.asStateFlow()

    init {
        loadPage("home")
        loadMedia()
    }

    fun selectPage(key: String) = loadPage(key)

    fun loadPage(pageKey: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, selectedPageKey = pageKey, error = null, message = null) }
            try {
                val page = apiService.getGmCmsPage(pageKey)
                val revs = runCatching { apiService.getGmCmsRevisions(pageKey).items }.getOrDefault(emptyList())
                val mottoVal = (page.draftConfig["motto"] as? JsonPrimitive)?.content.orEmpty()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        title = page.title,
                        subtitle = page.subtitle.orEmpty(),
                        motto = mottoVal,
                        status = page.status,
                        version = page.version,
                        sections = page.sections.sortedBy { s -> s.sortOrder }.map { s ->
                            EditableCmsSection(
                                sectionKey = s.sectionKey,
                                sectionType = s.sectionType,
                                title = s.title.orEmpty(),
                                body = (s.config["body"] as? JsonPrimitive)?.content.orEmpty(),
                                isVisible = s.isVisible,
                            )
                        },
                        revisions = revs,
                    )
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun loadMedia() {
        viewModelScope.launch {
            runCatching { apiService.getGmMedia().items }
                .onSuccess { list -> _uiState.update { it.copy(mediaItems = list) } }
        }
    }

    fun updateField(fn: (GmCmsUiState) -> GmCmsUiState) = _uiState.update { fn(it).copy(message = null, error = null) }

    fun addSection(type: String) {
        _uiState.update {
            val nextIdx = it.sections.size + 1
            it.copy(
                sections = it.sections + EditableCmsSection(
                    sectionKey = "${type.lowercase()}_$nextIdx",
                    sectionType = type,
                    title = type.replace('_', ' '),
                    body = "",
                    isVisible = true,
                ),
            )
        }
    }

    fun moveSection(index: Int, delta: Int) {
        _uiState.update {
            val target = index + delta
            if (target !in it.sections.indices) return@update it
            val list = it.sections.toMutableList()
            val item = list.removeAt(index)
            list.add(target, item)
            it.copy(sections = list)
        }
    }

    fun toggleSectionVisible(index: Int) {
        _uiState.update {
            val list = it.sections.toMutableList()
            val item = list[index]
            list[index] = item.copy(isVisible = !item.isVisible)
            it.copy(sections = list)
        }
    }

    fun saveDraft() {
        val s = _uiState.value
        if (s.title.isBlank()) {
            _uiState.update { it.copy(error = "Page title is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                apiService.saveGmCmsDraft(
                    pageKey = s.selectedPageKey,
                    request = SaveCmsDraftRequestDto(
                        title = s.title.trim(),
                        subtitle = s.subtitle.trim().ifBlank { null },
                        draftConfig = buildMap {
                            if (s.motto.isNotBlank()) put("motto", s.motto.trim())
                        },
                        sections = s.sections.mapIndexed { idx, sec ->
                            CmsSectionInputRequestDto(
                                sectionKey = sec.sectionKey,
                                sectionType = sec.sectionType,
                                title = sec.title.ifBlank { null },
                                sortOrder = idx,
                                isVisible = sec.isVisible,
                                config = mapOf("body" to sec.body),
                            )
                        },
                    ),
                )
                _uiState.update { it.copy(isBusy = false, message = "Draft saved (live Public Portal unchanged).") }
                loadPage(s.selectedPageKey)
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun publish() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                val res = apiService.publishGmCmsPage(
                    s.selectedPageKey,
                    PublishCmsPageRequestDto(changeNote = "Published from native KOMS Android CMS"),
                )
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        status = res.status,
                        version = res.version,
                        message = "Published v${res.version} to live Public Portal.",
                    )
                }
                loadPage(s.selectedPageKey)
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun restoreRevision(revisionId: String) {
        val key = _uiState.value.selectedPageKey
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                apiService.restoreGmCmsRevision(key, revisionId)
                _uiState.update { it.copy(isBusy = false, message = "Revision restored into draft. Review and publish.") }
                loadPage(key)
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun registerMedia(bucket: String, path: String, mime: String) {
        viewModelScope.launch {
            try {
                apiService.registerGmMedia(RegisterGmMediaRequestDto(bucket, path, mime, 0, "PUBLIC"))
                _uiState.update { it.copy(message = "Media asset registered.") }
                loadMedia()
            } catch (t: Throwable) {
                _uiState.update { it.copy(error = errorParser.parse(t).message) }
            }
        }
    }

    fun togglePreview(show: Boolean) = _uiState.update { it.copy(showPreview = show) }
}

@Composable
fun GrandMasterCmsScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterCmsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var showAddMedia by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            Column {
                GmBlackTopBar(
                    title = "Public Portal CMS",
                    subtitle = "Native Structured Content Builder (No WebView)",
                    onNavigateBack = onNavigateBack,
                )
                TabRow(selectedTabIndex = tab, containerColor = Color.White, contentColor = KomsObsidian) {
                    listOf("Editor", "Revisions", "Media").forEachIndexed { i, label ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium) })
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(KomsLightCanvas)
                .padding(innerPadding),
        ) {
            // Page picker pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.pageKeys.forEach { key ->
                    FilterChip(
                        selected = state.selectedPageKey == key,
                        onClick = { viewModel.selectPage(key) },
                        label = { Text(key.replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                    )
                }
            }

            if (state.message != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text(state.message!!, color = KomsSuccess, modifier = Modifier.padding(10.dp))
                }
            }
            if (state.error != null) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Text(state.error!!, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading CMS page...")
                tab == 0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text("Page Settings (v${state.version})", fontWeight = FontWeight.Bold, color = KomsObsidian)
                                        GmStatusBadge(state.status, positive = state.status == "PUBLISHED", neutral = state.status != "PUBLISHED")
                                    }
                                    OutlinedTextField(state.title, { v -> viewModel.updateField { it.copy(title = v) } }, label = { Text("Headline / Title *") }, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(state.subtitle, { v -> viewModel.updateField { it.copy(subtitle = v) } }, label = { Text("Subtitle") }, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(state.motto, { v -> viewModel.updateField { it.copy(motto = v) } }, label = { Text("Motto") }, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }

                        item {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("HERO", "TEXT", "IMAGE_TEXT", "HIGHLIGHTS", "CONTACT_INFO", "CTA").forEach { type ->
                                    OutlinedButton(onClick = { viewModel.addSection(type) }) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Text(" $type", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        itemsIndexed(state.sections, key = { idx, s -> "${s.sectionKey}_$idx" }) { idx, sec ->
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text("${idx + 1}. ${sec.sectionType}", fontWeight = FontWeight.Bold, color = KomsWarmGold)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { viewModel.moveSection(idx, -1) }) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up") }
                                            IconButton(onClick = { viewModel.moveSection(idx, 1) }) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move down") }
                                            Switch(checked = sec.isVisible, onCheckedChange = { viewModel.toggleSectionVisible(idx) })
                                        }
                                    }
                                    OutlinedTextField(sec.title, { v -> viewModel.updateField { st -> st.copy(sections = st.sections.toMutableList().apply { set(idx, sec.copy(title = v)) }) } }, label = { Text("Section Title") }, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(sec.body, { v -> viewModel.updateField { st -> st.copy(sections = st.sections.toMutableList().apply { set(idx, sec.copy(body = v)) }) } }, label = { Text("Structured Text Content") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { viewModel.togglePreview(true) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Visibility, contentDescription = null)
                                        Text(" Preview")
                                    }
                                    OutlinedButton(onClick = viewModel::saveDraft, enabled = !state.isBusy, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Save, contentDescription = null)
                                        Text(" Save Draft")
                                    }
                                }
                                KomsPrimaryButton(
                                    text = if (state.isBusy) "Publishing..." else "Publish Live to Public Portal",
                                    enabled = !state.isBusy,
                                    onClick = viewModel::publish,
                                )
                            }
                        }
                    }
                }
                tab == 1 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(state.revisions) { _, rev ->
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Version ${rev.version}", fontWeight = FontWeight.Bold, color = KomsObsidian)
                                        Text(rev.changeNote ?: "Published snapshot", style = MaterialTheme.typography.bodySmall)
                                        Text(KomsDateFormatter.formatIsoTimestamp(rev.createdAt), style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                                    }
                                    TextButton(onClick = { viewModel.restoreRevision(rev.id) }) {
                                        Icon(Icons.Default.Restore, contentDescription = null)
                                        Text(" Restore")
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            KomsPrimaryButton("Register Media Asset", onClick = { showAddMedia = true })
                        }
                        itemsIndexed(state.mediaItems) { _, item ->
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(item.objectPath, fontWeight = FontWeight.SemiBold, color = KomsObsidian)
                                    Text("${item.bucketName} • ${item.mimeType} • ${item.visibility}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showPreview) {
        AlertDialog(
            onDismissRequest = { viewModel.togglePreview(false) },
            title = { Text("Native Compose Preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = KomsObsidian, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(state.title.ifBlank { "Untitled" }, color = Color.White, fontWeight = FontWeight.Bold)
                            if (state.subtitle.isNotBlank()) Text(state.subtitle, color = KomsWarmGold, style = MaterialTheme.typography.bodySmall)
                            if (state.motto.isNotBlank()) Text(state.motto, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    state.sections.filter { it.isVisible }.forEach { s ->
                        Surface(shape = RoundedCornerShape(10.dp), color = KomsLightCanvas, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(10.dp)) {
                                Text(s.title.ifBlank { s.sectionType }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                if (s.body.isNotBlank()) Text(s.body, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.togglePreview(false) }) { Text("Close Preview") }
            },
        )
    }

    if (showAddMedia) {
        var bucket by remember { mutableStateOf("koms-media") }
        var path by remember { mutableStateOf("") }
        var mime by remember { mutableStateOf("image/jpeg") }
        AlertDialog(
            onDismissRequest = { showAddMedia = false },
            title = { Text("Register Media Asset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(bucket, { bucket = it }, label = { Text("Bucket") })
                    OutlinedTextField(path, { path = it }, label = { Text("Object Path / URL") })
                    OutlinedTextField(mime, { mime = it }, label = { Text("MIME Type") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (path.isNotBlank()) viewModel.registerMedia(bucket, path, mime)
                    showAddMedia = false
                }) { Text("Register") }
            },
            dismissButton = { TextButton(onClick = { showAddMedia = false }) { Text("Cancel") } },
        )
    }
}
