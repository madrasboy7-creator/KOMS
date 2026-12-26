package com.koms.app.feature.studentportal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsRemoteImage
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsStudentBottomNavigation
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.components.ReportSummaryCard
import com.koms.app.ui.components.StudentBottomTab
import com.koms.app.ui.components.StudentQuickActionCard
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
    val context = LocalContext.current

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "My KOMS Profile",
                subtitle = "Student Biodata & Official Exports",
                onNavigateBack = onNavigateBack,
                actions = {
                    val hasData = state.resource is AsyncResource.Success
                    if (hasData && !state.isEditing) {
                        IconButton(onClick = { viewModel.onEvent(StudentProfileEvent.StartEditing) }) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit permitted contacts")
                        }
                    }
                    IconButton(onClick = { viewModel.onEvent(StudentProfileEvent.Refresh) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh profile")
                    }
                },
            )
        },
        bottomBar = {
            KomsStudentBottomNavigation(
                selectedTab = StudentBottomTab.PROFILE,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        when (val resource = state.resource) {
            AsyncResource.Idle, AsyncResource.Loading -> {
                KomsLoadingState("Loading your student profile...", Modifier.padding(innerPadding))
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
                val p = payload.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (payload.isFromCache) {
                        item {
                            KomsCachedDataBanner(
                                lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                onRefresh = { viewModel.onEvent(StudentProfileEvent.Refresh) },
                            )
                        }
                    }

                    state.saveSuccessMessage?.let { msg ->
                        item {
                            Surface(color = KomsSuccessContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(msg, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }

                    state.saveError?.let { err ->
                        item {
                            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!p.photoUrl.isNullOrBlank()) {
                                        KomsRemoteImage(imageUrl = p.photoUrl, contentDescription = p.fullName, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Text(p.fullName.take(2).uppercase(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(p.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("${p.membershipNumber} • ${p.currentBeltRank?.name ?: "Unranked"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                    MasterStatusBadge(status = p.membershipStatus)
                                }
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KomsPrimaryButton("Profile PDF", { viewModel.exportProfilePdf(context, p) }, Modifier.weight(1f))
                            KomsSecondaryButton("ID Card PDF", { viewModel.exportIdCardPdf(context, p) }, Modifier.weight(1f))
                        }
                    }

                    if (state.isEditing) {
                        item {
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Edit Permitted Contact Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    KomsTextField(state.editPhone, { viewModel.onEvent(StudentProfileEvent.PhoneChanged(it)) }, "Phone", errorMessage = state.phoneError)
                                    KomsTextField(state.editPrimaryWhatsapp, { viewModel.onEvent(StudentProfileEvent.PrimaryWhatsappChanged(it)) }, "Primary WhatsApp Mobile")
                                    KomsTextField(state.editAlternatePhone, { viewModel.onEvent(StudentProfileEvent.AlternatePhoneChanged(it)) }, "Alternate Mobile")
                                    KomsTextField(state.editEmail, { viewModel.onEvent(StudentProfileEvent.EmailChanged(it)) }, "Email Address", errorMessage = state.emailError)
                                    KomsTextField(state.editResidentialAddress, { viewModel.onEvent(StudentProfileEvent.ResidentialAddressChanged(it)) }, "Residential Address", singleLine = false, minLines = 2)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        KomsSecondaryButton("Cancel", { viewModel.onEvent(StudentProfileEvent.CancelEditing) }, Modifier.weight(1f))
                                        KomsPrimaryButton("Save", { viewModel.onEvent(StudentProfileEvent.SaveChanges) }, Modifier.weight(1f), isLoading = state.isSaving)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        ReportSummaryCard(
                            title = "Personal Details",
                            rows = listOf(
                                "DOB / Age" to "${p.dateOfBirth ?: "—"} ${p.ageYears?.let { "($it yrs)" } ?: ""}".trim(),
                                "Gender / Blood Group" to "${p.gender ?: "—"} / ${p.bloodGroup ?: "—"}",
                                "Father / Mother" to "${p.fatherName ?: "—"} / ${p.motherName ?: "—"}",
                                "Primary WhatsApp" to (p.primaryWhatsapp ?: p.phone ?: "—"),
                                "Alternate Phone" to (p.alternatePhone ?: "—"),
                                "Email" to p.email,
                                "Residential Address" to (p.residentialAddress ?: "—"),
                            ),
                        )
                    }

                    item {
                        ReportSummaryCard(
                            title = "Karate & Dojo Assignment",
                            rows = listOf(
                                "Organisation" to p.organisationName,
                                "Dojo / Branch" to "${p.dojoName} (${p.branchCode ?: p.dojoCode})",
                                "Location" to p.dojoLocation.ifBlank { "—" },
                                "Assigned Master" to (p.assignedMasterName ?: "—"),
                                "Assigned Senior" to (p.assignedSeniorName ?: "—"),
                                "Karate Style" to (p.karateStyleName ?: "—"),
                                "Current Belt / Dan-Kyu" to "${p.currentBeltRank?.name ?: "Unranked"} ${p.danKyuGrade?.let { "($it)" } ?: ""}".trim(),
                                "Prev / Next Grading" to "${p.previousGradingDate ?: "—"} / ${p.nextGradingEligibleDate ?: "—"}",
                                "Training Batch" to "${p.trainingBatchName ?: "Unassigned"} ${p.trainingBatchSchedule?.let { "($it)" } ?: ""}".trim(),
                                "Date of Joining" to (p.dateOfJoining ?: p.joinedAtIso.take(10)),
                            ),
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                StudentQuickActionCard(title = "Certificates", subtitle = "Downloads & awards", icon = Icons.Default.WorkspacePremium, onClick = onNavigateToCertificates, modifier = Modifier.weight(1f))
                                StudentQuickActionCard(title = "Events", subtitle = "Tournaments & camp", icon = Icons.Default.Event, onClick = onNavigateToEventsTournaments, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                StudentQuickActionCard(title = "Notices", subtitle = "Dojo announcements", icon = Icons.Default.Campaign, onClick = onNavigateToAnnouncements, modifier = Modifier.weight(1f))
                                StudentQuickActionCard(title = "Alerts", subtitle = "Notifications", icon = Icons.Default.Notifications, onClick = onNavigateToNotifications, modifier = Modifier.weight(1f))
                            }
                            StudentQuickActionCard(title = "Settings & Security", subtitle = "Password, 2FA & theme", icon = Icons.Default.Settings, onClick = onNavigateToSettings, modifier = Modifier.fillMaxWidth())
                        }
                    }

                    item {
                        KomsSecondaryButton(text = "Sign Out", onClick = onSignOut)
                    }
                }
            }
        }
    }
}
