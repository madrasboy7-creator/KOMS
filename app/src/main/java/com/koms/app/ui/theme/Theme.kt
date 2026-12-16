package com.koms.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = KomsSecondary,
    secondary = KomsTertiary,
    tertiary = KomsPrimary,
)

private val LightColorScheme = lightColorScheme(
    primary = KomsPrimary,
    secondary = KomsSecondary,
    tertiary = KomsTertiary,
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
