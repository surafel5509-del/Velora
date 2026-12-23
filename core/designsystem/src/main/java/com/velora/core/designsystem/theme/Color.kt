package com.velora.core.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------
// Brand palette — single source of truth for Velora colors.
// ---------------------------------------------------------------------------

/** App background (dark theme). */
val VeloraBackground = Color(0xFF0B0B12)

/** Card / sheet surface (dark theme). */
val VeloraSurface = Color(0xFF15151F)

/** Raised surface, e.g. dialogs and menus (dark theme). */
val VeloraSurfaceElevated = Color(0xFF1E1E2C)

/** Chips, inputs and secondary containers (dark theme). */
val VeloraSurfaceVariant = Color(0xFF262633)

/** Primary violet. */
val VeloraPrimary = Color(0xFF7C4DFF)

/** Lighter violet for highlights on dark backgrounds. */
val VeloraPrimaryLight = Color(0xFF9D7BFF)

/** Accent amber. */
val VeloraAccent = Color(0xFFFFB547)

/** Primary text (dark theme). */
val VeloraText = Color(0xFFF5F5FA)

/** Secondary text (dark theme). */
val VeloraMuted = Color(0xFFA0A0B2)

/** Error / destructive actions. */
val VeloraError = Color(0xFFFF5470)

/** Text/icons on top of the primary violet. */
val VeloraOnPrimary = Color(0xFFFFFFFF)

// Light theme palette -------------------------------------------------------

val VeloraLightBackground = Color(0xFFFAFAFC)
val VeloraLightSurface = Color(0xFFFFFFFF)
val VeloraLightSurfaceElevated = Color(0xFFF4F4F8)
val VeloraLightSurfaceVariant = Color(0xFFE9E9F0)
val VeloraLightPrimary = Color(0xFF6A3DF0)
val VeloraLightAccent = Color(0xFFE89B1C)
val VeloraLightText = Color(0xFF14141C)
val VeloraLightMuted = Color(0xFF5A5A6E)

// Signature gradients -------------------------------------------------------

/** Violet gradient used by primary buttons and CTAs. */
val VeloraPrimaryGradient: Brush = Brush.linearGradient(
    listOf(Color(0xFF7C4DFF), Color(0xFF9D7BFF))
)

/** Amber gradient used for ratings, progress and highlights. */
val VeloraAccentGradient: Brush = Brush.linearGradient(
    listOf(Color(0xFFFFB547), Color(0xFFFF8A3D))
)

/** The brand gradient: violet flowing into amber (logo, hero accents). */
val VeloraBrandGradient: Brush = Brush.linearGradient(
    listOf(Color(0xFF7C4DFF), Color(0xFFFFB547))
)

/** Bottom scrim for hero banners (fades into the app background). */
val VeloraHeroScrim: Brush = Brush.verticalGradient(
    listOf(Color.Transparent, Color(0xFF0B0B12))
)

/** Bottom scrim for poster cards. */
val VeloraPosterScrim: Brush = Brush.verticalGradient(
    listOf(Color.Transparent, Color(0xFF000000).copy(alpha = 0.85f))
)
