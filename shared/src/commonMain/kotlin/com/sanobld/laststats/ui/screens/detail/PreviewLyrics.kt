/*
 * The look and the movement of the lines (dimmed lines, sizes, timings) follow Metrolist's lyrics view
 * (https://github.com/MetrolistGroup/Metrolist), InlineLyricsLine.
 * Metrolist Project (C) 2026 - Licensed under GPL-3.0
 */

package com.sanobld.laststats.ui.screens.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.data.remote.LyricLine
import com.sanobld.laststats.data.remote.activeLine
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.delay

/** The line lights up a little before it is sung, so the eye arrives with the voice. */
private const val LEAD_SEC = 0.2
private const val DIMMED = 0.35f
private const val LINE_MS = 750

/** Scroll: a spring that goes a little past its target, each line below leaving after the one above. */
private const val SCROLL_MS = 750
private const val STAGGER_MS = 70
private val scrollEasing = Easing { t ->
    val curve = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
    if (t < 0.4f) 1.02f * curve.transform(t / 0.4f)
    else 1f + 0.01f * (1f + cos(PI.toFloat() * (t - 0.4f) / 0.6f))
}

/** Lyrics that follow the preview, under its play button. Only there when their timing is certain. */
@Composable
internal fun PreviewLyricsCard(model: DetailModel) {
    val lines = model.previewLyrics
    AnimatedVisibility(
        lines.isNotEmpty() && model.previewOpen,
        enter = expandVertically(tween(450, easing = FastOutSlowInEasing)) + fadeIn(tween(300, delayMillis = 100)),
        exit = shrinkVertically(tween(350, easing = FastOutSlowInEasing)) + fadeOut(tween(200)),
    ) {
        val (active, position) = rememberLyricsPosition(model)
        val colors = MaterialTheme.colorScheme
        AccentCard {
            Column {
                Text(
                    L.detailLyrics, color = colors.onPrimaryContainer,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
                )
                SyncedLines(lines, active, 420.dp, position)
            }
        }
    }
}

/** The line being sung and the clock of the preview, refreshed at each frame while words are timed. */
@Composable
private fun rememberLyricsPosition(model: DetailModel): Pair<Int, () -> Double> {
    val lines = model.previewLyrics
    var active by remember(lines) { mutableStateOf(-1) }
    LaunchedEffect(lines, model.previewPlaying) {
        while (model.previewPlaying) {
            val at = model.previewPositionSec
            // Negative while it loads: the current line stays
            if (at >= 0) active = activeLine(lines, at + LEAD_SEC)
            delay(50)
        }
    }
    // Time of the preview, refreshed at each frame so the words fill smoothly
    val clock = remember(lines) { mutableStateOf(-1.0) }
    LaunchedEffect(lines, model.previewPlaying) {
        var last = -1.0
        var since = 0L
        while (model.previewPlaying && lines.any { it.words.isNotEmpty() || it.text.isEmpty() }) {
            withFrameNanos { now ->
                val at = model.previewPositionSec
                if (at >= 0) {
                    // Some players update their position in steps: fill in between them
                    if (at != last) {
                        last = at
                        since = now
                    }
                    clock.value = at + ((now - since) / 1e9).coerceIn(0.0, 0.25)
                }
            }
        }
    }
    return active to { clock.value }
}

/** The lyrics over the picture of the 3D card: they move with it and bounce on the beats. */
@Composable
internal fun CardLyrics(model: DetailModel, height: Dp, beat: () -> Float, modifier: Modifier = Modifier) {
    val lines = model.previewLyrics
    AnimatedVisibility(
        lines.isNotEmpty() && model.previewPlaying, modifier,
        enter = fadeIn(tween(600)), exit = fadeOut(tween(300)),
    ) {
        val (active, position) = rememberLyricsPosition(model)
        val colors = MaterialTheme.colorScheme
        // The lighter tone of the theme, in light mode as in dark mode: the picture is darkened under it
        val light = if (colors.onPrimaryContainer.luminance() > colors.primaryContainer.luminance()) {
            colors.onPrimaryContainer
        } else {
            colors.primaryContainer
        }
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.3f to Color.Black.copy(alpha = 0.65f), 1f to Color.Black.copy(alpha = 0.85f)))
                .padding(horizontal = 8.dp),
        ) {
            SyncedLines(lines, active, height, position, fontSize = 26.sp, color = light, beat = beat)
        }
    }
}

/** The lines, with the one at [active] lit and kept in the middle. */
@Composable
internal fun SyncedLines(
    lines: List<LyricLine>,
    active: Int,
    height: Dp,
    position: () -> Double,
    // Size and line height of Metrolist on Android (36 sp, 1.3)
    fontSize: TextUnit = 36.sp,
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    beat: () -> Float = { 0f },
) {
    val reduced = LocalReducedMotion.current
    val centers = remember(lines) { mutableStateMapOf<Int, Float>() }
    val middle = with(LocalDensity.current) { height.toPx() / 2 }
    val current = active.coerceAtLeast(0)
    val target = centers[current]?.let { middle - it }
    Box(
        Modifier.fillMaxWidth().height(height).clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // Lines fade out at the top and at the bottom
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, 0.22f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)) {
            lines.forEachIndexed { i, line ->
                val distance = abs(i - current)
                val scroll = remember(lines) { Animatable(Float.NaN) }
                LaunchedEffect(target) {
                    if (target == null) return@LaunchedEffect
                    if (scroll.value.isNaN() || reduced) {
                        scroll.snapTo(target)
                    } else {
                        val wait = (i - current).coerceIn(0, 6) * STAGGER_MS
                        scroll.animateTo(target, tween(SCROLL_MS, delayMillis = wait, easing = scrollEasing))
                    }
                }
                val lit by animateFloatAsState(
                    if (i == active) 1f else 0f,
                    if (reduced) snap() else tween(LINE_MS, easing = FastOutSlowInEasing), label = "lyricLight",
                )
                val scale by animateFloatAsState(
                    when {
                        i == active -> 1f
                        distance <= 1 -> 0.97f
                        distance <= 3 -> 0.93f
                        else -> 0.90f
                    },
                    if (reduced) snap() else tween(LINE_MS + 50, easing = FastOutSlowInEasing), label = "lyricScale",
                )
                // Progressive blur: sharp around the middle, up to 8 dp at the top and the bottom
                val away = abs((centers[i] ?: 0f) - (centers[current] ?: 0f)) / middle
                val blur by animateDpAsState(
                    if (reduced) 0.dp else (((away - 0.35f) / 0.65f).coerceIn(0f, 1f) * 8f).dp,
                    tween(LINE_MS), label = "lyricBlur",
                )
                val style = TextStyle(
                    color = color, fontSize = fontSize, lineHeight = fontSize * 1.3f,
                    fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
                )
                val placed = Modifier.fillMaxWidth()
                    .onPlaced { centers[i] = it.positionInParent().y + it.size.height / 2f }
                    .graphicsLayer {
                        val y = scroll.value
                        translationY = if (y.isNaN()) 0f else y
                        alpha = if (y.isNaN()) 0f else 1f
                        val k = scale * (1f + 0.035f * beat() * lit)
                        scaleX = k
                        scaleY = k
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .blur(blur, BlurredEdgeTreatment.Unbounded)
                    .padding(top = 8.dp, bottom = 8.dp, end = 20.dp)
                if (line.text.isEmpty() && i == active) {
                    InterludeDots(line.time, lines.getOrNull(i + 1)?.time ?: (line.time + 5.0), color, placed, position)
                } else if (line.words.isNotEmpty()) {
                    WordByWordLine(line, style, placed, { lit }, reduced, position)
                } else {
                    Text(line.text.ifEmpty { "♪" }, placed.graphicsLayer { alpha = DIMMED + (1f - DIMMED) * lit }, style = style)
                }
            }
        }
    }
}

/**
 * A line with timed words, drawn letter by letter: a soft edge fills it, each syllable rises as it is
 * sung and a short word that is held swells and glows. [lit] goes from 0 (not sung) to 1 (current).
 * Timings and amounts follow Metrolist's "Apple" animation (words/Apple.kt).
 */
@Composable
private fun WordByWordLine(
    line: LyricLine,
    style: TextStyle,
    modifier: Modifier,
    lit: () -> Float,
    reduced: Boolean,
    position: () -> Double,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val measurer = rememberTextMeasurer()
    val glyphs = remember(line, style) { line.text.map { measurer.measure(it.toString(), style) } }
    Text(
        line.text,
        modifier.drawWithContent {
            val text = layout ?: return@drawWithContent
            val light = lit()
            // Only the current line follows the clock, the others are not redrawn at each frame
            val at = if (light > 0f) position() else -1.0
            val em = style.fontSize.toPx()
            val edge = em
            val dim = style.color.copy(alpha = DIMMED)
            val full = style.color.copy(alpha = DIMMED + (1f - DIMMED) * light)

            var start = 0
            for (word in line.words) {
                val letters = word.text.trimEnd().length
                val end = (start + letters).coerceAtMost(line.text.length)
                val duration = (word.end - word.start).coerceAtLeast(0.01)
                val done = ((at - word.start) / duration).coerceIn(0.0, 1.0).toFloat()

                // The fill runs over the letters of the word, even when they wrap on two lines
                var total = 0f
                for (c in start until end) total += text.getBoundingBox(c).width
                val filled = done * (total + edge) - edge / 2
                var before = 0f

                val rise = FastOutSlowInEasing.transform((at - word.start).toFloat().coerceIn(0f, 1f))
                val held = duration >= 1.0 && letters <= 7 && !reduced

                for (c in start until end) {
                    val box = text.getBoundingBox(c)
                    val x = box.left + (filled - before)
                    before += box.width

                    var pulse = 0f
                    var glow = 0f
                    if (held) {
                        // The letters of a held word swell one after the other
                        val delay = (c - start + 1) * (duration / letters * 0.4).coerceAtMost(0.4)
                        val since = (at - word.start - delay).toFloat()
                        val response = duration.toFloat().coerceAtMost(3f)
                        val hold = (2 * duration / letters).toFloat()
                        pulse = spring(since, response) * (1f - spring(since - hold, response)) *
                            (duration - 1.0).toFloat().coerceIn(0f, 1f)
                        val strength = 0.45f * ((duration.toFloat() - 1f) / 0.5f).coerceIn(0f, 1f)
                        val fraction = (since / (hold + 2 * response)).coerceIn(0f, 1f)
                        glow = strength * sin(PI.toFloat() * fraction) * light
                    }
                    val lift = if (reduced) 0f else -em * (0.05f * rise * light + 0.035f * pulse)
                    val glyph = glyphs[c]
                    val top = Offset(box.left, text.getLineBaseline(text.getLineForOffset(c)) - glyph.firstBaseline + lift)
                    val shadow = if (glow > 0f) Shadow(style.color.copy(alpha = glow), Offset.Zero, em * 0.3f) else null

                    scale(1f + 0.1f * pulse, pivot = Offset(box.center.x, box.bottom)) {
                        when {
                            done <= 0f || x <= box.left - edge / 2 -> drawText(glyph, color = dim, topLeft = top, shadow = shadow)
                            done >= 1f || x >= box.right + edge / 2 -> drawText(glyph, color = full, topLeft = top, shadow = shadow)
                            else -> drawText(
                                glyph,
                                // In the coordinates of the glyph, which is drawn from its own corner
                                brush = Brush.horizontalGradient(
                                    listOf(full, dim),
                                    startX = x - box.left - edge / 2,
                                    endX = x - box.left + edge / 2,
                                ),
                                topLeft = top,
                                shadow = shadow,
                            )
                        }
                    }
                }
                // Spaces are not drawn
                start += word.text.length
            }
        },
        // The text itself only gives the layout (and is read by screen readers)
        style = style.copy(color = Color.Transparent),
        onTextLayout = { layout = it },
    )
}

/** A spring without overshoot, from 0 to 1 in about [response] seconds. */
private fun spring(t: Float, response: Float): Float {
    if (t <= 0f) return 0f
    val i = 2f * PI.toFloat() * t / response
    return 1f - (1f + i) * exp(-i)
}

/** Three dots that light up one after the other during an instrumental part. */
@Composable
private fun InterludeDots(from: Double, to: Double, color: Color, modifier: Modifier, position: () -> Double) {
    Canvas(modifier.fillMaxWidth().height(30.dp)) {
        val done = ((position() - from) / (to - from).coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f)
        val r = 6.dp.toPx()
        for (i in 0 until 3) {
            val light = (done * 3 - i).coerceIn(0f, 1f)
            drawCircle(color.copy(alpha = DIMMED + (1f - DIMMED) * light), r, Offset(r + i * r * 3.2f, size.height / 2))
        }
    }
}
