/*
 * The look and the movement of the lines (dimmed lines, sizes, timings) follow Metrolist's lyrics view
 * (https://github.com/MetrolistGroup/Metrolist), InlineLyricsLine.
 * Metrolist Project (C) 2026 - Licensed under GPL-3.0
 */

package com.sanobld.laststats.ui.screens.detail

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.rememberLiteMode
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import androidx.compose.runtime.collectAsState
import com.sanobld.laststats.data.remote.LONG_GAP_SEC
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
    val on by AppContainer.instance.settings.collectAsState(Prefs.previewLyrics)
    AnimatedVisibility(
        on && lines.isNotEmpty() && model.previewOpen,
        enter = expandVertically(tween(450, easing = FastOutSlowInEasing)) + fadeIn(tween(300, delayMillis = 100)),
        exit = shrinkVertically(tween(350, easing = FastOutSlowInEasing)) + fadeOut(tween(200)),
    ) {
        val (active, position) = rememberLyricsPosition(lines, model.previewPlaying) { model.previewPositionSec }
        val colors = MaterialTheme.colorScheme
        AccentCard {
            Column {
                Text(
                    L.detailLyrics, color = colors.onPrimaryContainer,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
                )
                SyncedLines(lines, active, 190.dp, position)
            }
        }
    }
}

/**
 * Battery saver or light mode: the lines only light up one after the other. No blur, no words filling
 * one by one, no bounce, so nothing is redrawn at each frame.
 */
@Composable
private fun rememberPlainLyrics(): Boolean {
    val eco by AppContainer.instance.state.ecoModeActive.collectAsState()
    return rememberLiteMode() || eco
}

/** The line being sung and the clock of the preview, refreshed at each frame while words are timed. */
@Composable
private fun rememberLyricsPosition(lines: List<LyricLine>, playing: Boolean, positionSec: () -> Double): Pair<Int, () -> Double> {
    val now by rememberUpdatedState(positionSec)
    var active by remember(lines) { mutableStateOf(-1) }
    val plain = rememberPlainLyrics()
    LaunchedEffect(lines, playing, plain) {
        while (playing) {
            val at = now()
            // Negative while it loads: the current line stays
            if (at >= 0) active = activeLine(lines, at + LEAD_SEC)
            delay(if (plain) 250L else 50L)
        }
    }
    // Time of the preview, refreshed at each frame so the words fill smoothly
    val clock = remember(lines) { mutableStateOf(-1.0) }
    LaunchedEffect(lines, playing, plain) {
        var last = -1.0
        var since = 0L
        while (!plain && playing && lines.any { it.words.isNotEmpty() || it.text.isEmpty() }) {
            withFrameNanos { frame ->
                val at = now()
                if (at >= 0) {
                    // Some players update their position in steps: fill in between them
                    if (at != last) {
                        last = at
                        since = frame
                    }
                    clock.value = at + ((frame - since) / 1e9).coerceIn(0.0, 0.25)
                }
            }
        }
    }
    return active to { clock.value }
}

/** Under the 3D card: only the line being sung, which bounces on the beats. */
@Composable
internal fun CardLyrics(
    lines: List<LyricLine>,
    playing: Boolean,
    positionSec: () -> Double,
    beat: () -> Float,
    modifier: Modifier = Modifier,
    /** Set over a picture: the words are then drawn in this colour, with a shadow to read them. */
    overPicture: Color = Color.Unspecified,
) {
    val (active, position) = rememberLyricsPosition(lines, playing, positionSec)
    val color = if (overPicture != Color.Unspecified) overPicture else MaterialTheme.colorScheme.onSurface
    val plain = rememberPlainLyrics()
    val reduced = LocalReducedMotion.current || plain
    val style = TextStyle(
        color = color, fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp, textAlign = TextAlign.Center,
        shadow = if (overPicture != Color.Unspecified) Shadow(Color.Black.copy(alpha = 0.75f), blurRadius = 16f) else null,
    )
    AnimatedContent(
        active,
        modifier.graphicsLayer {
            val k = if (reduced) 1f else 1f + 0.05f * beat()
            scaleX = k
            scaleY = k
        },
        transitionSpec = {
            (fadeIn(tween(300, delayMillis = 80)) + slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 3 }) togetherWith
                (fadeOut(tween(150)) + slideOutVertically(tween(300)) { -it / 3 })
        },
        contentAlignment = Alignment.Center, label = "cardLyric",
    ) { index ->
        val line = lines.getOrNull(index)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                line == null -> {}
                line.text.isEmpty() -> if (!plain) {
                    val end = lines.getOrNull(index + 1)?.time ?: line.time
                    if (end - line.time >= LONG_GAP_SEC) Interlude(line.time, end, color, position)
                }
                line.words.isNotEmpty() && !plain -> WordByWordLine(line, style, Modifier.fillMaxWidth(), { 1f }, position)
                else -> Text(line.text, Modifier.fillMaxWidth(), style = style)
            }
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
) {
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    val plain = rememberPlainLyrics()
    val reduced = LocalReducedMotion.current || plain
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
                    color = color, fontSize = 22.sp, lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
                )
                val placed = Modifier.fillMaxWidth()
                    .onPlaced { centers[i] = it.positionInParent().y + it.size.height / 2f }
                    .graphicsLayer {
                        val y = scroll.value
                        translationY = if (y.isNaN()) 0f else y
                        alpha = if (y.isNaN()) 0f else 1f
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .then(if (plain) Modifier else Modifier.blur(blur, BlurredEdgeTreatment.Unbounded))
                    .padding(vertical = if (line.text.isEmpty()) 0.dp else 7.dp)
                if (line.text.isEmpty()) {
                    // A silence takes room only while it lasts, and only when it is long
                    val end = lines.getOrNull(i + 1)?.time ?: line.time
                    val open = i == active && end - line.time >= LONG_GAP_SEC
                    val room by animateDpAsState(if (open) 56.dp else 0.dp, tween(500, easing = FastOutSlowInEasing), label = "gap")
                    Box(placed.height(room), contentAlignment = Alignment.CenterStart) {
                        if (open && !plain) Interlude(line.time, end, color, position)
                    }
                } else if (line.words.isNotEmpty() && !plain) {
                    WordByWordLine(line, style, placed, { lit }, position)
                } else {
                    Text(line.text, placed.graphicsLayer { alpha = DIMMED + (1f - DIMMED) * lit }, style = style)
                }
            }
        }
    }
}

/**
 * A line with timed words, animated as Metrolist's "Expressive" style (words/Expressive.kt): each
 * syllable brightens and wobbles as it starts, its letters fill and nudge one after the other, and the
 * syllables of a split word swell, wave and spring back. Long syllables glow.
 * [lit] goes from 0 (not sung) to 1 (current).
 */
@Composable
private fun WordByWordLine(
    line: LyricLine,
    style: TextStyle,
    modifier: Modifier,
    lit: () -> Float,
    position: () -> Double,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val measurer = rememberTextMeasurer()
    val glyphs = remember(line, style) { line.text.map { measurer.measure(it.toString(), style) } }
    val syllables = remember(line) { syllablesOf(line) }
    val reduced = LocalReducedMotion.current
    Text(
        line.text,
        modifier.drawWithContent {
            val text = layout ?: return@drawWithContent
            val light = lit()
            // Only the current line follows the clock, the others are not redrawn at each frame
            val at = if (light > 0f) position() else -1.0
            val em = style.fontSize.toPx()

            val count = line.text.length
            val scaleX = FloatArray(count) { 1f }
            val scaleY = FloatArray(count) { 1f }
            // Room the letters take on their sides: the ones after them move over
            val widen = FloatArray(count) { 1f }
            val wave = FloatArray(count)
            val glow = FloatArray(count)
            val fill = FloatArray(count)
            val alpha = FloatArray(count) { DIMMED }

            for (syl in syllables) {
                val duration = (syl.end - syl.start).coerceAtLeast(0.1)
                val sung = at > syl.start + duration
                val factor = ((at - syl.start) / duration).toFloat().coerceIn(0f, 1f)

                // A quick swell when the syllable starts: 125 ms up, 625 ms down
                val since = ((at - syl.start) * 1000).toFloat()
                val wobble = when {
                    since < 0f || since > 750f -> 0f
                    since < 125f -> since / 125f
                    else -> 1f - (since - 125f) / 625f
                }

                // Syllables of a split word grow together, then spring back
                var growPre = 0f
                var grow = 0f
                if (syl.group != null) {
                    val step = syl.place * 0.012f
                    val out = ((at - syl.group.end) / 0.6).toFloat().coerceIn(0f, 1f)
                    if (out > 0f) {
                        val from = step + 0.06f
                        growPre = from * exp(-2.5f * out) * cos(10f * out * PI.toFloat()) * (1f - out)
                        grow = from * exp(-3.5f * out) * cos(5f * out * PI.toFloat()) * (1f - out)
                    } else if (syl.last) {
                        growPre = step + 0.06f * (1f - exp(-2.5f * factor) * cos(10f * factor * PI.toFloat()) * (1f - factor))
                        grow = step + 0.06f * (1f - exp(-3.5f * factor) * cos(5f * factor * PI.toFloat()) * (1f - factor))
                    } else {
                        growPre = step + if (factor > 0f) 0.02f * (1f - factor) else 0f
                        grow = growPre
                    }
                }

                // Glow of the syllables that are held
                val millis = (duration * 1000).toFloat()
                val impact = (((millis / syl.length - 100f) / 250f).coerceIn(0f, 1f) * 0.6f +
                    ((millis - 300f) / 1500f).coerceIn(0f, 1f) * 0.4f).coerceIn(0f, 1f)
                val shine = if (sung) 0f else (factor * 5f).coerceIn(0f, 1f) * ((1f - factor) * 8f).coerceIn(0f, 1f)

                for (n in 0 until syl.length) {
                    val c = syl.first + n
                    if (c >= count) break
                    val progress = ((factor - n.toFloat() / syl.length) * syl.length).coerceIn(0f, 1f)
                    fill[c] = if (sung) 1f else progress
                    alpha[c] = if (sung) 1f else DIMMED + (1f - DIMMED) * factor
                    glow[c] = impact * shine * 0.6f * light
                    if (reduced) continue
                    val nudge = if (!sung && factor > 0f) 0.038f * sin(progress * PI.toFloat()) * exp(-3f * progress) else 0f
                    widen[c] = 1f + (wobble * 0.025f + growPre + nudge * 0.3f) * light
                    scaleX[c] = 1f + (wobble * 0.025f + grow + nudge * 0.3f) * light
                    scaleY[c] = 1f + (wobble * 0.015f + grow + nudge) * light
                    val group = syl.group
                    if (group != null) {
                        val fade = ((at - group.start) / 0.2).toFloat().coerceIn(0f, 1f) *
                            ((group.end - at) / 0.2).toFloat().coerceIn(0f, 1f)
                        wave[c] = sin((at * 6.0 + c * 0.4).toFloat()) * 3.24f * fade * light
                    }
                }
            }

            // The line stays centred (or left aligned) while its letters take more room
            val extra = FloatArray(text.lineCount)
            for (c in 0 until count) extra[text.getLineForOffset(c)] += text.getBoundingBox(c).width * (widen[c] - 1f)
            val pushed = FloatArray(text.lineCount)

            for (c in 0 until count) {
                val row = text.getLineForOffset(c)
                val box = text.getBoundingBox(c)
                val shift = pushed[row] - if (style.textAlign == TextAlign.Center) extra[row] / 2f else 0f
                pushed[row] += box.width * (scaleX[c] - 1f)
                if (line.text[c] == ' ') continue

                val glyph = glyphs[c]
                val top = Offset(box.left + shift, text.getLineBaseline(row) - glyph.firstBaseline + wave[c])
                val full = style.color.copy(alpha = DIMMED + (1f - DIMMED) * light)
                val base = style.color.copy(alpha = DIMMED + (alpha[c] - DIMMED) * light)
                val shadow = if (glow[c] > 0.01f) {
                    Shadow(style.color.copy(alpha = glow[c]), Offset.Zero, em * 0.25f)
                } else {
                    null
                }
                scale(scaleX[c], scaleY[c], pivot = Offset(top.x + box.width / 2f, box.bottom + wave[c])) {
                    when {
                        fill[c] > 0.99f -> drawText(glyph, color = full, topLeft = top, shadow = shadow)
                        fill[c] <= 0f -> drawText(glyph, color = base, topLeft = top, shadow = shadow)
                        else -> {
                            val edge = box.width * fill[c]
                            val soft = (box.width * 0.45f).coerceAtLeast(1f)
                            val from = (edge - soft).coerceAtLeast(0f)
                            drawText(
                                glyph,
                                brush = Brush.horizontalGradient(
                                    listOf(full, base), startX = from, endX = (edge + 0.5f).coerceAtLeast(from + 0.5f),
                                ),
                                topLeft = top,
                                shadow = shadow,
                            )
                        }
                    }
                }
            }
        },
        // The text itself only gives the layout (and is read by screen readers)
        style = style.copy(color = Color.Transparent),
        onTextLayout = { layout = it },
    )
}

/**
 * A long silence: a wavy ring that fills until the voice comes back, then swells and closes.
 * Follows Metrolist's IntervalIndicator.
 */
@Composable
private fun Interlude(from: Double, to: Double, color: Color, position: () -> Double) {
    Canvas(Modifier.size(36.dp)) {
        val now = position()
        val done = ((now - from) / (to - from).coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f)
        val shown = ((now - from - 0.3) / 0.2).toFloat().coerceIn(0f, 1f)
        // The last 0.8 s: up to 1.2 times its size, then nothing
        val ending = ((now - (to - 0.8)) / 0.8).toFloat().coerceIn(0f, 1f)
        val size = if (ending < 0.35f) 1f + 0.2f * ending / 0.35f else 1.2f * (1f - ending) / 0.65f
        val radius = 15.dp.toPx() * size
        val wave = 1.4.dp.toPx() * size
        val turn = (now * 2.0 * PI % (2.0 * PI)).toFloat()
        fun ring(part: Float): Path {
            val path = Path()
            val steps = (120 * part).toInt()
            for (i in 0..steps) {
                val angle = i / 120f * 2f * PI.toFloat()
                val r = radius + wave * sin(angle * 9 + turn)
                val x = center.x + r * cos(angle - PI.toFloat() / 2)
                val y = center.y + r * sin(angle - PI.toFloat() / 2)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            return path
        }
        val stroke = Stroke(3.5.dp.toPx() * size, cap = StrokeCap.Round)
        drawPath(ring(1f), color.copy(alpha = 0.4f * shown), style = stroke)
        if (done > 0f) drawPath(ring(done), color.copy(alpha = shown), style = stroke)
    }
}

/** A word sung in several syllables, from [start] to [end]. */
private class SplitWord(val start: Double, val end: Double)

/** A syllable: [length] letters from [first], the [place]th of its [group] when the word is split. */
private class Syllable(
    val first: Int,
    val length: Int,
    val start: Double,
    val end: Double,
    val group: SplitWord?,
    val place: Int,
    val last: Boolean,
)

private fun syllablesOf(line: LyricLine): List<Syllable> {
    val out = ArrayList<Syllable>()
    var char = 0
    var from = 0
    line.words.forEachIndexed { i, word ->
        // Syllables without a space between them make one word
        if (word.text.endsWith(' ') || i == line.words.lastIndex) {
            val parts = line.words.subList(from, i + 1)
            val group = if (parts.size > 1) SplitWord(parts.first().start, word.end) else null
            parts.forEachIndexed { place, part ->
                val length = part.text.trimEnd().length
                if (length > 0) out.add(Syllable(char, length, part.start, part.end, group, place, place == parts.lastIndex))
                char += part.text.length
            }
            from = i + 1
        }
    }
    return out
}
