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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.components.ReportSummaryCard
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer

@Composable
fun MasterReportsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterOperationsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadReports(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Reports",
                subtitle = "Strict dojo-scoped analytics",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KomsTextField(
                    value = from,
                    onValueChange = { from = it },
                    label = "From (YYYY-MM-DD)",
                    modifier = Modifier.weight(1f),
                )
                KomsTextField(
                    value = to,
                    onValueChange = { to = it },
                    label = "To (YYYY-MM-DD)",
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { viewModel.loadReports(dojoId, from, to) }) {
                    Text("Apply")
                }
            }

            when (val resource = state.reportsResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Generating dojo reports...")
                is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadReports(dojoId) })
                is AsyncResource.Success -> {
                    val r = resource.data
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            ReportSummaryCard(
                                title = "Student Membership Report",
                                icon = Icons.Default.Groups,
                                rows = listOf(
                                    "Total Registered" to r.totalRegisteredStudents.toString(),
                                    "Active Students" to r.activeStudents.toString(),
                                    "Suspended" to r.suspendedStudents.toString(),
                                    "Inactive" to r.inactiveStudents.toString(),
                                ),
                            )
                        }
                        item {
                            ReportSummaryCard(
                                title = "Attendance Report",
                                icon = Icons.Default.EventAvailable,
                                rows = listOf(
                                    "Total Attendance Marks" to r.totalAttendanceRecords.toString(),
                                    "Present / Late Marks" to r.presentOrLateRecords.toString(),
                                    "Attendance Rate" to "${r.attendancePercentage}%",
                                ),
                            )
                        }
                        item {
                            ReportSummaryCard(
                                title = "Manual INR Fee Collection Report",
                                icon = Icons.Default.CurrencyRupee,
                                rows = listOf(
                                    "Total Assessed" to "₹${r.totalAssessedInr}",
                                    "Total Collected" to "₹${r.totalCollectedInr}",
                                    "Outstanding Balance" to "₹${r.totalOutstandingInr}",
                                ),
                            )
                        }
                        item {
                            ReportSummaryCard(
                                title = "Grading Report",
                                icon = Icons.Default.MilitaryTech,
                                rows = listOf(
                                    "Total Gradings" to r.totalGradings.toString(),
                                    "Passed" to r.passedGradings.toString(),
                                    "Pending / Not Passed" to r.failedOrPendingGradings.toString(),
                                ),
                            )
                        }
                        item {
                            ReportSummaryCard(
                                title = "Events & Tournaments",
                                icon = Icons.Default.EmojiEvents,
                                rows = listOf(
                                    "Dojo Events" to r.totalDojoEvents.toString(),
                                    "Hosted Tournaments" to r.totalHostedTournaments.toString(),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MasterAnnouncementsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterOperationsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadAnnouncements(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(false) }
    var targetAudience by remember { mutableStateOf("ALL") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Announcements",
                subtitle = "Members & public notices",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Publish announcement")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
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

            when (val resource = state.announcementsResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading announcements...")
                is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadAnnouncements(dojoId) })
                is AsyncResource.Success -> {
                    if (resource.data.isEmpty()) {
                        KomsEmptyState(
                            title = "No announcements",
                            message = "Tap + to publish an announcement for dojo members.",
                            icon = Icons.Default.Campaign,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(resource.data, key = { it.id }) { ann ->
                                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(ann.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            MasterStatusBadge(
                                                if (ann.isPublic) "PUBLIC" else ann.targetRole ?: "DOJO",
                                            )
                                        }
                                        Text(ann.body, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            KomsDateFormatter.formatIsoTimestamp(ann.publishedAtIso),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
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
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Publish Dojo Announcement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(title, { title = it }, "Title *")
                    KomsTextField(body, { body = it }, "Message *", singleLine = false, minLines = 3)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL" to "All Dojo", "STUDENT" to "Students", "SENIOR" to "Seniors").forEach { (code, label) ->
                            FilterChip(
                                selected = targetAudience == code,
                                onClick = { targetAudience = code },
                                label = { Text(label) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPublic, onCheckedChange = { isPublic = it })
                        Text("Visible on Public Portal too")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        viewModel.createAnnouncement(
                            dojoId = dojoId,
                            title = title,
                            body = body,
                            isPublic = isPublic,
                            targetRole = targetAudience.takeIf { it != "ALL" },
                        )
                    },
                ) { Text("Publish") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun MasterSettingsAndAuditScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterOperationsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadSettingsAndAudit(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var stateName by remember { mutableStateOf("") }
    var timezone by remember { mutableStateOf("Asia/Kolkata") }
    var graceMinutes by remember { mutableStateOf("15") }
    var allowPublicRegistration by remember { mutableStateOf(true) }

    val loadedSettings = (state.settingsResource as? AsyncResource.Success)?.data
    LaunchedEffect(loadedSettings) {
        loadedSettings?.let {
            address = it.address.orEmpty()
            city = it.city.orEmpty()
            stateName = it.state.orEmpty()
            timezone = it.timezone
            graceMinutes = it.attendanceGraceMinutes.toString()
            allowPublicRegistration = it.allowPublicRegistration
        }
    }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Dojo Settings & Audit Log",
                subtitle = "Permitted config & immutable trail",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            state.actionMessage?.let { msg ->
                item {
                    Surface(color = KomsSuccessContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(msg, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            state.actionError?.let { err ->
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            item {
                when (val sRes = state.settingsResource) {
                    is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading settings...")
                    is AsyncResource.Error -> KomsErrorState(sRes.message, onRetry = { viewModel.loadSettingsAndAudit(dojoId) })
                    is AsyncResource.Success -> {
                        val s = sRes.data
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("${s.name} (${s.code}) • Currency: ${s.currencyCode}", fontWeight = FontWeight.Bold)
                                KomsTextField(address, { address = it }, "Dojo Address")
                                KomsTextField(city, { city = it }, "City")
                                KomsTextField(stateName, { stateName = it }, "State")
                                KomsTextField(timezone, { timezone = it }, "Timezone")
                                KomsTextField(graceMinutes, { graceMinutes = it }, "Attendance Grace Minutes")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Allow Public Student Registration")
                                    Switch(
                                        checked = allowPublicRegistration,
                                        onCheckedChange = { allowPublicRegistration = it },
                                    )
                                }
                                KomsPrimaryButton(
                                    text = "Save Dojo Settings",
                                    onClick = {
                                        viewModel.updateSettings(
                                            dojoId = dojoId,
                                            address = address,
                                            city = city,
                                            stateName = stateName,
                                            timezone = timezone,
                                            graceMinutesText = graceMinutes,
                                            allowPublicRegistration = allowPublicRegistration,
                                        )
                                    },
                                    isLoading = state.isSubmitting,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Dojo Audit Trail (Read-Only)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            when (val auditRes = state.auditLogsResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> {}
                is AsyncResource.Error -> item { Text(auditRes.message, color = MaterialTheme.colorScheme.error) }
                is AsyncResource.Success -> {
                    items(auditRes.data.items, key = { it.id }) { log ->
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(log.action, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${log.entityType} (${log.actorRole ?: "SYSTEM"}) • ${KomsDateFormatter.formatIsoTimestamp(log.createdAtIso)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                log.metadataText?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
