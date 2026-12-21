package com.koms.app.feature.grandmaster

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.koms.app.R
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsSuccess
import com.koms.app.ui.theme.KomsWarmGold

val GmBarBlue = Color(0xFF1A4B84)
val GmSoftCardBorder = Color(0xFFE6E9EE)

enum class GmBottomTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    DOJOS("Dojos", Icons.Default.Apartment),
    MASTERS("Masters", Icons.Default.Shield),
    ANALYTICS("Analytics", Icons.Default.Analytics),
    MORE("More", Icons.Default.MoreHoriz),
}

/**
 * Signature jet-black top bar matching the Student / Master / Super Admin reference design.
 */
@Composable
fun GmBlackTopBar(
    title: String,
    subtitle: String? = null,
    onNavigateBack: (() -> Unit)? = null,
    showEmblem: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Surface(color = KomsObsidian, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onNavigateBack != null) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            } else if (showEmblem) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, KomsWarmGold),
                    color = KomsObsidian,
                    modifier = Modifier.size(36.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.koms_emblem),
                        contentDescription = "KOMS emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = KomsWarmGold,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            actions()
        }
    }
}

@Composable
fun GmBottomNavigation(
    selectedTab: GmBottomTab,
    onTabSelected: (GmBottomTab) -> Unit,
) {
    Surface(
        color = Color.White,
        shadowElevation = 8.dp,
        border = BorderStroke(0.5.dp, GmSoftCardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GmBottomTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val fg = if (selected) KomsObsidian else Color(0xFF7A8594)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onTabSelected(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(3.dp)
                                .background(KomsAccentCrimson, RoundedCornerShape(2.dp)),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Icon(tab.icon, contentDescription = tab.label, tint = fg, modifier = Modifier.size(22.dp))
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun GmStatusBadge(
    label: String,
    positive: Boolean,
    neutral: Boolean = false,
) {
    val bg = when {
        neutral -> Color(0xFFEDF1F5)
        positive -> Color(0xFFDDF5E6)
        else -> Color(0xFFFFE5E7)
    }
    val fg = when {
        neutral -> Color(0xFF536070)
        positive -> Color(0xFF177A42)
        else -> Color(0xFFB71C24)
    }
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun GmReferenceStatTile(
    label: String,
    value: String,
    accent: Color,
    tintBg: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = tintBg,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = Color(0xFF4A5568),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = value,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = KomsObsidian,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun GmBarChart(
    labels: List<String>,
    values: List<Int>,
    modifier: Modifier = Modifier,
    barColor: Color = GmBarBlue,
) {
    val maxVal = (values.maxOrNull() ?: 1).coerceAtLeast(1)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            val count = values.size.coerceAtLeast(1)
            val gap = size.width * 0.05f
            val barWidth = ((size.width - gap * (count + 1)) / count).coerceAtLeast(10f)
            // subtle baseline grid
            for (i in 0..3) {
                val y = size.height * (i / 3f)
                drawLine(
                    color = Color(0xFFE5E9F0),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5f,
                )
            }
            values.forEachIndexed { idx, v ->
                val frac = (v.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
                val barHeight = size.height * frac
                val x = gap + idx * (barWidth + gap)
                val y = size.height - barHeight
                drawRoundRect(
                    color = if (idx == values.lastIndex) KomsAccentCrimson else barColor,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(8f, 8f),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            labels.forEach { lbl ->
                Text(lbl.takeLast(2), fontSize = 11.sp, color = Color(0xFF6B7280))
            }
        }
    }
}

@Composable
fun GmAreaLineChart(
    labels: List<String>,
    values: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = GmBarBlue,
) {
    val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp),
        ) {
            if (values.isEmpty()) return@Canvas
            val stepX = if (values.size > 1) size.width / (values.size - 1) else size.width
            val linePath = Path()
            val fillPath = Path()
            values.forEachIndexed { i, v ->
                val x = i * stepX
                val y = size.height - (v / maxVal).coerceIn(0.04f, 0.96f) * size.height
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo((values.size - 1) * stepX, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.35f), Color.Transparent),
                ),
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 5f, cap = StrokeCap.Round),
            )
            values.forEachIndexed { i, v ->
                val x = i * stepX
                val y = size.height - (v / maxVal).coerceIn(0.04f, 0.96f) * size.height
                drawCircle(color = Color.White, radius = 8f, center = Offset(x, y))
                drawCircle(color = lineColor, radius = 5f, center = Offset(x, y))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { lbl ->
                Text(lbl.takeLast(5), fontSize = 10.sp, color = Color(0xFF6B7280))
            }
        }
    }
}

@Composable
fun GmProgressRingCard(
    title: String,
    valueText: String,
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color(0xFFE5E9F0),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 12f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = 12f, cap = StrokeCap.Round),
                )
            }
            Text(
                text = valueText,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = KomsObsidian,
            )
        }
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color(0xFF4A5568))
    }
}

@Composable
fun GmNavActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, GmSoftCardBorder),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = KomsObsidian)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color(0xFF9CA3AF))
        }
    }
}

@Composable
fun GmMetricBarRow(
    label: String,
    valueLabel: String,
    fraction: Float,
    color: Color = KomsWarmGold,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = KomsObsidian, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(valueLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = color)
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = color,
            trackColor = Color(0xFFE5E9F0),
        )
    }
}

@Composable
fun GmPillStatHeader(
    title: String,
    value: String,
    positive: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4A5568))
        Text(value, fontWeight = FontWeight.ExtraBold, color = if (positive) KomsSuccess else KomsAccentCrimson)
    }
}
