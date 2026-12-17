package com.koms.app.feature.masterportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.MasterCertificate
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MasterAchievementsCertificatesScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterAchievementsCertificatesViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadAll(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var previewCert by remember { mutableStateOf<MasterCertificate?>(null) }

    var selectedStudentId by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var subtitleOrCategory by remember { mutableStateOf("") }
    var descriptionOrDate by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Achievements & Certificates",
                subtitle = "Official dojo honours",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    title = ""
                    subtitleOrCategory = ""
                    descriptionOrDate = if (selectedTab == 1) {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    } else ""
                    showCreateDialog = true
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = if (selectedTab == 0) "Award achievement" else "Issue certificate")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Achievements") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Certificates") })
            }

            state.actionMessage?.let { msg ->
                Surface(
                    color = KomsSuccessContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(msg, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                }
            }
            state.actionError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }

            if (selectedTab == 0) {
                when (val resource = state.achievementsResource) {
                    is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading achievements...")
                    is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadAll(dojoId) })
                    is AsyncResource.Success -> {
                        if (resource.data.isEmpty()) {
                            KomsEmptyState(
                                title = "No achievements awarded",
                                message = "Tap + to award an official dojo achievement.",
                                icon = Icons.Default.EmojiEvents,
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(resource.data, key = { it.id }) { ach ->
                                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(ach.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text("${ach.studentName} (${ach.membershipNumber})", style = MaterialTheme.typography.bodySmall)
                                            ach.category?.let { Text("Category: $it", style = MaterialTheme.typography.labelMedium) }
                                            ach.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                when (val resource = state.certificatesResource) {
                    is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading certificates...")
                    is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadAll(dojoId) })
                    is AsyncResource.Success -> {
                        if (resource.data.isEmpty()) {
                            KomsEmptyState(
                                title = "No certificates issued",
                                message = "Tap + to issue an official backend-numbered certificate.",
                                icon = Icons.Default.WorkspacePremium,
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(resource.data, key = { it.id }) { cert ->
                                    Card(
                                        onClick = { previewCert = cert },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(cert.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text("${cert.studentName} (${cert.membershipNumber})", style = MaterialTheme.typography.bodySmall)
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(cert.certificateNumber, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                                Text(cert.issuedDate, style = MaterialTheme.typography.labelMedium)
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

    if (showCreateDialog) {
        var studentMenu by remember { mutableStateOf(false) }
        val chosen = state.students.firstOrNull { it.membershipId == selectedStudentId }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (selectedTab == 0) "Award Achievement" else "Issue Official Certificate") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsSecondaryButton(
                        text = chosen?.let { "${it.fullName} (${it.membershipNumber})" } ?: "Select Student *",
                        onClick = { studentMenu = true },
                    )
                    DropdownMenu(expanded = studentMenu, onDismissRequest = { studentMenu = false }) {
                        state.students.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.fullName} (${st.membershipNumber})") },
                                onClick = {
                                    selectedStudentId = st.membershipId
                                    studentMenu = false
                                },
                            )
                        }
                    }
                    KomsTextField(title, { title = it }, "Title *")
                    KomsTextField(
                        subtitleOrCategory,
                        { subtitleOrCategory = it },
                        if (selectedTab == 0) "Category (e.g. TOURNAMENT)" else "Issued For (e.g. Yellow Belt Grading)",
                    )
                    KomsTextField(
                        descriptionOrDate,
                        { descriptionOrDate = it },
                        if (selectedTab == 0) "Description" else "Issue Date (YYYY-MM-DD) *",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        if (selectedTab == 0) {
                            viewModel.awardAchievement(dojoId, selectedStudentId, title, subtitleOrCategory, descriptionOrDate)
                        } else {
                            viewModel.issueCertificate(dojoId, selectedStudentId, title, subtitleOrCategory, descriptionOrDate)
                        }
                    },
                ) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    previewCert?.let { cert ->
        AlertDialog(
            onDismissRequest = { previewCert = null },
            title = { Text("Official Certificate Record") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(cert.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Number: ${cert.certificateNumber}")
                    Text("Recipient: ${cert.studentName} (${cert.membershipNumber})")
                    cert.issuedFor?.let { Text("Awarded For: $it") }
                    Text("Issue Date: ${cert.issuedDate}")
                }
            },
            confirmButton = {
                TextButton(onClick = { previewCert = null }) { Text("Close") }
            },
        )
    }
}
