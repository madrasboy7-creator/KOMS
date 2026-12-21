package com.koms.app.feature.studentportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsStudentBottomNavigation
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.ProfileInfoLine
import com.koms.app.ui.components.StudentBottomTab
import com.koms.app.ui.components.StudentProfileCard
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer

@Composable
fun StudentProfileScreen(
    onNavigateBack: () -> Unit,
    onTabSelected: (StudentBottomTab) -> Unit = {},
    onNavigateToEventsTournaments: () -> Unit = {},
    onNavigateToCertificates: () -> Unit = {},
    onNavigateToAnnouncements: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onSignOut: () -> Unit,
    viewModel: StudentProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        bottomBar = {
            KomsStudentBottomNavigation(
                selectedTab = StudentBottomTab.PROFILE,
                onTabSelected = onTabSelected,
            )
        },
        topBar = {
            KomsTopBar(
                title = "My Profile",
                onNavigateBack = onNavigateBack,
                actions = {
                    if (!state.isEditing && state.resource is AsyncResource.Success) {
                        IconButton(onClick = { viewModel.onEvent(StudentProfileEvent.StartEditing) }) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit profile")
                        }
                    }
                    IconButton(onClick = { viewModel.onEvent(StudentProfileEvent.Refresh) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh profile")
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState(
                    message = "Loading student profile...",
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Error -> {
                KomsErrorState(
                    message = resource.message,
                    onRetry = { viewModel.onEvent(StudentProfileEvent.Refresh) },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            is AsyncResource.Success -> {
                val payload = resource.data
                val profile = payload.data

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (payload.isFromCache) {
                        item {
                            KomsCachedDataBanner(
                                lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                onRefresh = { viewModel.onEvent(StudentProfileEvent.Refresh) },
                            )
                        }
                    }

                    if (!state.saveSuccessMessage.isNullOrBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = KomsSuccessContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = state.saveSuccessMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = KomsSuccess,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }

                    item {
                        StudentProfileCard(profile = profile)
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("Contact Details", style = MaterialTheme.typography.titleMedium)

                                if (state.isEditing) {
                                    KomsTextField(
                                        value = state.editEmail,
                                        onValueChange = { viewModel.onEvent(StudentProfileEvent.EmailChanged(it)) },
                                        label = "Email Address",
                                        leadingIcon = Icons.Default.Email,
                                        errorMessage = state.emailError,
                                        enabled = !state.isSaving,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    )
                                    KomsTextField(
                                        value = state.editPhone,
                                        onValueChange = { viewModel.onEvent(StudentProfileEvent.PhoneChanged(it)) },
                                        label = "Contact Number",
                                        leadingIcon = Icons.Default.Phone,
                                        errorMessage = state.phoneError,
                                        enabled = !state.isSaving,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    )
                                    if (!state.saveError.isNullOrBlank()) {
                                        Text(
                                            text = state.saveError.orEmpty(),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                    KomsPrimaryButton(
                                        text = if (state.isSaving) "Saving..." else "Save Changes",
                                        onClick = { viewModel.onEvent(StudentProfileEvent.SaveChanges) },
                                        isLoading = state.isSaving,
                                    )
                                    KomsSecondaryButton(
                                        text = "Cancel",
                                        onClick = { viewModel.onEvent(StudentProfileEvent.CancelEditing) },
                                        enabled = !state.isSaving,
                                    )
                                } else {
                                    ProfileInfoLine("Email Address", profile.email)
                                    ProfileInfoLine("Contact Number", profile.phone ?: "Not set")
                                    profile.dateOfBirth?.let { ProfileInfoLine("Date of Birth", it) }
                                    profile.guardianName?.let { ProfileInfoLine("Parent / Guardian", it) }
                                    profile.previousExperience?.let { ProfileInfoLine("Previous Experience", it) }

                                    KomsSecondaryButton(
                                        text = "Edit Contact Info",
                                        onClick = { viewModel.onEvent(StudentProfileEvent.StartEditing) },
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Organisation-controlled fields (membership status, assigned dojo, student ID, and belt rank) can only be updated by your Dojo Master.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "More Student Modules",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                KomsSecondaryButton(text = "Events & Tournaments", onClick = onNavigateToEventsTournaments)
                                KomsSecondaryButton(text = "Certificates Gallery", onClick = onNavigateToCertificates)
                                KomsSecondaryButton(text = "Announcements", onClick = onNavigateToAnnouncements)
                                KomsSecondaryButton(text = "Notifications Centre", onClick = onNavigateToNotifications)
                                KomsSecondaryButton(text = "Settings & Preferences", onClick = onNavigateToSettings)
                            }
                        }
                    }

                    item {
                        KomsSecondaryButton(
                            text = "Sign Out",
                            onClick = onSignOut,
                        )
                    }
                }
            }
        }
    }
}
