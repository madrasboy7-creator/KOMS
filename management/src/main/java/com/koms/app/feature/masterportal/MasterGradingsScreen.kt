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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.MasterStatusBadge
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MasterGradingsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterGradingsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadGradings(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showRecordDialog by remember { mutableStateOf(false) }
    var selectedStudentId by remember { mutableStateOf("") }
    var selectedBeltId by remember { mutableStateOf("") }
    var gradingDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var passed by remember { mutableStateOf(true) }
    var remarks by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Belt & Grading",
                subtitle = "Organisation grading structures",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showRecordDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Record grading")
            }
        },
    ) { padding ->
        when (val resource = state.overviewResource) {
            is AsyncResource.Loading, is AsyncResource.Idle ->
                KomsLoadingState("Loading grading data...", modifier = Modifier.padding(padding))
            is AsyncResource.Error ->
                KomsErrorState(resource.message, onRetry = { viewModel.loadGradings(dojoId) }, modifier = Modifier.padding(padding))
            is AsyncResource.Success -> {
                val overview = resource.data.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (resource.data.isFromCache) {
                        item { KomsCachedDataBanner(resource.data.lastSyncedEpochMs, onRefresh = { viewModel.loadGradings(dojoId) }) }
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
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Students by Current Belt", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                overview.beltDistribution.forEach { dist ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(dist.beltName)
                                        Text("${dist.studentCount} students", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Grading History (${overview.history.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    items(overview.history, key = { it.id }) { item ->
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${item.studentName} (${item.membershipNumber})", fontWeight = FontWeight.SemiBold)
                                    MasterStatusBadge(if (item.passed) "PASSED" else "PENDING")
                                }
                                Text("${item.karateStyleName}: ${item.fromBeltName ?: "-"} -> ${item.toBeltName}")
                                Text("Date: ${item.gradingDate}", style = MaterialTheme.typography.bodySmall)
                                item.remarks?.let { Text("Remarks: $it", style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRecordDialog) {
        val overview = (state.overviewResource as? AsyncResource.Success)?.data?.data
        var studentMenu by remember { mutableStateOf(false) }
        var beltMenu by remember { mutableStateOf(false) }
        val chosenStudent = state.students.firstOrNull { it.membershipId == selectedStudentId }
        val chosenBelt = overview?.beltCatalog?.firstOrNull { it.id == selectedBeltId }

        AlertDialog(
            onDismissRequest = { showRecordDialog = false },
            title = { Text("Record Official Grading") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsSecondaryButton(
                        text = chosenStudent?.let { "${it.fullName} (${it.membershipNumber})" } ?: "Select Student *",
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

                    KomsSecondaryButton(
                        text = chosenBelt?.let { "${it.karateStyleName}: ${it.name}" } ?: "Select Awarded Belt *",
                        onClick = { beltMenu = true },
                    )
                    DropdownMenu(expanded = beltMenu, onDismissRequest = { beltMenu = false }) {
                        overview?.beltCatalog.orEmpty().forEach { belt ->
                            DropdownMenuItem(
                                text = { Text("${belt.karateStyleName} - ${belt.name}") },
                                onClick = {
                                    selectedBeltId = belt.id
                                    beltMenu = false
                                },
                            )
                        }
                    }

                    KomsTextField(gradingDate, { gradingDate = it }, "Grading Date (YYYY-MM-DD) *")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = passed, onCheckedChange = { passed = it })
                        Text("Examination Passed (Promotes Belt)")
                    }
                    KomsTextField(remarks, { remarks = it }, "Examiner Remarks")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRecordDialog = false
                        viewModel.recordGrading(dojoId, selectedStudentId, selectedBeltId, gradingDate, passed, remarks)
                    },
                ) { Text("Record") }
            },
            dismissButton = {
                TextButton(onClick = { showRecordDialog = false }) { Text("Cancel") }
            },
        )
    }
}
