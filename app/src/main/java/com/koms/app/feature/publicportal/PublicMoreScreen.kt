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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.ui.components.KomsBottomNavigation
import com.koms.app.ui.components.KomsRemoteImage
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
    val fallbackBody: String,
)

private val moreSections = listOf(
    MoreSectionSpec(
        key = "about",
        title = "About KOMS",
        subtitle = "Organization overview, mission & vision",
        icon = Icons.Default.Info,
        fallbackBody = "Official KOMS Portal information. Grand Master updates to About KOMS appear here once published.",
    ),
    MoreSectionSpec(
        key = "contact",
        title = "Contact & Support",
        subtitle = "Official email, phone, address & FAQ",
        icon = Icons.Default.Call,
        fallbackBody = "Official headquarters and support contacts appear here once published.",
    ),
    MoreSectionSpec(
        key = "footer",
        title = "Organization Footer & Links",
        subtitle = "Copyright, useful links & official social handles",
        icon = Icons.Default.School,
        fallbackBody = "Official links and copyright notices appear here once published.",
    ),
    MoreSectionSpec(
        key = "karate",
        title = "Karate-Do",
        subtitle = "Lineage, fundamentals & kata",
        icon = Icons.Default.SportsMartialArts,
        fallbackBody = "Published Karate-Do syllabus information will appear here.",
    ),
    MoreSectionSpec(
        key = "privacy",
        title = "Privacy Policy",
        subtitle = "Student & guardian data protection",
        icon = Icons.Default.PrivacyTip,
        fallbackBody = "KOMS enforces strict role-based access control and protects student records.",
    ),
    MoreSectionSpec(
        key = "terms",
        title = "Terms of Use",
        subtitle = "Organisation rules & dojo conduct",
        icon = Icons.Default.Gavel,
        fallbackBody = "Membership applications remain pending until reviewed by an authorised Master.",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicMoreScreen(
    onTabSelected: (PublicBottomTab) -> Unit,
    onNavigateToTournaments: () -> Unit,
    onNavigateToAnnouncements: () -> Unit = {},
    onNavigateToLogin: () -> Unit,
    onNavigateBack: () -> Unit,
    cmsViewModel: PublicCmsViewModel = hiltViewModel(),
) {
    val cmsPages by cmsViewModel.pages.collectAsStateWithLifecycle()
    val categories by cmsViewModel.categories.collectAsStateWithLifecycle()
    val styles by cmsViewModel.styles.collectAsStateWithLifecycle()
    val isRefreshing by cmsViewModel.isRefreshing.collectAsStateWithLifecycle()
    var expandedKey by rememberSaveable { mutableStateOf("about") }

    OnResumeRefreshEffect {
        cmsViewModel.refresh(force = false)
    }

    Scaffold(
        containerColor = KomsObsidian,
        topBar = {
            KomsTopBar(
                title = "More & Info",
                subtitle = "About, Categories, Announcements & Portal",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { cmsViewModel.refresh(force = true) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh public content", tint = Color.White)
                    }
                },
            )
        },
        bottomBar = {
            KomsBottomNavigation(
                selectedTab = PublicBottomTab.MORE,
                onTabSelected = onTabSelected,
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { cmsViewModel.refresh(force = true) },
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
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
                            .clickable(onClick = onNavigateToAnnouncements),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, tint = KomsWarmGold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Public Announcements", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("View live published notices & updates", color = MoreMutedText, style = MaterialTheme.typography.bodySmall)
                            }
                        }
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
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = KomsWarmGold)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tournaments & Championships", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("View published Kata, Kumite & Kobudo schedules", color = MoreMutedText, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                item {
                    val isCatExpanded = expandedKey == "categories_styles"
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
                        border = BorderStroke(
                            1.dp,
                            if (isCatExpanded) KomsWarmGold.copy(alpha = 0.5f) else KomsObsidianBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedKey = if (isCatExpanded) "" else "categories_styles" },
                    ) {
                        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Default.Category, contentDescription = null, tint = KomsWarmGold)
                                Column(Modifier.weight(1f)) {
                                    Text("Martial Arts Categories & Styles", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${categories.size} categories • ${styles.size} styles", color = MoreMutedText, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (isCatExpanded) {
                                if (categories.isEmpty() && styles.isEmpty()) {
                                    Text("No published categories or styles yet.", color = MoreMutedText, style = MaterialTheme.typography.bodySmall)
                                } else {
                                    categories.forEach { cat ->
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (!cat.imageUrl.isNullOrBlank()) {
                                                KomsRemoteImage(
                                                    imageUrl = cat.imageUrl,
                                                    contentDescription = cat.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)),
                                                )
                                            }
                                            Text("Category: ${cat.name}", color = KomsWarmGold, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            if (!cat.description.isNullOrBlank()) {
                                                Text(cat.description!!, color = Color(0xFFD0D8E5), style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    styles.forEach { style ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (!style.imageUrl.isNullOrBlank()) {
                                                KomsRemoteImage(
                                                    imageUrl = style.imageUrl,
                                                    contentDescription = style.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(10.dp)),
                                                )
                                            }
                                            Text("Style: ${style.name}", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                            if (!style.description.isNullOrBlank()) {
                                                Text(style.description!!, color = Color(0xFFD0D8E5), style = MaterialTheme.typography.bodySmall)
                                            }
                                            if (style.features.isNotEmpty()) {
                                                Text("Features: ${style.features.joinToString(", ")}", color = MoreMutedText, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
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
                            .clickable { expandedKey = if (isExpanded) "" else spec.key },
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(imageVector = spec.icon, contentDescription = null, tint = KomsWarmGold)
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
                                val cfg = cmsPage?.config.orEmpty()
                                val banner = cfg["heroImageUrl"] ?: cfg["footerLogoUrl"]
                                if (!banner.isNullOrBlank()) {
                                    KomsRemoteImage(
                                        imageUrl = banner,
                                        contentDescription = spec.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                                val labeledFields = listOf(
                                    "Organization" to cfg["organizationName"],
                                    "Introduction" to cfg["introduction"],
                                    "Description" to cfg["description"],
                                    "Mission" to cfg["mission"],
                                    "Vision" to cfg["vision"],
                                    "History" to cfg["history"],
                                    "Objectives" to cfg["objectives"],
                                    "Core Values" to cfg["coreValues"],
                                    "Email" to cfg["officialEmail"],
                                    "Phone" to cfg["officialPhone"],
                                    "Address" to cfg["officeAddress"],
                                    "Website" to cfg["websiteUrl"],
                                    "Support Info" to cfg["supportInfo"],
                                    "FAQ" to cfg["faq"],
                                    "Organization Info" to cfg["organizationInfo"],
                                    "Useful Links" to cfg["usefulLinks"],
                                    "Social Links" to cfg["socialLinks"],
                                    "Copyright" to cfg["copyrightText"],
                                ).filter { !it.second.isNullOrBlank() }

                                labeledFields.forEach { (label, value) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(label, color = KomsWarmGold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text(value!!, color = Color(0xFFD0D8E5), style = MaterialTheme.typography.bodySmall)
                                    }
                                }

                                val cmsSections = cmsPage?.sections.orEmpty()
                                cmsSections.forEach { sec ->
                                    NativeCmsSectionCard(sec)
                                }

                                if (labeledFields.isEmpty() && cmsSections.isEmpty()) {
                                    Text(
                                        text = spec.fallbackBody,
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
}

