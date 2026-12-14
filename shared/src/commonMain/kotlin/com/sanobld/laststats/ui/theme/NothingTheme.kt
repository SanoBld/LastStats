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

    /**
     * True while the Nothing style is on. Read where no composition is at hand (shape outlines,
     * brushes): set by the theme before the app content is composed.
     */
    @Volatile
    var active: Boolean = false

    // Brand palette (community brand references: nothing.wiki, Rainbrand): black, white, greys, one red
    /** The red of the Nothing brand: the red dot, the recording light, Nothing OS widgets. */
    val Red = Color(0xFFD71921)
    private val RedDark = Red
    /** "Window grey": secondary text and dividers. */
    val Grey = Color(0xFFB1B3B3)
    /** Light grey of the section backgrounds. */
    val LightGrey = Color(0xFFF4F4F4)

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
            onSurfaceVariant = Grey,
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
            background = LightGrey,
            onBackground = Color.Black,
            surface = LightGrey,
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
            outline = Grey,
            outlineVariant = Color(0xFFDCDCDC),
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

    /**
     * Ndot 55 (dot matrix; Ndot 57 is deprecated by Nothing) for big numbers and display titles, NType 82 Headline
     * for headings, NType 82 Regular for text, a monospace for labels (Nothing uses Lettera Mono, a paid font:
     * Space Mono, free, stands in).
     */
    fun typography(): Typography {
        val d = Typography()
        val dot = FontCatalog.familyFor("Ndot55", null) ?: FontFamily.Default
        val type = FontCatalog.familyFor("NType82", null) ?: FontFamily.Default
        val mono = FontCatalog.familyFor("SpaceMono", null) ?: FontFamily.Monospace
        fun TextStyle.f(family: FontFamily, weight: FontWeight = FontWeight.Normal, spacing: Float? = null) =
            copy(fontFamily = family, fontWeight = weight, letterSpacing = spacing?.em ?: letterSpacing)
        return d.copy(
            // The dot-matrix font has one weight: big numbers look like the Nothing clock
            displayLarge = d.displayLarge.f(dot, spacing = 0.02f),
            displayMedium = d.displayMedium.f(dot, spacing = 0.02f),
            displaySmall = d.displaySmall.f(dot, spacing = 0.02f),
            // Headings in NType 82 Headline (the dot font stays for display sizes, as Nothing does)
            headlineLarge = d.headlineLarge.f(type, FontWeight.Bold),
            headlineMedium = d.headlineMedium.f(type, FontWeight.Bold),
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

/**
 * A decorative gradient, or one flat colour in the Nothing style: Nothing uses no gradients.
 * Pass Color.Transparent as [flat] for glows and shines, which then simply go away.
 */
inline fun decoBrush(flat: Color, gradient: () -> androidx.compose.ui.graphics.Brush): androidx.compose.ui.graphics.Brush =
    if (NothingUi.active) androidx.compose.ui.graphics.SolidColor(flat) else gradient()

/** The outline of a circle (or a pill on a long box): every Material shape becomes one in the Nothing style. */
fun nothingOutline(size: androidx.compose.ui.geometry.Size, ld: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density): androidx.compose.ui.graphics.Outline =
    androidx.compose.foundation.shape.CircleShape.createOutline(size, ld, density)

/** True while the Nothing interface style is on: components can drop Material You only touches (cookie shapes...). */
val LocalNothingUi = staticCompositionLocalOf { false }
