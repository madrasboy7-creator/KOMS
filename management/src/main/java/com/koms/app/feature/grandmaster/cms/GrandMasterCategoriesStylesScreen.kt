package com.koms.app.feature.grandmaster.cms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.CreateGmCategoryRequestDto
import com.koms.app.core.network.CreateGmStyleRequestDto
import com.koms.app.core.network.GmCategoryDto
import com.koms.app.core.network.GmMediaItemDto
import com.koms.app.core.network.GmStyleDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.UpdateGmCategoryRequestDto
import com.koms.app.core.network.UpdateGmStyleRequestDto
import com.koms.app.core.network.UpdatePublishStatusRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmCategoriesStylesUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val categories: List<GmCategoryDto> = emptyList(),
    val styles: List<GmStyleDto> = emptyList(),
    val mediaItems: List<GmMediaItemDto> = emptyList(),
    val pendingForceDeleteCategoryId: String? = null,
    val pendingForceDeleteStyleId: String? = null,
    val conflictMessage: String? = null,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterCategoriesStylesViewModel @Inject constructor(
    val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmCategoriesStylesUiState())
    val uiState: StateFlow<GmCategoriesStylesUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val cats = apiService.getGmCategories().items
                val styles = apiService.getGmStyles().items
                val media = runCatching { apiService.getGmMedia().items }.getOrDefault(emptyList())
                _uiState.update { it.copy(isLoading = false, categories = cats, styles = styles, mediaItems = media) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun saveCategory(existingId: String?, name: String, desc: String, imageUrl: String, status: String, order: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                if (existingId == null) {
                    apiService.createGmCategory(
                        CreateGmCategoryRequestDto(
                            name = name.trim(),
                            description = desc.trim().ifBlank { null },
                            imageUrl = imageUrl.trim().ifBlank { null },
                            status = status,
                            displayOrder = order,
                        ),
                    )
                } else {
                    apiService.updateGmCategory(
                        existingId,
                        UpdateGmCategoryRequestDto(
                            name = name.trim(),
                            description = desc.trim().ifBlank { null },
                            imageUrl = imageUrl.trim().ifBlank { null },
                            status = status,
                            displayOrder = order,
                        ),
                    )
                }
                _uiState.update { it.copy(isBusy = false, message = "Category saved.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun toggleCategoryPublish(item: GmCategoryDto) {
        val next = if (item.status == "PUBLISHED") "UNPUBLISHED" else "PUBLISHED"
        viewModelScope.launch {
            runCatching { apiService.updateGmCategoryStatus(item.id, UpdatePublishStatusRequestDto(next)) }
                .onSuccess {
                    _uiState.update { it.copy(message = "Category \"${item.name}\" set to $next.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }

    fun deleteCategory(categoryId: String, force: Boolean = false) {
        viewModelScope.launch {
            try {
                apiService.deleteGmCategory(categoryId, force)
                _uiState.update {
                    it.copy(
                        pendingForceDeleteCategoryId = null,
                        conflictMessage = null,
                        message = "Category deleted.",
                    )
                }
                load()
            } catch (t: Throwable) {
                val parsed = errorParser.parse(t)
                if (parsed.statusCode == 409 && !force) {
                    _uiState.update {
                        it.copy(pendingForceDeleteCategoryId = categoryId, conflictMessage = parsed.message)
                    }
                } else {
                    _uiState.update { it.copy(error = parsed.message, pendingForceDeleteCategoryId = null) }
                }
            }
        }
    }

    fun saveStyle(
        existingId: String?,
        name: String,
        categoryId: String?,
        desc: String,
        imageUrl: String,
        featuresCsv: String,
        status: String,
        order: Int,
    ) {
        val features = featuresCsv.split(',').map { it.trim() }.filter { it.isNotBlank() }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                if (existingId == null) {
                    apiService.createGmStyle(
                        CreateGmStyleRequestDto(
                            name = name.trim(),
                            categoryId = categoryId,
                            description = desc.trim().ifBlank { null },
                            imageUrl = imageUrl.trim().ifBlank { null },
                            features = features,
                            status = status,
                            displayOrder = order,
                        ),
                    )
                } else {
                    apiService.updateGmStyle(
                        existingId,
                        UpdateGmStyleRequestDto(
                            name = name.trim(),
                            categoryId = categoryId,
                            description = desc.trim().ifBlank { null },
                            imageUrl = imageUrl.trim().ifBlank { null },
                            features = features,
                            status = status,
                            displayOrder = order,
                        ),
                    )
                }
                _uiState.update { it.copy(isBusy = false, message = "Martial arts style saved.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun toggleStylePublish(item: GmStyleDto) {
        val next = if (item.status == "PUBLISHED") "UNPUBLISHED" else "PUBLISHED"
        viewModelScope.launch {
            runCatching { apiService.updateGmStyleStatus(item.id, UpdatePublishStatusRequestDto(next)) }
                .onSuccess {
                    _uiState.update { it.copy(message = "Style \"${item.name}\" set to $next.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }

    fun deleteStyle(styleId: String, force: Boolean = false) {
        viewModelScope.launch {
            try {
                val res = apiService.deleteGmStyle(styleId, force)
                _uiState.update {
                    it.copy(
                        pendingForceDeleteStyleId = null,
                        conflictMessage = null,
                        message = if (res.archived) "Style unpublished/archived because belt ranks reference it." else "Style deleted.",
                    )
                }
                load()
            } catch (t: Throwable) {
                val parsed = errorParser.parse(t)
                if (parsed.statusCode == 409 && !force) {
                    _uiState.update {
                        it.copy(pendingForceDeleteStyleId = styleId, conflictMessage = parsed.message)
                    }
                } else {
                    _uiState.update { it.copy(error = parsed.message, pendingForceDeleteStyleId = null) }
                }
            }
        }
    }

    fun dismissConflict() = _uiState.update {
        it.copy(pendingForceDeleteCategoryId = null, pendingForceDeleteStyleId = null, conflictMessage = null)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GrandMasterCategoriesStylesScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterCategoriesStylesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var editingCategory by remember { mutableStateOf<GmCategoryDto?>(null) }
    var showNewCategory by remember { mutableStateOf(false) }
    var editingStyle by remember { mutableStateOf<GmStyleDto?>(null) }
    var showNewStyle by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            Column {
                GmBlackTopBar(
                    title = "Categories & Styles",
                    subtitle = "Martial Arts Catalog Control",
                    onNavigateBack = onNavigateBack,
                )
                PrimaryTabRow(selectedTabIndex = tab, containerColor = Color.White, contentColor = KomsObsidian) {
                    listOf("Categories (${state.categories.size})", "Styles (${state.styles.size})").forEachIndexed { idx, label ->
                        Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(label, fontWeight = FontWeight.SemiBold) })
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (tab == 0) showNewCategory = true else showNewStyle = true },
                containerColor = KomsObsidian,
                contentColor = Color.White,
                shape = RoundedCornerShape(999.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(if (tab == 0) "Add Category" else "Add Style", fontWeight = FontWeight.Bold) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().background(KomsLightCanvas).padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.message?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(it, color = KomsSuccess, modifier = Modifier.padding(10.dp))
                }
            }
            state.error?.let {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(it, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                }
            }

            when {
                state.isLoading -> KomsLoadingState("Loading categories & styles...")
                tab == 0 -> {
                    if (state.categories.isEmpty()) {
                        KomsEmptyState("No categories yet", "Add a martial arts category such as Traditional Karate or Kobudo.")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 84.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.categories, key = { it.id }) { cat ->
                                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            GmRemoteImagePreview(cat.imageUrl, cat.name, Modifier.size(48.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(cat.name, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                                Text("Order: ${cat.displayOrder} • ${cat.stylesCount} styles • ${cat.dojosCount} dojos", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                            }
                                            GmStatusBadge(cat.status, positive = cat.status == "PUBLISHED", neutral = cat.status == "DRAFT")
                                        }
                                        cat.description?.takeIf { it.isNotBlank() }?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(onClick = { viewModel.toggleCategoryPublish(cat) }) {
                                                Text(if (cat.status == "PUBLISHED") "Unpublish" else "Publish")
                                            }
                                            Row {
                                                IconButton(onClick = { editingCategory = cat }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit")
                                                }
                                                IconButton(onClick = { viewModel.deleteCategory(cat.id) }) {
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
                else -> {
                    if (state.styles.isEmpty()) {
                        KomsEmptyState("No martial arts styles yet", "Add Shorin-Ryu, Shotokan, or Kobudo styles.")
                    } else {
                        LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 84.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.styles, key = { it.id }) { style ->
                                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            GmRemoteImagePreview(style.imageUrl, style.name, Modifier.size(48.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(style.name, fontWeight = FontWeight.Bold, color = KomsObsidian)
                                                Text("${style.categoryName ?: "Uncategorized"} • Order: ${style.displayOrder}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                            }
                                            GmStatusBadge(style.status, positive = style.status == "PUBLISHED", neutral = style.status == "DRAFT")
                                        }
                                        style.description?.takeIf { it.isNotBlank() }?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
                                        }
                                        if (style.features.isNotEmpty()) {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                style.features.forEach { feat ->
                                                    AssistChip(onClick = {}, label = { Text(feat, style = MaterialTheme.typography.labelSmall) })
                                                }
                                            }
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(onClick = { viewModel.toggleStylePublish(style) }) {
                                                Text(if (style.status == "PUBLISHED") "Unpublish" else "Publish")
                                            }
                                            Row {
                                                IconButton(onClick = { editingStyle = style }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "Edit")
                                                }
                                                IconButton(onClick = { viewModel.deleteStyle(style.id) }) {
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
            }
        }
    }

    if (showNewCategory || editingCategory != null) {
        val cat = editingCategory
        var name by remember(cat) { mutableStateOf(cat?.name.orEmpty()) }
        var desc by remember(cat) { mutableStateOf(cat?.description.orEmpty()) }
        var imageUrl by remember(cat) { mutableStateOf(cat?.imageUrl.orEmpty()) }
        var status by remember(cat) { mutableStateOf(cat?.status ?: "PUBLISHED") }
        var orderText by remember(cat) { mutableStateOf((cat?.displayOrder ?: 0).toString()) }
        var showMediaPicker by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showNewCategory = false; editingCategory = null },
            title = { Text(if (cat == null) "Add Category" else "Edit Category") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Category Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(imageUrl, { imageUrl = it }, label = { Text("Category Image URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { showMediaPicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Category Image") }
                    OutlinedTextField(orderText, { orderText = it.filter(Char::isDigit) }, label = { Text("Display Order") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PUBLISHED", "DRAFT", "UNPUBLISHED").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && !state.isBusy, onClick = {
                    viewModel.saveCategory(cat?.id, name, desc, imageUrl, status, orderText.toIntOrNull() ?: 0)
                    showNewCategory = false
                    editingCategory = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNewCategory = false; editingCategory = null }) { Text("Cancel") } },
        )

        if (showMediaPicker) {
            GmMediaPickerDialog(
                mediaItems = state.mediaItems,
                onDismiss = { showMediaPicker = false },
                onSelectUrl = { url -> imageUrl = url; showMediaPicker = false },
                onUploadUri = { uri ->
                    readAndValidatePickedImage(context, uri).mapCatching { payload ->
                        uploadImageToSupabaseMedia(viewModel.apiService, "organisation-assets", "categories", payload).getOrThrow()
                    }
                },
            )
        }
    }

    if (showNewStyle || editingStyle != null) {
        val st = editingStyle
        var name by remember(st) { mutableStateOf(st?.name.orEmpty()) }
        var selectedCatId by remember(st) { mutableStateOf(st?.categoryId) }
        var catExpanded by remember { mutableStateOf(false) }
        var desc by remember(st) { mutableStateOf(st?.description.orEmpty()) }
        var imageUrl by remember(st) { mutableStateOf(st?.imageUrl.orEmpty()) }
        var featuresCsv by remember(st) { mutableStateOf(st?.features?.joinToString(", ").orEmpty()) }
        var status by remember(st) { mutableStateOf(st?.status ?: "PUBLISHED") }
        var orderText by remember(st) { mutableStateOf((st?.displayOrder ?: 0).toString()) }
        var showMediaPicker by remember { mutableStateOf(false) }

        val selectedCatName = state.categories.firstOrNull { it.id == selectedCatId }?.name ?: "None"
        AlertDialog(
            onDismissRequest = { showNewStyle = false; editingStyle = null },
            title = { Text(if (st == null) "Add Martial Arts Style" else "Edit Style") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Style Name *") }, modifier = Modifier.fillMaxWidth())
                    ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                        OutlinedTextField(
                            value = selectedCatName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Associated Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            DropdownMenuItem(text = { Text("None") }, onClick = { selectedCatId = null; catExpanded = false })
                            state.categories.forEach { c ->
                                DropdownMenuItem(text = { Text(c.name) }, onClick = { selectedCatId = c.id; catExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(featuresCsv, { featuresCsv = it }, label = { Text("Features (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(imageUrl, { imageUrl = it }, label = { Text("Style Image URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { showMediaPicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Style Image") }
                    OutlinedTextField(orderText, { orderText = it.filter(Char::isDigit) }, label = { Text("Display Order") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PUBLISHED", "DRAFT", "UNPUBLISHED").forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && !state.isBusy, onClick = {
                    viewModel.saveStyle(st?.id, name, selectedCatId, desc, imageUrl, featuresCsv, status, orderText.toIntOrNull() ?: 0)
                    showNewStyle = false
                    editingStyle = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNewStyle = false; editingStyle = null }) { Text("Cancel") } },
        )

        if (showMediaPicker) {
            GmMediaPickerDialog(
                mediaItems = state.mediaItems,
                onDismiss = { showMediaPicker = false },
                onSelectUrl = { url -> imageUrl = url; showMediaPicker = false },
                onUploadUri = { uri ->
                    readAndValidatePickedImage(context, uri).mapCatching { payload ->
                        uploadImageToSupabaseMedia(viewModel.apiService, "organisation-assets", "styles", payload).getOrThrow()
                    }
                },
            )
        }
    }

    if (state.pendingForceDeleteCategoryId != null || state.pendingForceDeleteStyleId != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissConflict,
            title = { Text("Confirm Referenced Deletion") },
            text = { Text(state.conflictMessage ?: "This item is actively referenced. Confirm to proceed.") },
            confirmButton = {
                TextButton(onClick = {
                    state.pendingForceDeleteCategoryId?.let { viewModel.deleteCategory(it, force = true) }
                    state.pendingForceDeleteStyleId?.let { viewModel.deleteStyle(it, force = true) }
                }) { Text("Confirm", color = KomsAccentCrimson) }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissConflict) { Text("Cancel") } },
        )
    }
}
