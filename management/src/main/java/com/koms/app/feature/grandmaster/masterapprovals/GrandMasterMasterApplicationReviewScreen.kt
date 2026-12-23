package com.koms.app.feature.grandmaster.masterapprovals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koms.app.core.network.ApiErrorParser
import com.koms.app.core.network.ApproveMasterAppRequestDto
import com.koms.app.core.network.GmMasterApplicationDetailDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.RejectMasterAppRequestDto
import com.koms.app.core.network.RequestCorrectionMasterAppRequestDto
import com.koms.app.core.network.SuspendOrReactivateMasterRequestDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.feature.grandmaster.cms.GmRemoteImagePreview
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import com.koms.app.ui.theme.KomsWarmGold
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GmMasterReviewUiState(
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val detail: GmMasterApplicationDetailDto? = null,
    val message: String? = null,
    val error: String? = null,
)

@HiltViewModel
class GrandMasterMasterReviewViewModel @Inject constructor(
    private val apiService: KomsApiService,
    private val errorParser: ApiErrorParser,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GmMasterReviewUiState())
    val uiState: StateFlow<GmMasterReviewUiState> = _uiState.asStateFlow()

    fun load(authId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching { apiService.getGmMasterApplicationDetail(authId) }
                .onSuccess { d -> _uiState.update { it.copy(isLoading = false, detail = d) } }
                .onFailure { t -> _uiState.update { it.copy(isLoading = false, error = errorParser.parse(t).message) } }
        }
    }

    fun approve(authId: String, remarks: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching {
                apiService.approveGmMasterApplication(authId, ApproveMasterAppRequestDto(remarks = remarks.ifBlank { null }))
            }
                .onSuccess { res ->
                    val fcmNote = res.fcmDispatch?.let {
                        if (!it.configured) " (FCM not configured; stored in-app)"
                        else " (FCM sent: ${it.sent}, failed: ${it.failed})"
                    }.orEmpty()
                    _uiState.update { it.copy(isBusy = false, message = "Master approved (${res.masterCode})$fcmNote.") }
                    load(authId)
                }
                .onFailure { t -> _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) } }
        }
    }

    fun reject(authId: String, reason: String) {
        if (reason.isBlank()) {
            _uiState.update { it.copy(error = "Rejection reason is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching { apiService.rejectGmMasterApplication(authId, RejectMasterAppRequestDto(reason.trim())) }
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, message = "Application rejected and applicant notified.") }
                    load(authId)
                }
                .onFailure { t -> _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) } }
        }
    }

    fun requestCorrection(authId: String, comments: String) {
        if (comments.isBlank()) {
            _uiState.update { it.copy(error = "Correction comments are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching {
                apiService.requestCorrectionGmMasterApplication(authId, RequestCorrectionMasterAppRequestDto(comments.trim()))
            }
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, message = "Correction requested (ACTION_REQUIRED).") }
                    load(authId)
                }
                .onFailure { t -> _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) } }
        }
    }

    fun suspend(authId: String, remarks: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching { apiService.suspendGmMaster(authId, SuspendOrReactivateMasterRequestDto(remarks.ifBlank { null })) }
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, message = "Master account suspended & backend access revoked.") }
                    load(authId)
                }
                .onFailure { t -> _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) } }
        }
    }

    fun reactivate(authId: String, remarks: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching { apiService.reactivateGmMaster(authId, SuspendOrReactivateMasterRequestDto(remarks.ifBlank { null })) }
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, message = "Master account reactivated.") }
                    load(authId)
                }
                .onFailure { t -> _uiState.update { it.copy(isBusy = false, error = errorParser.parse(t).message) } }
        }
    }
}

@Composable
fun GrandMasterMasterApplicationReviewScreen(
    authId: String,
    onNavigateBack: () -> Unit,
    viewModel: GrandMasterMasterReviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeDialog by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(authId) { viewModel.load(authId) }

    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = "Master Application Review",
                subtitle = state.detail?.applicationCode ?: "Application Details",
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        when {
            state.isLoading && state.detail == null -> KomsLoadingState("Loading application...", Modifier.padding(innerPadding))
            state.error != null && state.detail == null -> KomsErrorState(state.error!!, { viewModel.load(authId) }, Modifier.padding(innerPadding))
            state.detail != null -> {
                val d = state.detail!!
                LazyColumn(
                    modifier = Modifier.fillMaxSize().background(KomsLightCanvas).padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.message?.let {
                        item {
                            Surface(shape = RoundedCornerShape(10.dp), color = KomsSuccessContainer, modifier = Modifier.fillMaxWidth()) {
                                Text(it, color = KomsSuccess, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                    state.error?.let {
                        item {
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                                Text(it, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = KomsObsidian), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                GmRemoteImagePreview(d.profilePhotoUrl, d.fullName, Modifier.size(64.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(d.fullName, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("${d.applicationCode}${d.masterCode?.let { " • $it" }.orEmpty()}", color = KomsWarmGold, style = MaterialTheme.typography.labelLarge)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GmStatusBadge(d.status, positive = d.status == "APPROVED", neutral = d.status == "PENDING" || d.status == "ACTION_REQUIRED")
                                        GmStatusBadge(if (d.accountActive) "ACCOUNT ACTIVE" else "INACTIVE", positive = d.accountActive)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        ReviewSectionCard("Personal & Contact Information") {
                            ReviewRow("Full Name", d.fullName)
                            ReviewRow("Email", "${d.email} (${if (d.emailVerified) "Verified" else "Unverified"})")
                            ReviewRow("Phone", "${d.phone ?: "—"} (${if (d.phoneVerified) "Verified" else "Unverified"})")
                            ReviewRow("Address", d.address ?: "—")
                            ReviewRow("Submitted At", KomsDateFormatter.formatIsoTimestamp(d.submittedAt))
                        }
                    }

                    item {
                        ReviewSectionCard("Dojo, Category & Style") {
                            d.dojoLogoUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                GmRemoteImagePreview(url, "Dojo Logo", Modifier.size(56.dp))
                            }
                            ReviewRow("Dojo Name", d.dojoName ?: "—")
                            ReviewRow("Dojo Address", d.dojoAddress ?: "—")
                            ReviewRow("Category", d.categoryName ?: "—")
                            ReviewRow("Style", d.styleName ?: "—")
                            ReviewRow("Qualification / Rank", d.qualification ?: "—")
                            ReviewRow("Experience", d.experienceYears?.let { "$it years" } ?: "—")
                            ReviewRow("Description", d.dojoDescription ?: "—")
                        }
                    }

                    item {
                        ReviewSectionCard("Supporting Documents") {
                            if (d.supportingDocs.isEmpty()) {
                                Text("No supporting documents attached.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                            } else {
                                d.supportingDocs.forEachIndexed { i, doc ->
                                    Text("${i + 1}. $doc", style = MaterialTheme.typography.bodySmall, color = KomsObsidian)
                                }
                            }
                            d.rejectionReason?.takeIf { it.isNotBlank() }?.let { ReviewRow("Rejection Reason", it) }
                            d.correctionNotes?.takeIf { it.isNotBlank() }?.let { ReviewRow("Correction Notes", it) }
                        }
                    }

                    item {
                        ReviewSectionCard("Actions") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (d.status in listOf("PENDING", "ACTION_REQUIRED", "REJECTED")) {
                                    Button(
                                        onClick = { activeDialog = "APPROVE" },
                                        enabled = !state.isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = KomsSuccess),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("APPROVE MASTER", fontWeight = FontWeight.Bold) }
                                }
                                if (d.status in listOf("PENDING", "ACTION_REQUIRED")) {
                                    OutlinedButton(
                                        onClick = { activeDialog = "CORRECTION" },
                                        enabled = !state.isBusy,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("REQUEST CORRECTION (ACTION_REQUIRED)") }
                                    Button(
                                        onClick = { activeDialog = "REJECT" },
                                        enabled = !state.isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("REJECT APPLICATION", fontWeight = FontWeight.Bold) }
                                }
                                if (d.status == "APPROVED") {
                                    Button(
                                        onClick = { activeDialog = "SUSPEND" },
                                        enabled = !state.isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("SUSPEND MASTER ACCOUNT", fontWeight = FontWeight.Bold) }
                                }
                                if (d.status == "SUSPENDED" || d.status == "REVOKED") {
                                    Button(
                                        onClick = { activeDialog = "REACTIVATE" },
                                        enabled = !state.isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = KomsSuccess),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("REACTIVATE MASTER ACCOUNT", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }

                    item {
                        ReviewSectionCard("Approval History") {
                            if (d.approvalHistory.isEmpty()) {
                                Text("No history records yet.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                            } else {
                                d.approvalHistory.forEach { h ->
                                    Column(Modifier.padding(vertical = 4.dp)) {
                                        Text("${h.previousStatus ?: "NEW"} → ${h.newStatus}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = KomsObsidian)
                                        Text("By ${h.actionByName} • ${KomsDateFormatter.formatIsoTimestamp(h.actionDate)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                                        h.remarks?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeDialog?.let { mode ->
        var input by remember { mutableStateOf("") }
        val isRequired = mode == "REJECT" || mode == "CORRECTION"
        AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = {
                Text(
                    when (mode) {
                        "APPROVE" -> "Approve Master Application"
                        "REJECT" -> "Reject Master Application"
                        "CORRECTION" -> "Request Application Corrections"
                        "SUSPEND" -> "Suspend Master Account"
                        else -> "Reactivate Master Account"
                    },
                )
            },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(if (isRequired) "Reason / Comments *" else "Remarks (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = (!isRequired || input.isNotBlank()) && !state.isBusy,
                    onClick = {
                        when (mode) {
                            "APPROVE" -> viewModel.approve(authId, input)
                            "REJECT" -> viewModel.reject(authId, input)
                            "CORRECTION" -> viewModel.requestCorrection(authId, input)
                            "SUSPEND" -> viewModel.suspend(authId, input)
                            "REACTIVATE" -> viewModel.reactivate(authId, input)
                        }
                        activeDialog = null
                    },
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { activeDialog = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ReviewSectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GmSoftCardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
            content()
        }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280), modifier = Modifier.weight(0.4f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = KomsObsidian, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.6f))
    }
}
