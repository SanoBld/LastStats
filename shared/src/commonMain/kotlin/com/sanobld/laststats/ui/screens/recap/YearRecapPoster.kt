/*
 * Poster colours and backdrop of the year story, from Metrolist's Wrapped (WrappedVisuals.kt).
 * Metrolist Project (C) 2026, GPL-3.0. Adapted for LastStats: one palette per slide instead of per chapter,
 * and a ColorScheme built from it so the existing slides take the poster colours without being rewritten.
 */
package com.sanobld.laststats.ui.screens.recap

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Poster colours. Fixed roles keep the same tones in light and dark themes, so every slide stays loud. */
@Immutable
internal data class YrPalette(
    val background: Color,
    val ink: Color,
    val fill: Color,
    val glow: Color,
    val sticker: Color = fill,
    val onSticker: Color = background,
    val pill: Color = ink,
    val onPill: Color = background,
    val vinyl: Color = ink,
    /** Colour of the moving pattern behind the art (the ink, or the picture's colour over a picture). */
    val pattern: Color = ink,
)

/**
 * Colours of slide [index]: posters alternate light and dark and rotate through the three accent hues
 * (Metrolist's wrappedPalette). A pure black theme keeps black grounds.
 */
internal fun yrPalette(c: ColorScheme, index: Int): YrPalette {
    val pureBlack = c.surface == Color.Black
    val darkTheme = c.surface.luminance() < 0.5f
    val inverted = index % 2 == 1
    val light: Color
    val deep: Color
    val container: Color
    val onContainer: Color
    val accent: Color
    when (index % 3) {
        0 -> {
            light = c.primaryFixed; deep = c.onPrimaryFixed
            container = c.primaryContainer; onContainer = c.onPrimaryContainer
            accent = c.tertiaryFixedDim
        }
        1 -> {
            light = c.tertiaryFixed; deep = c.onTertiaryFixed
            container = c.tertiaryContainer; onContainer = c.onTertiaryContainer
            accent = c.primaryFixedDim
        }
        else -> {
            light = c.secondaryFixed; deep = c.onSecondaryFixed
            container = c.secondaryContainer; onContainer = c.onSecondaryContainer
            accent = if (inverted) c.tertiaryFixedDim else c.primaryFixedDim
        }
    }
    // Same roles as Metrolist's WrappedPalette(background, ink, fill, sticker, onSticker, pill, onPill, vinyl, glow)
    val raw = when {
        pureBlack || inverted -> YrPalette(if (pureBlack) Color.Black else deep, light, accent, accent, accent, deep, light, deep, accent)
        // Dark theme: the light posters move to the theme's dark containers instead of glowing pastel grounds
        darkTheme && container.luminance() < 0.5f -> YrPalette(container, onContainer, accent, accent, accent, deep, onContainer, container, deep)
        else -> YrPalette(light, deep, deep, accent, deep, accent, deep, light, deep)
    }
    return raw.readable()
}

/** WCAG contrast ratio of two colours (1 to 21). */
internal fun yrContrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** [c] pushed towards [to] until it reads on [bg] (some themes give accents too close to the ground). */
internal fun yrReadable(c: Color, bg: Color, to: Color, min: Float): Color {
    if (yrContrast(c, bg) >= min) return c
    for (i in 1..10) {
        val x = lerp(c, to, i / 10f)
        if (yrContrast(x, bg) >= min) return x
    }
    return to
}

/** Every text colour of the palette made readable on what it sits on. */
internal fun YrPalette.readable(): YrPalette {
    val far = if (background.luminance() > 0.5f) Color.Black else Color.White
    val ink2 = yrReadable(ink, background, far, 7f)
    val fill2 = yrReadable(fill, background, ink2, 3.5f)
    val sticker2 = yrReadable(sticker, background, ink2, 1.6f)
    val onSticker2 = yrReadable(onSticker, sticker2, if (sticker2.luminance() > 0.5f) Color.Black else Color.White, 4.5f)
    val onPill2 = yrReadable(onPill, pill, if (pill.luminance() > 0.5f) Color.Black else Color.White, 4.5f)
    return copy(ink = ink2, fill = fill2, sticker = sticker2, onSticker = onSticker2, onPill = onPill2)
}

/**
 * Palette of a slide shown over its picture: white text, dark tinted tiles and pills that stay readable on
 * any picture (before, the tiles took the theme's light ground and white text disappeared on them).
 */
internal fun yrImagePalette(c: ColorScheme): YrPalette {
    // [c] is the dark scheme made from the picture's own colour: tiles, stickers and pills take its tones
    val deep = lerp(c.primaryContainer, Color.Black, 0.45f)
    return YrPalette(
        background = deep,
        ink = Color.White,
        fill = c.primary,
        glow = c.tertiary,
        sticker = c.primary,
        onSticker = c.onPrimary,
        pill = c.primaryFixed,
        onPill = c.onPrimaryFixed,
        vinyl = c.primaryFixedDim,
        // Over a picture the pattern takes its colour (white waves fought with the photo)
        pattern = c.primary,
    ).readable()
}

/**
 * A full colour scheme painted with [p]: the slides read `MaterialTheme.colorScheme`, so they take the poster
 * colours (ground, ink, tiles) as they are. Tiles are the ink washed over the ground.
 */
internal fun yrPosterScheme(base: ColorScheme, p: YrPalette): ColorScheme {
    fun wash(k: Float) = p.ink.copy(alpha = k).compositeOver(p.background)
    val glowTile = p.glow.copy(alpha = 0.45f).compositeOver(p.background)
    val onGlowTile = if (glowTile.luminance() > 0.5f) lerp(p.ink, Color.Black, 0.2f) else lerp(p.ink, Color.White, 0.2f)
    return base.copy(
        background = p.background,
        onBackground = p.ink,
        surface = p.background,
        onSurface = p.ink,
        surfaceVariant = wash(0.12f),
        onSurfaceVariant = p.ink.copy(alpha = 0.78f).compositeOver(p.background),
        surfaceContainerLowest = wash(0.03f),
        surfaceContainerLow = wash(0.06f),
        surfaceContainer = wash(0.09f),
        surfaceContainerHigh = wash(0.12f),
        surfaceContainerHighest = wash(0.16f),
        primary = p.fill,
        onPrimary = p.background,
        primaryContainer = wash(0.14f),
        onPrimaryContainer = p.ink,
        secondary = p.ink.copy(alpha = 0.85f).compositeOver(p.background),
        onSecondary = p.background,
        secondaryContainer = wash(0.2f),
        onSecondaryContainer = p.ink,
        tertiary = p.glow,
        onTertiary = if (p.glow.luminance() > 0.5f) Color.Black else Color.White,
        tertiaryContainer = glowTile,
        onTertiaryContainer = onGlowTile,
        outline = p.ink.copy(alpha = 0.5f).compositeOver(p.background),
        outlineVariant = p.ink.copy(alpha = 0.22f).compositeOver(p.background),
    )
}

/**
 * The poster ground: the slide colour, lit by soft pools of the accent colour that drift like light on water,
 * blending into the next slide's colours while swiping (Metrolist's WrappedBackdrop).
 */
@Composable
internal fun YrPosterBackdrop(palettes: List<YrPalette>, position: () -> Float, modifier: Modifier = Modifier) {
    if (palettes.isEmpty()) return
    // Still glows with reduced motion and on less powerful devices (lite mode): no redraw every frame
    val still = LocalReducedMotion.current || com.sanobld.laststats.core.rememberLiteMode()
    val drift: State<Float> = if (still) {
        remember { mutableStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "yrDrift").animateFloat(
            0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "drift",
        )
    }
    Canvas(modifier) {
        val raw = position().coerceIn(0f, palettes.lastIndex.toFloat())
        // The colours always follow the swipe (a fade, never a jump), even when the light pools stand still
        val progress = raw
        val index = floor(progress).toInt()
        val next = (index + 1).coerceAtMost(palettes.lastIndex)
        val fraction = progress - index
        val background = lerp(palettes[index].background, palettes[next].background, fraction)
        val glow = lerp(palettes[index].glow, palettes[next].glow, fraction)
        val light = background.luminance() > 0.5f
        drawRect(background)
        val turn = drift.value * 2f * PI.toFloat()
        val span = maxOf(size.width, size.height)
        repeat(3) { pool ->
            // Whole turns per cycle keep the loop seamless; each pool moves at its own pace
            val d = turn * (pool + 2)
            val center = Offset(
                size.width * (0.5f + 0.38f * sin(d + pool * 2.1f)) - size.width * 0.2f * sin(fraction * PI.toFloat()) * (pool + 1),
                size.height * (0.3f + 0.25f * pool + 0.12f * cos(d + pool * 1.7f)),
            )
            val radius = span * (0.42f + 0.08f * pool)
            val color = if (pool == 1) (if (light) Color.White else glow) else glow
            val alpha = if (light) (if (pool == 1) 0.55f else 0.5f) else (if (pool == 1) 0.18f else 0.3f)
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), center, radius), radius, center)
        }
    }
}

/** Slide content in the poster colours of slide [index]. */
@Composable
internal fun YrPosterScheme(base: ColorScheme, index: Int, content: @Composable () -> Unit) {
    val p = remember(base, index) { yrPalette(base, index) }
    val sc = remember(base, index) { yrPosterScheme(base, p) }
    MaterialTheme(colorScheme = sc, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides sc.onSurface,
            LocalYrPoster provides p,
        ) { content() }
    }
}

/** Poster colours of the slide being drawn; null over a picture (the slide then uses its own scheme). */
internal val LocalYrPoster = androidx.compose.runtime.staticCompositionLocalOf<YrPalette?> { null }
