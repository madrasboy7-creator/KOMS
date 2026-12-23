package com.koms.app.feature.grandmaster.cms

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Unpublished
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.CmsPageSummaryDto
import com.koms.app.core.network.CmsRevisionItemDto
import com.koms.app.core.network.CmsSectionInputRequestDto
import com.koms.app.core.network.GmCmsSummaryDto
import com.koms.app.core.network.GmMediaItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.PublishCmsPageRequestDto
import com.koms.app.core.network.ReplaceMediaRequestDto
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
import com.koms.app.ui.theme.KomsObsidianCard
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

data class EditableCmsSection(
    val sectionKey: String,
    val sectionType: String,
    val title: String,
    val body: String,
    val imageUrl: String = "",
    val layout: String = "TEXT_ONLY",
    val isVisible: Boolean = true,
)

data class GmCmsUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val pageKeys: List<String> = listOf("home", "about", "contact", "footer", "navigation", "dojo_directory", "events", "tournaments", "gallery"),
    val selectedPageKey: String = "home",
    val summary: GmCmsSummaryDto = GmCmsSummaryDto(),
    val pageSummaries: List<CmsPageSummaryDto> = emptyList(),
    val title: String = "",
    val subtitle: String = "",
    val motto: String = "",
    val fields: Map<String, String> = emptyMap(),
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
    val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmCmsUiState())
    val uiState: StateFlow<GmCmsUiState> = _uiState.asStateFlow()

    init {
        loadSummaryAndList()
        loadPage("home")
        loadMedia()
    }

    fun loadSummaryAndList() {
        viewModelScope.launch {
            runCatching { apiService.getGmCmsSummary() }
                .onSuccess { sum -> _uiState.update { it.copy(summary = sum) } }
            runCatching { apiService.getGmCmsPages().items }
                .onSuccess { list -> _uiState.update { it.copy(pageSummaries = list) } }
        }
    }

    fun selectPage(key: String) = loadPage(key)

    fun loadPage(pageKey: String, clearMessages: Boolean = true) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    selectedPageKey = pageKey,
                    error = if (clearMessages) null else it.error,
                    message = if (clearMessages) null else it.message,
                )
            }
            try {
                val page = apiService.getGmCmsPage(pageKey)
                val revs = runCatching { apiService.getGmCmsRevisions(pageKey).items }.getOrDefault(emptyList())
                val cfgMap = page.draftConfig.mapValues { (_, v) ->
                    (v as? JsonPrimitive)?.content.orEmpty()
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        title = page.title,
                        subtitle = page.subtitle.orEmpty(),
                        motto = cfgMap["motto"].orEmpty(),
                        fields = cfgMap,
                        status = page.status,
                        version = page.version,
                        sections = page.sections.sortedBy { s -> s.sortOrder }.map { s ->
                            EditableCmsSection(
                                sectionKey = s.sectionKey,
                                sectionType = s.sectionType,
                                title = s.title.orEmpty(),
                                body = (s.config["body"] as? JsonPrimitive)?.content.orEmpty(),
                                imageUrl = (s.config["imageUrl"] as? JsonPrimitive)?.content.orEmpty(),
                                layout = (s.config["layout"] as? JsonPrimitive)?.content ?: "TEXT_ONLY",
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

    fun setConfigField(key: String, value: String) {
        _uiState.update { st ->
            val next = st.fields.toMutableMap()
            next[key] = value
            st.copy(fields = next, message = null, error = null)
        }
    }

    fun addSection(type: String) {
        _uiState.update {
            val nextIdx = it.sections.size + 1
            it.copy(
                sections = it.sections + EditableCmsSection(
                    sectionKey = "${type.lowercase()}_$nextIdx",
                    sectionType = type,
                    title = type.replace('_', ' '),
                    body = "",
                    layout = if (type == "ABOUT_BLOCK" || type == "IMAGE_TEXT") "IMAGE_LEFT" else "TEXT_ONLY",
                    isVisible = true,
                ),
            )
        }
    }

    fun deleteSection(index: Int) {
        _uiState.update {
            val list = it.sections.toMutableList()
            if (index in list.indices) list.removeAt(index)
            it.copy(sections = list)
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
            _uiState.update { it.copy(error = "Page headline / title is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                val draftJson = buildMap<String, JsonElement> {
                    s.fields.forEach { (k, v) -> if (v.isNotBlank()) put(k, JsonPrimitive(v.trim())) }
                    if (s.motto.isNotBlank()) put("motto", JsonPrimitive(s.motto.trim()))
                }
                apiService.saveGmCmsDraft(
                    pageKey = s.selectedPageKey,
                    request = SaveCmsDraftRequestDto(
                        title = s.title.trim(),
                        subtitle = s.subtitle.trim().ifBlank { null },
                        draftConfig = draftJson,
                        sections = s.sections.mapIndexed { idx, sec ->
                            CmsSectionInputRequestDto(
                                sectionKey = sec.sectionKey,
                                sectionType = sec.sectionType,
                                title = sec.title.ifBlank { null },
                                sortOrder = idx,
                                isVisible = sec.isVisible,
                                config = buildMap {
                                    put("body", JsonPrimitive(sec.body))
                                    if (sec.imageUrl.isNotBlank()) put("imageUrl", JsonPrimitive(sec.imageUrl.trim()))
                                    put("layout", JsonPrimitive(sec.layout))
                                },
                            )
                        },
                    ),
                )
                _uiState.update { it.copy(isBusy = false, message = "Draft saved (live Public Portal unchanged).") }
                loadSummaryAndList()
                loadPage(s.selectedPageKey, clearMessages = false)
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
                    PublishCmsPageRequestDto(changeNote = "Published from KOMS Management CMS"),
                )
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        status = res.status,
                        version = res.version,
                        message = "Published v${res.version} live to KOMS Community.",
                    )
                }
                loadSummaryAndList()
                loadPage(s.selectedPageKey, clearMessages = false)
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun unpublish() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                val res = apiService.unpublishGmCmsPage(s.selectedPageKey)
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        status = res.status,
                        message = "\"${s.selectedPageKey}\" unpublished; no longer visible to public visitors.",
                    )
                }
                loadSummaryAndList()
                loadPage(s.selectedPageKey, clearMessages = false)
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
                loadPage(key, clearMessages = false)
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun deleteMedia(mediaId: String) {
        viewModelScope.launch {
            runCatching { apiService.deleteGmMedia(mediaId) }
                .onSuccess {
                    _uiState.update { it.copy(message = "Media asset deleted.") }
                    loadMedia()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }

    fun replaceMedia(mediaId: String, objectPath: String, mime: String, bytesSize: Int) {
        viewModelScope.launch {
            runCatching { apiService.replaceGmMedia(mediaId, ReplaceMediaRequestDto(objectPath, mime, bytesSize)) }
                .onSuccess {
                    _uiState.update { it.copy(message = "Media asset replaced.") }
                    loadMedia()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }

    fun togglePreview(show: Boolean) = _uiState.update { it.copy(showPreview = show) }
}

private data class SummaryRowSpec(val title: String, val actions: String, val onClick: () -> Unit)

@Composable
fun GrandMasterCmsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToCategoriesStyles: () -> Unit = {},
    onNavigateToPublicDojos: () -> Unit = {},
    onNavigateToAnnouncements: () -> Unit = {},
    onNavigateToEvents: () -> Unit = {},
    viewModel: GrandMasterCmsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var mediaPickerTarget by remember { mutableStateOf<String?>(null) }
    var replacingMediaId by remember { mutableStateOf<String?>(null) }

    val uploadMediaLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val targetReplaceId = replacingMediaId
                replacingMediaId = null
                readAndValidatePickedImage(context, uri)
                    .onSuccess { payload ->
                        if (targetReplaceId != null) {
                            uploadImageToSupabaseMedia(viewModel.apiService, "organisation-assets", "cms", payload)
                                .onSuccess { newUrl ->
                                    viewModel.replaceMedia(targetReplaceId, newUrl, payload.mimeType, payload.bytes.size)
                                }
                                .onFailure { e -> viewModel.updateField { it.copy(error = e.message) } }
                        } else {
                            uploadImageToSupabaseMedia(viewModel.apiService, "organisation-assets", "cms", payload)
                                .onSuccess {
                                    viewModel.updateField { st -> st.copy(message = "Uploaded image to Media Library.") }
                                    viewModel.loadMedia()
                                }
                                .onFailure { e -> viewModel.updateField { st -> st.copy(error = e.message) } }
                        }
                    }
                    .onFailure { e -> viewModel.updateField { st -> st.copy(error = e.message) } }
            }
        }
    }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            Column {
                GmBlackTopBar(
                    title = "Public UI Management",
                    subtitle = "Control KOMS Community Live Content",
                    onNavigateBack = onNavigateBack,
                )
                PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.White, contentColor = KomsObsidian) {
                    listOf("Summary", "Editor", "Revisions", "Media").forEachIndexed { i, label ->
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
            state.message?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(it, color = KomsSuccess, modifier = Modifier.padding(10.dp))
                }
            }
            state.error?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(it, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                }
            }

            when (tab) {
                0 -> {
                    val rows = listOf(
                        SummaryRowSpec("Home Page", "Edit / Preview / Publish") { viewModel.selectPage("home"); tab = 1 },
                        SummaryRowSpec("About KOMS", "Edit / Preview / Publish") { viewModel.selectPage("about"); tab = 1 },
                        SummaryRowSpec("Categories", "Add / Edit / Delete") { onNavigateToCategoriesStyles() },
                        SummaryRowSpec("Styles", "Add / Edit / Delete") { onNavigateToCategoriesStyles() },
                        SummaryRowSpec("Dojo Information", "Manage / Publish") { onNavigateToPublicDojos() },
                        SummaryRowSpec("Announcements", "Create / Edit / Delete") { onNavigateToAnnouncements() },
                        SummaryRowSpec("Events", "Create / Edit / Delete") { onNavigateToEvents() },
                        SummaryRowSpec("Contact Details", "Edit / Publish") { viewModel.selectPage("contact"); tab = 1 },
                        SummaryRowSpec("Footer", "Edit / Publish") { viewModel.selectPage("footer"); tab = 1 },
                        SummaryRowSpec("Media Library", "Upload / Replace / Delete") { tab = 3 },
                    )
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = KomsObsidian), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("PUBLIC UI OVERVIEW", style = MaterialTheme.typography.labelSmall, color = KomsWarmGold, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Published Sections: ${state.summary.publishedSections}  •  Draft Sections: ${state.summary.draftSections}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "Active Announcements: ${state.summary.activeAnnouncements}  •  Upcoming Events: ${state.summary.upcomingEvents}",
                                        color = Color(0xFFCBD5E1),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        "Last Published By: ${state.summary.lastPublishedBy ?: "—"}  •  Updated: ${state.summary.lastUpdated?.let { KomsDateFormatter.formatIsoTimestamp(it) } ?: "—"}",
                                        color = Color(0xFF9AA5B4),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                        itemsIndexed(rows) { _, row ->
                            Card(
                                onClick = row.onClick,
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, GmSoftCardBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.padding(14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(row.title, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                        Text(row.actions, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                    }
                                    Text("Open →", color = KomsAccentCrimson, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
                1 -> {
                    Column(Modifier.fillMaxSize()) {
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
                        if (state.isLoading) {
                            KomsLoadingState("Loading CMS page...")
                        } else {
                            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                item {
                                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                                Text("${state.selectedPageKey.uppercase()} (v${state.version})", fontWeight = FontWeight.Bold, color = KomsObsidian)
                                                GmStatusBadge(state.status, positive = state.status == "PUBLISHED", neutral = state.status != "PUBLISHED")
                                            }
                                            OutlinedTextField(state.title, { v -> viewModel.updateField { it.copy(title = v) } }, label = { Text("Main Heading / Page Title *") }, modifier = Modifier.fillMaxWidth())
                                            OutlinedTextField(state.subtitle, { v -> viewModel.updateField { it.copy(subtitle = v) } }, label = { Text("Subtitle") }, modifier = Modifier.fillMaxWidth())

                                            when (state.selectedPageKey) {
                                                "home" -> {
                                                    OutlinedTextField(state.motto, { v -> viewModel.updateField { it.copy(motto = v) } }, label = { Text("Motto") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["heroDescription"].orEmpty(), { viewModel.setConfigField("heroDescription", it) }, label = { Text("Hero Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["heroImageUrl"].orEmpty(), { viewModel.setConfigField("heroImageUrl", it) }, label = { Text("Hero Background Image URL") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedButton(onClick = { mediaPickerTarget = "cfg:heroImageUrl" }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Hero Image") }
                                                    OutlinedTextField(state.fields["logoUrl"].orEmpty(), { viewModel.setConfigField("logoUrl", it) }, label = { Text("Branding Logo URL") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedButton(onClick = { mediaPickerTarget = "cfg:logoUrl" }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Logo") }
                                                    OutlinedTextField(state.fields["primaryButtonText"].orEmpty(), { viewModel.setConfigField("primaryButtonText", it) }, label = { Text("Primary Button Text") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["primaryButtonDest"].orEmpty(), { viewModel.setConfigField("primaryButtonDest", it) }, label = { Text("Primary Button Destination (e.g. DojoDirectory)") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["secondaryButtonText"].orEmpty(), { viewModel.setConfigField("secondaryButtonText", it) }, label = { Text("Secondary Button Text") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["secondaryButtonDest"].orEmpty(), { viewModel.setConfigField("secondaryButtonDest", it) }, label = { Text("Secondary Button Destination (e.g. StudentRegistration)") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["promoBanner"].orEmpty(), { viewModel.setConfigField("promoBanner", it) }, label = { Text("Promotional Banner Text") }, modifier = Modifier.fillMaxWidth())
                                                }
                                                "about" -> {
                                                    OutlinedTextField(state.fields["organizationName"].orEmpty(), { viewModel.setConfigField("organizationName", it) }, label = { Text("Organization Name") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["introduction"].orEmpty(), { viewModel.setConfigField("introduction", it) }, label = { Text("Introduction") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["description"].orEmpty(), { viewModel.setConfigField("description", it) }, label = { Text("Organization Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["mission"].orEmpty(), { viewModel.setConfigField("mission", it) }, label = { Text("Mission") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["vision"].orEmpty(), { viewModel.setConfigField("vision", it) }, label = { Text("Vision") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["history"].orEmpty(), { viewModel.setConfigField("history", it) }, label = { Text("History") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["objectives"].orEmpty(), { viewModel.setConfigField("objectives", it) }, label = { Text("Objectives") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["coreValues"].orEmpty(), { viewModel.setConfigField("coreValues", it) }, label = { Text("Core Values") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["bannerUrl"].orEmpty(), { viewModel.setConfigField("bannerUrl", it) }, label = { Text("About Banner Image URL") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedButton(onClick = { mediaPickerTarget = "cfg:bannerUrl" }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload About Image") }
                                                }
                                                "contact" -> {
                                                    OutlinedTextField(state.fields["officialEmail"].orEmpty(), { viewModel.setConfigField("officialEmail", it) }, label = { Text("Official Email") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["officialPhone"].orEmpty(), { viewModel.setConfigField("officialPhone", it) }, label = { Text("Official Phone Number") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["officeAddress"].orEmpty(), { viewModel.setConfigField("officeAddress", it) }, label = { Text("Office Address") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["websiteUrl"].orEmpty(), { viewModel.setConfigField("websiteUrl", it) }, label = { Text("Website URL") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["socialLinks"].orEmpty(), { viewModel.setConfigField("socialLinks", it) }, label = { Text("Social Media Links") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["supportInfo"].orEmpty(), { viewModel.setConfigField("supportInfo", it) }, label = { Text("Support Hours & Help Info") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["faqs"].orEmpty(), { viewModel.setConfigField("faqs", it) }, label = { Text("FAQs (Q: ... / A: ...)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                                                }
                                                "footer" -> {
                                                    OutlinedTextField(state.fields["copyrightText"].orEmpty(), { viewModel.setConfigField("copyrightText", it) }, label = { Text("Copyright Text") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["organizationInfo"].orEmpty(), { viewModel.setConfigField("organizationInfo", it) }, label = { Text("Organization Footer Info") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["usefulLinks"].orEmpty(), { viewModel.setConfigField("usefulLinks", it) }, label = { Text("Useful Links (Label | Route)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["contactDetails"].orEmpty(), { viewModel.setConfigField("contactDetails", it) }, label = { Text("Footer Contact Details") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["socialLinks"].orEmpty(), { viewModel.setConfigField("socialLinks", it) }, label = { Text("Social Media Links") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedTextField(state.fields["footerLogoUrl"].orEmpty(), { viewModel.setConfigField("footerLogoUrl", it) }, label = { Text("Footer Logo URL") }, modifier = Modifier.fillMaxWidth())
                                                    OutlinedButton(onClick = { mediaPickerTarget = "cfg:footerLogoUrl" }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Footer Logo") }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("HERO", "ABOUT_BLOCK", "PROMO_BANNER", "TEXT", "IMAGE_TEXT", "HIGHLIGHTS", "FAQ_LIST", "CONTACT_INFO", "CTA").forEach { type ->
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
                                                Text("${idx + 1}. ${sec.sectionType}", fontWeight = FontWeight.Bold, color = KomsWarmGold, modifier = Modifier.weight(1f))
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(onClick = { viewModel.moveSection(idx, -1) }) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up") }
                                                    IconButton(onClick = { viewModel.moveSection(idx, 1) }) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move down") }
                                                    IconButton(onClick = { viewModel.deleteSection(idx) }) { Icon(Icons.Default.Delete, contentDescription = "Delete section", tint = KomsAccentCrimson) }
                                                    Switch(checked = sec.isVisible, onCheckedChange = { viewModel.toggleSectionVisible(idx) })
                                                }
                                            }
                                            OutlinedTextField(sec.title, { v -> viewModel.updateField { st -> st.copy(sections = st.sections.toMutableList().apply { set(idx, sec.copy(title = v)) }) } }, label = { Text("Section Title") }, modifier = Modifier.fillMaxWidth())
                                            OutlinedTextField(sec.body, { v -> viewModel.updateField { st -> st.copy(sections = st.sections.toMutableList().apply { set(idx, sec.copy(body = v)) }) } }, label = { Text("Structured Content") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                                            if (sec.sectionType in listOf("ABOUT_BLOCK", "IMAGE_TEXT", "HERO", "PROMO_BANNER")) {
                                                OutlinedTextField(sec.imageUrl, { v -> viewModel.updateField { st -> st.copy(sections = st.sections.toMutableList().apply { set(idx, sec.copy(imageUrl = v)) }) } }, label = { Text("Section Image URL") }, modifier = Modifier.fillMaxWidth())
                                                OutlinedButton(onClick = { mediaPickerTarget = "sec:$idx" }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Section Image") }
                                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    listOf("IMAGE_LEFT", "IMAGE_RIGHT", "TOP_BANNER", "TEXT_ONLY").forEach { lay ->
                                                        FilterChip(
                                                            selected = sec.layout == lay,
                                                            onClick = { viewModel.updateField { st -> st.copy(sections = st.sections.toMutableList().apply { set(idx, sec.copy(layout = lay)) }) } },
                                                            label = { Text(lay.replace('_', ' '), style = MaterialTheme.typography.labelSmall) },
                                                        )
                                                    }
                                                }
                                            }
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
                                            text = if (state.isBusy) "Publishing..." else "Publish Live to KOMS Community",
                                            enabled = !state.isBusy,
                                            onClick = viewModel::publish,
                                        )
                                        if (state.status == "PUBLISHED") {
                                            OutlinedButton(
                                                onClick = viewModel::unpublish,
                                                enabled = !state.isBusy,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Icon(Icons.Default.Unpublished, contentDescription = null, tint = KomsAccentCrimson)
                                                Text(" Unpublish Page", color = KomsAccentCrimson)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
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
                            KomsPrimaryButton("Upload Image / Banner / Logo (≤5 MB)", onClick = {
                                replacingMediaId = null
                                uploadMediaLauncher.launch("image/*")
                            })
                        }
                        itemsIndexed(state.mediaItems) { _, item ->
                            val previewUrl = item.publicUrl ?: item.objectPath
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    GmRemoteImagePreview(previewUrl, item.objectPath, Modifier.size(56.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.objectPath.substringAfterLast('/'), fontWeight = FontWeight.SemiBold, color = KomsObsidian)
                                        Text("${item.bucketName} • ${item.mimeType} • ${item.visibility}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                    }
                                    IconButton(onClick = {
                                        replacingMediaId = item.id
                                        uploadMediaLauncher.launch("image/*")
                                    }) {
                                        Icon(Icons.Default.SwapHoriz, contentDescription = "Replace")
                                    }
                                    IconButton(onClick = { viewModel.deleteMedia(item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = KomsAccentCrimson)
                                    }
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
            title = { Text("KOMS Community Live Preview") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(color = KomsObsidian, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.fields["heroImageUrl"]?.takeIf { it.isNotBlank() }?.let { url ->
                                GmRemoteImagePreview(url, "Hero Banner", Modifier.fillMaxWidth().height(110.dp))
                            }
                            Text(state.title.ifBlank { "Untitled" }, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (state.subtitle.isNotBlank()) Text(state.subtitle, color = KomsWarmGold, style = MaterialTheme.typography.bodySmall)
                            if (state.motto.isNotBlank()) Text(state.motto, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelSmall)
                            state.fields["heroDescription"]?.takeIf { it.isNotBlank() }?.let {
                                Text(it, color = Color(0xFFE2E8F0), style = MaterialTheme.typography.bodySmall)
                            }
                            state.fields["promoBanner"]?.takeIf { it.isNotBlank() }?.let {
                                Surface(color = KomsAccentCrimson, shape = RoundedCornerShape(8.dp)) {
                                    Text(it, color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                                }
                            }
                        }
                    }
                    state.sections.filter { it.isVisible }.forEach { s ->
                        Surface(shape = RoundedCornerShape(12.dp), color = KomsObsidianCard, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (s.imageUrl.isNotBlank()) {
                                    GmRemoteImagePreview(s.imageUrl, s.title, Modifier.fillMaxWidth().height(90.dp))
                                }
                                Text(s.title.ifBlank { s.sectionType }, color = KomsWarmGold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                if (s.body.isNotBlank()) Text(s.body, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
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

    mediaPickerTarget?.let { target ->
        GmMediaPickerDialog(
            mediaItems = state.mediaItems,
            onDismiss = { mediaPickerTarget = null },
            onSelectUrl = { url ->
                if (target.startsWith("cfg:")) {
                    viewModel.setConfigField(target.removePrefix("cfg:"), url)
                } else if (target.startsWith("sec:")) {
                    val idx = target.removePrefix("sec:").toIntOrNull()
                    if (idx != null) {
                        viewModel.updateField { st ->
                            val list = st.sections.toMutableList()
                            if (idx in list.indices) list[idx] = list[idx].copy(imageUrl = url)
                            st.copy(sections = list)
                        }
                    }
                }
                mediaPickerTarget = null
            },
            onUploadUri = { uri ->
                readAndValidatePickedImage(context, uri).mapCatching { payload ->
                    val uploaded = uploadImageToSupabaseMedia(viewModel.apiService, "organisation-assets", "cms", payload).getOrThrow()
                    viewModel.loadMedia()
                    uploaded
                }
            },
            onDeleteMedia = { id -> viewModel.deleteMedia(id) },
        )
    }
}
