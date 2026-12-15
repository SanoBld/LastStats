package com.sanobld.laststats.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * The Nothing look, as Nothing OS 5.0: monochrome black, white and greys, one red accent,
 * Geist (the Nothing OS 5.0 system typeface) for text, Geist Mono for labels, NType 82 for headings,
 * and the dot-matrix Ndot kept for accents only (big numbers).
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
    val LightGrey = Color(0xFFF2F2F2) // page background of Nothing X

    /**
     * Colours measured in the Nothing X app: black page with #1C1C1C cards and #323232 round buttons,
     * or #F2F2F2 page with white cards; grey text #B7B7B7 / #585858.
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
            secondary = Color(0xFFB7B7B7),
            onSecondary = Color.Black,
            secondaryContainer = Color(0xFF323232),
            onSecondaryContainer = Color.White,
            tertiary = Red,
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFF1C1C1C),
            onTertiaryContainer = Color.White,
            background = Color.Black,
            onBackground = Color.White,
            surface = Color.Black,
            onSurface = Color.White,
            surfaceVariant = Color(0xFF1C1C1C),
            onSurfaceVariant = Color(0xFFB7B7B7), // white at 60 % (Nothing OS 5.0 secondary content)
            surfaceTint = Color.Transparent,
            inverseSurface = Color.White,
            inverseOnSurface = Color.Black,
            error = Red,
            onError = Color.White,
            errorContainer = Color(0xFF3A1214),
            onErrorContainer = Color(0xFFFFDAD8),
            outline = Color(0xFF555555),
            outlineVariant = Color(0xFF323232),
            scrim = Color.Black,
            surfaceBright = Color(0xFF323232),
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF1C1C1C),
            surfaceContainer = Color(0xFF1C1C1C),
            surfaceContainerHigh = Color(0xFF1C1C1C),
            surfaceContainerHighest = Color(0xFF323232),
        )
    } else {
        lightColorScheme(
            primary = Color.Black,
            onPrimary = Color.White,
            primaryContainer = Red,
            onPrimaryContainer = Color.White,
            inversePrimary = Red,
            secondary = Color(0xFF585858),
            onSecondary = Color.White,
            // Nothing OS 5.0 secondary buttons ("Cancel", "Done"): a light grey pill with black text
            secondaryContainer = Color(0xFFE6E6E6),
            onSecondaryContainer = Color.Black,
            tertiary = Red,
            onTertiary = Color.White,
            tertiaryContainer = Color.White,
            onTertiaryContainer = Color.Black,
            background = LightGrey,
            onBackground = Color.Black,
            surface = LightGrey,
            onSurface = Color.Black,
            surfaceVariant = Color(0xFFE0E0E0),
            onSurfaceVariant = Color(0xFF585858), // black at 60 % (Nothing OS 5.0 secondary content)
            surfaceTint = Color.Transparent,
            inverseSurface = Color.Black,
            inverseOnSurface = Color.White,
            error = Red,
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD8),
            onErrorContainer = Color(0xFF410004),
            outline = Grey,
            outlineVariant = Color(0xFFD8D9D9),
            scrim = Color.Black,
            surfaceBright = Color.White,
            surfaceDim = Color(0xFFE4E4E4),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color.White,
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            surfaceContainerHighest = Color(0xFFE6E6E6),
        )
    }

    /**
     * As the Nothing X app: the phone's own font for every text, NType 82 Regular for headings,
     * Ndot 55 only for big numbers (the dot matrix is an accent).
     */
    fun typography(): Typography {
        val d = Typography()
        val dot = FontCatalog.familyFor("Ndot55", null) ?: FontFamily.Default
        val type = FontCatalog.familyFor("NType82", null) ?: FontFamily.Default
        // As the Nothing X app: text in the phone's own font, so it follows the system font (Roboto or Geist)
        val sans = FontFamily.Default
        val mono = FontFamily.Default
        fun TextStyle.f(family: FontFamily, weight: FontWeight = FontWeight.Normal, spacing: Float? = null) =
            copy(fontFamily = family, fontWeight = weight, letterSpacing = spacing?.em ?: letterSpacing)
        return d.copy(
            // The dot-matrix font has one weight: big numbers look like the Nothing clock
            displayLarge = d.displayLarge.f(dot, spacing = 0.02f),
            displayMedium = d.displayMedium.f(dot, spacing = 0.02f),
            displaySmall = d.displaySmall.f(dot, spacing = 0.02f),
            // Page and section headings in NType 82 Regular (weight 400), as nothing.tech and the
            // Nothing OS settings titles: Nothing never sets its headings in bold
            headlineLarge = d.headlineLarge.f(type),
            headlineMedium = d.headlineMedium.f(type),
            headlineSmall = d.headlineSmall.f(type),
            titleLarge = d.titleLarge.f(type),
            // Rows, text and buttons in Geist, the Nothing OS 5.0 system typeface
            titleMedium = d.titleMedium.f(sans),
            titleSmall = d.titleSmall.f(sans),
            bodyLarge = d.bodyLarge.f(sans),
            bodyMedium = d.bodyMedium.f(sans),
            bodySmall = d.bodySmall.f(sans),
            labelLarge = d.labelLarge.f(sans, FontWeight.Medium, spacing = 0.01f),
            // Small technical labels in monospace, spaced, as the "STREAK" or "TOTAL TIME" captions
            labelMedium = d.labelMedium.f(sans, spacing = 0.01f),
            labelSmall = d.labelSmall.f(mono, spacing = 0.04f),
        )
    }

    /** Colour sources of the Nothing style, as Nothing OS 5.0 (Classic theme, Dynamic Colours, wallpaper colours). */
    const val COLOR_CLASSIC = "classic"
    const val COLOR_DYNAMIC = "dynamic"
    const val COLOR_ADAPTIVE = "adaptive"

    /**
     * Nothing OS 5.0 colour engine: the monochrome base stays, the [seed] colour goes to the
     * accent ("on" states, icons, widgets) and very lightly tints the cards.
     */
    fun tinted(dark: Boolean, seed: Color): ColorScheme {
        val base = scheme(dark)
        val h = com.materialkolor.hct.Hct.fromInt(seed.toArgb())
        val chroma = maxOf(h.chroma, 40.0)
        fun tone(c: Double, t: Double) = Color(com.materialkolor.hct.Hct.from(h.hue, c, t).toInt())
        val accent = tone(chroma, if (dark) 72.0 else 45.0)
        val box = tone(chroma, if (dark) 40.0 else 55.0)
        fun tint(c: Color) = androidx.compose.ui.graphics.lerp(c, accent, if (dark) 0.07f else 0.05f)
        return base.copy(
            primaryContainer = box,
            onPrimaryContainer = tone(chroma * 0.4, if (dark) 96.0 else 99.0),
            inversePrimary = accent,
            tertiary = accent,
            onTertiary = tone(chroma * 0.4, if (dark) 12.0 else 98.0),
            tertiaryContainer = tint(base.tertiaryContainer),
            surfaceContainerLow = tint(base.surfaceContainerLow),
            surfaceContainer = tint(base.surfaceContainer),
            surfaceContainerHigh = tint(base.surfaceContainerHigh),
            surfaceContainerHighest = tint(base.surfaceContainerHighest),
            surfaceVariant = tint(base.surfaceVariant),
        )
    }

    /** Nothing motion: the standard curve (as nothing.tech), short, never a bounce. */
    val Ease = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
    const val FastMs = 150
    const val MediumMs = 250
    const val PageMs = 300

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
