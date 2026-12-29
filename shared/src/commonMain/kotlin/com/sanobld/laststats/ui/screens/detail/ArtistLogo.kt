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
import kotlin.math.max
import kotlin.math.min

/** Where the logo of an artist stands. [Pending]: not known yet, so nothing is shown in its place. */
internal sealed interface LogoState {
    data object Pending : LogoState
    data object None : LogoState
    data class Ready(val bitmap: ImageBitmap) : LogoState
}

/**
 * The logo of [name], or [LogoState.None] when [name] is blank. Already seen, it is there on the first
 * frame (or right after it is read from disk): the plain name never flashes before it.
 */
@Composable
internal fun rememberArtistLogo(name: String): LogoState {
    var url by remember(name) { mutableStateOf(if (name.isEmpty()) "" else ArtistLogoService.known(name)) }
    var gaveUp by remember(name) { mutableStateOf(false) }
    LaunchedEffect(name) {
        if (name.isEmpty()) return@LaunchedEffect
        val patience = launch { delay(PATIENCE_MS); gaveUp = true }
        val found = ArtistLogoService.find(name)
        patience.cancel()
        // A refreshed address waits for the next visit: the picture never swaps under the eyes.
        if (url.isNullOrEmpty() && !(url == "" && found.isEmpty())) url = found
    }
    val address = url
    val picture = rememberNetImage(address.orEmpty(), 1000)
    return when {
        address == null -> if (gaveUp) LogoState.None else LogoState.Pending
        address.isEmpty() -> LogoState.None
        picture is NetImageState.Ready -> LogoState.Ready(picture.bitmap)
        picture is NetImageState.Loading -> LogoState.Pending
        else -> LogoState.None
    }
}

/** How long a first lookup may keep the place empty before the name shows. */
private const val PATIENCE_MS = 2500L

/** What the logo's own pixels say: [light] from 0 (black) to 1 (white), [oneColor] when it is black, white or grey. */
internal class LogoTone(val light: Float, val oneColor: Boolean)

internal fun toneOf(bitmap: ImageBitmap): LogoTone {
    val px = IntArray(bitmap.width * bitmap.height)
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
    if (seen == 0) return LogoTone(1f, true)
    return LogoTone((light / seen).toFloat(), coloured < seen / 10)
}

/**
 * Colour the logo must be painted with on [surface], or null to keep its own.
 * A one colour logo takes the text colour (white on dark, black on light), so a black logo
 * stays readable on a dark page. A coloured one is repainted only when it would vanish.
 */
internal fun logoTint(tone: LogoTone, surface: Color, text: Color): Color? {
    if (tone.oneColor) return text
    val s = surface.luminance()
    val contrast = (max(tone.light, s) + 0.05f) / (min(tone.light, s) + 0.05f)
    return if (contrast < 2.2f) text else null
}

/** The logo centred, as large as the width allows without getting taller than a headline. */
@Composable
internal fun ArtistLogo(
    bitmap: ImageBitmap,
    name: String,
    modifier: Modifier = Modifier,
    surface: Color = MaterialTheme.colorScheme.surface,
    text: Color = MaterialTheme.colorScheme.onSurface,
    maxLogoHeight: Dp = 112.dp,
) {
    val tone = remember(bitmap) { toneOf(bitmap) }
    val tint = logoTint(tone, surface, text)?.let { ColorFilter.tint(it) }
    val ratio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // Wide logos fill the line, square ones may stand a little taller.
        val height = min(if (ratio < 1.8f) maxLogoHeight else maxLogoHeight * 0.8f, min(maxWidth, 440.dp) / ratio)
        Box(Modifier.widthIn(max = 440.dp).fillMaxWidth().height(height)) {
            // Soft shadow of the same shape, so it stands out on a busy picture.
            Image(
                bitmap, null, Modifier.fillMaxSize().offset(y = 1.5.dp), contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(surface.copy(alpha = 0.55f)),
            )
            Image(bitmap, name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, colorFilter = tint)
        }
    }
}
