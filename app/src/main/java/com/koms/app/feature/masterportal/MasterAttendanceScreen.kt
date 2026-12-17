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
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.AttendanceSessionCard
import com.koms.app.ui.components.CameraQrScannerView
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MasterAttendanceScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    onOpenSessionDetail: (String) -> Unit,
    viewModel: MasterAttendanceViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadSessions(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var sessionTitle by remember { mutableStateOf("") }
    var sessionDate by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var startTime by remember { mutableStateOf("18:00") }
    var endTime by remember { mutableStateOf("19:30") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Attendance Management",
                subtitle = "Sessions & Digital QR Check-in",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Create attendance session")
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

            when (val resource = state.sessionsResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading sessions...")
                is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadSessions(dojoId) })
                is AsyncResource.Success -> {
                    val sessions = resource.data.data.items
                    if (sessions.isEmpty()) {
                        KomsEmptyState(
                            title = "No attendance sessions",
                            message = "Tap + to create a training session for your dojo.",
                            icon = Icons.Default.EventAvailable,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (resource.data.isFromCache) {
                                item {
                                    KomsCachedDataBanner(
                                        resource.data.lastSyncedEpochMs,
                                        onRefresh = { viewModel.loadSessions(dojoId) },
                                    )
                                }
                            }
                            items(sessions, key = { it.id }) { session ->
                                AttendanceSessionCard(
                                    session = session,
                                    onClick = { onOpenSessionDetail(session.id) },
                                )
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
            title = { Text("Create Attendance Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(sessionTitle, { sessionTitle = it }, "Session Title *", placeholder = "Evening Kata & Kumite")
                    KomsTextField(sessionDate, { sessionDate = it }, "Date (YYYY-MM-DD) *")
                    KomsTextField(startTime, { startTime = it }, "Start Time (HH:mm)")
                    KomsTextField(endTime, { endTime = it }, "End Time (HH:mm)")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        viewModel.createSession(dojoId, sessionTitle, sessionDate, startTime, endTime)
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun MasterAttendanceSessionDetailScreen(
    dojoId: String,
    sessionId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterAttendanceViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId, sessionId) { viewModel.loadSessionDetail(dojoId, sessionId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showScanner by remember { mutableStateOf(false) }
    var manualQrToken by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Session Check-in",
                subtitle = "QR verification & manual marking",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { padding ->
        when (val detail = state.detailResource) {
            is AsyncResource.Loading, is AsyncResource.Idle ->
                KomsLoadingState("Loading session roster...", modifier = Modifier.padding(padding))
            is AsyncResource.Error ->
                KomsErrorState(
                    detail.message,
                    onRetry = { viewModel.loadSessionDetail(dojoId, sessionId) },
                    modifier = Modifier.padding(padding),
                )
            is AsyncResource.Success -> {
                val session = detail.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(session.sessionTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("${session.sessionDate} ${listOfNotNull(session.startTime, session.endTime).joinToString(" - ")}")
                                KomsSecondaryButton(
                                    text = if (showScanner) "Hide QR Camera Scanner" else "Scan Student QR ID",
                                    onClick = { showScanner = !showScanner },
                                )
                            }
                        }
                    }

                    if (showScanner) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CameraQrScannerView(
                                    isProcessing = state.isSubmitting,
                                    onQrScanned = { token -> viewModel.checkInWithQr(dojoId, sessionId, token) },
                                )
                                KomsTextField(
                                    value = manualQrToken,
                                    onValueChange = { manualQrToken = it },
                                    label = "Or paste signed QR payload",
                                    leadingIcon = Icons.Default.QrCodeScanner,
                                )
                                KomsPrimaryButton(
                                    text = "Verify & Check In QR Token",
                                    onClick = { viewModel.checkInWithQr(dojoId, sessionId, manualQrToken) },
                                    isLoading = state.isSubmitting,
                                )
                            }
                        }
                    }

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
                        Text(
                            text = "Dojo Roster (${session.roster.size} active students)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    items(session.roster, key = { it.membershipId }) { entry ->
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${entry.studentName} (${entry.membershipNumber})", fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("PRESENT", "LATE", "ABSENT", "EXCUSED").forEach { st ->
                                        FilterChip(
                                            selected = entry.status == st,
                                            onClick = { viewModel.markStudent(dojoId, sessionId, entry.membershipId, st) },
                                            label = { Text(st) },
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
}
