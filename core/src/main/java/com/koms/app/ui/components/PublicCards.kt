package com.koms.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.TempleBuddhist
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.koms.core.R
import com.koms.app.domain.model.PublicAnnouncement
import com.koms.app.domain.model.PublicDojoSummary
import com.koms.app.domain.model.PublicEvent
import com.koms.app.domain.model.PublicTournament
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsObsidianBorder
import com.koms.app.ui.theme.KomsObsidianCard
import com.koms.app.ui.theme.KomsSuccessBright
import com.koms.app.ui.theme.KomsWarmGold

/**
 * Full-bleed dark karate hero header matching the official KOMS design.
 */
@Composable
fun KomsMartialHeroHeader(
    title: String = "KOMS",
    subtitle: String = "KARATE ORGANIZATION SYSTEM",
    motto: String = "Discipline · Strength · Internal Peace",
    bannerUrl: String? = null,
    logoUrl: String? = null,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(KomsObsidian),
    ) {
        KomsRemoteImage(
            imageUrl = bannerUrl,
            contentDescription = "KOMS Karate Organization banner",
            contentScale = ContentScale.Crop,
            fallbackDrawableRes = R.drawable.koms_hero_banner,
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            KomsObsidian.copy(alpha = 0.92f),
                            KomsObsidian.copy(alpha = 0.55f),
                            KomsObsidian.copy(alpha = 0.25f),
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, KomsObsidian),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, KomsWarmGold.copy(alpha = 0.85f)),
                color = KomsObsidian,
                modifier = Modifier.size(60.dp),
            ) {
                KomsRemoteImage(
                    imageUrl = logoUrl,
                    contentDescription = "KOMS crest emblem",
                    contentScale = ContentScale.Crop,
                    fallbackDrawableRes = R.drawable.koms_emblem,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = KomsWarmGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = motto,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onLoginClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KomsAccentCrimson,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.height(40.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Login,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Login",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
fun KomsSectionTitleBar(
    title: String,
    badgeLabel: String? = "Verified",
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(20.dp)
                .background(KomsAccentCrimson, RoundedCornerShape(2.dp)),
        )
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!badgeLabel.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = KomsSuccessBright.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, KomsSuccessBright.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = KomsSuccessBright,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = badgeLabel,
                        color = KomsSuccessBright,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun DojoCard(
    dojo: PublicDojoSummary,
    onClick: () -> Unit,
    onEnrollClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
        border = BorderStroke(1.dp, KomsObsidianBorder),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .width(114.dp)
                        .height(152.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A2230)),
                ) {
                    KomsRemoteImage(
                        imageUrl = dojo.coverImageUrl ?: dojo.logoUrl,
                        contentDescription = dojo.name,
                        contentScale = ContentScale.Crop,
                        fallbackDrawableRes = R.drawable.dojo_cover_default,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = dojo.name.uppercase(),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = KomsSuccessBright.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, KomsSuccessBright.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = dojo.code,
                                color = KomsSuccessBright,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (dojo.approvalStatus.equals("PENDING", ignoreCase = true)) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = KomsWarmGold.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, KomsWarmGold.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = "Pending Grand Master Approval",
                                color = KomsWarmGold,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Text(
                        text = buildString {
                            append("— ")
                            append(dojo.formattedLocation.ifBlank { "Approved Branch" })
                            dojo.distanceKm?.let { append(" • $it km away") }
                        },
                        color = Color(0xFFA0AEC0),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (!dojo.masterName.isNullOrBlank() || dojo.monthlyFeeInr != null || dojo.entryFeeInr != null) {
                        Text(
                            text = listOfNotNull(
                                dojo.masterName?.takeIf { it.isNotBlank() }?.let { name ->
                                    buildString {
                                        append("Master: $name")
                                        dojo.masterBeltRank?.let { append(" ($it)") }
                                        dojo.masterExperienceYears?.let { append(" • ${it}y") }
                                    }
                                },
                                dojo.entryFeeInr?.let { "Entry ₹${it.toInt()}" },
                                dojo.monthlyFeeInr?.let { "₹${it.toInt()}/mo" },
                            ).joinToString(" • "),
                            color = KomsWarmGold,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (dojo.classDays.isNotEmpty() || !dojo.contactNumber.isNullOrBlank()) {
                        Text(
                            text = listOfNotNull(
                                dojo.classDays.takeIf { it.isNotEmpty() }?.joinToString(", "),
                                dojo.contactNumber?.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                            ).joinToString(" • "),
                            color = Color(0xFFB8C2D1),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val fullAddress = listOfNotNull(
                        dojo.address?.takeIf { it.isNotBlank() },
                        dojo.formattedLocation.takeIf { it.isNotBlank() },
                    ).joinToString(", ")
                    if (fullAddress.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = KomsWarmGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = fullAddress,
                                color = Color(0xFFDDE3EE),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    HorizontalDivider(color = KomsObsidianBorder.copy(alpha = 0.7f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.SportsMartialArts,
                            contentDescription = null,
                            tint = Color(0xFFB8C2D1),
                            modifier = Modifier.size(15.dp),
                        )
                        val styleText = if (dojo.karateStyles.isNotEmpty()) {
                            dojo.karateStyles.joinToString(", ") { it.name }
                        } else {
                            "Okinawa Shorin Ryu & Kobudo"
                        }
                        Text(
                            text = "Styles: $styleText",
                            color = Color(0xFFDDE3EE),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.TempleBuddhist,
                            contentDescription = null,
                            tint = KomsWarmGold,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = dojo.organisationName,
                            color = KomsWarmGold,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onClick,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF4A5568)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Details", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onEnrollClick ?: onClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KomsAccentCrimson,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(36.dp),
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Enroll Now", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            // Subtle crimson bottom glow accent like reference design
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(KomsAccentCrimson, KomsAccentCrimson.copy(alpha = 0.25f), Color.Transparent),
                        ),
                    ),
            )
        }
    }
}

@Composable
fun EventCard(
    event: PublicEvent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
        border = BorderStroke(1.dp, KomsObsidianBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (!event.bannerUrl.isNullOrBlank()) {
                KomsRemoteImage(
                    imageUrl = event.bannerUrl,
                    contentDescription = event.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = KomsAccentCrimson.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = event.eventType.replace('_', ' '),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF7A82),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = event.dojoName ?: "Organisation-wide",
                    style = MaterialTheme.typography.labelSmall,
                    color = KomsWarmGold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(15.dp), tint = KomsWarmGold)
                Text(
                    text = KomsDateFormatter.formatIsoTimestamp(event.startsAtIso),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD0D8E5),
                )
            }
            if (!event.location.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = KomsWarmGold)
                    Text(
                        text = event.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA0AEC0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun TournamentCard(
    tournament: PublicTournament,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
        border = BorderStroke(1.dp, KomsObsidianBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(17.dp), tint = KomsWarmGold)
                    Text(
                        text = tournament.status,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = KomsWarmGold,
                    )
                }
                Text(
                    text = KomsDateFormatter.formatIsoDate(tournament.tournamentDateIso),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA0AEC0),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tournament.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Host: ${tournament.hostDojoName ?: "KOMS Organisation"}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD0D8E5),
            )
            if (!tournament.venue.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(15.dp), tint = KomsWarmGold)
                    Text(
                        text = tournament.venue,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA0AEC0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (tournament.categories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${tournament.categories.size} public division(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = KomsAccentCrimson,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
fun AnnouncementCard(
    announcement: PublicAnnouncement,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = KomsObsidianCard),
        border = BorderStroke(1.dp, KomsObsidianBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (!announcement.coverImageUrl.isNullOrBlank()) {
                KomsRemoteImage(
                    imageUrl = announcement.coverImageUrl,
                    contentDescription = announcement.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Campaign, contentDescription = null, tint = KomsWarmGold, modifier = Modifier.size(18.dp))
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = announcement.shortDescription?.takeIf { it.isNotBlank() } ?: announcement.body,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD0D8E5),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${announcement.dojoName ?: "Organisation"} • ${KomsDateFormatter.formatIsoTimestamp(announcement.publishedAtIso)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9AA5B4),
            )
        }
    }
}
