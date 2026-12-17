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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.koms.app.ui.components.JudgeScoreCard
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTextField
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.TournamentCard
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MasterTournamentsScreen(
    dojoId: String,
    onNavigateBack: () -> Unit,
    onOpenTournamentDetail: (String) -> Unit,
    viewModel: MasterEventsTournamentsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId) { viewModel.loadTournaments(dojoId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var venue by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var description by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Tournament Management",
                subtitle = "Kata, Kumite, Kobudo & 5-Judge Scoring",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Create tournament")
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

            when (val resource = state.tournamentsResource) {
                is AsyncResource.Loading, is AsyncResource.Idle -> KomsLoadingState("Loading tournaments...")
                is AsyncResource.Error -> KomsErrorState(resource.message, onRetry = { viewModel.loadTournaments(dojoId) })
                is AsyncResource.Success -> {
                    if (resource.data.isEmpty()) {
                        KomsEmptyState(
                            title = "No dojo tournaments",
                            message = "Tap + to schedule a dojo tournament.",
                            icon = Icons.Default.EmojiEvents,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(resource.data, key = { it.id }) { tournament ->
                                TournamentCard(
                                    tournament = tournament,
                                    onClick = { onOpenTournamentDetail(tournament.id) },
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
            title = { Text("Create Dojo Tournament") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsTextField(title, { title = it }, "Tournament Title *")
                    KomsTextField(venue, { venue = it }, "Venue")
                    KomsTextField(date, { date = it }, "Tournament Date (YYYY-MM-DD) *")
                    KomsTextField(description, { description = it }, "Description")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPublic, onCheckedChange = { isPublic = it })
                        Text("Visible on Public Portal")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        viewModel.createTournament(dojoId, title, venue, date, isPublic, description)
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
fun MasterTournamentDetailScreen(
    dojoId: String,
    tournamentId: String,
    onNavigateBack: () -> Unit,
    viewModel: MasterEventsTournamentsViewModel = hiltViewModel(),
) {
    LaunchedEffect(dojoId, tournamentId) { viewModel.loadTournamentDetail(dojoId, tournamentId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showCategoryDialog by remember { mutableStateOf(false) }
    var registerTargetCategoryId by remember { mutableStateOf<String?>(null) }
    var judgeTargetCategoryId by remember { mutableStateOf<String?>(null) }
    var scoreTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    var categoryType by remember { mutableStateOf("KATA") }
    var kobudoEquipment by remember { mutableStateOf("BO_STAFF") }
    var divisionName by remember { mutableStateOf("") }
    var ageGroup by remember { mutableStateOf("18+") }
    var beltGroup by remember { mutableStateOf("All Belts") }

    var selectedStudentId by remember { mutableStateOf("") }
    var selectedJudgeUserId by remember { mutableStateOf("") }
    var selectedJudgeSlot by remember { mutableIntStateOf(1) }
    var rawScoreText by remember { mutableStateOf("8.50") }

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "5-Judge Scoring & Categories",
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCategoryDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add tournament category")
            }
        },
    ) { padding ->
        when (val resource = state.tournamentDetailResource) {
            is AsyncResource.Loading, is AsyncResource.Idle ->
                KomsLoadingState("Loading tournament details...", modifier = Modifier.padding(padding))
            is AsyncResource.Error ->
                KomsErrorState(
                    resource.message,
                    onRetry = { viewModel.loadTournamentDetail(dojoId, tournamentId) },
                    modifier = Modifier.padding(padding),
                )
            is AsyncResource.Success -> {
                val detail = resource.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(detail.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("${detail.tournamentDate} • ${detail.venue ?: "Dojo Arena"}")
                                Text(
                                    "Official WKF/KOMS 5-Judge Scoring: 1.00–10.00 scale, drops 1 lowest + 1 highest, sums middle 3.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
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

                    items(detail.categories, key = { it.id }) { cat ->
                        val isAssignedJudge = cat.judges.any { it.isCurrentUser }
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${cat.divisionName} (${cat.categoryType}${cat.kobudoEquipment?.let { " - $it" }.orEmpty()})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text("Judges Assigned (${cat.judges.size}/5):", style = MaterialTheme.typography.labelLarge)
                                cat.judges.forEach { slot -> JudgeScoreCard(slot) }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    KomsSecondaryButton(
                                        text = "+ Student",
                                        onClick = { registerTargetCategoryId = cat.id },
                                        modifier = Modifier.weight(1f),
                                    )
                                    KomsSecondaryButton(
                                        text = "+ Judge",
                                        onClick = { judgeTargetCategoryId = cat.id },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text("Participants (${cat.participants.size}):", style = MaterialTheme.typography.labelLarge)
                                cat.participants.forEach { part ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("${part.studentName} (${part.membershipNumber})", fontWeight = FontWeight.SemiBold)
                                            Text("Scores Submitted: ${part.scoresCount} / 5")
                                            part.result?.let { res ->
                                                Text(
                                                    "Final Score: ${res.finalScore} (Dropped Low: ${res.droppedLowestScore}, High: ${res.droppedHighestScore})",
                                                    color = KomsSuccess,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            if (isAssignedJudge) {
                                                TextButton(
                                                    onClick = { scoreTarget = cat.id to part.participantId },
                                                ) {
                                                    Text("Submit My Judge Score (1.00 - 10.00)")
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
    }

    if (showCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Add Tournament Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("KATA", "KUMITE", "KOBUDO").forEach { type ->
                            FilterChip(selected = categoryType == type, onClick = { categoryType = type }, label = { Text(type) })
                        }
                    }
                    if (categoryType == "KOBUDO") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("BO_STAFF", "NUNCHAKU", "SAI", "TONFA").forEach { eq ->
                                FilterChip(selected = kobudoEquipment == eq, onClick = { kobudoEquipment = eq }, label = { Text(eq) })
                            }
                        }
                    }
                    KomsTextField(divisionName, { divisionName = it }, "Division Name *")
                    KomsTextField(ageGroup, { ageGroup = it }, "Age Group")
                    KomsTextField(beltGroup, { beltGroup = it }, "Belt Group")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCategoryDialog = false
                        viewModel.addCategory(dojoId, tournamentId, categoryType, kobudoEquipment, divisionName, ageGroup, beltGroup)
                    },
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showCategoryDialog = false }) { Text("Cancel") } },
        )
    }

    registerTargetCategoryId?.let { catId ->
        var studentMenu by remember { mutableStateOf(false) }
        val chosen = state.students.firstOrNull { it.membershipId == selectedStudentId }
        AlertDialog(
            onDismissRequest = { registerTargetCategoryId = null },
            title = { Text("Register Dojo Student") },
            text = {
                Column {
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
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        registerTargetCategoryId = null
                        viewModel.registerParticipant(dojoId, tournamentId, catId, selectedStudentId)
                    },
                ) { Text("Register") }
            },
            dismissButton = { TextButton(onClick = { registerTargetCategoryId = null }) { Text("Cancel") } },
        )
    }

    judgeTargetCategoryId?.let { catId ->
        var seniorMenu by remember { mutableStateOf(false) }
        val chosen = state.seniors.firstOrNull { it.userId == selectedJudgeUserId }
        AlertDialog(
            onDismissRequest = { judgeTargetCategoryId = null },
            title = { Text("Assign Authorised Judge (Slot 1..5)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KomsSecondaryButton(
                        text = chosen?.fullName ?: "Select Senior Instructor *",
                        onClick = { seniorMenu = true },
                    )
                    DropdownMenu(expanded = seniorMenu, onDismissRequest = { seniorMenu = false }) {
                        state.seniors.forEach { s ->
                            DropdownMenuItem(
                                text = { Text("${s.fullName} (${s.email})") },
                                onClick = {
                                    selectedJudgeUserId = s.userId
                                    seniorMenu = false
                                },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { slot ->
                            FilterChip(
                                selected = selectedJudgeSlot == slot,
                                onClick = { selectedJudgeSlot = slot },
                                label = { Text("J$slot") },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        judgeTargetCategoryId = null
                        viewModel.assignJudge(dojoId, tournamentId, catId, selectedJudgeUserId, selectedJudgeSlot)
                    },
                ) { Text("Assign") }
            },
            dismissButton = { TextButton(onClick = { judgeTargetCategoryId = null }) { Text("Cancel") } },
        )
    }

    scoreTarget?.let { (catId, partId) ->
        AlertDialog(
            onDismissRequest = { scoreTarget = null },
            title = { Text("Submit Official Judge Score") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Scale: 1.00 to 10.00. Backend computes final score once all 5 judges submit.")
                    KomsTextField(rawScoreText, { rawScoreText = it }, "Score (1.00 - 10.00) *")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scoreTarget = null
                        viewModel.submitScore(dojoId, tournamentId, catId, partId, rawScoreText)
                    },
                ) { Text("Submit Score") }
            },
            dismissButton = { TextButton(onClick = { scoreTarget = null }) { Text("Cancel") } },
        )
    }
}
