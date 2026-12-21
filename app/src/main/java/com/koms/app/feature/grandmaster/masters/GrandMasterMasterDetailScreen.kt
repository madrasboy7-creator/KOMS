package com.koms.app.feature.grandmaster.masters

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koms.app.core.network.GmOnboardingMasterItemDto
import com.koms.app.feature.grandmaster.GmBlackTopBar
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.feature.grandmaster.GmStatusBadge
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import com.koms.app.ui.theme.KomsWarmGold

@Composable
fun GrandMasterMasterDetailScreen(
    master: GmOnboardingMasterItemDto,
    onNavigateBack: () -> Unit,
    onViewDojo: (String) -> Unit,
    onEditProfile: () -> Unit,
) {
    Scaffold(
        containerColor = KomsLightCanvas,
        topBar = {
            GmBlackTopBar(
                title = master.fullName,
                subtitle = master.masterCode,
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = KomsObsidian),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(64.dp).clip(CircleShape).background(KomsWarmGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = KomsWarmGold, modifier = Modifier.size(34.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(master.fullName, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(master.masterCode, style = MaterialTheme.typography.labelLarge, color = KomsWarmGold, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GmStatusBadge(
                                    label = if (master.accountActive) "ACCOUNT ACTIVE" else "INACTIVE",
                                    positive = master.accountActive,
                                )
                                GmStatusBadge(
                                    label = "DOJO: ${master.approvalStatus}",
                                    positive = master.approvalStatus == "APPROVED",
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
                    border = BorderStroke(1.dp, GmSoftCardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Master Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                        DetailRow("Phone", master.phone ?: "—")
                        DetailRow("Email", master.email)
                        DetailRow("Belt Rank", master.beltRank ?: "—")
                        DetailRow("Experience", master.experienceYears?.let { "$it years" } ?: "—")
                        master.age?.let { DetailRow("Age", "$it") }
                        master.trainedUnder?.takeIf { it.isNotBlank() }?.let { DetailRow("Trained By", it) }
                        master.professionalWork?.takeIf { it.isNotBlank() }?.let { DetailRow("Professional Work", it) }
                        master.achievements?.takeIf { it.isNotBlank() }?.let { DetailRow("Achievements", it) }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, GmSoftCardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Associated Dojo & Candidates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = KomsObsidian)
                        DetailRow("Associated Dojo", master.dojoName ?: "Not assigned yet")
                        DetailRow("Candidate Count", master.candidateCount.toString())
                        DetailRow("Approval Status", master.approvalStatus)
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onEditProfile,
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Edit Profile")
                    }
                    master.dojoId?.let { dId ->
                        Button(
                            onClick = { onViewDojo(dId) },
                            colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Default.Apartment, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("View Dojo")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = KomsObsidian)
    }
}
