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
 * the dot-matrix Ndot font for big numbers, NType 82 for headings, a grotesk sans for text and Space Mono for labels.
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
    /** "Window grey": secondary text and dividers. */
    val Grey = Color(0xFFB1B3B3)
    /** Light grey of the section backgrounds. */
    val LightGrey = Color(0xFFF4F4F4)

    /**
     * As in Nothing OS: ink (white on black, black on light grey) for buttons, switches and selections,
     * flat grey tiles on the background, the red only for what is "on" (containers of active states).
     */
    fun scheme(dark: Boolean): ColorScheme = if (dark) {
        darkColorScheme(
            primary = Color.White,
            onPrimary = Color.Black,
            primaryContainer = Red,
            onPrimaryContainer = Color.White,
            inversePrimary = Red,
            secondary = Grey,
            onSecondary = Color.Black,
            secondaryContainer = Color(0xFF2A2A2A),
            onSecondaryContainer = Color.White,
            tertiary = Red,
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFF242424),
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
            error = Red,
            onError = Color.White,
            errorContainer = Color(0xFF3A1214),
            onErrorContainer = Color(0xFFFFDAD8),
            outline = Color(0xFF4A4A4A),
            outlineVariant = Color(0xFF2A2A2A),
            scrim = Color.Black,
            surfaceBright = Color(0xFF2A2A2A),
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF111111),
            surfaceContainer = Color(0xFF161616),
            surfaceContainerHigh = Color(0xFF1C1C1C),
            surfaceContainerHighest = Color(0xFF262626),
        )
    } else {
        lightColorScheme(
            primary = Color.Black,
            onPrimary = Color.White,
            primaryContainer = Red,
            onPrimaryContainer = Color.White,
            inversePrimary = Red,
            secondary = Color(0xFF5E5E5E),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFF1B1B1B),
            onSecondaryContainer = Color.White,
            tertiary = Red,
            onTertiary = Color.White,
            tertiaryContainer = Color.White,
            onTertiaryContainer = Color.Black,
            background = Color(0xFFEBEBEB),
            onBackground = Color.Black,
            surface = Color(0xFFEBEBEB),
            onSurface = Color.Black,
            surfaceVariant = Color(0xFFE0E0E0),
            onSurfaceVariant = Color(0xFF5E5E5E),
            surfaceTint = Color.Transparent,
            inverseSurface = Color.Black,
            inverseOnSurface = Color.White,
            error = Red,
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD8),
            onErrorContainer = Color(0xFF410004),
            outline = Grey,
            outlineVariant = Color(0xFFD6D6D6),
            scrim = Color.Black,
            surfaceBright = Color.White,
            surfaceDim = Color(0xFFDDDDDD),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF6F6F6),
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            surfaceContainerHighest = Color(0xFFF2F2F2),
        )
    }

    /**
     * Ndot 55 (dot matrix; Ndot 57 is deprecated by Nothing) for big numbers and display titles, NType 82 Headline
     * for headings, Space Grotesk for text, a monospace for labels (Nothing uses Lettera Mono, a paid font:
     * Space Mono, free, stands in).
     */
    fun typography(): Typography {
        val d = Typography()
        val dot = FontCatalog.familyFor("Ndot55", null) ?: FontFamily.Default
        val type = FontCatalog.familyFor("NType82", null) ?: FontFamily.Default
        val sans = FontCatalog.familyFor("SpaceGrotesk", null) ?: FontFamily.SansSerif
        val mono = FontCatalog.familyFor("SpaceMono", null) ?: FontFamily.Monospace
        fun TextStyle.f(family: FontFamily, weight: FontWeight = FontWeight.Normal, spacing: Float? = null) =
            copy(fontFamily = family, fontWeight = weight, letterSpacing = spacing?.em ?: letterSpacing)
        return d.copy(
            // The dot-matrix font has one weight: big numbers look like the Nothing clock
            displayLarge = d.displayLarge.f(dot, spacing = 0.02f),
            displayMedium = d.displayMedium.f(dot, spacing = 0.02f),
            displaySmall = d.displaySmall.f(dot, spacing = 0.02f),
            // Page and section headings in NType 82, as the Nothing OS settings titles
            headlineLarge = d.headlineLarge.f(type, FontWeight.Bold),
            headlineMedium = d.headlineMedium.f(type, FontWeight.Bold),
            headlineSmall = d.headlineSmall.f(type, FontWeight.Bold),
            titleLarge = d.titleLarge.f(type, FontWeight.Bold),
            // Rows, text and buttons in a plain grotesk sans, as in Nothing OS lists
            titleMedium = d.titleMedium.f(sans),
            titleSmall = d.titleSmall.f(sans),
            bodyLarge = d.bodyLarge.f(sans),
            bodyMedium = d.bodyMedium.f(sans),
            bodySmall = d.bodySmall.f(sans),
            labelLarge = d.labelLarge.f(sans, spacing = 0.01f),
            // Small technical labels in monospace, spaced, as the "STREAK" or "TOTAL TIME" captions
            labelMedium = d.labelMedium.f(mono, spacing = 0.06f),
            labelSmall = d.labelSmall.f(mono, spacing = 0.08f),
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
