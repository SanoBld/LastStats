package com.sanobld.laststats.ui.screens.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.YearRecapData
import com.sanobld.laststats.data.remote.ImageService
import com.sanobld.laststats.data.remote.MotionArtworkService
import com.sanobld.laststats.ui.components.MotionArtworkVideo
import com.sanobld.laststats.ui.components.ShareBlob
import com.sanobld.laststats.ui.components.ShareLabel
import com.sanobld.laststats.ui.components.ShareMark
import com.sanobld.laststats.ui.components.ShareRank
import com.sanobld.laststats.ui.components.ShareTile
import com.sanobld.laststats.ui.components.M3ShapedBox
import com.sanobld.laststats.ui.components.shareSolidColor
import com.sanobld.laststats.ui.screens.detail.FillImage
import com.sanobld.laststats.ui.theme.LocalBlurEnabled
import com.sanobld.laststats.ui.theme.M3BlurText
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.softBlur
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import androidx.compose.runtime.collectAsState as collectFlowAsState

/** True while a slide is drawn for sharing: every animation jumps to its end. */
internal val LocalYrInstant = staticCompositionLocalOf { false }


/** Cover behind the slides. */
internal enum class YrBg {
    Full, Band, None;

    val key: String get() = name.lowercase()

    companion object {
        fun from(value: String, fallback: YrBg): YrBg = entries.firstOrNull { it.key == value } ?: fallback
    }
}

/** What to show or play for a slide. [type] is artists, tracks or albums. */
internal data class PvReq(val type: String, val name: String, val artist: String) {
    companion object {
        fun of(type: String, r: RankedEntry) = PvReq(type, r.name, r.artist)
    }
}

/** [id] is the Deezer track id ("" when unknown), used to ask its tempo. */
internal data class PvRes(val url: String, val title: String, val cover: String = "", val id: String = "")

/** One slide of the story: [bg] is its cover, [preview] is the song to play, [content] is the slide itself. */
internal class YrSlideDef(
    val bg: PvReq?,
    val preview: PvReq?,
    val content: @Composable () -> Unit,
    /** True when the slide is played with (friend comparison): taps do not change the slide. */
    val interactive: Boolean = false,
    /** False while the slide has nothing worth sharing (the friend comparison before a friend is picked). */
    val shareable: () -> Boolean = { true },
)

internal fun yrSoft(s: ColorScheme): Color = lerp(s.onPrimaryContainer, s.primary, 0.55f)

internal fun yrFmt(n: Int): String = fmtFull(n)

private val EaseOutCubic = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
private val EaseOutBack = CubicBezierEasing(0.175f, 0.885f, 0.32f, 1.275f)

internal fun typeIcon(type: String) = when (type) {
    "artists" -> Icons.Rounded.Person
    "albums" -> Icons.Rounded.Album
    else -> Icons.Rounded.MusicNote
}

/** Address of the picture of an item, through the same chain as the rest of the app. */
/** Picture links found for the story (kept while the app runs: the slides show them at once). */
internal object YrUrls {
    val map = HashMap<String, String>()
    fun key(type: String, name: String, artist: String) = "$type|$name|$artist"
}

/** Finds the picture of an item and puts it on disk and in memory, so the slide shows it at once. */
internal suspend fun yrPrefetchImage(q: PvReq) = yrPrefetchUrl(yrResolveUrl(q.type, q.name, q.artist))

/** Same for a picture whose address is already known (profile pictures). */
internal suspend fun yrPrefetchUrl(url: String) {
    if (url.isEmpty() || com.sanobld.laststats.ui.components.ImageMemory.closest(url, 0) != null) return
    try {
        val bytes = com.sanobld.laststats.data.local.OfflineImageCache.bytesFor(url) ?: return
        val bmp = kotlinx.coroutines.withContext(com.sanobld.laststats.core.IoDispatcher) {
            com.sanobld.laststats.core.decodeImageBitmap(bytes, 360)
        } ?: return
        com.sanobld.laststats.ui.components.ImageMemory.put(url, 360, bmp)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
    }
}

internal suspend fun yrResolveUrl(type: String, name: String, artist: String): String = YrUrls.map[YrUrls.key(type, name, artist)] ?: yrResolveUrlNet(type, name, artist).also {
    if (it.isNotEmpty()) YrUrls.map[YrUrls.key(type, name, artist)] = it
}

private suspend fun yrResolveUrlNet(type: String, name: String, artist: String): String = try {
    val url = when (type) {
        "artists" -> ImageService.resolveArtist(name, null)
        "albums" -> ImageService.resolveAlbum(name, artist, null)
        else -> ImageService.resolveTrack(name, artist, null)
    }
    // No cover for this song or album: the artist's picture, so a slide is never left without a picture
    if (url.isEmpty() && type != "artists" && artist.isNotEmpty()) ImageService.resolveArtist(artist, null) else url
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    ""
}

// ── Animations ───────────────────────────────────────────────────────────────

/** Fade, rise and grow after a delay. [pop] adds an overshoot (the reveal of a #1). */
@Composable
internal fun YrReveal(delayMs: Int = 0, pop: Boolean = false, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val skip = LocalYrInstant.current || LocalReducedMotion.current
    val blurOn = LocalBlurEnabled.current
    val p = remember { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (p.value < 1f) {
            delay(delayMs.toLong())
            p.animateTo(1f, tween(if (pop) 750 else 520, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            alpha = (v / 0.6f).coerceIn(0f, 1f)
            val k = if (pop) EaseOutBack.transform(v) else EaseOutCubic.transform(v)
            val start = if (pop) 0.5f else 0.94f
            val sc = start + (1f - start) * k
            scaleX = sc
            scaleY = sc
            translationY = size.height * 0.25f * (1f - EaseOutCubic.transform(v))
            if (blurOn && v < 1f) softBlur(8.dp.toPx() * (1f - v))
        },
    ) { content() }
}

/** Headline that appears letter by letter. */
@Composable
internal fun YrBlurTitle(text: String, style: TextStyle, delayMs: Int = 0, modifier: Modifier = Modifier) {
    val skip = LocalYrInstant.current
    val p = remember(text) { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(text) {
        if (p.value < 1f) {
            delay(delayMs.toLong())
            p.animateTo(1f, tween(500 + text.length.coerceIn(1, 40) * 28, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    M3BlurText(text, { p.value }, modifier, style)
}

/** A number that counts up from 0 after a delay. */
@Composable
internal fun YrCountUp(
    value: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    delayMs: Int = 0,
    durationMs: Int = 1200,
    fmt: (Int) -> String = ::yrFmt,
) {
    val skip = LocalYrInstant.current || LocalReducedMotion.current
    val p = remember(value) { Animatable(if (skip) 1f else 0f) }
    LaunchedEffect(value) {
        if (p.value < 1f) {
            delay(delayMs.toLong())
            p.animateTo(1f, tween(durationMs, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    val shown = (value * EaseOutCubic.transform(p.value)).toInt().let { if (p.value >= 1f) value else it }
    Text(fmt(shown), modifier = modifier, textAlign = TextAlign.Center, style = androidx.compose.material3.LocalTextStyle.current.merge(style))
}

// ── Slide frames ─────────────────────────────────────────────────────────────

/** One story slide: a centred column. */
@Composable
internal fun YrSlide(
    /** Starts at the top instead of the middle: the art band of every chapter then sits at the same height. */
    top: Boolean = false,
    /** Wide windows: the slide keeps a poster's width, its pattern still runs to both edges. */
    maxWidth: androidx.compose.ui.unit.Dp = 560.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalYrInstant.current) {
        // Shared picture: the slide fills the room of the card, centred (no empty band at the top)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
        return
    }
    // No fade of the whole slide: it comes in with the swipe, and each part has its own entrance
    // Everything on one screen: a slide never scrolls, it is made a little smaller when the screen is short
    YrFit(Modifier.fillMaxSize().padding(start = 24.dp, top = 12.dp, end = 24.dp, bottom = 24.dp), top = top) {
        Column(
            Modifier.widthIn(max = maxWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/**
 * Lays [content] out at its natural height, centred; when it is taller than the room it has, it is scaled
 * down (from the top centre) until it fits, so nothing needs a scroll.
 */
@Composable
internal fun YrFit(modifier: Modifier = Modifier, minScale: Float = 0.55f, top: Boolean = false, content: @Composable () -> Unit) {
    // Scaled down, a slide would leave empty sides: it is laid out wider by as much, so it still fills the width.
    // Only grows for a given room (the text wraps less when wider), so it settles at once.
    var room by remember { mutableStateOf(0 to 0) }
    var widen by remember { mutableStateOf(1f) }
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, c ->
        val w = c.maxWidth
        val h = c.maxHeight
        if (room != w to h) {
            room = w to h
            widen = 1f
        }
        val ps = measurables.map { it.measure(androidx.compose.ui.unit.Constraints(maxWidth = (w * widen).toInt())) }
        val natural = ps.maxOfOrNull { it.height } ?: 0
        val s = if (h == androidx.compose.ui.unit.Constraints.Infinity || (natural <= h && widen == 1f) || natural == 0) 1f
        else (h.toFloat() / natural).coerceAtLeast(minScale)
            // Laid out wider: never past the sides, even when the wider text got shorter
            .coerceAtMost(w.toFloat() / ps.maxOf { it.width }.coerceAtLeast(1))
        if (1f / s > widen + 0.01f) widen = 1f / s
        layout(w, if (h == androidx.compose.ui.unit.Constraints.Infinity) natural else h) {
            val space = if (h == androidx.compose.ui.unit.Constraints.Infinity) natural else h
            for (pl in ps) {
                val shownH = pl.height * s
                val y = if (top) 0 else ((space - shownH) / 2f).coerceAtLeast(0f).toInt()
                pl.placeWithLayer((w - pl.width) / 2, y) {
                    scaleX = s
                    scaleY = s
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                }
            }
        }
    }
}

// ── Pictures ─────────────────────────────────────────────────────────────────

/** Artwork of an item. The shape follows the app setting unless [shapeIndex] is given. */
@Composable
internal fun YrImg(name: String, artist: String, type: String, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, shapeIndex: Int? = null) {
    val scheme = MaterialTheme.colorScheme
    val wait = com.sanobld.laststats.ui.components.LocalShareWait.current
    // A link found while the story was loading shows at once (no wait, no flash)
    val url by produceState(YrUrls.map[YrUrls.key(type, name, artist)] ?: "", name, artist, type) {
        if (value.isNotEmpty()) return@produceState
        wait?.begin()
        try {
            value = yrResolveUrl(type, name, artist)
        } finally {
            wait?.end()
        }
    }
    M3ShapedBox(modifier, seed = name, shapeIndex = shapeIndex, size = size) {
        FillImage(url, (size.value * 3).toInt().coerceAtLeast(96), Modifier.size(size)) {
            Box(Modifier.size(size).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(typeIcon(type), null, tint = yrSoft(scheme), modifier = Modifier.size(size * 0.5f))
            }
        }
    }
}

/** Round (or shaped) profile picture with a coloured initial while loading. */
@Composable
internal fun YrAvatar(url: String, label: String, size: androidx.compose.ui.unit.Dp) {
    val s = MaterialTheme.colorScheme
    M3ShapedBox(seed = label, size = size) {
        FillImage(url, (size.value * 3).toInt().coerceAtLeast(96), Modifier.size(size)) {
            Box(Modifier.size(size).background(s.primaryContainer), contentAlignment = Alignment.Center) {
                Text(
                    if (label.isEmpty()) "?" else label.take(1).uppercase(),
                    color = s.onPrimaryContainer, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Black,
                )
            }
        }
    }
}

/** Profile picture in a plain circle (no Material shape), with the first letter when missing. */
@Composable
internal fun YrAvatarCircle(url: String, label: String, size: androidx.compose.ui.unit.Dp) {
    val s = MaterialTheme.colorScheme
    Box(Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape)) {
        FillImage(url, (size.value * 3).toInt().coerceAtLeast(96), Modifier.size(size)) {
            Box(Modifier.size(size).background(s.primaryContainer), contentAlignment = Alignment.Center) {
                Text(
                    if (label.isEmpty()) "?" else label.take(1).uppercase(),
                    color = s.onPrimaryContainer, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Black,
                )
            }
        }
    }
}

@Composable
private fun CoverImage(url: String, modifier: Modifier, fallback: @Composable () -> Unit) {
    val still = LocalYrInstant.current || com.sanobld.laststats.ui.theme.LocalCapture.current
    val a = remember(url) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(url) { if (!still) a.animateTo(1f, tween(500)) }
    Box(modifier.graphicsLayer { alpha = a.value }) {
        FillImage(url, 1600, Modifier.fillMaxSize(), fallback)
    }
}

/** Cover behind the whole page: full screen with a dark veil (and the animated cover when allowed), or a band at the top. */
@Composable
internal fun YrBackdrop(req: PvReq, band: Boolean) {
    val s = MaterialTheme.colorScheme
    val container = AppContainer.instance
    val motionPref by container.settings.collectAsState(Prefs.motionArtwork)
    val eco by container.state.ecoModeActive.collectFlowAsState()
    val instant = LocalYrInstant.current
    val url by produceState("", req) { value = yrResolveUrl(req.type, req.name, req.artist) }
    var video by remember(req) { mutableStateOf<String?>(null) }
    var videoFailed by remember(req) { mutableStateOf(false) }
    val lite = com.sanobld.laststats.core.rememberLiteMode()
    val motionWanted = !band && !instant && motionPref && !eco && !lite && MotionArtworkService.supported

    LaunchedEffect(req, motionWanted) {
        if (!motionWanted) return@LaunchedEffect
        try {
            video = when {
                req.type == "artists" -> MotionArtworkService.findArtist(req.name)
                req.artist.isEmpty() -> null
                else -> MotionArtworkService.find(
                    artist = req.artist,
                    album = if (req.type == "albums") req.name else "",
                    track = if (req.type == "tracks") req.name else "",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The still cover stays.
        }
    }

    val fallback: @Composable () -> Unit = {
        if (band) Spacer(Modifier.size(0.dp))
        else Box(Modifier.fillMaxSize().background(s.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(typeIcon(req.type), null, tint = yrSoft(s), modifier = Modifier.size(96.dp))
        }
    }

    if (band) {
        val h = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 210.dp
        Box(Modifier.fillMaxWidth().height(h)) {
            if (url.isNotEmpty()) {
                CoverImage(
                    url,
                    Modifier.fillMaxSize().fadeBottom(0xF2),
                    fallback,
                )
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x80000000), Color.Transparent))))
        }
        return
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (url.isNotEmpty()) CoverImage(url, Modifier.fillMaxSize(), fallback) else fallback()
        val v = video
        if (v != null && !videoFailed && motionWanted) {
            MotionArtworkVideo(v, Modifier.fillMaxSize(), onFailed = { videoFailed = true })
        }
        Box(
            Modifier.fillMaxSize().background(
                // Dark enough that text and lists read over any cover (lettering, bright photos)
                Brush.verticalGradient(0f to Color(0x80000000), 0.45f to Color(0xA6000000), 1f to Color(0xE0000000)),
            ),
        )
    }
}

/** Fades the bottom of a picture out (alpha [top] at the top, 0 at the bottom). */
internal fun Modifier.fadeBottom(top: Int): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(listOf(Color(top shl 24), Color.Transparent)),
            blendMode = BlendMode.DstIn,
        )
    }

/** Cover painted by the share card: full poster or a band at the top that fades into the card colour. */
@Composable
internal fun YrCardCover(req: PvReq, full: Boolean, bandHeight: androidx.compose.ui.unit.Dp) {
    val url by produceState("", req) { value = yrResolveUrl(req.type, req.name, req.artist) }
    if (url.isEmpty()) return
    if (full) {
        Box(Modifier.requiredSize(360.dp, 640.dp)) {
            FillImage(url, 1600, Modifier.fillMaxSize()) { }
            Box(
                Modifier.fillMaxSize().background(
                    // Darker than on screen: in a still picture the text must read over any cover
                    Brush.verticalGradient(0f to Color(0xB3000000), 0.5f to Color(0xA6000000), 1f to Color(0xE0000000)),
                ),
            )
        }
        return
    }
    Box(Modifier.fillMaxWidth().height(bandHeight)) {
        Box(Modifier.fillMaxSize().fadeBottom(0xE6).clipToBounds(), contentAlignment = Alignment.Center) {
            FillImage(url, 1200, Modifier.requiredSize(360.dp, 360.dp)) { }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x73000000), Color.Transparent))))
    }
}

/** True inside a share card: its lines say "I", since the person posts them about themselves. */
internal val LocalYrMe = androidx.compose.runtime.staticCompositionLocalOf { false }

/** "2019–2026" when the recap covers every year, null for a single year. */
internal val LocalYrSpan = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

/** The year as written big on the slides: the range of years for the "All years" recap. */
@Composable
@androidx.compose.runtime.ReadOnlyComposable
internal fun yrYearLabel(year: Int): String = LocalYrSpan.current ?: "$year"

/** [tx] for the story: with all years, the key + "_all" when there is one; inside a share card, the first person version (key + "_me") when there is one. */
@Composable
@androidx.compose.runtime.ReadOnlyComposable
internal fun ytx(key: String, args: Map<String, String>? = null): String {
    if (LocalYrSpan.current != null) {
        if (LocalYrMe.current) {
            val me = tx(key + "_all_me", args)
            if (me != key + "_all_me") return me
        }
        val all = tx(key + "_all", args)
        if (all != key + "_all") return all
    }
    if (LocalYrMe.current) {
        val me = tx(key + "_me", args)
        if (me != key + "_me") return me
    }
    return tx(key, args)
}

/** The covers of a mosaic card: the top of the card's list (artists for the summary and the profile). */
internal fun yrMosaicOf(kind: String, d: YearRecapData): List<PvReq> {
    val type = if (kind == "tracks" || kind == "albums") kind else "artists"
    val list = when (type) {
        "tracks" -> d.tracks
        "albums" -> d.albums
        else -> d.artists
    }
    return list.take(12).map { PvReq.of(type, it) }
}

/**
 * The whole card covered with square covers, 3 a row, darkened like a full cover so the text reads.
 * With fewer covers than squares they come back, shifted by one each row so two same covers never touch.
 */
@Composable
private fun YrCardMosaic(reqs: List<PvReq>) {
    Box(Modifier.requiredSize(360.dp, 640.dp)) {
        Column {
            for (r in 0 until 6) {
                Row {
                    for (c in 0 until 3) {
                        val req = reqs[(r * 3 + c + r) % reqs.size]
                        Box(Modifier.size(120.dp).clipToBounds()) { YrMosaicTile(req) }
                    }
                }
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color(0xC0000000), 0.5f to Color(0xA6000000), 1f to Color(0xE0000000)),
            ),
        )
    }
}

@Composable
private fun YrMosaicTile(req: PvReq) {
    val wait = com.sanobld.laststats.ui.components.LocalShareWait.current
    val url by produceState(YrUrls.map[YrUrls.key(req.type, req.name, req.artist)] ?: "", req) {
        if (value.isNotEmpty()) return@produceState
        wait?.begin()
        try {
            value = yrResolveUrl(req.type, req.name, req.artist)
        } finally {
            wait?.end()
        }
    }
    if (url.isNotEmpty()) FillImage(url, 360, Modifier.fillMaxSize()) { }
}

// ── Share card ───────────────────────────────────────────────────────────────

/** One line of text that gets smaller until it fits. */
@Composable
private fun FitLine(text: String, color: Color, maxSize: Float, weight: FontWeight, modifier: Modifier = Modifier, center: Boolean = false) {
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    BoxWithConstraints(modifier, contentAlignment = if (center) Alignment.Center else Alignment.TopStart) {
        val maxPx = constraints.maxWidth
        val size = remember(text, maxPx, base) {
            var sz = maxSize
            while (sz > 8f) {
                val w = measurer.measure(AnnotatedString(text), base.copy(fontSize = sz.sp, fontWeight = weight), maxLines = 1, softWrap = false).size.width
                if (w <= maxPx) break
                sz -= 0.5f
            }
            sz
        }
        Text(text, color = color, fontSize = size.sp, fontWeight = weight, maxLines = 1, softWrap = false, lineHeight = (size * 1.1f).sp)
    }
}

/**
 * Shows a 360 x 640 dp share card at the size the room allows. The card is laid out at its real size
 * and the reported size is the scaled one, so it never spills out of its slot (the old preview was
 * cut on the sides). Text is laid out at font scale 1, as in the shared picture.
 */
@Composable
internal fun YrScaledCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dens = LocalDensity.current
    Layout(
        content = {
            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(dens.density, 1f)) { content() }
        },
        modifier = modifier,
    ) { ms, c ->
        val w = 360.dp.roundToPx()
        val h = 640.dp.roundToPx()
        val p = ms.first().measure(Constraints.fixed(w, h))
        val fw = if (c.hasBoundedWidth) c.maxWidth.toFloat() / w else 1f
        val fh = if (c.hasBoundedHeight) c.maxHeight.toFloat() / h else 1f
        val f = minOf(fw, fh, 1f)
        layout((w * f).toInt(), (h * f).toInt()) {
            p.placeWithLayer(0, 0) {
                scaleX = f
                scaleY = f
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

/** Hours label without the "(estimated)" part, too long for a tile. */
private fun hoursLabel(): String = tx("yr_card_hours").replace(Regex("\\s*[\\(（][^\\)）]*[\\)）]"), "")

/**
 * Portrait card of 360 x 640 dp, drawn into a PNG by the share button.
 * Every card has the same frame: header (name, title, year), a body that fills all the room,
 * and a footer (@username and the logo). Only the body changes from one card to another.
 */
@Composable
internal fun YrShareCard(
    year: Int,
    username: String,
    data: YearRecapData,
    hours: Int,
    photo: ImageBitmap?,
    photoDark: Boolean,
    cover: PvReq?,
    heroCover: Boolean,
    slide: (@Composable () -> Unit)?,
    /** Which card: "summary", "artists", "tracks", "albums" or "profile". */
    kind: String = "summary",
    /**
     * What is behind a card of the last slide: "cover" (the #1 in a band), "full" (the #1 over the whole card),
     * "mosaic" (the year's covers), "gradient" (colours, no picture), "profile" (the photo) or "none".
     */
    backdrop: String = "none",
) {
    // "Colours of the cover": a card takes the colours of its own picture, not of the song playing.
    // A single slide already wears the colours of its slide.
    // A shared card speaks for the person: "I listened to", not "you listened to"
    CompositionLocalProvider(LocalYrMe provides true) {
        if (slide == null) {
            YrCardTheme(cover ?: yrTopOf(kind, data), photo) { YrShareCardBody(year, username, data, hours, photo, photoDark, cover, heroCover, null, kind, backdrop) }
        } else {
            YrShareCardBody(year, username, data, hours, photo, photoDark, cover, heroCover, slide, kind, "none")
        }
    }
}

/** Scheme of a card built from its picture ([cover] first, else [photo]) when the story follows the covers. */
@Composable
private fun YrCardTheme(cover: PvReq?, photo: ImageBitmap?, content: @Composable () -> Unit) {
    val settings = AppContainer.instance.settings
    val follow by settings.collectAsState(Prefs.yearCoverColours)
    val harmony by settings.collectAsState(Prefs.colorHarmony)
    val oled by settings.collectAsState(Prefs.oledMode)
    val themeMode by settings.collectAsState(Prefs.theme)
    val dark = com.sanobld.laststats.ui.theme.isDarkFor(themeMode, androidx.compose.foundation.isSystemInDarkTheme())
    val wait = com.sanobld.laststats.ui.components.LocalShareWait.current
    var seed by remember(cover, photo) { mutableStateOf<Color?>(null) }
    LaunchedEffect(follow, cover, photo) {
        if (!follow) return@LaunchedEffect
        wait?.begin()
        try {
            seed = when {
                cover != null -> com.sanobld.laststats.ui.theme.ArtworkColor.seedOf(yrResolveUrl(cover.type, cover.name, cover.artist))
                photo != null -> withContext(Dispatchers.Default) { com.sanobld.laststats.ui.theme.ArtworkColor.seedOf(photo) }
                else -> null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        } finally {
            wait?.end()
        }
    }
    val sd = seed
    if (!follow || sd == null) {
        content()
        return
    }
    val sc = remember(sd, dark, harmony, oled) {
        val b = com.sanobld.laststats.ui.theme.buildAppScheme(sd, dark, harmony, fromImage = true)
        if (dark && oled) com.sanobld.laststats.ui.theme.applyOled(b, harmony) else b
    }
    MaterialTheme(colorScheme = sc, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides sc.onSurface) { content() }
    }
}

@Composable
private fun YrShareCardBody(
    year: Int,
    username: String,
    data: YearRecapData,
    hours: Int,
    photo: ImageBitmap?,
    photoDark: Boolean,
    cover: PvReq?,
    heroCover: Boolean,
    slide: (@Composable () -> Unit)?,
    kind: String,
    backdrop: String,
) {
    val scheme = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val displayName = settings.get(Prefs.displayName).trim().ifEmpty { username }
    val single = slide != null
    // A picture band at the top: the #1 cover, or the photo. The body then never shows that same
    // picture again (it shows the other one, or none), so no card has its picture twice.
    val band = 230.dp
    // A picture over the whole card (the cover of a slide, the #1, or the mosaic): the text is white on it
    val fullCover = cover != null && (heroCover || backdrop == "full")
    val mosaic = if (!single && backdrop == "mosaic") yrMosaicOf(kind, data) else emptyList()
    val onFull = fullCover || mosaic.isNotEmpty()
    val gradient = !single && backdrop == "gradient"
    val coverBand = cover != null && !fullCover
    val photoBand = photo != null && !onFull && !coverBand && (single || (backdrop == "profile" && kind != "profile"))
    val onImage = onFull || coverBand || (photoBand && photoDark)
    val c1 = if (onImage) Color.White.copy(alpha = 0.85f) else yrSoft(scheme)
    val c2 = if (onImage) Color.White else scheme.onSurface
    val title = when {
        single -> ytx("yr_intro_h", mapOf("year" to "$year"))
        kind == "artists" -> tx("yr_top_artists")
        kind == "tracks" -> tx("yr_top_tracks")
        kind == "albums" -> tx("yr_top_albums")
        else -> ytx("yr_intro_h", mapOf("year" to "$year"))
    }

    Box(Modifier.size(360.dp, 640.dp).clip(RoundedCornerShape(28.dp)).background(shareSolidColor(scheme))) {
        // Background: the colours, soft Material blobs, then the picture
        if (gradient) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(
                        0f to scheme.primaryContainer, 0.55f to scheme.tertiaryContainer, 1f to scheme.secondaryContainer,
                        start = androidx.compose.ui.geometry.Offset.Zero, end = androidx.compose.ui.geometry.Offset.Infinite,
                    ),
                ),
            )
        }
        if (!onFull) {
            ShareBlob(220.dp, scheme.primary.copy(alpha = 0.08f), Modifier.align(Alignment.BottomEnd).offset(x = 70.dp, y = 70.dp), lobes = 10, amplitude = 0.09f)
            ShareBlob(160.dp, scheme.tertiary.copy(alpha = 0.08f), Modifier.align(Alignment.CenterStart).offset(x = (-90).dp, y = 60.dp), lobes = 7, amplitude = 0.14f)
        }
        if (cover != null) {
            Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(if (fullCover) 640.dp else band)) {
                YrCardCover(cover, fullCover, band)
            }
        } else if (mosaic.isNotEmpty()) {
            YrCardMosaic(mosaic)
        } else if (photoBand && photo != null) {
            Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(band)) {
                Box(Modifier.fillMaxSize().fadeBottom(0xE6).clipToBounds(), contentAlignment = Alignment.Center) {
                    Image(photo, null, Modifier.requiredSize(360.dp, 360.dp), contentScale = ContentScale.Crop)
                }
                if (photoDark) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x73000000), Color.Transparent))))
            }
        }
        Column(Modifier.fillMaxSize().padding(start = 20.dp, top = 22.dp, end = 20.dp, bottom = 14.dp)) {
            ShareCardHeader(displayName, title, year, c1, c2, onImage)
            Spacer(Modifier.height(if (coverBand || photoBand) 92.dp else 14.dp))
            Column(Modifier.weight(1f).fillMaxWidth()) {
                // Over a whole picture the tiles and names take the colours made for a picture
                val onPic = onFull && !single
                YrSlideScheme(scheme, onPic) {
                when {
                    single -> com.sanobld.laststats.ui.components.ShareFit(Modifier.fillMaxSize(), fill = true) { slide?.invoke() }
                    kind == "artists" || kind == "tracks" || kind == "albums" -> ShareTopBody(kind, data, firstPicture = !coverBand && !fullCover)
                    kind == "profile" -> ShareProfileBody(displayName, username, data, hours, photo, artistPicture = !coverBand && !fullCover)
                    else -> ShareSummaryBody(
                        username, data, hours,
                        hero = when {
                            photoBand -> SumHero.Artist
                            photo != null -> SumHero.Photo
                            coverBand || fullCover -> SumHero.None
                            else -> SumHero.Artist
                        },
                        photo = photo,
                    )
                }
                }
            }
            Spacer(Modifier.height(10.dp))
            // Footer: who it is and the logo, the same on every card
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "@$username", Modifier.weight(1f), color = if (onFull) Color.White.copy(alpha = 0.8f) else yrSoft(scheme),
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                ShareMark(if (onFull) Color.White.copy(alpha = 0.8f) else yrSoft(scheme).copy(alpha = 0.8f))
            }
        }
    }
}

/** Header of every card: the name small, the title big (shrinks to fit), the year in a pill. */
@Composable
private fun ShareCardHeader(displayName: String, title: String, year: Int, c1: Color, c2: Color, onImage: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(displayName, color = c1, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            FitLine(title, c2, 26f, FontWeight.Black, Modifier.fillMaxWidth().height(32.dp))
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.clip(RoundedCornerShape(14.dp))
                .background(if (onImage) Color.White.copy(alpha = 0.22f) else scheme.primary)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(yrYearLabel(year), color = if (onImage) Color.White else scheme.onPrimary, fontSize = 17.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** Names on the share cards: the text colour pulled towards the accent colour. */
@Composable
private fun shareName(): Color {
    val sc = MaterialTheme.colorScheme
    return androidx.compose.ui.graphics.lerp(sc.onSurface, sc.primary, 0.55f)
}

@Composable
private fun shareTile(): Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)

/** Summary: the picture and the two big numbers, top artists and tracks side by side, three small facts. */
@Composable
private fun ColumnScope.ShareSummaryBody(username: String, data: YearRecapData, hours: Int, hero: SumHero, photo: ImageBitmap?) {
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val top = data.artists.firstOrNull()
        when {
            hero == SumHero.Photo && photo != null -> Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                com.sanobld.laststats.ui.components.M3ShapedBox(seed = username, size = 150.dp) {
                    Image(photo, null, Modifier.size(150.dp), contentScale = ContentScale.Crop)
                }
            }
            hero == SumHero.Artist && top != null -> Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                YrImg(top.name, "", "artists", 150.dp)
            }
            // The picture is already the band above: the two numbers take the whole row
            else -> Unit
        }
        Column(Modifier.weight(1f).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ShareStatTile(tx("yr_scrobbles"), yrFmt(data.total), Modifier.fillMaxWidth().weight(1f), big = true)
            ShareStatTile(hoursLabel(), yrFmt(hours), Modifier.fillMaxWidth().weight(1f), big = true)
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ShareTop5(tx("yr_top_artists"), data.artists.map { it.name }, Modifier.weight(1f).fillMaxSize())
        ShareTop5(tx("yr_top_tracks"), data.tracks.map { it.name }, Modifier.weight(1f).fillMaxSize())
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ShareStatTile(tx("yr_card_days"), yrFmt(data.activeDays), Modifier.weight(1f))
        ShareStatTile(tx("yr_card_streak"), yrFmt(data.longestStreak), Modifier.weight(1f))
        ShareStatTile(tx("yr_card_artists"), yrFmt(data.uniqueArtists), Modifier.weight(1f))
    }
}

/** Picture next to the two big numbers of the summary. */
private enum class SumHero { Photo, Artist, None }

/** The #1 of the card [kind], whose cover can fill the band. */
internal fun yrTopOf(kind: String, d: YearRecapData): PvReq? = when (kind) {
    "tracks" -> d.tracks.firstOrNull()?.let { PvReq.of("tracks", it) }
    "albums" -> d.albums.firstOrNull()?.let { PvReq.of("albums", it) }
    else -> d.artists.firstOrNull()?.let { PvReq.of("artists", it) }
}

/** Top artists, tracks or albums: the #1 big, #2 to #5 in rows that share the room left. [firstPicture] off when the band shows it. */
@Composable
private fun ColumnScope.ShareTopBody(kind: String, data: YearRecapData, firstPicture: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val list = when (kind) {
        "tracks" -> data.tracks
        "albums" -> data.albums
        else -> data.artists
    }.take(5)
    val first = list.firstOrNull() ?: return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(scheme.primaryContainer).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (firstPicture) {
            YrImg(first.name, first.artist, kind, 124.dp, shapeIndex = 0)
            Spacer(Modifier.width(14.dp))
        } else {
            Spacer(Modifier.width(6.dp))
        }
        Column(Modifier.weight(1f)) {
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(scheme.primary).padding(horizontal = 10.dp, vertical = 3.dp)) {
                Text("#1", color = scheme.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(6.dp))
            Text(first.name, color = scheme.onPrimaryContainer, fontSize = if (firstPicture) 23.sp else 28.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 27.sp)
            if (kind != "artists" && first.artist.isNotEmpty()) {
                Text(first.artist, color = scheme.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${yrFmt(first.count)} ${tx("yr_plays_short")}", color = scheme.primary, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
    Spacer(Modifier.height(10.dp))
    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.drop(1).forEachIndexed { i, e -> ShareRankRow(i + 2, e, kind, Modifier.weight(1f)) }
        // Fewer than five: the empty rows keep their place, so the card never has a hole
        repeat(4 - (list.size - 1)) { Spacer(Modifier.weight(1f)) }
    }
}

/** One ranked line: rank, picture, name, artist, plays. Its height is given by the parent. */
@Composable
private fun ShareRankRow(rank: Int, e: RankedEntry, kind: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(20.dp)).background(shareTile()).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$rank", color = scheme.primary, fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
        Spacer(Modifier.width(8.dp))
        YrImg(e.name, e.artist, kind, 40.dp, shapeIndex = rank)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(e.name, color = shareName(), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 20.sp)
            if (kind != "artists" && e.artist.isNotEmpty()) {
                Text(e.artist, color = yrSoft(scheme), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(yrFmt(e.count), color = scheme.primary, fontSize = 16.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

/** The person: big photo with the name on it, six numbers, then the #1 artist and song. */
@Composable
private fun ColumnScope.ShareProfileBody(displayName: String, username: String, data: YearRecapData, hours: Int, photo: ImageBitmap?, artistPicture: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val pictured = photo != null || (artistPicture && data.artists.isNotEmpty())
    val nameInk = if (pictured) Color.White else scheme.onPrimaryContainer
    Box(Modifier.fillMaxWidth().weight(1f).heightIn(min = 150.dp).clip(RoundedCornerShape(30.dp)).background(scheme.primaryContainer)) {
        if (photo != null) {
            Image(photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (artistPicture) {
            // No photo: the #1 artist, unless the band above already shows it
            data.artists.firstOrNull()?.let { YrImg(it.name, "", "artists", 320.dp, Modifier.fillMaxSize(), shapeIndex = 0) }
        }
        if (pictured) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xB3000000))))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(displayName, color = nameInk, fontSize = 26.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 28.sp)
            if (!displayName.equals(username, ignoreCase = true)) {
                Text("@$username", color = nameInk.copy(alpha = 0.85f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    val facts = listOf(
        tx("yr_scrobbles") to yrFmt(data.total),
        hoursLabel() to yrFmt(hours),
        tx("yr_card_days") to yrFmt(data.activeDays),
        tx("yr_card_streak") to yrFmt(data.longestStreak),
        tx("yr_card_artists") to yrFmt(data.uniqueArtists),
        tx("yr_card_tracks") to yrFmt(data.uniqueTracks),
    )
    facts.chunked(3).forEachIndexed { i, row ->
        if (i > 0) Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (label, value) -> ShareStatTile(label, value, Modifier.weight(1f)) }
        }
    }
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        data.artists.firstOrNull()?.let { ShareRankRow(1, it, "artists") }
        data.tracks.firstOrNull()?.let { ShareRankRow(1, it, "tracks") }
    }
}

/** Top 5 names of the summary: the lines share the height of the tile. */
@Composable
private fun ShareTop5(label: String, names: List<String>, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(shareTile()).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, color = yrSoft(scheme), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
            names.take(5).forEachIndexed { i, n ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", color = scheme.primary, fontSize = 17.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(20.dp))
                    Text(n, color = shareName(), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A number with its label in a rounded tile. [big] for the two main numbers of the summary. */
@Composable
private fun ShareStatTile(label: String, value: String, modifier: Modifier, big: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.then(if (big) Modifier else Modifier.height(70.dp)).clip(RoundedCornerShape(20.dp))
            .background(if (big) scheme.primaryContainer else shareTile()).padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        FitLine(value, scheme.primary, if (big) 34f else 25f, FontWeight.Black, Modifier.fillMaxWidth().height(if (big) 38.dp else 29.dp), center = true)
        Text(label, color = yrSoft(scheme), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Genres of the year for the story: the top tags of the top artists, and the artist who weighs most in the first one. */
internal class YrGenres(
    val tags: List<com.sanobld.laststats.domain.TagWeight>,
    val leadArtist: String,
    /** The same genres month by month, null when the year is too short to draw them. */
    val stream: RecapTagStream? = null,
)

/** Genres of the year [d] from the Last.fm tags of its top artists (kept on the device), null when too few are known. */
internal suspend fun yrLoadGenres(d: YearRecapData, service: com.sanobld.laststats.data.remote.LastFmService, year: Int): YrGenres? {
    val artists = d.artistsWide.ifEmpty { d.artists }.take(20)
    if (artists.isEmpty()) return null
    val tags = com.sanobld.laststats.ui.screens.charts.GenreTags.get(artists.map { it.name }, service)
    val weights = com.sanobld.laststats.domain.ChartsEngine.aggregateTags(
        artists.map { it.count.toLong() to (tags[it.name.lowercase()] ?: emptyList()) }, 8,
    )
    if (weights.size < 2) return null
    val first = weights.first().name
    val lead = artists.firstOrNull { a -> tags[a.name.lowercase()].orEmpty().take(5).any { it.trim().equals(first, ignoreCase = true) } }?.name.orEmpty()
    // The stream needs the tags of more artists: without them in time, the slide shows the shares only
    val stream = kotlinx.coroutines.withTimeoutOrNull(9_000) {
        try {
            com.sanobld.laststats.ui.screens.charts.chartTagStream(year.takeIf { it != com.sanobld.laststats.domain.YEAR_ALL }, service)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    return YrGenres(weights, lead, stream)
}
