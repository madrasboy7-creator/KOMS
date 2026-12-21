package com.koms.app.feature.publicportal

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.domain.model.StudentApplicationConfirmation
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.RegistrationFormField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentRegistrationScreen(
    onNavigateBack: () -> Unit,
    onSubmitted: (StudentApplicationConfirmation) -> Unit,
    viewModel: StudentRegistrationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var dojoMenuExpanded by remember { mutableStateOf(false) }
    var regModeTab by rememberSaveable { mutableIntStateOf(0) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        viewModel.onEvent(StudentRegistrationEvent.PhotoChanged(uri?.toString()))
    }

    LaunchedEffect(state.confirmation) {
        state.confirmation?.let { confirmation ->
            onSubmitted(confirmation)
        }
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Student Registration",
                subtitle = "Application for Dojo Master review",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        if (state.isLoadingDojos && state.availableDojos.isEmpty()) {
            KomsLoadingState(
                message = "Loading active dojos...",
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrimaryTabRow(selectedTabIndex = regModeTab) {
                Tab(selected = regModeTab == 0, onClick = { regModeTab = 0 }, text = { Text("New Student") })
                Tab(selected = regModeTab == 1, onClick = { regModeTab = 1 }, text = { Text("Existing Transfer") })
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Submitting this application sends your request to the selected Dojo Master. Student membership activates only after Master approval.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(14.dp),
                )
            }

            if (!state.dojosLoadError.isNullOrBlank() && state.availableDojos.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = state.dojosLoadError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        TextButton(onClick = { viewModel.onEvent(StudentRegistrationEvent.RetryLoadDojos) }) {
                            Text("Retry loading dojos")
                        }
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = dojoMenuExpanded,
                onExpandedChange = {
                    if (state.availableDojos.isNotEmpty() && !state.isSubmitting) {
                        dojoMenuExpanded = !dojoMenuExpanded
                    }
                },
            ) {
                OutlinedTextField(
                    value = state.selectedDojoName.ifBlank { "Select a Dojo *" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Target Dojo *") },
                    isError = !state.dojoError.isNullOrBlank(),
                    supportingText = state.dojoError?.let { err ->
                        { Text(err, color = MaterialTheme.colorScheme.error) }
                    },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dojoMenuExpanded) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(
                    expanded = dojoMenuExpanded,
                    onDismissRequest = { dojoMenuExpanded = false },
                ) {
                    state.availableDojos.forEach { dojo ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(dojo.name, style = MaterialTheme.typography.bodyLarge)
                                    if (dojo.formattedLocation.isNotBlank()) {
                                        Text(
                                            dojo.formattedLocation,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                viewModel.onEvent(StudentRegistrationEvent.SelectDojo(dojo))
                                dojoMenuExpanded = false
                            },
                        )
                    }
                }
            }

            RegistrationFormField(
                value = state.applicantName,
                onValueChange = { viewModel.onEvent(StudentRegistrationEvent.NameChanged(it)) },
                label = "Applicant Full Name",
                required = true,
                leadingIcon = Icons.Default.Person,
                errorMessage = state.nameError,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
            )

            RegistrationFormField(
                value = state.applicantEmail,
                onValueChange = { viewModel.onEvent(StudentRegistrationEvent.EmailChanged(it)) },
                label = "Email Address",
                required = true,
                placeholder = "applicant@example.com",
                leadingIcon = Icons.Default.Email,
                errorMessage = state.emailError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
            )

            RegistrationFormField(
                value = state.applicantPhone,
                onValueChange = { viewModel.onEvent(StudentRegistrationEvent.PhoneChanged(it)) },
                label = "Mobile / Phone Number",
                required = true,
                placeholder = "+91 9876543210",
                leadingIcon = Icons.Default.Phone,
                errorMessage = state.phoneError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next,
                ),
            )

            RegistrationFormField(
                value = state.dateOfBirth,
                onValueChange = { viewModel.onEvent(StudentRegistrationEvent.DateOfBirthChanged(it)) },
                label = "Date of Birth",
                required = false,
                placeholder = "YYYY-MM-DD",
                helperText = buildString {
                    append("YYYY-MM-DD")
                    state.calculatedAge?.let { append(" • Calculated Age: $it yrs") }
                },
                leadingIcon = Icons.Default.Cake,
                errorMessage = state.dateOfBirthError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
            )

            if (regModeTab == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RegistrationFormField(
                        value = state.gender,
                        onValueChange = { viewModel.onEvent(StudentRegistrationEvent.GenderChanged(it)) },
                        label = "Gender",
                        required = false,
                        placeholder = "Male / Female",
                        modifier = Modifier.weight(1f),
                    )
                    RegistrationFormField(
                        value = state.bloodGroup,
                        onValueChange = { viewModel.onEvent(StudentRegistrationEvent.BloodGroupChanged(it)) },
                        label = "Blood Group",
                        required = false,
                        placeholder = "O+, A+, B+",
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RegistrationFormField(
                        value = state.fatherName,
                        onValueChange = { viewModel.onEvent(StudentRegistrationEvent.FatherNameChanged(it)) },
                        label = "Father's Name",
                        required = false,
                        modifier = Modifier.weight(1f),
                    )
                    RegistrationFormField(
                        value = state.motherName,
                        onValueChange = { viewModel.onEvent(StudentRegistrationEvent.MotherNameChanged(it)) },
                        label = "Mother's Name",
                        required = false,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RegistrationFormField(
                        value = state.whatsappNumber,
                        onValueChange = { viewModel.onEvent(StudentRegistrationEvent.WhatsappChanged(it)) },
                        label = "WhatsApp Number",
                        required = false,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f),
                    )
                    RegistrationFormField(
                        value = state.alternateNumber,
                        onValueChange = { viewModel.onEvent(StudentRegistrationEvent.AlternatePhoneChanged(it)) },
                        label = "Alternate Number",
                        required = false,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f),
                    )
                }
                RegistrationFormField(
                    value = state.address,
                    onValueChange = { viewModel.onEvent(StudentRegistrationEvent.AddressChanged(it)) },
                    label = "Residential Address",
                    required = false,
                    leadingIcon = Icons.Default.Home,
                    singleLine = false,
                    minLines = 2,
                )
                OutlinedButton(
                    onClick = { photoPicker.launch("image/*") },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    androidx.compose.material3.Icon(Icons.Default.AddAPhoto, contentDescription = null)
                    Text(if (state.profilePhotoUri != null) "  Profile Photo Selected (Change)" else "  Upload Profile Photograph")
                }
            } else {
                RegistrationFormField(
                    value = state.transferReason,
                    onValueChange = { viewModel.onEvent(StudentRegistrationEvent.TransferReasonChanged(it)) },
                    label = "Transfer Reason (Existing Student)",
                    required = false,
                    placeholder = "Sign in as existing student to preserve your history & transfer",
                    singleLine = false,
                    minLines = 2,
                )
            }

            RegistrationFormField(
                value = state.guardianName,
                onValueChange = { viewModel.onEvent(StudentRegistrationEvent.GuardianNameChanged(it)) },
                label = "Parent / Guardian Name",
                required = state.isMinor,
                leadingIcon = Icons.Default.FamilyRestroom,
                errorMessage = state.guardianError,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
            )

            RegistrationFormField(
                value = state.previousExperience,
                onValueChange = {
                    viewModel.onEvent(StudentRegistrationEvent.PreviousExperienceChanged(it))
                },
                label = "Previous Karate Experience",
                required = false,
                placeholder = "Optional: style, years practiced, prior rank",
                leadingIcon = Icons.Default.SportsMartialArts,
                singleLine = false,
                minLines = 3,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            )

            if (!state.submissionError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.submissionError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            KomsPrimaryButton(
                text = when {
                    state.isSubmitting -> "Submitting..."
                    regModeTab == 1 -> "Request Dojo Transfer"
                    else -> "Submit Application"
                },
                onClick = {
                    if (regModeTab == 1) {
                        viewModel.onEvent(StudentRegistrationEvent.SubmitTransfer)
                    } else {
                        viewModel.onEvent(StudentRegistrationEvent.Submit)
                    }
                },
                enabled = state.availableDojos.isNotEmpty() || state.selectedDojoId.isNotBlank(),
                isLoading = state.isSubmitting,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
