/*
 * Showing the artist's logo in place of their name is adapted from Metrolist
 * (ui/screens/ArtistScreen.kt), Copyright (C) 2026 Metrolist Project, GPL-3.0.
 * https://github.com/MetrolistGroup/Metrolist
 */
package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sanobld.laststats.data.remote.ArtistLogoService
import com.sanobld.laststats.ui.components.NetImageState
import com.sanobld.laststats.ui.components.rememberNetImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Where the logo of a name stands. [None]: the written name is shown. [Pending]: a logo is on its way. */
internal sealed interface LogoState {
    data object Pending : LogoState
    data object None : LogoState
    data class Ready(val bitmap: ImageBitmap) : LogoState
}

/**
 * The logo of an artist, album or track ([type] is "artists", "albums" or "tracks").
 *
 * A page shows the written name until a logo is really there, then changes once. A logo found on an
 * earlier visit is shown straight away, without the written name first. [holdWhileSearching] is for
 * a choice that must not be made before the answer is known (sharing): it stays [LogoState.Pending].
 */
@Composable
internal fun rememberLogo(type: String, name: String, artist: String, holdWhileSearching: Boolean = false): LogoState {
    val before = remember(type, name, artist) { ArtistLogoService.known(type, name, artist) }
    var url by remember(type, name, artist) { mutableStateOf(before) }
    var gaveUp by remember(type, name, artist) { mutableStateOf(false) }
    LaunchedEffect(type, name, artist) {
        // A stored picture that cannot be read, or a slow answer: the name does not stay hidden.
        val patience = launch { delay(PATIENCE_MS); gaveUp = true }
        val found = ArtistLogoService.find(type, name, artist)
        // A refreshed address waits for the next visit: the picture never swaps under the eyes.
        if (url.isNullOrEmpty()) url = found
        if (found.isEmpty()) patience.cancel()
    }
    val address = url.orEmpty()
    val picture = rememberNetImage(address, 1000)
    // A picture on a solid background is a photo or a box, not a logo.
    val usable = (picture as? NetImageState.Ready)?.let { remember(it.bitmap) { hasTransparency(it.bitmap) } } ?: false
    val expected = holdWhileSearching || !before.isNullOrEmpty()
    return when {
        address.isNotEmpty() && picture is NetImageState.Ready -> if (usable) LogoState.Ready(picture.bitmap) else LogoState.None
        address.isNotEmpty() && picture is NetImageState.Failed -> LogoState.None
        expected && !gaveUp && url != "" -> LogoState.Pending
        else -> LogoState.None
    }
}

/** At least a sixth of the picture lets the page show through. */
internal fun hasTransparency(bitmap: ImageBitmap): Boolean {
    val px = IntArray(bitmap.width * bitmap.height)
    bitmap.readPixels(px)
    return px.count { (it ushr 24) < 128 } > px.size / 6
}

/** How long the place may stay empty for a logo that is expected. */
private const val PATIENCE_MS = 2500L

/** Height kept for the name on a page, written or drawn: the page under it never moves. */
internal val LOGO_SLOT = 176.dp

/**
 * What the logo's own pixels say: [light] from 0 (black) to 1 (white), [oneColor] when it is black,
 * white or grey, [shaded] when its shape is drawn inside (outline, texture, light next to dark).
 */
internal class LogoTone(val light: Float, val oneColor: Boolean, val shaded: Boolean)

internal fun toneOf(bitmap: ImageBitmap): LogoTone {
    val width = bitmap.width
    val px = IntArray(width * bitmap.height)
    bitmap.readPixels(px)
    var seen = 0
    var coloured = 0
    var light = 0.0
    var i = 0
    while (i < px.size) {
        val c = px[i]
        i += 3
        if ((c ushr 24) < 128) continue
        val color = Color(c)
        seen++
        light += color.luminance()
        if (max(color.red, max(color.green, color.blue)) - min(color.red, min(color.green, color.blue)) > 0.16f) coloured++
    }
    if (seen == 0) return LogoTone(1f, oneColor = true, shaded = false)
    return LogoTone((light / seen).toFloat(), coloured < seen / 10, hasInnerDetail(px, width))
}

/**
 * True when solid pixels close to each other differ a lot in brightness. Painted with one colour,
 * such a logo would lose its letters and become a blot. A smooth gradient does not count.
 */
private fun hasInnerDetail(px: IntArray, width: Int): Boolean {
    val step = max(2, width / 200)
    var solid = 0
    var edges = 0
    fun brightness(c: Int) = ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
    fun differs(at: Int, from: Int) = at < px.size && (px[at] ushr 24) >= 200 && abs(brightness(px[at]) - from) > 64
    for (i in px.indices) {
        val c = px[i]
        if ((c ushr 24) < 200) continue
        solid++
        val here = brightness(c)
        if ((i % width + step < width && differs(i + step, here)) || differs(i + step * width, here)) edges++
    }
    return edges > solid * 3 / 100
}

/**
 * Colour the logo must be painted with on [surface], or null to keep its own.
 * A one colour logo takes the text colour (white on dark, black on light), so a black logo
 * stays readable on a dark page. A coloured one is repainted only when it would vanish.
 * A [LogoTone.shaded] one is never repainted: painting fills its whole outline.
 */
internal fun logoTint(tone: LogoTone, surface: Color, text: Color): Color? {
    if (tone.shaded) return null
    if (tone.oneColor) return text
    return if (contrast(tone, surface) < 2.2f) text else null
}

private fun contrast(tone: LogoTone, surface: Color): Float {
    val s = surface.luminance()
    return (max(tone.light, s) + 0.05f) / (min(tone.light, s) + 0.05f)
}

/** The logo centred, as large as the width allows, up to [maxLogoHeight]. */
@Composable
internal fun ArtistLogo(
    bitmap: ImageBitmap,
    name: String,
    modifier: Modifier = Modifier,
    surface: Color = MaterialTheme.colorScheme.surface,
    text: Color = MaterialTheme.colorScheme.onSurface,
    maxLogoHeight: Dp = 168.dp,
) {
    val tone = remember(bitmap) { toneOf(bitmap) }
    val tint = logoTint(tone, surface, text)?.let { ColorFilter.tint(it) }
    val ratio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Wide logos fill the line, square ones may stand a little taller.
        val height = min(if (ratio < 1.8f) maxLogoHeight else maxLogoHeight * 0.8f, min(maxWidth, 560.dp) / ratio)
        Box(Modifier.widthIn(max = 560.dp).fillMaxWidth().height(height)) {
            // Soft shadow of the same shape, so it stands out on a busy picture.
            Image(
                bitmap, null, Modifier.fillMaxSize().offset(y = 1.5.dp), contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(surface.copy(alpha = 0.55f)),
            )
            Image(bitmap, name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = tint)
        }
    }
}
