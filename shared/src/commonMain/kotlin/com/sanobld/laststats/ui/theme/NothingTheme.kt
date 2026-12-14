package com.sanobld.laststats.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * The Nothing look (as on Nothing phones): monochrome black, white and greys, one red accent,
 * the dot-matrix Ndot font for big numbers and titles, NType 82 for text and Space Mono for labels.
 * Chosen in Settings > Appearance > Interface style, in place of Material You.
 */
object NothingUi {
    const val KEY = "nothing"

    /** The red of the Nothing brand (the red dot, the recording light). */
    val Red = Color(0xFFD71921)
    private val RedDark = Color(0xFFFF3B3B)

    fun scheme(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = RedDark,
            onPrimary = Color.White,
            primaryContainer = Color(0xFF242424),
            onPrimaryContainer = Color.White,
            inversePrimary = Red,
            secondary = Color(0xFFE6E6E6),
            onSecondary = Color.Black,
            secondaryContainer = Color(0xFF1E1E1E),
            onSecondaryContainer = Color.White,
            tertiary = Color(0xFFBDBDBD),
            onTertiary = Color.Black,
            tertiaryContainer = Color(0xFF2C2C2C),
            onTertiaryContainer = Color.White,
            background = Color.Black,
            onBackground = Color.White,
            surface = Color.Black,
            onSurface = Color.White,
            surfaceVariant = Color(0xFF1B1B1B),
            onSurfaceVariant = Color(0xFFA6A6A6),
            surfaceTint = Color.Transparent,
            inverseSurface = Color.White,
            inverseOnSurface = Color.Black,
            error = RedDark,
            onError = Color.White,
            errorContainer = Color(0xFF3A1214),
            onErrorContainer = Color(0xFFFFDAD8),
            outline = Color(0xFF4A4A4A),
            outlineVariant = Color(0xFF2A2A2A),
            scrim = Color.Black,
            surfaceBright = Color(0xFF2A2A2A),
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0D0D0D),
            surfaceContainer = Color(0xFF141414),
            surfaceContainerHigh = Color(0xFF1B1B1B),
            surfaceContainerHighest = Color(0xFF242424),
        )
    } else {
        lightColorScheme(
            primary = Red,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE4E4E4),
            onPrimaryContainer = Color.Black,
            inversePrimary = RedDark,
            secondary = Color(0xFF1A1A1A),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFEAEAEA),
            onSecondaryContainer = Color.Black,
            tertiary = Color(0xFF4D4D4D),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFDCDCDC),
            onTertiaryContainer = Color.Black,
            background = Color(0xFFF2F2F2),
            onBackground = Color.Black,
            surface = Color(0xFFF2F2F2),
            onSurface = Color.Black,
            surfaceVariant = Color(0xFFE6E6E6),
            onSurfaceVariant = Color(0xFF5E5E5E),
            surfaceTint = Color.Transparent,
            inverseSurface = Color.Black,
            inverseOnSurface = Color.White,
            error = Red,
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD8),
            onErrorContainer = Color(0xFF410004),
            outline = Color(0xFFBDBDBD),
            outlineVariant = Color(0xFFD9D9D9),
            scrim = Color.Black,
            surfaceBright = Color.White,
            surfaceDim = Color(0xFFE0E0E0),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFAFAFA),
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color(0xFFEBEBEB),
            surfaceContainerHighest = Color(0xFFE2E2E2),
        )
    }

    /** Ndot 57 (dot matrix) for display and headlines, NType 82 for titles and text, Space Mono for labels. */
    fun typography(): Typography {
        val d = Typography()
        val dot = FontCatalog.familyFor("Ndot57", null) ?: FontFamily.Default
        val type = FontCatalog.familyFor("NType82", null) ?: FontFamily.Default
        val mono = FontCatalog.familyFor("SpaceMono", null) ?: FontFamily.Monospace
        fun TextStyle.f(family: FontFamily, weight: FontWeight = FontWeight.Normal, spacing: Float? = null) =
            copy(fontFamily = family, fontWeight = weight, letterSpacing = spacing?.em ?: letterSpacing)
        return d.copy(
            // The dot-matrix font has one weight: big numbers and titles look like the Nothing clock
            displayLarge = d.displayLarge.f(dot, spacing = 0.02f),
            displayMedium = d.displayMedium.f(dot, spacing = 0.02f),
            displaySmall = d.displaySmall.f(dot, spacing = 0.02f),
            headlineLarge = d.headlineLarge.f(dot, spacing = 0.02f),
            headlineMedium = d.headlineMedium.f(dot, spacing = 0.02f),
            headlineSmall = d.headlineSmall.f(type, FontWeight.Bold),
            titleLarge = d.titleLarge.f(type, FontWeight.Bold),
            titleMedium = d.titleMedium.f(type, FontWeight.Bold),
            titleSmall = d.titleSmall.f(type, FontWeight.Bold),
            bodyLarge = d.bodyLarge.f(type),
            bodyMedium = d.bodyMedium.f(type),
            bodySmall = d.bodySmall.f(type),
            // Small technical labels in monospace, slightly spaced, as in the Nothing settings
            labelLarge = d.labelLarge.f(mono, spacing = 0.04f).copy(fontSize = 13.sp),
            labelMedium = d.labelMedium.f(mono, spacing = 0.05f),
            labelSmall = d.labelSmall.f(mono, spacing = 0.06f),
        )
    }

    /** Rounded cards and pill buttons, softer than Material You's big shapes. */
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
}

/** True while the Nothing interface style is on: components can drop Material You only touches (cookie shapes...). */
val LocalNothingUi = staticCompositionLocalOf { false }
