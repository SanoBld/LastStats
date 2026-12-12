package com.sanobld.laststats.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.decodeImageBitmap
import com.sanobld.laststats.data.local.OfflineImageCache
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import kotlinx.coroutines.withContext

/**
 * Main colour of a cover, as Material You picks a wallpaper colour: the hue that covers the
 * most colourful pixels wins (grey, black and white pixels are ignored).
 */
object ArtworkColor {
    /** Seed returned for a black and white picture. */
    val NeutralSeed = Color(0xFF808080)
    private val cache = HashMap<String, Color?>()

    suspend fun seedOf(url: String): Color? {
        if (url.isBlank()) return null
        cache[url]?.let { return it }
        if (cache.containsKey(url)) return null
        val color = try {
            val bytes = OfflineImageCache.bytesFor(url) ?: return null
            // 128 px instead of 64: four times the pixels, so the colour counted is the real one
            withContext(IoDispatcher) { decodeImageBitmap(bytes, 128)?.let { seedOf(it) } }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        cache[url] = color
        return color
    }

    private const val BINS = 72          // hue bins of 5°, so two close hues are not merged
    private const val BIN_DEG = 360.0 / BINS
    private const val CH_STEP = 4.0      // one step of the colourfulness histogram
    private const val CH_STEPS = 31

    fun seedOf(bmp: ImageBitmap): Color? {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return null
        val px = IntArray(w * h)
        bmp.readPixels(px)
        val weight = DoubleArray(BINS)
        // Sums for the average colour of each bin: the hue goes round, so it is averaged as a vector
        val sx = DoubleArray(BINS)
        val sy = DoubleArray(BINS)
        val sTone = DoubleArray(BINS)
        // How colourful the pixels of each bin are, in steps of 4, to read a percentile from it
        val chromaHist = Array(BINS) { DoubleArray(CH_STEPS) }
        var opaque = 0
        var colourful = 0
        for (argb in px) {
            if ((argb ushr 24) < 128) continue
            opaque++
            val hct = Hct.fromInt(argb)
            // A little lower than before: muted covers keep a colour of their own instead of going grey
            if (hct.chroma < 10.0 || hct.tone < 10.0 || hct.tone > 94.0) continue
            colourful++
            val bin = ((hct.hue / BIN_DEG).toInt()).coerceIn(0, BINS - 1)
            // Colourful pixels count more, like Material's own scoring
            val k = hct.chroma
            weight[bin] += k
            val rad = hct.hue * kotlin.math.PI / 180.0
            sx[bin] += k * kotlin.math.cos(rad)
            sy[bin] += k * kotlin.math.sin(rad)
            sTone[bin] += k * hct.tone
            chromaHist[bin][(hct.chroma / CH_STEP).toInt().coerceIn(0, CH_STEPS - 1)] += k
        }
        var top = -1
        var topW = 0.0
        // Neighbours within 10° count as well: a hue split over two bins still wins
        val span = (10.0 / BIN_DEG).toInt()
        for (i in 0 until BINS) {
            var wsum = 0.0
            for (d in -span..span) wsum += weight[(i + d + BINS) % BINS] * (if (d == 0) 1.0 else 0.5)
            if (wsum > topW) {
                topW = wsum
                top = i
            }
        }
        if (opaque == 0) return null
        // A black and white picture (or nearly): the page goes grey too, instead of falling back to
        // the app's accent. A grey seed gives Material's grey scheme (see buildAppScheme).
        if (top < 0 || topW < 60.0 || colourful * 100 < opaque * 4) return NeutralSeed
        // The colour of the winning hue, read off its own pixels (and those of the bins next to it).
        // The single brightest pixel of the bin used to be taken, and one vivid speck could set the
        // colour of a whole page.
        var ax = 0.0
        var ay = 0.0
        var at = 0.0
        var aw = 0.0
        val hist = DoubleArray(CH_STEPS)
        for (d in -span..span) {
            val i = (top + d + BINS) % BINS
            ax += sx[i]; ay += sy[i]; at += sTone[i]; aw += weight[i]
            for (c in 0 until CH_STEPS) hist[c] += chromaHist[i][c]
        }
        if (aw <= 0.0) return NeutralSeed
        var hue = kotlin.math.atan2(ay, ax) * 180.0 / kotlin.math.PI
        if (hue < 0) hue += 360.0
        // Colourfulness: the 75th percentile, not the mean. A vivid cover stays vivid, while a lone
        // bright speck no longer decides on its own.
        var acc = 0.0
        var chroma = hist.size * CH_STEP
        for (c in 0 until CH_STEPS) {
            acc += hist[c]
            if (acc >= aw * 0.75) { chroma = c * CH_STEP + CH_STEP / 2; break }
        }
        val tone = (at / aw).coerceIn(30.0, 80.0)
        return Color(Hct.from(hue, chroma, tone).toInt())
    }
}

/**
 * Wraps a detail page in a colour scheme made from its cover when the option
 * "Colours from the artwork" is on; otherwise the app's own scheme.
 */
@Composable
fun ArtworkThemed(imageUrl: String, content: @Composable () -> Unit) {
    val settings = AppContainer.instance.settings
    val on by settings.collectAsState(Prefs.artworkColorTheme)
    val harmony by settings.collectAsState(Prefs.colorHarmony)
    val oled by settings.collectAsState(Prefs.oledMode)
    val base = MaterialTheme.colorScheme
    val seed by produceState<Color?>(null, imageUrl, on) {
        value = if (on) ArtworkColor.seedOf(imageUrl) else null
    }
    val s = seed
    if (!on || s == null) {
        content()
        return
    }
    val dark = base.surface.toArgb().let { Hct.fromInt(it).tone < 50.0 }
    val built = androidx.compose.runtime.remember(s, dark, harmony, oled) {
        val sc = buildAppScheme(s, dark, harmony, fromImage = true)
        if (dark && oled) applyOled(sc, harmony) else sc
    }
    // Fades from the app colours to the cover colours
    var started by androidx.compose.runtime.remember(built) { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(built) { started = true }
    val k by androidx.compose.animation.core.animateFloatAsState(
        if (started) 1f else 0f, androidx.compose.animation.core.tween(600), label = "artK",
    )
    val shown = lerpScheme(base, built, k)
    MaterialTheme(colorScheme = shown, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        // Text without its own colour follows the page colours, not the app's (no blue text left)
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides shown.onSurface,
            content = content,
        )
    }
}
