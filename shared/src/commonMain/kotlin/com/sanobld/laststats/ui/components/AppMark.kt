package com.sanobld.laststats.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.decodeImageBitmap
import com.sanobld.laststats.resources.Res
import com.sanobld.laststats.system.AppIconService
import kotlinx.coroutines.withContext

/** The four original logos of the Google theme set (used by the onboarding animation). */
val GoogleLogoKeys = listOf("google", "google_yellow", "google_green", "google_blue")

/** Every colour logo with its hue (degrees); the grey one is used for grey themes. */
val LogoHues = listOf("google" to 0f, "google_rose" to 353f, "google_orange" to 33f, "google_yellow" to 38f, "google_lime" to 113f, "google_green" to 145f, "google_turquoise" to 173f, "google_cyan" to 193f, "google_blue" to 223f, "google_violet" to 273f, "google_magenta" to 313f)
val AllLogoKeys = LogoHues.map { it.first } + "google_gray"

/**
 * Which real logo to show: the launcher icon when it is one of the logos of the set,
 * otherwise the one whose hue is closest to the app colour.
 */
fun logoKeyFor(primary: Color): String {
    val chosen = try {
        AppIconService.current()
    } catch (_: Exception) {
        "default"
    }
    if (chosen in AllLogoKeys) return chosen
    val argb = primary.toArgb()
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    if (max - min < 0.08f) return "google_gray" // grey themes
    val h = when (max) {
        r -> 60f * (((g - b) / (max - min)) % 6f)
        g -> 60f * ((b - r) / (max - min) + 2f)
        else -> 60f * ((r - g) / (max - min) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return LogoHues.minByOrNull { val d = kotlin.math.abs(it.second - h); minOf(d, 360f - d) }!!.first
}

private val logoCache = HashMap<String, ImageBitmap>()

/** Loads one logo picture (kept in memory once read). */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
fun rememberLogo(key: String): ImageBitmap? {
    val bmp by produceState(logoCache[key], key) {
        if (value != null) return@produceState
        value = try {
            withContext(IoDispatcher) { decodeImageBitmap(Res.readBytes("files/app_icons/$key.png")) }
                ?.also { logoCache[key] = it }
        } catch (_: Exception) {
            null
        }
    }
    return bmp
}

/**
 * The real LastStats logo (not a drawing of it): the Google theme logo that matches the app,
 * or [key] when given. Transparent around the mark, so it sits on any background.
 */
@Composable
fun AppMark(size: Dp, modifier: Modifier = Modifier, key: String? = null, tint: Color? = null) {
    val k = key ?: logoKeyFor(MaterialTheme.colorScheme.primary)
    val bmp = rememberLogo(k)
    Box(modifier.size(size)) {
        if (bmp != null) {
            Image(
                bmp, contentDescription = "LastStats", modifier = Modifier.size(size),
                // One colour: the shape of the real logo filled with [tint]
                colorFilter = tint?.let { androidx.compose.ui.graphics.ColorFilter.tint(it) },
            )
        }
    }
}

/**
 * The LastStats logo in ONE flat colour (three rounded bars and a dot), drawn in code so it stays
 * sharp at any size. Use [monoMarkColor] to get black or white from the background behind it.
 */
@Composable
fun MonoMark(size: Dp, color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 192f
        fun pill(l: Float, t: Float, r: Float, b: Float) {
            val rad = (r - l) / 2f * k
            drawRoundRect(
                color, topLeft = androidx.compose.ui.geometry.Offset(l * k, t * k),
                size = androidx.compose.ui.geometry.Size((r - l) * k, (b - t) * k),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(rad, rad),
            )
        }
        pill(82f, 22f, 110f, 134f) // tall bar
        pill(45f, 47f, 73f, 108f) // left bar
        pill(119f, 54f, 147f, 101f) // right bar
        drawCircle(color, radius = 14f * k, center = androidx.compose.ui.geometry.Offset(96f * k, 156f * k)) // dot
    }
}

/** Black on a light background, white on a dark one. */
fun monoMarkColor(background: Color): Color = if (background.luminance() > 0.5f) Color.Black else Color.White
