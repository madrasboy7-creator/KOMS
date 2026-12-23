package com.koms.app.feature.grandmaster.masters

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.DojoInstructorRequestDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.OnboardingMasterDojoRequestDto
import com.koms.app.core.network.OnboardingMasterDojoResponseDto
import com.koms.app.core.network.RegisterMasterAccountRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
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

private val WIZARD_DAN_RANKS = listOf(
    "1st Dan", "2nd Dan", "3rd Dan", "4th Dan", "5th Dan",
    "6th Dan", "7th Dan", "8th Dan", "9th Dan", "10th Dan",
)
private val WIZARD_WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

data class GmOnboardingWizardUiState(
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val result: OnboardingMasterDojoResponseDto? = null,
)

@HiltViewModel
class GrandMasterOnboardingWizardViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmOnboardingWizardUiState())
    val uiState: StateFlow<GmOnboardingWizardUiState> = _uiState.asStateFlow()

    fun submit(request: OnboardingMasterDojoRequestDto) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            runCatching { apiService.onboardGmMasterAndDojo(request) }
                .onSuccess { res ->
                    _uiState.update { it.copy(isSubmitting = false, result = res) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isSubmitting = false, error = errorParser.parse(err).message) }
                }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrandMasterOnboardingWizardScreen(
    onNavigateBack: () -> Unit,
    onContinueToMasterDetails: (OnboardingMasterDojoResponseDto) -> Unit,
    viewModel: GrandMasterOnboardingWizardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var step by rememberSaveable { mutableIntStateOf(1) }

    // Step 1 – Master Profile (prepopulated per specification)
    var fullName by rememberSaveable { mutableStateOf("Rubeshwaren") }
    var phone by rememberSaveable { mutableStateOf("8838343872") }
    var email by rememberSaveable { mutableStateOf("") }
    var experienceYears by rememberSaveable { mutableStateOf("16") }
    var trainedUnder by rememberSaveable { mutableStateOf("Kubendren – 3rd Dan") }
    var achievements by rememberSaveable { mutableStateOf("") }
    var beltRank by rememberSaveable { mutableStateOf("2nd Dan") }
    var age by rememberSaveable { mutableStateOf("24") }
    var professionalWork by rememberSaveable { mutableStateOf("Full Stack Developer") }
    var imageUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var beltMenuExpanded by remember { mutableStateOf(false) }

    // Step 2 – Dojo Registration (prepopulated per specification)
    var dojoName by rememberSaveable { mutableStateOf("Ranga Nagar Dojo") }
    var entryFee by rememberSaveable { mutableStateOf("700") }
    var monthlyFee by rememberSaveable { mutableStateOf("200") }
    var contactNumber by rememberSaveable { mutableStateOf("8838343872") }
    var googleMapsUrl by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var longitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var address by rememberSaveable { mutableStateOf("") }
    val selectedDays = remember { mutableStateListOf("Saturday", "Sunday") }
    val additionalInstructors = remember { mutableStateListOf<DojoInstructorRequestDto>() }
    var showAddInstructorDialog by remember { mutableStateOf(false) }

    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    var copiedBanner by rememberSaveable { mutableStateOf(false) }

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

    fun captureCurrentLocation() {
        val loc = readWizardLocation(context)
        if (loc != null) {
            latitude = loc.latitude
            longitude = loc.longitude
            googleMapsUrl = "https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
            validationError = null
        } else {
            validationError = "Unable to read GPS fix. Use Open Maps or paste a Google Maps share URL."
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            captureCurrentLocation()
        } else {
            validationError = "Location permission declined. Please paste a Google Maps share URL."
        }
    }

    // Dedicated Credential Confirmation Screen after creation
    val created = state.result
    if (created != null) {
        Scaffold(
            containerColor = KomsLightCanvas,
            topBar = {
                GmBlackTopBar(
                    title = "Master Account Created",
                    subtitle = "Save credentials now (shown once)",
                    onNavigateBack = onNavigateBack,
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, KomsSuccess.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = KomsSuccess, modifier = Modifier.size(28.dp))
                                Text("MASTER ACCOUNT CREATED", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = KomsObsidian)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = KomsSuccessContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Master ID: ${created.masterCode}", fontWeight = FontWeight.ExtraBold, color = KomsObsidian)
                                    Text("Temporary Password: ${created.temporaryPassword}", fontWeight = FontWeight.ExtraBold, color = KomsAccentCrimson)
                                    Text("Login Email: ${created.email}", style = MaterialTheme.typography.bodySmall)
                                    Text("Dojo Name: ${created.dojoName} (${created.dojoCode})", style = MaterialTheme.typography.bodyMedium)
                                    Text("Account Status: ${created.accountStatus} • Dojo Status: ${created.approvalStatus}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                "This temporary password is shown only once. Password change is required on first login.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.DarkGray,
                            )
                            if (copiedBanner) {
                                Text("Credentials copied to clipboard.", color = KomsSuccess, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clipText = "Master ID: ${created.masterCode}\nEmail: ${created.email}\nTemporary Password: ${created.temporaryPassword}\nDojo: ${created.dojoName}"
                                    cm.setPrimaryClip(ClipData.newPlainText("KOMS Master Credentials", clipText))
                                    copiedBanner = true
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Copy Credentials")
                            }
                            Button(
                                onClick = { onContinueToMasterDetails(created) },
                                colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                            ) {
                                Text("Continue to Master Details", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Create Master & Register Dojo",
                subtitle = "Step $step of 3 • ${when (step) { 1 -> "Master Profile"; 2 -> "Dojo Registration"; else -> "Review & Create" }}",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LinearProgressIndicator(
                    progress = { step / 3f },
                    color = KomsAccentCrimson,
                    trackColor = Color(0xFFE2E8F0),
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                )
            }

            if (step == 1) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GmSoftCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .background(KomsLightCanvas)
                                    .border(2.dp, KomsWarmGold, CircleShape)
                                    .clickable { imagePicker.launch("image/*") },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (previewBitmap != null) {
                                    Image(bitmap = previewBitmap!!, contentDescription = "Master photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(42.dp), tint = Color.Gray)
                                }
                            }
                            OutlinedButton(onClick = { imagePicker.launch("image/*") }) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(if (previewBitmap != null) "  Change Profile Picture" else "  Upload Profile Picture")
                            }
                        }
                    }
                }
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GmSoftCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Step 1 – Master Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                            OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = experienceYears, onValueChange = { experienceYears = it.filter(Char::isDigit) }, label = { Text("Experience (yrs) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = age, onValueChange = { age = it.filter(Char::isDigit) }, label = { Text("Age *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = beltRank,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Belt Rank (1st Dan – 10th Dan) *") },
                                    trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Box(modifier = Modifier.matchParentSize().clickable { beltMenuExpanded = true })
                                DropdownMenu(expanded = beltMenuExpanded, onDismissRequest = { beltMenuExpanded = false }) {
                                    WIZARD_DAN_RANKS.forEach { rank ->
                                        DropdownMenuItem(text = { Text(rank) }, onClick = { beltRank = rank; beltMenuExpanded = false })
                                    }
                                }
                            }
                            OutlinedTextField(value = trainedUnder, onValueChange = { trainedUnder = it }, label = { Text("Trained By (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = professionalWork, onValueChange = { professionalWork = it }, label = { Text("Professional Work (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = achievements, onValueChange = { achievements = it }, label = { Text("Achievements (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            } else if (step == 2) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GmSoftCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Step 2 – Dojo Registration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                            OutlinedTextField(value = dojoName, onValueChange = { dojoName = it }, label = { Text("Dojo Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = fullName, onValueChange = {}, readOnly = true, label = { Text("Primary Instructor") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = contactNumber, onValueChange = { contactNumber = it }, label = { Text("Contact Number *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = entryFee, onValueChange = { entryFee = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Entry Fee (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = monthlyFee, onValueChange = { monthlyFee = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monthly Fee (₹) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address (optional)") }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GmSoftCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Class Days *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                WIZARD_WEEKDAYS.forEach { day ->
                                    val selected = selectedDays.contains(day)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { if (selected) selectedDays.remove(day) else selectedDays.add(day) },
                                        label = { Text(day) },
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GmSoftCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Google Maps Location *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        if (fine || coarse) captureCurrentLocation()
                                        else locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Capture Location")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val url = googleMapsUrl.ifBlank { "geo:0,0?q=${Uri.encode(dojoName.ifBlank { "Chennai" })}" }
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Maps")
                                }
                            }
                            OutlinedTextField(value = googleMapsUrl, onValueChange = { googleMapsUrl = it }, label = { Text("Google Maps Share URL *") }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GmSoftCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("Additional Instructors", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                OutlinedButton(onClick = { showAddInstructorDialog = true }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Add Instructor")
                                }
                            }
                            if (additionalInstructors.isEmpty()) {
                                Text("No additional instructors added.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            } else {
                                additionalInstructors.forEachIndexed { idx, inst ->
                                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                        Text("${inst.fullName} (${inst.beltRank ?: "Instructor"})", modifier = Modifier.weight(1f))
                                        IconButton(onClick = { additionalInstructors.removeAt(idx) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Step 3 – Review and Create
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, GmSoftCardBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Step 3 – Review & Create", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                            Text("Master: $fullName • $beltRank • $experienceYears yrs exp • Age $age", fontWeight = FontWeight.SemiBold)
                            Text("Phone: $phone" + (if (trainedUnder.isNotBlank()) " • Trained by: $trainedUnder" else ""), style = MaterialTheme.typography.bodySmall)
                            if (professionalWork.isNotBlank()) Text("Profession: $professionalWork", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(4.dp))
                            Text("Dojo: $dojoName", fontWeight = FontWeight.SemiBold, color = KomsAccentCrimson)
                            Text("Schedule: ${selectedDays.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                            Text("Fees: Entry ₹$entryFee • Monthly ₹$monthlyFee", style = MaterialTheme.typography.bodySmall)
                            Text("Contact: $contactNumber", style = MaterialTheme.typography.bodySmall)
                            Text("Maps URL: $googleMapsUrl", style = MaterialTheme.typography.bodySmall)
                            if (additionalInstructors.isNotEmpty()) {
                                Text("Additional Instructors: ${additionalInstructors.joinToString { it.fullName }}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            item {
                (validationError ?: state.error)?.let { err ->
                    Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (step > 1) {
                        OutlinedButton(
                            onClick = { validationError = null; step -= 1 },
                            modifier = Modifier.weight(1f).height(50.dp),
                        ) {
                            Text(if (step == 3) "BACK TO EDIT" else "Back")
                        }
                    }
                    Button(
                        onClick = {
                            if (step == 1) {
                                val exp = experienceYears.toIntOrNull()
                                val ageInt = age.toIntOrNull()
                                when {
                                    fullName.isBlank() -> validationError = "Full Name is required"
                                    phone.trim().length < 7 -> validationError = "Valid Phone Number is required"
                                    exp == null -> validationError = "Experience must be numeric"
                                    ageInt == null || ageInt < 16 -> validationError = "Valid Age (16+) is required"
                                    else -> { validationError = null; step = 2 }
                                }
                            } else if (step == 2) {
                                val eFee = entryFee.toDoubleOrNull()
                                val mFee = monthlyFee.toDoubleOrNull()
                                when {
                                    dojoName.isBlank() -> validationError = "Dojo Name is required"
                                    selectedDays.isEmpty() -> validationError = "Select at least one class day"
                                    eFee == null -> validationError = "Entry Fee is required"
                                    mFee == null -> validationError = "Monthly Fee is required"
                                    googleMapsUrl.isBlank() -> validationError = "Google Maps Share URL is required"
                                    contactNumber.trim().length < 7 -> validationError = "Valid Contact Number is required"
                                    else -> { validationError = null; step = 3 }
                                }
                            } else {
                                validationError = null
                                viewModel.submit(
                                    OnboardingMasterDojoRequestDto(
                                        master = RegisterMasterAccountRequestDto(
                                            fullName = fullName.trim(),
                                            phone = phone.trim(),
                                            email = email.trim().ifBlank { null },
                                            experienceYears = experienceYears.toInt(),
                                            beltRank = beltRank,
                                            age = age.toInt(),
                                            trainedUnder = trainedUnder.trim().ifBlank { null },
                                            achievements = achievements.trim().ifBlank { null },
                                            professionalWork = professionalWork.trim().ifBlank { null },
                                            profileImageUrl = imageUriString,
                                        ),
                                        dojoName = dojoName.trim(),
                                        classDays = selectedDays.toList(),
                                        entryFeeInr = entryFee.toDouble(),
                                        monthlyFeeInr = monthlyFee.toDouble(),
                                        googleMapsUrl = googleMapsUrl.trim(),
                                        latitude = latitude,
                                        longitude = longitude,
                                        address = address.trim().ifBlank { null },
                                        contactNumber = contactNumber.trim(),
                                        additionalInstructors = additionalInstructors.toList(),
                                    ),
                                )
                            }
                        },
                        enabled = !state.isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp),
                    ) {
                        Text(
                            text = when {
                                state.isSubmitting -> "Creating..."
                                step < 3 -> "Next Step"
                                else -> "CREATE MASTER & REGISTER DOJO"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (showAddInstructorDialog) {
        var instName by remember { mutableStateOf("") }
        var instPhone by remember { mutableStateOf("") }
        var instBelt by remember { mutableStateOf("1st Dan") }
        var instExp by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddInstructorDialog = false },
            title = { Text("Add Instructor") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = instName, onValueChange = { instName = it }, label = { Text("Instructor Name *") })
                    OutlinedTextField(value = instPhone, onValueChange = { instPhone = it }, label = { Text("Contact Number") })
                    OutlinedTextField(value = instBelt, onValueChange = { instBelt = it }, label = { Text("Belt Rank") })
                    OutlinedTextField(value = instExp, onValueChange = { instExp = it.filter(Char::isDigit) }, label = { Text("Experience (yrs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (instName.isNotBlank()) {
                            additionalInstructors.add(
                                DojoInstructorRequestDto(
                                    fullName = instName.trim(),
                                    phone = instPhone.trim().ifBlank { null },
                                    beltRank = instBelt.trim().ifBlank { null },
                                    experienceYears = instExp.toIntOrNull(),
                                ),
                            )
                            showAddInstructorDialog = false
                        }
                    },
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddInstructorDialog = false }) { Text("Cancel") } },
        )
    }
}

@SuppressLint("MissingPermission")
private fun readWizardLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    var best: Location? = null
    for (provider in lm.getProviders(true)) {
        val c = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
        if (best == null || c.accuracy < best.accuracy) best = c
    }
    return best
}
