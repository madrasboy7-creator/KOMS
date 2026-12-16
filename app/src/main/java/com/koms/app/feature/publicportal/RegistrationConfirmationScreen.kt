package com.koms.app.feature.publicportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsPrimaryButton
import com.koms.app.ui.components.KomsSecondaryButton
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsSuccessContainer
import com.koms.app.ui.theme.KomsWarningContainer
import com.koms.app.ui.theme.KomsWarningContent

@Composable
fun RegistrationConfirmationScreen(
    referenceCode: String,
    dojoName: String,
    applicantName: String,
    applicantEmail: String,
    status: String,
    submittedAtIso: String,
    message: String,
    onDoneToPublicHome: () -> Unit,
    onBrowseDojos: () -> Unit,
) {
    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Application Received",
                onNavigateBack = onDoneToPublicHome,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = KomsSuccessContainer,
                modifier = Modifier.size(72.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Application submitted",
                    tint = KomsSuccess,
                    modifier = Modifier.padding(16.dp),
                )
            }

            Text(
                text = "Registration Application Submitted",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = KomsWarningContainer,
            ) {
                Text(
                    text = "Status: $status",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = KomsWarningContent,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryRow(label = "Reference Code", value = referenceCode)
                    SummaryRow(label = "Target Dojo", value = dojoName)
                    SummaryRow(label = "Applicant", value = applicantName)
                    SummaryRow(label = "Email", value = applicantEmail)
                    SummaryRow(
                        label = "Submitted",
                        value = KomsDateFormatter.formatIsoTimestamp(submittedAtIso),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            KomsPrimaryButton(
                text = "Return to Public Home",
                onClick = onDoneToPublicHome,
            )
            KomsSecondaryButton(
                text = "Browse More Dojos",
                onClick = onBrowseDojos,
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}
