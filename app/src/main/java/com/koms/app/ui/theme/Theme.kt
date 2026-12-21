package com.koms.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = KomsSecondary,
    onPrimary = KomsPrimaryDark,
    primaryContainer = KomsPrimary,
    onPrimaryContainer = Color.White,
    secondary = KomsTertiary,
    tertiary = KomsWarmGold,
    background = KomsDarkSurface,
    surface = KomsDarkSurface,
    surfaceVariant = KomsDarkSurfaceVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = KomsPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFECEFF3),
    onPrimaryContainer = KomsObsidian,
    secondary = KomsAccentCrimson,
    onSecondary = Color.White,
    tertiary = KomsWarmGold,
    background = KomsLightCanvas,
    surface = Color.White,
    surfaceVariant = Color(0xFFEDF0F4),
)

@Composable
fun KomsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KomsTypography,
        content = content,
    )
}
