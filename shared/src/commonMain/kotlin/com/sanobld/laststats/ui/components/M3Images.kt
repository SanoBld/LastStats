package com.sanobld.laststats.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.decodeImageBitmap
import com.sanobld.laststats.data.local.OfflineImageCache
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.ui.theme.ImageShape
import com.sanobld.laststats.ui.theme.shapeIndexFor
import com.sanobld.laststats.ui.theme.resolveImageShape
import kotlinx.coroutines.withContext

/** Decoded pictures kept in memory (main thread only). Old ones leave first when the budget is full. */
object ImageMemory {
    // Smaller on modest phones and computers, where memory runs out first
    private val budgetBytes = if (com.sanobld.laststats.core.PlatformCaps.lowEnd) 40L * 1024 * 1024 else 96L * 1024 * 1024
    private val map = LinkedHashMap<String, ImageBitmap>()
    /** Keys of every decoded size of one address: [closest] no longer scans the whole cache. */
    private val sizes = HashMap<String, MutableList<String>>()
    private var used = 0L

    private fun key(url: String, maxPx: Int) = "$maxPx|$url"

    private fun cost(b: ImageBitmap) = b.width.toLong() * b.height * 4

    fun get(url: String, maxPx: Int): ImageBitmap? {
        val k = key(url, maxPx)
        val v = map.remove(k) ?: return null
        map[k] = v
        return v
    }

    /**
     * The same picture already decoded at another size: a bigger one is used as it is, a smaller
     * one is shown at once while the sharp one loads (no blank flash when a picture seen in a
     * list opens big on another page).
     */
    fun closest(url: String, maxPx: Int): ImageBitmap? {
        val keys = sizes[url] ?: return null
        var best: ImageBitmap? = null
        for (k in keys) {
            val v = map[k] ?: continue
            if (best == null) best = v
            val bigEnough = maxPx <= 0 || maxOf(v.width, v.height) >= maxPx * 0.9f
            val bestBig = maxPx <= 0 || maxOf(best.width, best.height) >= maxPx * 0.9f
            if (bigEnough && (!bestBig || v.width < best.width)) best = v
            else if (!bigEnough && !bestBig && v.width > best.width) best = v
        }
        return best
    }

    fun put(url: String, maxPx: Int, bitmap: ImageBitmap) {
        val k = key(url, maxPx)
        map.remove(k)?.let { used -= cost(it) }
        map[k] = bitmap
        used += cost(bitmap)
        sizes.getOrPut(url) { ArrayList(2) }.let { if (k !in it) it.add(k) }
        val it = map.entries.iterator()
        while (used > budgetBytes && it.hasNext()) {
            val e = it.next()
            if (e.key == k) continue
            used -= cost(e.value)
            it.remove()
            val u = e.key.substringAfter('|')
            sizes[u]?.let { l -> l.remove(e.key); if (l.isEmpty()) sizes.remove(u) }
        }
    }

    fun clear() {
        map.clear()
        sizes.clear()
        used = 0
    }
}

sealed interface NetImageState {
    data object Loading : NetImageState
    data class Ready(val bitmap: ImageBitmap) : NetImageState
    data object Failed : NetImageState
}

/** Loads a picture from the offline cache (or the network) and decodes it. */
@Composable
fun rememberNetImage(url: String, wantedPx: Int = 0): NetImageState {
    // Very big pictures are decoded smaller on modest phones (never for a share picture)
    val maxPx = if (com.sanobld.laststats.core.PlatformCaps.lowEnd && !com.sanobld.laststats.ui.theme.LocalCapture.current) minOf(wantedPx, 1280) else wantedPx
    var sharp by remember(url, maxPx) { mutableStateOf(false) }
    var state by remember(url, maxPx) {
        val exact = if (url.isBlank()) null else ImageMemory.get(url, maxPx)
        sharp = exact != null
        mutableStateOf<NetImageState>(
            when {
                url.isBlank() -> NetImageState.Failed
                exact != null -> NetImageState.Ready(exact)
                else -> ImageMemory.closest(url, maxPx)?.let { NetImageState.Ready(it) } ?: NetImageState.Loading
            },
        )
    }
    val shareWait = LocalShareWait.current
    LaunchedEffect(url, maxPx) {
        val cur = state
        val needLoad = cur is NetImageState.Loading ||
            (cur is NetImageState.Ready && !sharp && maxPx > 0 && maxOf(cur.bitmap.width, cur.bitmap.height) < maxPx * 0.9f)
        if (needLoad) {
            shareWait?.begin()
            try {
            val bytes = try {
                OfflineImageCache.bytesFor(url)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val bitmap = bytes?.let { withContext(IoDispatcher) { decodeImageBitmap(it, maxPx) } }
            state = if (bitmap != null) {
                ImageMemory.put(url, maxPx, bitmap)
                sharp = true
                NetImageState.Ready(bitmap)
            } else if (cur is NetImageState.Ready) {
                cur
            } else {
                NetImageState.Failed
            }
            } finally {
                shareWait?.end()
            }
        }
    }
    return state
}

/** A picture that just arrived: it fades in and settles from a slight zoom. Put a clip before it. */
@Composable
fun Modifier.imageAppear(): Modifier {
    if (com.sanobld.laststats.ui.theme.LocalReducedMotion.current) return this
    val v = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { v.animateTo(1f, tween(600, easing = com.sanobld.laststats.ui.theme.M3Motion.EaseOutCubic)) }
    return graphicsLayer {
        val k = v.value
        alpha = k
        val sc = 1.12f - 0.12f * k
        scaleX = sc
        scaleY = sc
    }
}

/** The shape setting of the app (mix, square, circle or one chosen shape). */
@Composable
private fun rememberImageShapeMode(): String {
    val container = AppContainer.instanceOrNull ?: return "mix"
    val mode by container.settings.collectAsState(Prefs.imageShape)
    return mode
}

/** Clips [content] with a Material You shape. The same [seed] always gives the same shape. */
@Composable
fun M3ShapedBox(
    modifier: Modifier = Modifier,
    seed: String? = null,
    shapeIndex: Int? = null,
    size: Dp? = null,
    content: @Composable () -> Unit,
) {
    val mode = rememberImageShapeMode()
    val index = shapeIndex ?: shapeIndexFor(seed ?: "")
    val shape = remember(mode, index) { resolveImageShape(mode, index) }
    Box(
        modifier
            .then(if (size != null) Modifier.size(size) else Modifier)
            .clip(shape),
    ) {
        content()
    }
}

/** The outline as a path, so it can be measured or moved. */
internal fun Outline.asPath(): Path {
    val path = Path()
    when (this) {
        is Outline.Generic -> path.addPath(this.path)
        is Outline.Rounded -> path.addRoundRect(this.roundRect)
        is Outline.Rectangle -> path.addRect(this.rect)
    }
    return path
}

/** Turns a shape by [angle] degrees around its centre. */
private data class RotatedShape(val base: Shape, val angle: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = base.createOutline(size, layoutDirection, density).asPath()
        val m = Matrix()
        m.translate(size.width / 2f, size.height / 2f)
        m.rotateZ(angle)
        m.translate(-size.width / 2f, -size.height / 2f)
        path.transform(m)
        return Outline.Generic(path)
    }
}

/**
 * [content] clipped by a shape that turns slowly (a clover by default). Square and circle settings stay still.
 * [content] gets the size it should draw at, which is bigger than the box so the corners stay filled.
 */
@Composable
fun M3SpinShape(
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable (bigSize: Dp) -> Unit,
) {
    val mode = rememberImageShapeMode()
    if (mode == "square" || mode == "circle") {
        Box(modifier.size(size).clip(resolveImageShape(mode, 0))) { content(size) }
        return
    }
    val n = if (mode.startsWith("shape:")) mode.substring(6).toIntOrNull() ?: 4 else 4
    val inner = size * 0.74f
    val big = size * 1.45f
    val loop = com.sanobld.laststats.ui.theme.rememberLoop(10_000)
    val base = remember(n) { ImageShape(n) }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(inner)
                .graphicsLayer {
                    shape = RotatedShape(base, loop.value * 360f)
                    clip = true
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.requiredSize(big)) { content(big) }
        }
    }
}

/** First letters of the first two words of [name] ("Daft Punk" gives "DP"), empty when it has none. */
fun initialsOf(name: String): String =
    name.split(' ', '-', '_', '.', '/', '(', ')', '[', ']')
        .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
        .take(2).joinToString("").uppercase()

/** A picture from a web address, in a Material You shape, with a loader and a music note on failure. */
@Composable
fun M3NetImage(
    url: String,
    size: Dp,
    modifier: Modifier = Modifier,
    seed: String? = null,
    fallback: (@Composable () -> Unit)? = null,
    /** A fixed shape instead of the one picked from [seed]. Never wrap this image in a second shape. */
    shapeIndex: Int? = null,
    /** Name whose initials stand in for a missing picture. */
    label: String? = seed,
) {
    val scheme = MaterialTheme.colorScheme
    val px = with(LocalDensity.current) { size.toPx() }.toInt().coerceAtLeast(64)
    val state = rememberNetImage(url, px)
    M3ShapedBox(modifier, seed = seed ?: url, shapeIndex = shapeIndex, size = size) {
        Crossfade(targetState = state, animationSpec = tween(220), label = "img") { s ->
            when (s) {
                is NetImageState.Ready -> Image(
                    bitmap = s.bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size),
                )
                NetImageState.Loading -> M3ImagePlaceholder(Modifier.size(size))
                NetImageState.Failed -> if (fallback != null) {
                    fallback()
                } else {
                    Box(Modifier.size(size).background(scheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        val letters = initialsOf(label.orEmpty())
                        if (letters.isNotEmpty()) {
                            val fontSize = with(LocalDensity.current) { (size * 0.34f).toSp() }
                            Text(letters, color = scheme.onSurfaceVariant, fontSize = fontSize, fontWeight = FontWeight.Black, maxLines = 1)
                        } else Icon(
                            Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(size * 0.5f),
                        )
                    }
                }
            }
        }
    }
}
