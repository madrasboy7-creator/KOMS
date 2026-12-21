package com.koms.app.feature.grandmaster.masters

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.RegisterMasterAccountRequestDto
import com.koms.app.core.network.RegisterMasterAccountResponseDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

private val DAN_RANKS = listOf(
    "1st Dan", "2nd Dan", "3rd Dan", "4th Dan", "5th Dan",
    "6th Dan", "7th Dan", "8th Dan", "9th Dan", "10th Dan",
)

data class GmMasterRegisterUiState(
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val createdAccount: RegisterMasterAccountResponseDto? = null,
)

@HiltViewModel
class GrandMasterMasterRegisterViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmMasterRegisterUiState())
    val uiState: StateFlow<GmMasterRegisterUiState> = _uiState.asStateFlow()

    fun registerMaster(request: RegisterMasterAccountRequestDto) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            runCatching { apiService.registerGmMasterAccount(request) }
                .onSuccess { res ->
                    _uiState.update { it.copy(isSubmitting = false, createdAccount = res) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isSubmitting = false, error = errorParser.parse(err).message) }
                }
        }
    }

    fun clearCreated() {
        _uiState.update { it.copy(createdAccount = null) }
    }
}

@Composable
fun GrandMasterMasterRegisterScreen(
    onNavigateBack: () -> Unit,
    onProceedToRegisterDojo: (masterUserId: String) -> Unit,
    viewModel: GrandMasterMasterRegisterViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var experienceYears by rememberSaveable { mutableStateOf("") }
    var trainedUnder by rememberSaveable { mutableStateOf("") }
    var achievements by rememberSaveable { mutableStateOf("") }
    var beltRank by rememberSaveable { mutableStateOf("2nd Dan") }
    var age by rememberSaveable { mutableStateOf("") }
    var professionalWork by rememberSaveable { mutableStateOf("") }
    var imageUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    var beltMenuExpanded by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        imageUriString = uri?.toString()
    }

    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = imageUriString) {
        val raw = imageUriString
        value = if (raw.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(raw))?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Create Master Account",
                subtitle = "Generates MASTER-KOMS ID & initial password",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(KomsLightCanvas)
                                .border(2.dp, KomsWarmGold, CircleShape)
                                .clickable { imagePicker.launch("image/*") },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap!!,
                                    contentDescription = "Master profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(44.dp),
                                    tint = Color.Gray,
                                )
                            }
                        }
                        OutlinedButton(onClick = { imagePicker.launch("image/*") }) {
                            Icon(imageVector = Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  Upload Profile Picture")
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Master Personal Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone Number *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = experienceYears,
                                onValueChange = { experienceYears = it.filter(Char::isDigit) },
                                label = { Text("Experience (yrs) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = age,
                                onValueChange = { age = it.filter(Char::isDigit) },
                                label = { Text("Age *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = beltRank,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Belt Position (1st Dan – 10th Dan) *") },
                                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { beltMenuExpanded = true },
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { beltMenuExpanded = true },
                            )
                            DropdownMenu(
                                expanded = beltMenuExpanded,
                                onDismissRequest = { beltMenuExpanded = false },
                            ) {
                                DAN_RANKS.forEach { rank ->
                                    DropdownMenuItem(
                                        text = { Text(rank) },
                                        onClick = {
                                            beltRank = rank
                                            beltMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = trainedUnder,
                            onValueChange = { trainedUnder = it },
                            label = { Text("Trained By (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = professionalWork,
                            onValueChange = { professionalWork = it },
                            label = { Text("Professional Work (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = achievements,
                            onValueChange = { achievements = it },
                            label = { Text("Achievements (optional)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        (validationError ?: state.error)?.let { err ->
                            Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                val expInt = experienceYears.toIntOrNull()
                                val ageInt = age.toIntOrNull()
                                when {
                                    fullName.isBlank() -> validationError = "Full Name is required"
                                    phone.trim().length < 7 -> validationError = "Valid Phone Number is required"
                                    expInt == null -> validationError = "Years of Experience must be numeric"
                                    ageInt == null || ageInt < 16 -> validationError = "Valid Age (16+) is required"
                                    else -> {
                                        validationError = null
                                        viewModel.registerMaster(
                                            RegisterMasterAccountRequestDto(
                                                fullName = fullName.trim(),
                                                phone = phone.trim(),
                                                email = email.trim().ifBlank { null },
                                                experienceYears = expInt,
                                                beltRank = beltRank,
                                                age = ageInt,
                                                trainedUnder = trainedUnder.trim().ifBlank { null },
                                                achievements = achievements.trim().ifBlank { null },
                                                professionalWork = professionalWork.trim().ifBlank { null },
                                                profileImageUrl = imageUriString,
                                            ),
                                        )
                                    }
                                }
                            },
                            enabled = !state.isSubmitting,
                            colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Text(
                                text = if (state.isSubmitting) "Creating Master Account..." else "Create Master Account",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }

    state.createdAccount?.let { created ->
        AlertDialog(
            onDismissRequest = { viewModel.clearCreated() },
            title = { Text("Master Account Created") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Master: ${created.fullName} (${created.beltRank})", fontWeight = FontWeight.Bold)
                    Text("Master ID: ${created.masterCode}")
                    Text("Email: ${created.email}")
                    Text("Temporary Password: ${created.temporaryPassword}", color = KomsAccentCrimson, fontWeight = FontWeight.Bold)
                    Text(
                        "Save this temporary password now — it is shown only once and requires a password change on first login.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val userId = created.userId
                        viewModel.clearCreated()
                        onProceedToRegisterDojo(userId)
                    },
                ) {
                    Text("Register Dojo Now")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCreated()
                        onNavigateBack()
                    },
                ) {
                    Text("Done")
                }
            },
        )
    }
}
