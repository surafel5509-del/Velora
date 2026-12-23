package com.velora.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Velora is dark-first. The light theme is an optional alternative; dynamic
 * (wallpaper) color is intentionally disabled so the brand stays consistent.
 */
private val VeloraDarkColorScheme = darkColorScheme(
    primary = VeloraPrimary,
    onPrimary = VeloraOnPrimary,
    primaryContainer = Color(0xFF2A1B5E),
    onPrimaryContainer = Color(0xFFD9CCFF),
    secondary = VeloraAccent,
    onSecondary = Color(0xFF3A2500),
    secondaryContainer = Color(0xFF4A3200),
    onSecondaryContainer = Color(0xFFFFDDB0),
    background = VeloraBackground,
    onBackground = VeloraText,
    surface = VeloraSurface,
    onSurface = VeloraText,
    surfaceVariant = VeloraSurfaceVariant,
    onSurfaceVariant = VeloraMuted,
    error = VeloraError,
    onError = Color.White,
    errorContainer = Color(0xFF5E1220),
    onErrorContainer = Color(0xFFFFD6DD),
    outline = Color(0xFF3A3A4A),
    outlineVariant = Color(0xFF2A2A38),
)

private val VeloraLightColorScheme = lightColorScheme(
    primary = VeloraLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4DAFF),
    onPrimaryContainer = Color(0xFF2A1B5E),
    secondary = VeloraLightAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE8C2),
    onSecondaryContainer = Color(0xFF4A3200),
    background = VeloraLightBackground,
    onBackground = VeloraLightText,
    surface = VeloraLightSurface,
    onSurface = VeloraLightText,
    surfaceVariant = VeloraLightSurfaceVariant,
    onSurfaceVariant = VeloraLightMuted,
    error = VeloraError,
    onError = Color.White,
    errorContainer = Color(0xFFFFD6DD),
    onErrorContainer = Color(0xFF5E1220),
    outline = Color(0xFFC9C9D4),
    outlineVariant = Color(0xFFE2E2EA),
)

@Composable
fun VeloraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) VeloraDarkColorScheme else VeloraLightColorScheme,
        typography = VeloraTypography,
        content = content,
    )
}
