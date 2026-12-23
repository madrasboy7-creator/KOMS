package com.koms.app.feature.grandmaster.dojos

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.koms.app.core.network.GmMasterAuthorisationItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.RegisterDojoRequestDto
import com.koms.app.core.network.RegisterDojoResponseDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private val WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

data class GmDojoRegisterUiState(
    val isLoadingMasters: Boolean = true,
    val isSubmitting: Boolean = false,
    val masters: List<GmMasterAuthorisationItemDto> = emptyList(),
    val error: String? = null,
    val registeredDojo: RegisterDojoResponseDto? = null,
)

@HiltViewModel
class GrandMasterDojoRegisterViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmDojoRegisterUiState())
    val uiState: StateFlow<GmDojoRegisterUiState> = _uiState.asStateFlow()

    init {
        loadMasters()
    }

    private fun loadMasters() {
        viewModelScope.launch {
            runCatching { apiService.getGmAuthorisations(status = "APPROVED") }
                .onSuccess { res ->
                    _uiState.update { it.copy(isLoadingMasters = false, masters = res.items) }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingMasters = false) }
                }
        }
    }

    fun registerDojo(request: RegisterDojoRequestDto) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            runCatching { apiService.registerGmDojoWithMaster(request) }
                .onSuccess { res ->
                    _uiState.update { it.copy(isSubmitting = false, registeredDojo = res) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isSubmitting = false, error = errorParser.parse(err).message) }
                }
        }
    }

    fun clearRegistered() {
        _uiState.update { it.copy(registeredDojo = null) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrandMasterDojoRegisterScreen(
    preselectedMasterUserId: String? = null,
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterDojoRegisterViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var dojoName by rememberSaveable { mutableStateOf("") }
    var selectedMasterId by rememberSaveable { mutableStateOf(preselectedMasterUserId.orEmpty()) }
    var masterDropdownOpen by remember { mutableStateOf(false) }
    var entryFee by rememberSaveable { mutableStateOf("") }
    var monthlyFee by rememberSaveable { mutableStateOf("") }
    var googleMapsUrl by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var longitude by rememberSaveable { mutableStateOf<Double?>(null) }
    var address by rememberSaveable { mutableStateOf("") }
    var contactNumber by rememberSaveable { mutableStateOf("") }
    val selectedDays = remember { mutableStateListOf("Saturday", "Sunday") }
    val additionalInstructors = remember { mutableStateListOf<DojoInstructorRequestDto>() }
    var showAddInstructorDialog by remember { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedMasterName = state.masters.firstOrNull { it.userId == selectedMasterId }?.fullName
        ?: state.masters.firstOrNull()?.also {
            if (selectedMasterId.isBlank()) selectedMasterId = it.userId
        }?.fullName
        ?: "Select Primary Master"

    fun captureCurrentLocation() {
        val loc = readBestLocation(context)
        if (loc != null) {
            latitude = loc.latitude
            longitude = loc.longitude
            googleMapsUrl = "https://maps.google.com/?q=${loc.latitude},${loc.longitude}"
            validationError = null
        } else {
            validationError = "Could not read GPS fix. Paste a Google Maps share URL or open Maps to copy it."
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
            validationError = "Location permission declined. Paste the Google Maps share URL manually."
        }
    }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Register Dojo",
                subtitle = "Submitted as Pending Grand Master Approval",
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
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Dojo Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = dojoName,
                            onValueChange = { dojoName = it },
                            label = { Text("Dojo Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { masterDropdownOpen = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Primary Instructor: $selectedMasterName")
                            }
                            DropdownMenu(
                                expanded = masterDropdownOpen,
                                onDismissRequest = { masterDropdownOpen = false },
                            ) {
                                state.masters.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text("${m.fullName} (${m.qualification ?: "Master"})") },
                                        onClick = {
                                            selectedMasterId = m.userId
                                            val masterPhone = m.phone
                                            if (contactNumber.isBlank() && !masterPhone.isNullOrBlank()) {
                                                contactNumber = masterPhone
                                            }
                                            masterDropdownOpen = false
                                        },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = contactNumber,
                            onValueChange = { contactNumber = it },
                            label = { Text("Contact Number *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = entryFee,
                                onValueChange = { entryFee = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Entry Fee (₹) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = monthlyFee,
                                onValueChange = { monthlyFee = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Monthly Fee (₹) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Classes Per Week *", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WEEKDAYS.forEach { day ->
                                val isSelected = selectedDays.contains(day)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) selectedDays.remove(day) else selectedDays.add(day)
                                    },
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
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Google Maps Location *", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (fine || coarse) {
                                        captureCurrentLocation()
                                    } else {
                                        locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share Current")
                            }
                            OutlinedButton(
                                onClick = {
                                    val target = googleMapsUrl.ifBlank { "geo:0,0?q=${Uri.encode(dojoName.ifBlank { "Chennai" })}" }
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open Maps")
                            }
                        }
                        OutlinedTextField(
                            value = googleMapsUrl,
                            onValueChange = { googleMapsUrl = it },
                            label = { Text("Google Maps Share URL *") },
                            modifier = Modifier.fillMaxWidth(),
                        )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Additional Instructors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { showAddInstructorDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Add Instructor")
                            }
                        }
                        if (additionalInstructors.isEmpty()) {
                            Text("No additional instructors added yet.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        } else {
                            additionalInstructors.forEachIndexed { idx, inst ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(inst.fullName, fontWeight = FontWeight.SemiBold)
                                        Text("${inst.beltRank ?: "Instructor"} • ${inst.experienceYears ?: 0} yrs", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                    IconButton(onClick = { additionalInstructors.removeAt(idx) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove instructor")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                (validationError ?: state.error)?.let { err ->
                    Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        val entryVal = entryFee.toDoubleOrNull()
                        val monthlyVal = monthlyFee.toDoubleOrNull()
                        when {
                            dojoName.isBlank() -> validationError = "Dojo Name is required"
                            selectedMasterId.isBlank() -> validationError = "Please select a Primary Master"
                            selectedDays.isEmpty() -> validationError = "Select at least one class day"
                            entryVal == null -> validationError = "Entry Fee is required"
                            monthlyVal == null -> validationError = "Monthly Fee is required"
                            googleMapsUrl.isBlank() -> validationError = "Google Maps URL is required"
                            contactNumber.trim().length < 7 -> validationError = "Valid Contact Number is required"
                            else -> {
                                validationError = null
                                viewModel.registerDojo(
                                    RegisterDojoRequestDto(
                                        dojoName = dojoName.trim(),
                                        primaryMasterUserId = selectedMasterId,
                                        classDays = selectedDays.toList(),
                                        entryFeeInr = entryVal,
                                        monthlyFeeInr = monthlyVal,
                                        googleMapsUrl = googleMapsUrl.trim(),
                                        latitude = latitude,
                                        longitude = longitude,
                                        address = address.trim().ifBlank { null },
                                        contactNumber = contactNumber.trim(),
                                        additionalInstructors = additionalInstructors.toList(),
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
                        text = if (state.isSubmitting) "Submitting for GM Approval..." else "Register Dojo",
                        fontWeight = FontWeight.Bold,
                    )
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
                    OutlinedTextField(value = instPhone, onValueChange = { instPhone = it }, label = { Text("Phone Number") })
                    OutlinedTextField(value = instBelt, onValueChange = { instBelt = it }, label = { Text("Dan / Belt Rank") })
                    OutlinedTextField(
                        value = instExp,
                        onValueChange = { instExp = it.filter(Char::isDigit) },
                        label = { Text("Years of Experience") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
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
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddInstructorDialog = false }) { Text("Cancel") }
            },
        )
    }

    state.registeredDojo?.let { created ->
        AlertDialog(
            onDismissRequest = { viewModel.clearRegistered() },
            title = { Text("Dojo Registered") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${created.dojoName} (${created.dojoCode})", fontWeight = FontWeight.Bold)
                    Text("Primary Master: ${created.primaryMasterName}")
                    Text("Status: Pending Grand Master Approval")
                    Text("An approval request and notification have been sent to the Grand Master.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearRegistered()
                        onNavigateBack()
                    },
                ) {
                    Text("Done")
                }
            },
        )
    }
}

@SuppressLint("MissingPermission")
private fun readBestLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    var best: Location? = null
    for (provider in lm.getProviders(true)) {
        val c = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
        if (best == null || c.accuracy < best.accuracy) best = c
    }
    return best
}
