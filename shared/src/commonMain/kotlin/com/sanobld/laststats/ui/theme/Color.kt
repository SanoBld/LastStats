package com.sanobld.laststats.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.blend.Blend
import com.materialkolor.hct.Hct
import com.materialkolor.palettes.TonalPalette
import com.materialkolor.scheme.DynamicScheme
import com.materialkolor.scheme.SchemeNeutral
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.scheme.SchemeVibrant

val DefaultAccent = Color(0xFF6750A4)

/** Named accents shown in the pickers, in display order. */
val AccentSwatches: Map<String, Color> = linkedMapOf(
    "purple" to Color(0xFF7C3AED),
    "blue" to Color(0xFF1D4ED8),
    "green" to Color(0xFF059669),
    "red" to Color(0xFFDC2626),
    "orange" to Color(0xFFD97706),
    "pink" to Color(0xFFDB2777),
    "teal" to Color(0xFF0F766E),
    "neutral" to Color(0xFF607D8B),
)

/** Accepts a named key ("purple", "blue"...) or a hex code "#RRGGBB". */
fun accentFromString(s: String?): Color {
    if (s.isNullOrEmpty()) return DefaultAccent
    if (s.startsWith("#") && s.length == 7) {
        val v = s.substring(1).toLongOrNull(16)
        if (v != null) return Color((0xFF000000L or v).toInt())
    }
    return AccentSwatches[s] ?: DefaultAccent
}

/** Uppercase "#RRGGBB". */
fun colorToHex(c: Color): String {
    val argb = c.toArgb()
    fun hex(v: Int) = v.toString(16).uppercase().padStart(2, '0')
    return "#" + hex((argb shr 16) and 0xFF) + hex((argb shr 8) and 0xFF) + hex(argb and 0xFF)
}

// ── HSL helpers ──────────────────────────────────────────────────────────────

private class Hsl(val h: Float, val s: Float, val l: Float)

private fun Color.toHsl(): Hsl {
    val out = FloatArray(3)
    ColorMath.colorToHSL(toArgb(), out)
    return Hsl(out[0], out[1], out[2])
}

private fun hsl(h: Float, s: Float, l: Float): Color =
    Color(ColorMath.HSLToColor(floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))

/** True for colours with (near) zero saturation: black, white and greys. */
fun isNeutralColor(c: Color): Boolean = c.toHsl().s < 0.03f

/** Same rule as Flutter's estimateBrightnessForColor. */
fun isDarkColor(c: Color): Boolean {
    val v = c.luminance() + 0.05f
    return v * v <= 0.15f
}

private fun toNeutralGray(c: Color): Color = hsl(0f, 0f, c.toHsl().l)

// ── Colour scheme from Material colour utilities ─────────────────────────────

private fun tone(p: TonalPalette, t: Int): Color = Color(p.tone(t))

private fun schemeOf(ds: DynamicScheme, dark: Boolean): ColorScheme {
    val p = ds.primaryPalette
    val s = ds.secondaryPalette
    val t = ds.tertiaryPalette
    val n = ds.neutralPalette
    val nv = ds.neutralVariantPalette
    val e = ds.errorPalette
    return if (dark) {
        darkColorScheme(
            primary = tone(p, 80), onPrimary = tone(p, 20),
            primaryContainer = tone(p, 30), onPrimaryContainer = tone(p, 90),
            inversePrimary = tone(p, 40),
            secondary = tone(s, 80), onSecondary = tone(s, 20),
            secondaryContainer = tone(s, 30), onSecondaryContainer = tone(s, 90),
            tertiary = tone(t, 80), onTertiary = tone(t, 20),
            tertiaryContainer = tone(t, 30), onTertiaryContainer = tone(t, 90),
            background = tone(n, 6), onBackground = tone(n, 90),
            surface = tone(n, 6), onSurface = tone(n, 90),
            surfaceVariant = tone(nv, 30), onSurfaceVariant = tone(nv, 80),
            surfaceTint = tone(p, 80),
            inverseSurface = tone(n, 90), inverseOnSurface = tone(n, 20),
            error = tone(e, 80), onError = tone(e, 20),
            errorContainer = tone(e, 30), onErrorContainer = tone(e, 90),
            outline = tone(nv, 60), outlineVariant = tone(nv, 30),
            scrim = Color.Black,
            surfaceBright = tone(n, 24), surfaceDim = tone(n, 6),
            surfaceContainerLowest = tone(n, 4), surfaceContainerLow = tone(n, 10),
            surfaceContainer = tone(n, 12), surfaceContainerHigh = tone(n, 17),
            surfaceContainerHighest = tone(n, 22),
        )
    } else {
        lightColorScheme(
            primary = tone(p, 40), onPrimary = tone(p, 100),
            primaryContainer = tone(p, 90), onPrimaryContainer = tone(p, 10),
            inversePrimary = tone(p, 80),
            secondary = tone(s, 40), onSecondary = tone(s, 100),
            secondaryContainer = tone(s, 90), onSecondaryContainer = tone(s, 10),
            tertiary = tone(t, 40), onTertiary = tone(t, 100),
            tertiaryContainer = tone(t, 90), onTertiaryContainer = tone(t, 10),
            background = tone(n, 98), onBackground = tone(n, 10),
            surface = tone(n, 98), onSurface = tone(n, 10),
            surfaceVariant = tone(nv, 90), onSurfaceVariant = tone(nv, 30),
            surfaceTint = tone(p, 40),
            inverseSurface = tone(n, 20), inverseOnSurface = tone(n, 95),
            error = tone(e, 40), onError = tone(e, 100),
            errorContainer = tone(e, 90), onErrorContainer = tone(e, 10),
            outline = tone(nv, 50), outlineVariant = tone(nv, 80),
            scrim = Color.Black,
            surfaceBright = tone(n, 98), surfaceDim = tone(n, 87),
            surfaceContainerLowest = tone(n, 100), surfaceContainerLow = tone(n, 96),
            surfaceContainer = tone(n, 94), surfaceContainerHigh = tone(n, 92),
            surfaceContainerHighest = tone(n, 90),
        )
    }
}

private fun dynamicSchemeFor(seed: Color, dark: Boolean, harmony: String): DynamicScheme {
    val hct = Hct.fromInt(seed.toArgb())
    return when (harmony) {
        "vivid" -> SchemeVibrant(hct, dark, 0.0)
        "soft" -> SchemeNeutral(hct, dark, 0.0)
        else -> SchemeTonalSpot(hct, dark, 0.0)
    }
}

/** Applies [f] to the roles that carry a hue, so a grey seed can be made truly grey. */
private fun ColorScheme.mapAll(f: (Color) -> Color): ColorScheme = copy(
    primary = f(primary), onPrimary = f(onPrimary),
    primaryContainer = f(primaryContainer), onPrimaryContainer = f(onPrimaryContainer),
    secondary = f(secondary), onSecondary = f(onSecondary),
    secondaryContainer = f(secondaryContainer), onSecondaryContainer = f(onSecondaryContainer),
    tertiary = f(tertiary), onTertiary = f(onTertiary),
    tertiaryContainer = f(tertiaryContainer), onTertiaryContainer = f(onTertiaryContainer),
    outline = f(outline), outlineVariant = f(outlineVariant),
    surfaceTint = f(surfaceTint),
    background = f(background), onBackground = f(onBackground),
    surface = f(surface), onSurface = f(onSurface),
    surfaceVariant = f(surfaceVariant), onSurfaceVariant = f(onSurfaceVariant),
    surfaceDim = f(surfaceDim), surfaceBright = f(surfaceBright),
    surfaceContainerLowest = f(surfaceContainerLowest), surfaceContainerLow = f(surfaceContainerLow),
    surfaceContainer = f(surfaceContainer), surfaceContainerHigh = f(surfaceContainerHigh),
    surfaceContainerHighest = f(surfaceContainerHighest),
)

/**
 * The colour utilities add a faint hue even to a seed with no chroma.
 * For a black, white or grey accent this removes that tint again.
 */
fun neutralizeIfGraySeed(scheme: ColorScheme, seed: Color): ColorScheme =
    if (!isNeutralColor(seed)) scheme else scheme.mapAll(::toNeutralGray)

/** Same fix for a scheme that came from the system (wallpaper colours). */
fun neutralizeIfGraySchemeItself(scheme: ColorScheme): ColorScheme =
    neutralizeIfGraySeed(scheme, scheme.primary)

/**
 * The colour styles. Every one is generated by the Material colour algorithm (HCT palettes, 2025
 * spec), so each role keeps the contrast Material guarantees in light, dark and black themes.
 *
 * Two families, so the difference between them is plain to see:
 *  - one hue ("tone on tone"): every role, surfaces included, comes from the hue of the accent.
 *    They only differ by how colourful they are. Nothing of another hue can slip in.
 *      soft < mono < tinted (coloured surfaces) < vivid
 *  - several hues: Material's own styles, with complementary colours by design.
 *      classic, expressive, content (faithful to the accent), rainbow, fruit
 *  - gray: no colour at all. dynamic: picks a style from how colourful the accent is.
 */
private class OneHue(val primary: Double, val secondary: Double, val tertiary: Double, val neutral: Double, val neutralVariant: Double)

private val OneHueStyles = mapOf(
    // Neutrals keep a visible share of the hue: texts and backgrounds are tints of the accent, never plain black or white
    "soft" to OneHue(primary = 24.0, secondary = 12.0, tertiary = 18.0, neutral = 8.0, neutralVariant = 12.0),
    "mono" to OneHue(primary = 44.0, secondary = 18.0, tertiary = 28.0, neutral = 10.0, neutralVariant = 16.0),
    "tinted" to OneHue(primary = 48.0, secondary = 24.0, tertiary = 32.0, neutral = 16.0, neutralVariant = 24.0),
    "vivid" to OneHue(primary = 90.0, secondary = 40.0, tertiary = 60.0, neutral = 12.0, neutralVariant = 18.0),
)

/** Every key of the colour styles, in the order of the settings menu (one-hue family first). */
val ColorHarmonyKeys = listOf("dynamic", "mono", "tinted", "vivid", "soft", "classic", "expressive", "content", "rainbow", "fruit", "gray")

/** True for the styles drawn from the accent's hue only. */
fun isOneHueHarmony(harmony: String): Boolean = harmony in OneHueStyles

private fun keyColor(hue: Double, chroma: Double): Color = Color(Hct.from(hue, chroma, 50.0).toInt())

/**
 * Builds the app colour scheme for a seed and a style (see [ColorHarmonyKeys]).
 */
fun buildAppScheme(seed: Color, dark: Boolean, harmony: String, fromImage: Boolean = false): ColorScheme {
    val hct = Hct.fromInt(seed.toArgb())
    // A black, white or grey accent has no hue to build on: every style becomes Material's own
    // grey scheme (made with its contrast rules, instead of a coloured scheme greyed afterwards)
    val neutralSeed = isNeutralColor(seed)
    val one = if (neutralSeed) null else OneHueStyles[harmony]
    val style = if (neutralSeed) com.materialkolor.PaletteStyle.Monochrome else when (harmony) {
        "expressive" -> com.materialkolor.PaletteStyle.Expressive
        "rainbow" -> com.materialkolor.PaletteStyle.Rainbow
        "fruit" -> com.materialkolor.PaletteStyle.FruitSalad
        "content" -> com.materialkolor.PaletteStyle.Fidelity
        "gray" -> com.materialkolor.PaletteStyle.Monochrome
        "dynamic" -> when {
            hct.chroma < 16.0 -> com.materialkolor.PaletteStyle.Neutral
            hct.chroma < 48.0 -> com.materialkolor.PaletteStyle.TonalSpot
            else -> com.materialkolor.PaletteStyle.Vibrant
        }
        else -> com.materialkolor.PaletteStyle.TonalSpot
    }
    val generated = runCatching {
        if (one != null) {
            // One hue: the five palettes share the accent's hue, only their colourfulness differs
            val h = hct.hue
            com.materialkolor.dynamicColorScheme(
                seedColor = seed, isDark = dark,
                primary = keyColor(h, one.primary),
                secondary = keyColor(h, one.secondary),
                tertiary = keyColor(h, one.tertiary),
                neutral = keyColor(h, one.neutral),
                neutralVariant = keyColor(h, one.neutralVariant),
                style = com.materialkolor.PaletteStyle.TonalSpot,
                specVersion = com.materialkolor.dynamiccolor.ColorSpec.SpecVersion.SPEC_2025,
            )
        } else if (fromImage && !neutralSeed) {
            // Colours taken from a cover or a photo: the main colour IS the picture's colour, and the
            // backgrounds are tinted with it. Styles like Expressif or Salade de fruits turn the hue
            // right round, which gave a page with nothing of the picture in it.
            com.materialkolor.dynamicColorScheme(
                seedColor = seed, isDark = dark, style = style,
                primary = Color(Hct.from(hct.hue, maxOf(hct.chroma, 32.0), 50.0).toInt()),
                neutral = keyColor(hct.hue, 8.0), neutralVariant = keyColor(hct.hue, 12.0),
                specVersion = com.materialkolor.dynamiccolor.ColorSpec.SpecVersion.SPEC_2025,
            )
        } else if (harmony == "dynamic" && !neutralSeed && hct.chroma >= 16.0) {
            // Automatic: texts and backgrounds lean towards the accent too (tints, not plain grey)
            com.materialkolor.dynamicColorScheme(
                seedColor = seed, isDark = dark, style = style,
                neutral = keyColor(hct.hue, 8.0), neutralVariant = keyColor(hct.hue, 12.0),
                specVersion = com.materialkolor.dynamiccolor.ColorSpec.SpecVersion.SPEC_2025,
            )
        } else {
            com.materialkolor.dynamicColorScheme(
                seedColor = seed, isDark = dark, style = style,
                specVersion = com.materialkolor.dynamiccolor.ColorSpec.SpecVersion.SPEC_2025,
            )
        }
    }.getOrElse { schemeOf(dynamicSchemeFor(seed, dark, harmony), dark) }
    return generated.readableContainers(dark)
}

/**
 * Coloured cards hold ordinary text too (titles, grey captions, accent figures), not only their own
 * "on" colour. Their tone is kept near the page's (pale in light themes, deep in dark ones) so every
 * one of those texts reads on them.
 */
private fun ColorScheme.readableContainers(dark: Boolean): ColorScheme {
    fun fix(box: Color, on: Color): Pair<Color, Color> {
        val h = Hct.fromInt(box.toArgb())
        if (if (dark) h.tone <= 18.0 else h.tone >= 90.0) return box to on
        val fill = Color(Hct.from(h.hue, h.chroma, if (dark) 18.0 else 90.0).toInt())
        val text = Color(Hct.from(h.hue, minOf(h.chroma, 32.0), if (dark) 92.0 else 12.0).toInt())
        return fill to text
    }
    val (p, onP) = fix(primaryContainer, onPrimaryContainer)
    val (s, onS) = fix(secondaryContainer, onSecondaryContainer)
    val (t, onT) = fix(tertiaryContainer, onTertiaryContainer)
    val (e, onE) = fix(errorContainer, onErrorContainer)
    return copy(
        primaryContainer = p, onPrimaryContainer = onP,
        secondaryContainer = s, onSecondaryContainer = onS,
        tertiaryContainer = t, onTertiaryContainer = onT,
        errorContainer = e, onErrorContainer = onE,
    )
}

/** Moves the error colours towards the primary, like the system colour "harmonize". */
fun harmonizeErrorColors(s: ColorScheme): ColorScheme {
    val source = s.primary.toArgb()
    fun h(c: Color) = Color(Blend.harmonize(c.toArgb(), source))
    return s.copy(
        error = h(s.error), onError = h(s.onError),
        errorContainer = h(s.errorContainer), onErrorContainer = h(s.onErrorContainer),
    )
}

/** Scheme from the system wallpaper colours with the chosen harmony. */
fun buildSystemScheme(system: ColorScheme, harmony: String, dark: Boolean): ColorScheme =
    // "Classic" is the system's own palette, untouched; any other style is rebuilt from the
    // wallpaper's main colour, so a style looks the same whether the colour comes from the
    // wallpaper or from the accent picker
    if (harmony == "classic") neutralizeIfGraySchemeItself(harmonizeErrorColors(system)).readableContainers(dark)
    else buildAppScheme(system.primary, dark, harmony)

/** Pure black surfaces for OLED screens (Metrolist "pure black"). */
fun applyOled(dark: ColorScheme, harmony: String): ColorScheme {
    // Only the page itself turns black. Containers keep a darkened (still tinted) tone, as in the
    // Material "AMOLED" schemes of Tomato and Metrolist: with every container black too, cards,
    // tonal buttons, chips and sheets disappeared into the background.
    fun dim(c: Color, k: Float) = lerp(c, Color.Black, k)
    val oled = dark.copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = dim(dark.surfaceContainerLow, 0.55f),
        surfaceContainer = dim(dark.surfaceContainer, 0.42f),
        surfaceContainerHigh = dim(dark.surfaceContainerHigh, 0.30f),
        surfaceContainerHighest = dim(dark.surfaceContainerHighest, 0.22f),
        surfaceBright = dim(dark.surfaceBright, 0.22f),
        surfaceVariant = dim(dark.surfaceVariant, 0.30f),
    )
    return oled
}

/** True when the "night" window applies at [hour] (it can wrap past midnight). */
fun isNightByHour(dayStartHour: Int, nightStartHour: Int, hour: Int): Boolean {
    if (nightStartHour == dayStartHour) return false
    return if (nightStartHour > dayStartHour) {
        hour >= nightStartHour || hour < dayStartHour
    } else {
        hour >= nightStartHour && hour < dayStartHour
    }
}

/** Blend of two schemes, used to animate an accent change. */
fun lerpScheme(a: ColorScheme, b: ColorScheme, f: Float): ColorScheme = when {
    f <= 0f -> a
    f >= 1f -> b
    else -> a.copy(
        primary = lerp(a.primary, b.primary, f), onPrimary = lerp(a.onPrimary, b.onPrimary, f),
        primaryContainer = lerp(a.primaryContainer, b.primaryContainer, f),
        onPrimaryContainer = lerp(a.onPrimaryContainer, b.onPrimaryContainer, f),
        inversePrimary = lerp(a.inversePrimary, b.inversePrimary, f),
        secondary = lerp(a.secondary, b.secondary, f), onSecondary = lerp(a.onSecondary, b.onSecondary, f),
        secondaryContainer = lerp(a.secondaryContainer, b.secondaryContainer, f),
        onSecondaryContainer = lerp(a.onSecondaryContainer, b.onSecondaryContainer, f),
        tertiary = lerp(a.tertiary, b.tertiary, f), onTertiary = lerp(a.onTertiary, b.onTertiary, f),
        tertiaryContainer = lerp(a.tertiaryContainer, b.tertiaryContainer, f),
        onTertiaryContainer = lerp(a.onTertiaryContainer, b.onTertiaryContainer, f),
        background = lerp(a.background, b.background, f), onBackground = lerp(a.onBackground, b.onBackground, f),
        surface = lerp(a.surface, b.surface, f), onSurface = lerp(a.onSurface, b.onSurface, f),
        surfaceVariant = lerp(a.surfaceVariant, b.surfaceVariant, f),
        onSurfaceVariant = lerp(a.onSurfaceVariant, b.onSurfaceVariant, f),
        surfaceTint = lerp(a.surfaceTint, b.surfaceTint, f),
        inverseSurface = lerp(a.inverseSurface, b.inverseSurface, f),
        inverseOnSurface = lerp(a.inverseOnSurface, b.inverseOnSurface, f),
        error = lerp(a.error, b.error, f), onError = lerp(a.onError, b.onError, f),
        errorContainer = lerp(a.errorContainer, b.errorContainer, f),
        onErrorContainer = lerp(a.onErrorContainer, b.onErrorContainer, f),
        outline = lerp(a.outline, b.outline, f), outlineVariant = lerp(a.outlineVariant, b.outlineVariant, f),
        scrim = lerp(a.scrim, b.scrim, f),
        surfaceBright = lerp(a.surfaceBright, b.surfaceBright, f), surfaceDim = lerp(a.surfaceDim, b.surfaceDim, f),
        surfaceContainer = lerp(a.surfaceContainer, b.surfaceContainer, f),
        surfaceContainerHigh = lerp(a.surfaceContainerHigh, b.surfaceContainerHigh, f),
        surfaceContainerHighest = lerp(a.surfaceContainerHighest, b.surfaceContainerHighest, f),
        surfaceContainerLow = lerp(a.surfaceContainerLow, b.surfaceContainerLow, f),
        surfaceContainerLowest = lerp(a.surfaceContainerLowest, b.surfaceContainerLowest, f),
        // The Wrapped posters are painted with these: left out, their ground jumped at the end of the fade
        primaryFixed = lerp(a.primaryFixed, b.primaryFixed, f),
        primaryFixedDim = lerp(a.primaryFixedDim, b.primaryFixedDim, f),
        onPrimaryFixed = lerp(a.onPrimaryFixed, b.onPrimaryFixed, f),
        onPrimaryFixedVariant = lerp(a.onPrimaryFixedVariant, b.onPrimaryFixedVariant, f),
        secondaryFixed = lerp(a.secondaryFixed, b.secondaryFixed, f),
        secondaryFixedDim = lerp(a.secondaryFixedDim, b.secondaryFixedDim, f),
        onSecondaryFixed = lerp(a.onSecondaryFixed, b.onSecondaryFixed, f),
        onSecondaryFixedVariant = lerp(a.onSecondaryFixedVariant, b.onSecondaryFixedVariant, f),
        tertiaryFixed = lerp(a.tertiaryFixed, b.tertiaryFixed, f),
        tertiaryFixedDim = lerp(a.tertiaryFixedDim, b.tertiaryFixedDim, f),
        onTertiaryFixed = lerp(a.onTertiaryFixed, b.onTertiaryFixed, f),
        onTertiaryFixedVariant = lerp(a.onTertiaryFixedVariant, b.onTertiaryFixedVariant, f),
    )
}

/** Colour of a tonal step of [seed], used to tint cards from a cover colour. */
fun tonalColor(seed: Color, tone: Int): Color =
    Color(TonalPalette.fromHct(Hct.fromInt(seed.toArgb())).tone(tone))


/**
 * Colours of a podium (#1, #2, #3) and of their text: one hue, three clearly different steps
 * (strong, middle, soft), in every colour style. Before, #2 and #3 used the secondary and tertiary
 * containers, which are almost the same in the one-hue styles. A grey scheme gives a grey podium.
 */
fun podiumColors(s: ColorScheme): List<Pair<Color, Color>> {
    val dark = isDarkColor(s.surface)
    val p = Hct.fromInt(s.primary.toArgb())
    val chroma = if (p.chroma < 8.0) 0.0 else p.chroma
    // Text = a deep or a pale tint of the same hue (never plain black or white), 50+ tones away from its bar
    val textChroma = if (chroma == 0.0) 0.0 else maxOf(chroma * 0.5, 24.0)
    fun step(tone: Double, k: Double): Pair<Color, Color> {
        val c = Color(Hct.from(p.hue, chroma * k, tone).toInt())
        val on = if (tone >= 60.0) Hct.from(p.hue, textChroma, minOf(20.0, tone - 50.0)) else Hct.from(p.hue, textChroma * 0.6, 95.0)
        return c to Color(on.toInt())
    }
    return if (dark) listOf(s.primary to s.onPrimary, step(44.0, 0.85), step(30.0, 0.6))
    else listOf(s.primary to s.onPrimary, step(68.0, 0.8), step(88.0, 0.5))
}

/** Five tones of the accent for charts (darkest first in light themes), then the outline colour. */
fun accentTones(s: ColorScheme): List<Color> {
    val dark = isDarkColor(s.surface)
    val p = Hct.fromInt(s.primary.toArgb())
    val chroma = if (p.chroma < 8.0) 0.0 else maxOf(p.chroma, 36.0)
    val tones = if (dark) listOf(88.0, 76.0, 64.0, 52.0, 40.0) else listOf(28.0, 40.0, 52.0, 64.0, 76.0)
    return tones.map { Color(Hct.from(p.hue, chroma, it).toInt()) } + s.outline
}
