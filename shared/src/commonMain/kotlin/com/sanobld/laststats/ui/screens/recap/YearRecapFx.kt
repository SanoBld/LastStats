package com.sanobld.laststats.ui.screens.recap

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.MaterialShapes
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.ui.theme.toShape
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// Effects of the year recap, ported from the original app (year_recap_fx.dart).

/**
 * Clock of the story (seconds) and a soft beat at 120 bpm, shared by every moving shape.
 * Read only in draw / layer blocks, so it never recomposes the slides.
 */
internal class YrPulse {
    var time by mutableFloatStateOf(0f)

    /** Kick on each beat of the music that fades out (0..1); a slow breathing when nothing plays. */
    var beat by mutableFloatStateOf(0f)

    /** Loudness of the music now (0..1). */
    var level by mutableFloatStateOf(0f)
}

internal val LocalYrPulse = staticCompositionLocalOf { YrPulse() }

/** False when the person turned the story's vibrations off (⋮ menu). */
internal val LocalYrHaptics = staticCompositionLocalOf { true }

/** The page and the slide index each slide may read (teasers move on by themselves). */
internal class YrNav(val current: () -> Int, val next: (Int) -> Unit)

internal val LocalYrNav = staticCompositionLocalOf { YrNav({ 0 }, {}) }

/** Plays a song now, but only when the slide asking is the one on screen. */
internal val LocalYrPlay = staticCompositionLocalOf<(PvReq?) -> Unit> { {} }

/** Last.fm service of the story (public stats of the artists and songs). */
internal val LocalYrService = staticCompositionLocalOf<com.sanobld.laststats.data.remote.LastFmService?> { null }

/** Index of the slide being built, given by the page around each slide. */
internal val LocalYrIndex = staticCompositionLocalOf { -1 }

@Composable
internal fun rememberYrPulse(enabled: Boolean, preview: YrPreview? = null, haptics: Boolean = true): YrPulse {
    val p = remember { YrPulse() }
    // Vibrations on the beats of the song (strong beats only), not at random
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    LaunchedEffect(enabled, preview, haptics) {
        if (!enabled) return@LaunchedEffect
        val start = withFrameNanos { it }
        var last = start
        var lastBeat = Int.MIN_VALUE
        var lastBuzzAt = 0f
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                last = now
                p.time = (now - start) / 1_000_000_000f
                val track = preview?.pulse
                val pos = preview?.positionSec ?: -1.0
                var tb: Float
                var tl: Float
                if (track != null && pos >= 0.0) {
                    val (b, l) = pulseAt(track, pos)
                    tb = b
                    tl = l
                    val bi = beatIndexAt(track, pos)
                    if (bi >= 0 && bi != lastBeat) {
                        lastBeat = bi
                        // With the exact tempo of the catalogue (Deezer BPM) the beat grid is sure: softer
                        // beats vibrate too, and the strongest ones a little harder
                        val st = beatStrength(track, bi)
                        val minSt = if (track.catalogBpm > 0) 0.35f else 0.55f
                        if (haptics && st > minSt && p.time - lastBuzzAt > 0.25f) {
                            lastBuzzAt = p.time
                            haptic(if (st > 0.85f) com.sanobld.laststats.core.M3Haptic.Light else com.sanobld.laststats.core.M3Haptic.Selection)
                        }
                    }
                } else if (pos >= 0.0) {
                    // Playing but no curve: a soft sway
                    tl = 0.32f + 0.1f * sin(p.time * 2.1f)
                    tb = 0f
                } else {
                    // Paused: breathing
                    tl = 0.08f + 0.05f * sin(p.time * 0.9f)
                    tb = 0f
                }
                p.level += (tl - p.level) * (1f - exp(-dt / (if (tl > p.level) 0.04f else 0.22f)))
                p.beat = if (tb > p.beat) tb else p.beat + (tb - p.beat) * (1f - exp(-dt / 0.1f))
            }
        }
    }
    return p
}

/** The Material shapes of the story, in the order of the original app. */
internal val yrPulseShapes: List<RoundedPolygon>
    get() = listOf(
        MaterialShapes.Cookie12, MaterialShapes.Sunny, MaterialShapes.Cookie9, MaterialShapes.Clover4,
        MaterialShapes.Pentagon, MaterialShapes.SoftBurst, MaterialShapes.Cookie7, MaterialShapes.Flower,
    )

/** A Material shape that turns slowly and kicks on the beat, with [content] in its middle. */
@Composable
internal fun PulseBlob(
    size: Dp,
    color: Color,
    shape: RoundedPolygon,
    modifier: Modifier = Modifier,
    parity: Int = 0,
    content: @Composable () -> Unit = {},
) {
    val pulse = LocalYrPulse.current
    val still = LocalReducedMotion.current || LocalYrInstant.current
    val clip = remember(shape) { shape.toShape() }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    if (!still) {
                        val dir = if (parity % 2 == 0) 1f else -1f
                        rotationZ = dir * pulse.time * 14f
                        val k = 1f + 0.05f * pulse.beat
                        scaleX = k
                        scaleY = k
                    }
                }
                .clip(clip)
                .background(color),
        )
        content()
    }
}

/** The year, one digit per Material shape, each popping in on its own beat. */
@Composable
internal fun YrYearTiles(year: String, s: ColorScheme) {
    val shapes = yrPulseShapes
    val specs = listOf(shapes[0], shapes[5], shapes[2], shapes[6])
    val bg = listOf(s.primaryContainer, s.tertiaryContainer, s.secondaryContainer, s.primary)
    val fg = listOf(s.onPrimaryContainer, s.onTertiaryContainer, s.onSecondaryContainer, s.onPrimary)
    Row(verticalAlignment = Alignment.CenterVertically) {
        year.forEachIndexed { i, c ->
            YrReveal(200 + i * 180, pop = true, modifier = Modifier.padding(horizontal = 3.dp)) {
                Box(Modifier.graphicsLayer { rotationZ = if (i % 2 == 0) -4f else 4f }) {
                    PulseBlob(72.dp, bg[i % 4], specs[i % 4], parity = i) {
                        Text("$c", color = fg[i % 4], fontSize = 38.sp, fontWeight = FontWeight.Black, lineHeight = 38.sp)
                    }
                }
            }
        }
    }
}

/** "Swipe up": a chevron that keeps nudging upwards. */
@Composable
internal fun YrSwipeHint(color: Color, label: String) {
    val pulse = LocalYrPulse.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            Icons.Rounded.KeyboardArrowUp, null, tint = color,
            modifier = Modifier.size(30.dp).graphicsLayer {
                val ph = (pulse.time / 1.4f) % 1f
                val v = if (ph < 0.5f) ph * 2 else 2 - ph * 2
                translationY = -8.dp.toPx() * EaseInOutCubic.transform(v)
            },
        )
        Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

private val EaseInOutCubic = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/**
 * Suspense, then reveal: for [waitMs] [before] gets the progress (0..1) to build up (rolling
 * digits, a trembling "?"); then [after] lands, with confetti when asked.
 */
@Composable
internal fun YrSuspense(
    waitMs: Int,
    confetti: Boolean = false,
    before: @Composable (Float) -> Unit,
    after: @Composable () -> Unit,
) {
    val skip = LocalYrInstant.current || LocalReducedMotion.current
    var hit by remember { mutableStateOf(skip) }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (hit) return@LaunchedEffect
        t.animateTo(1f, tween(waitMs, easing = LinearEasing))
        if (confetti) com.sanobld.laststats.ui.components.showM3Confetti()
        hit = true
    }
    AnimatedContent(
        targetState = hit,
        transitionSpec = {
            (fadeIn(tween(520)) + scaleIn(tween(520), initialScale = 0.7f)) togetherWith
                (fadeOut(tween(320)) + scaleOut(tween(320), targetScale = 1.35f))
        },
        contentAlignment = Alignment.Center,
        label = "yrSuspense",
    ) { done ->
        if (done) after() else before(t.value)
    }
}

/** Digits rolling like a slot machine during the suspense: same length as the real number. */
internal fun yrScramble(real: Int, t: Float): String {
    val n = "$real".length
    val step = (t.toDouble().pow(0.6) * 26).toInt()
    val r = Random(step * 7919 + real)
    var v = 0L
    for (k in 0 until n) v = v * 10 + (if (k == 0) 1 + r.nextInt(9) else r.nextInt(10))
    return yrFmt(v.toInt())
}

/** A number in a turning cookie (consistency, discoveries). */
@Composable
internal fun YrBigNumber(s: ColorScheme, n: Int, shape: RoundedPolygon) {
    YrReveal(pop = true) {
        PulseBlob(170.dp, s.primaryContainer, shape) {
            YrCountUp(n, TextStyle(color = s.primary, fontSize = 56.sp, fontWeight = FontWeight.Black, lineHeight = 56.sp), durationMs = 900)
        }
    }
}

/**
 * Now playing: the song's cover in a spinning disc with its progress around it.
 * Tap = play / pause.
 */
@Composable
internal fun YrDisc(cover: String, playing: Boolean, progress: Float, ring: Color, s: ColorScheme, bpm: Int = 0, onTap: () -> Unit) {
    val pulse = LocalYrPulse.current
    val still = LocalReducedMotion.current
    val k by androidx.compose.animation.core.animateFloatAsState(if (playing) 1f else 0.9f, M3MotionSpring, label = "disc")
    // Outer box is not clipped, so the badge on the corner stays whole
    Box(Modifier.size(60.dp)) {
    Box(
        Modifier.size(56.dp).align(Alignment.TopStart).m3Clickable(onTap, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // Progress of the song around the record
        Canvas(Modifier.fillMaxSize()) {
            val w = 4.dp.toPx()
            val box = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            drawArc(ring.copy(alpha = 0.22f), 0f, 360f, false, topLeft = Offset(w / 2, w / 2), size = box, style = Stroke(w))
            drawArc(ring, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft = Offset(w / 2, w / 2), size = box, style = Stroke(w, cap = StrokeCap.Round))
        }
        // The record: turns while it plays, beats lightly with the music
        Box(
            Modifier.size(44.dp)
                .graphicsLayer {
                    if (playing && !still) rotationZ = (pulse.time * 40f) % 360f
                    val b = k * (1f + 0.04f * pulse.beat)
                    scaleX = b
                    scaleY = b
                }
                .clip(CircleShape).background(s.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            // Plain circle crop (the record is round): no app image shape here
            if (cover.isNotEmpty()) com.sanobld.laststats.ui.screens.detail.FillImage(cover, 160, Modifier.fillMaxSize().clip(CircleShape)) {}
            else Icon(Icons.Rounded.MusicNote, null, tint = s.onPrimaryContainer, modifier = Modifier.size(22.dp))
            Box(Modifier.size(9.dp).clip(CircleShape).background(s.surface))
        }
    }
        // Tempo of the song (Deezer's BPM, or the one read from the preview) on the top corner
        if (bpm > 0) {
            Text(
                "$bpm BPM",
                Modifier.align(Alignment.TopStart).offset(x = 34.dp, y = (-2).dp).clip(CircleShape).background(s.surface)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                color = s.primary, fontSize = 9.sp, fontWeight = FontWeight.Black, lineHeight = 11.sp, maxLines = 1, softWrap = false,
            )
        }
        // Clear play / pause badge on the corner, always shown and never cut
        Box(
            Modifier.align(Alignment.BottomEnd).size(24.dp).clip(CircleShape).background(s.surface).padding(2.dp)
                .clip(CircleShape).background(s.primary).m3Clickable(onTap, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = s.onPrimary, modifier = Modifier.size(14.dp))
        }
    }
}

private val M3MotionSpring = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.55f, stiffness = 500f)

/**
 * Material shapes floating along the edges, drifting and turning with the music
 * (the original app's PulseShapeField). [layout] reshuffles them on each slide, [calm] slows them.
 */
@Composable
internal fun YrShapeField(layout: Int, colors: List<Color>, calm: Boolean) {
    val pulse = LocalYrPulse.current
    val still = LocalReducedMotion.current
    val shapes = yrPulseShapes
    val clips = remember { shapes.map { it.toShape() } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val rnd = Random(layout * 31 + 7)
        // Seven shapes: half outside the screen, so they frame the slide without covering it
        for (i in 0 until 7) {
            val left = i % 2 == 0
            val sz = (70 + rnd.nextInt(90)).dp
            val y = h * ((i + 0.5f) / 7f) + (rnd.nextInt(40) - 20).dp
            val x = if (left) (-sz * 0.55f) else (w - sz * 0.45f)
            val capture = LocalYrInstant.current || com.sanobld.laststats.ui.theme.LocalCapture.current
            val anim = remember(layout, i) { Animatable(if (capture) 1f else 0f) }
            LaunchedEffect(layout, i) { if (!capture) anim.animateTo(1f, tween(700, delayMillis = i * 60)) }
            val phase = rnd.nextFloat() * 6f
            Box(
                Modifier.offset(x, y - sz / 2).size(sz)
                    .graphicsLayer {
                        val a = anim.value
                        alpha = a
                        val t = if (still) 0f else pulse.time * (if (calm) 0.3f else 1f)
                        translationY = sin(t * 0.8f + phase) * 10.dp.toPx()
                        rotationZ = (t * (if (i % 2 == 0) 9f else -9f) + phase * 40f) % 360f
                        val k = (0.6f + 0.4f * a) * (1f + (if (calm || still) 0f else 0.06f * pulse.beat))
                        scaleX = k
                        scaleY = k
                    }
                    .clip(clips[i % clips.size])
                    .background(colors[i % colors.size]),
            )
        }
    }
}

/** Value of [t] inside [a]..[b], 0..1. */
internal fun yrIv(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)


/** Questions already answered once (going back to a slide shows its answer straight away). */
internal object YrAskMemory {
    val seen = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()

    /** Slide index -> "show the answer now", while that slide is still asking. */
    val asking = HashMap<Int, () -> Unit>()

    /** A tap forward on a slide still asking shows its answer instead of leaving it. */
    fun answer(index: Int): Boolean = asking.remove(index)?.let { it(); true } ?: false
}

/**
 * Question, then its answer on the same slide: the question (big sentence in a shape) stays
 * for a moment, then morphs into [content]. Shared or replayed slides show the answer at once.
 */
@Composable
internal fun YrAsk(
    s: ColorScheme,
    key: String,
    title: String,
    sub: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    shape: RoundedPolygon,
    content: @Composable () -> Unit,
) {
    val skip = LocalYrInstant.current || YrAskMemory.seen[key] == true
    var asked by remember { mutableStateOf(!skip) }
    val index = LocalYrIndex.current
    androidx.compose.runtime.DisposableEffect(asked) {
        if (asked) YrAskMemory.asking[index] = { YrAskMemory.seen[key] = true; asked = false }
        onDispose { YrAskMemory.asking.remove(index) }
    }
    LaunchedEffect(Unit) {
        if (!asked) return@LaunchedEffect
        kotlinx.coroutines.delay((1400L + (title.length + sub.length) * 40L).coerceIn(2600L, 4600L))
        YrAskMemory.seen[key] = true
        asked = false
    }
    AnimatedContent(
        targetState = asked,
        transitionSpec = {
            (fadeIn(tween(480, delayMillis = 120)) + scaleIn(tween(520), initialScale = 0.88f)) togetherWith
                (fadeOut(tween(300)) + scaleOut(tween(340), targetScale = 1.18f))
        },
        contentAlignment = Alignment.Center,
        label = "yrAsk",
    ) { q ->
        if (q) {
            YrSlide {
                YrReveal(pop = true) {
                    PulseBlob(120.dp, s.primaryContainer, shape) {
                        Icon(icon, null, tint = s.onPrimaryContainer, modifier = Modifier.size(50.dp))
                    }
                }
                Spacer(Modifier.height(32.dp))
                YrBlurTitle(
                    title,
                    TextStyle(color = s.onPrimaryContainer, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp, textAlign = TextAlign.Center),
                    delayMs = 250,
                )
                Spacer(Modifier.height(16.dp))
                YrReveal(1000) {
                    Text(sub, textAlign = TextAlign.Center, color = s.primary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 24.sp)
                }
            }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
        }
    }
}
