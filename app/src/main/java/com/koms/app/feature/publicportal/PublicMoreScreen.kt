package com.koms.app.feature.publicportal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.PublicBottomTab
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsObsidianBorder
import com.koms.app.ui.theme.KomsObsidianCard
import com.koms.app.ui.theme.KomsWarmGold

private val MoreMutedText = Color(0xFF9AA5B4)

private data class MoreSectionSpec(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val defaultBody: String,
)

private val moreSections = listOf(
    MoreSectionSpec(
        key = "about",
        title = "About Organisation",
        subtitle = "Shorin-Ryu Karate-Do & Kobudo Renmei Bukenkan – India",
        icon = Icons.Default.Info,
        defaultBody = "Shorin-Ryu Karate-Do (Matsubayashi), Kobudo Renmei Bukenkan – India is dedicated to preserving traditional Okinawan Karate-Do and Kobudo across Chennai and India. Motto: Discipline · Strength · Internal Peace.",
    ),
    MoreSectionSpec(
        key = "karate",
        title = "Karate-Do",
        subtitle = "Matsubayashi Shorin-Ryu lineage & kata",
        icon = Icons.Default.SportsMartialArts,
        defaultBody = "Traditional Matsubayashi Shorin-Ryu training emphasizes natural stance, swift footwork, Kata mastery, Kihon fundamentals, and disciplined Kumite.",
    ),
    MoreSectionSpec(
        key = "kobudo",
        title = "Kobudo",
        subtitle = "Traditional Okinawan weapon arts",
        icon = Icons.Default.School,
        defaultBody = "Structured Kobudo curriculum covering Bo, Sai, Nunchaku, and Tekko under certified Bukenkan instructors.",
    ),
    MoreSectionSpec(
        key = "contact",
        title = "Contact Us",
        subtitle = "Headquarters & dojo inquiries",
        icon = Icons.Default.Call,
        defaultBody = "Reach out to an approved Chennai dojo directly from the Dojos tab or submit an admission application via Join This Dojo.",
    ),
    MoreSectionSpec(
        key = "privacy",
        title = "Privacy Policy",
        subtitle = "Student & guardian data protection",
        icon = Icons.Default.PrivacyTip,
        defaultBody = "KOMS protects student biodata, attendance, and fee records with strict role-based access control. Public pages never expose private student information.",
    ),
    MoreSectionSpec(
        key = "terms",
        title = "Terms of Use",
        subtitle = "Organisation rules & dojo conduct",
        icon = Icons.Default.Gavel,
        defaultBody = "Membership applications remain pending until reviewed and approved by an authorised Dojo Master. All dojo activities follow Bukenkan – India safety and conduct standards.",
    ),
)

@Composable
fun PublicMoreScreen(
    onTabSelected: (PublicBottomTab) -> Unit,
    onNavigateToTournaments: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateBack: () -> Unit,
    cmsViewModel: PublicCmsViewModel = hiltViewModel(),
) {
    val cmsPages by cmsViewModel.pages.collectAsStateWithLifecycle()
    var expandedKey by rememberSaveable { mutableStateOf("about") }

    Scaffold(
        containerColor = KomsObsidian,
        topBar = {
            KomsTopBar(
                title = "More & Info",
                subtitle = "Organisation, Policies & Portal Login",
                onNavigateBack = onNavigateBack,
            )
        },
        bottomBar = {
            KomsBottomNavigation(
                selectedTab = PublicBottomTab.MORE,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Button(
                    onClick = onNavigateToLogin,
                    colors = ButtonDefaults.buttonColors(containerColor = KomsAccentCrimson),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Login,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Member / Master / Grand Master Login", fontWeight = FontWeight.Bold)
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
                    border = BorderStroke(1.dp, KomsObsidianBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToTournaments() },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = KomsWarmGold,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tournaments & Championships",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "View published Kata, Kumite & Kobudo schedules",
                                color = MoreMutedText,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            items(moreSections, key = { it.key }) { spec ->
                val cmsPage = cmsPages.firstOrNull { it.pageKey.equals(spec.key, ignoreCase = true) }
                val isExpanded = expandedKey == spec.key
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
                    border = BorderStroke(
                        1.dp,
                        if (isExpanded) KomsWarmGold.copy(alpha = 0.5f) else KomsObsidianBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            expandedKey = if (isExpanded) "" else spec.key
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = null,
                                tint = KomsWarmGold,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cmsPage?.title?.takeIf { it.isNotBlank() } ?: spec.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = cmsPage?.subtitle?.takeIf { it.isNotBlank() } ?: spec.subtitle,
                                    color = MoreMutedText,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        if (isExpanded) {
                            val cmsSections = cmsPage?.sections.orEmpty()
                            if (cmsSections.isNotEmpty()) {
                                cmsSections.forEach { sec ->
                                    NativeCmsSectionCard(
                                        title = sec.title,
                                        sectionType = sec.sectionType,
                                        bodyElement = sec.config["body"],
                                    )
                                }
                            } else {
                                Text(
                                    text = spec.defaultBody,
                                    color = MoreMutedText,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
