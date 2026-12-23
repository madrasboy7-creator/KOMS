package com.koms.app.feature.grandmaster.cms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.koms.app.core.network.GmCategoryDto
import com.koms.app.core.network.GmMediaItemDto
import com.koms.app.core.network.GmPublicDojoInfoDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.UpdateGmPublicDojoRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsLoadingState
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

data class GmPublicDojosUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val items: List<GmPublicDojoInfoDto> = emptyList(),
    val categories: List<GmCategoryDto> = emptyList(),
    val mediaItems: List<GmMediaItemDto> = emptyList(),
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterPublicDojosViewModel @Inject constructor(
    val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmPublicDojosUiState())
    val uiState: StateFlow<GmPublicDojosUiState> = _uiState.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val dojos = apiService.getGmPublicDojos().items
                val cats = runCatching { apiService.getGmCategories().items }.getOrDefault(emptyList())
                val media = runCatching { apiService.getGmMedia().items }.getOrDefault(emptyList())
                _uiState.update { it.copy(isLoading = false, items = dojos, categories = cats, mediaItems = media) }
            } catch (t: Throwable) {
                _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) }
            }
        }
    }

    fun togglePublic(dojo: GmPublicDojoInfoDto, isPublic: Boolean) {
        viewModelScope.launch {
            runCatching { apiService.updateGmPublicDojo(dojo.id, UpdateGmPublicDojoRequestDto(isPublic = isPublic)) }
                .onSuccess {
                    _uiState.update { it.copy(message = "${dojo.name} public visibility set to ${if (isPublic) "Published" else "Hidden"}.") }
                    load()
                }
                .onFailure { t -> _uiState.update { it.copy(error = errorParser.parse(t).message) } }
        }
    }

    fun saveDojoInfo(
        dojoId: String,
        name: String,
        logoUrl: String,
        coverUrl: String,
        description: String,
        categoryId: String?,
        stylesCsv: String,
        area: String,
        city: String,
        stateName: String,
        contact: String,
        email: String,
        website: String,
        instagram: String,
        isPublic: Boolean,
    ) {
        val styles = stylesCsv.split(',').map { it.trim() }.filter { it.isNotBlank() }
        val social = buildMap {
            if (website.isNotBlank()) put("website", website.trim())
            if (instagram.isNotBlank()) put("instagram", instagram.trim())
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                apiService.updateGmPublicDojo(
                    dojoId,
                    UpdateGmPublicDojoRequestDto(
                        name = name.trim(),
                        logoUrl = logoUrl.trim().ifBlank { null },
                        coverImageUrl = coverUrl.trim().ifBlank { null },
                        description = description.trim().ifBlank { null },
                        categoryId = categoryId,
                        styleNames = styles,
                        area = area.trim().ifBlank { null },
                        city = city.trim().ifBlank { null },
                        state = stateName.trim().ifBlank { null },
                        contactNumber = contact.trim().ifBlank { null },
                        email = email.trim().ifBlank { null },
                        socialLinks = social,
                        isPublic = isPublic,
                    ),
                )
                _uiState.update { it.copy(isBusy = false, message = "Public dojo profile updated.") }
                load()
            } catch (t: Throwable) {
                _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrandMasterPublicDojosScreen(
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterPublicDojosViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editingDojo by remember { mutableStateOf<GmPublicDojoInfoDto?>(null) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Public Dojo Information",
                subtitle = "Approved Dojos Public Visibility & Branding",
                onNavigateBack = onNavigateBack,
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
                state.isLoading -> KomsLoadingState("Loading approved dojos...")
                state.items.isEmpty() -> KomsEmptyState("No approved dojos yet", "Approve a dojo first to manage its public profile.")
                else -> LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.items, key = { it.id }) { dojo ->
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, GmSoftCardBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    GmRemoteImagePreview(dojo.logoUrl ?: dojo.coverImageUrl, dojo.name, Modifier.size(48.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("${dojo.name} (${dojo.code})", fontWeight = FontWeight.Bold, color = KomsObsidian)
                                        val loc = listOfNotNull(dojo.area, dojo.city, dojo.state).joinToString(", ")
                                        if (loc.isNotBlank()) Text(loc, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                                    }
                                    GmStatusBadge(if (dojo.isPublic) "PUBLISHED" else "HIDDEN", positive = dojo.isPublic, neutral = !dojo.isPublic)
                                }
                                dojo.categoryName?.let { Text("Category: $it", style = MaterialTheme.typography.labelSmall, color = KomsObsidian) }
                                if (dojo.styleNames.isNotEmpty()) {
                                    Text("Styles: ${dojo.styleNames.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4A5568))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Visible in Public App", style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = dojo.isPublic, onCheckedChange = { viewModel.togglePublic(dojo, it) })
                                    }
                                    IconButton(onClick = { editingDojo = dojo }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit public dojo profile")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingDojo?.let { d ->
        var name by remember(d) { mutableStateOf(d.name) }
        var logoUrl by remember(d) { mutableStateOf(d.logoUrl.orEmpty()) }
        var coverUrl by remember(d) { mutableStateOf(d.coverImageUrl.orEmpty()) }
        var desc by remember(d) { mutableStateOf(d.description.orEmpty()) }
        var categoryId by remember(d) { mutableStateOf(d.categoryId) }
        var catExpanded by remember { mutableStateOf(false) }
        var stylesCsv by remember(d) { mutableStateOf(d.styleNames.joinToString(", ")) }
        var area by remember(d) { mutableStateOf(d.area.orEmpty()) }
        var city by remember(d) { mutableStateOf(d.city.orEmpty()) }
        var stateName by remember(d) { mutableStateOf(d.state.orEmpty()) }
        var contact by remember(d) { mutableStateOf(d.contactNumber.orEmpty()) }
        var email by remember(d) { mutableStateOf(d.email.orEmpty()) }
        var website by remember(d) { mutableStateOf(d.socialLinks["website"].orEmpty()) }
        var instagram by remember(d) { mutableStateOf(d.socialLinks["instagram"].orEmpty()) }
        var isPublic by remember(d) { mutableStateOf(d.isPublic) }
        var pickerTarget by remember { mutableStateOf<String?>(null) }

        val catName = state.categories.firstOrNull { it.id == categoryId }?.name ?: "None"
        AlertDialog(
            onDismissRequest = { editingDojo = null },
            title = { Text("Edit Public Dojo Info") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Dojo Name *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(desc, { desc = it }, label = { Text("Public Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                        OutlinedTextField(
                            value = catName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Martial Arts Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            DropdownMenuItem(text = { Text("None") }, onClick = { categoryId = null; catExpanded = false })
                            state.categories.forEach { c ->
                                DropdownMenuItem(text = { Text(c.name) }, onClick = { categoryId = c.id; catExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(stylesCsv, { stylesCsv = it }, label = { Text("Styles (comma-separated)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(logoUrl, { logoUrl = it }, label = { Text("Dojo Logo URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { pickerTarget = "logo" }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Logo") }
                    OutlinedTextField(coverUrl, { coverUrl = it }, label = { Text("Cover Image URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { pickerTarget = "cover" }, modifier = Modifier.fillMaxWidth()) { Text("Pick / Upload Cover Image") }
                    OutlinedTextField(area, { area = it }, label = { Text("Area / Locality") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(city, { city = it }, label = { Text("City") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(stateName, { stateName = it }, label = { Text("State") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(contact, { contact = it }, label = { Text("Public Contact Phone") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(email, { email = it }, label = { Text("Public Email") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(website, { website = it }, label = { Text("Website URL") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(instagram, { instagram = it }, label = { Text("Instagram / Social URL") }, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Publish Publicly")
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && !state.isBusy, onClick = {
                    viewModel.saveDojoInfo(d.id, name, logoUrl, coverUrl, desc, categoryId, stylesCsv, area, city, stateName, contact, email, website, instagram, isPublic)
                    editingDojo = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingDojo = null }) { Text("Cancel") } },
        )

        if (pickerTarget != null) {
            GmMediaPickerDialog(
                mediaItems = state.mediaItems,
                onDismiss = { pickerTarget = null },
                onSelectUrl = { url ->
                    if (pickerTarget == "logo") logoUrl = url else coverUrl = url
                    pickerTarget = null
                },
                onUploadUri = { uri ->
                    readAndValidatePickedImage(context, uri).mapCatching { payload ->
                        uploadImageToSupabaseMedia(viewModel.apiService, "koms-public", "dojos/${d.code.lowercase()}", payload).getOrThrow()
                    }
                },
            )
        }
    }
}
