package com.sanobld.laststats.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import kotlin.math.max
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The game world, in pixels of the canvas. A vinyl rolls on the floor and jumps over equalizer bars that come
 * faster and faster. Plain fields (not Compose state): the canvas is redrawn once per frame anyway.
 */
internal class RunnerWorld {
    var w = 0f
    var h = 0f
    val ground get() = h * 0.84f
    val r get() = h * 0.10f
    val px get() = w * 0.14f
    /** Height of the bottom of the vinyl above the floor, and its speed (up is positive). */
    var y = 0f
    var vy = 0f
    var speed = 0f
    var distance = 0f
    var spin = 0f
    var dead = false
    /** Obstacles: left edge, width, height, as groups of bars. */
    val bars = ArrayList<FloatArray>()
    private var nextGap = 0f
    private val rnd = Random(Random.nextLong())

    fun reset() {
        y = 0f; vy = 0f; distance = 0f; spin = 0f; dead = false
        speed = h * 1.7f
        bars.clear()
        nextGap = w * 0.6f
    }

    fun jump() {
        if (y <= 0.5f) vy = h * 2.15f
    }

    fun step(dt: Float) {
        if (dead || h <= 0f) return
        speed = (speed + h * 0.045f * dt).coerceAtMost(h * 3.4f)
        distance += speed * dt
        spin += speed * dt / r
        vy -= h * 5.6f * dt
        y = max(0f, y + vy * dt)
        if (y == 0f && vy < 0f) vy = 0f
        for (b in bars) b[0] -= speed * dt
        bars.removeAll { it[0] + it[1] < -10f }
        val lastEnd = bars.lastOrNull()?.let { it[0] + it[1] } ?: -1f
        if (lastEnd < w - nextGap) {
            // A group of one to three bars of different heights, like a little equalizer
            val n = 1 + rnd.nextInt(if (distance > h * 25) 3 else 2)
            var x = w + 4f
            val bw = h * (0.07f + rnd.nextFloat() * 0.03f)
            repeat(n) {
                bars.add(floatArrayOf(x, bw, h * (0.12f + rnd.nextFloat() * 0.18f)))
                x += bw + h * 0.025f
            }
            nextGap = h * (1.25f + rnd.nextFloat() * 1.3f) * (speed / (h * 1.7f))
        }
        // The vinyl touches a bar: game over (a little forgiveness on the edges)
        val cx = px
        val cy = ground - y - r
        val rr = r * 0.82f
        for (b in bars) {
            val nx = cx.coerceIn(b[0], b[0] + b[1])
            val ny = cy.coerceIn(ground - b[2], ground)
            val dx = cx - nx
            val dy = cy - ny
            if (dx * dx + dy * dy < rr * rr) dead = true
        }
    }

    val score: Int get() = (distance / (h * 0.6f).coerceAtLeast(1f)).toInt()
}

/**
 * A hidden game for the big error screens, like the dinosaur of an offline browser: only a small vinyl shows,
 * and tapping it opens the game. Endless: the bars come faster up to a cruising speed, then it lasts as long
 * as you do. The best score is kept on the device. Nothing runs until the game is opened and tapped.
 */
@Composable
fun ErrorMiniGame(modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(!open, enter = fadeIn()) { HiddenVinyl { open = true } }
        AnimatedVisibility(open, enter = fadeIn() + expandVertically(expandFrom = Alignment.Top)) { RunnerGame() }
    }
}

/** The discreet way in: a small, quiet vinyl. */
@Composable
private fun HiddenVinyl(onOpen: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val disc = s.onSurfaceVariant.copy(alpha = 0.45f)
    val groove = s.surface.copy(alpha = 0.5f)
    val label = s.primary.copy(alpha = 0.7f)
    val name = tx("game_title")
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .semantics { contentDescription = name }
            .pointerInput(Unit) { detectTapGestures { onOpen() } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(30.dp)) {
            val r = size.minDimension / 2f
            drawCircle(disc, r)
            drawCircle(groove, r * 0.74f, style = Stroke(1.dp.toPx()))
            drawCircle(groove, r * 0.56f, style = Stroke(1.dp.toPx()))
            drawCircle(label, r * 0.32f)
            drawCircle(s.surface, r * 0.08f)
        }
    }
}

@Composable
private fun RunnerGame() {
    val s = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val world = remember { RunnerWorld() }
    var best by remember { mutableStateOf(settings.get(Prefs.gameBest)) }
    // 0: waiting for the first tap, 1: running, 2: lost
    var phase by remember { mutableStateOf(0) }
    var score by remember { mutableStateOf(0) }
    var newBest by remember { mutableStateOf(false) }
    var frame by remember { mutableLongStateOf(0L) }
    // When the last run ended: a tap right after a fall does not restart by accident
    var lostAt by remember { mutableStateOf<TimeSource.Monotonic.ValueTimeMark?>(null) }

    LaunchedEffect(phase) {
        if (phase != 1) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (phase == 1) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                world.step(dt)
                score = world.score
                frame = now
                if (world.dead) {
                    newBest = score > best
                    if (newBest) {
                        best = score
                        settings.put(Prefs.gameBest, score)
                    }
                    lostAt = TimeSource.Monotonic.markNow()
                    phase = 2
                }
            }
        }
    }

    val primary = s.primary
    val onPrimary = s.onPrimary
    val bar = s.tertiary
    val bar2 = s.secondary
    val line = s.outlineVariant
    Column(
        Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.surfaceContainerHigh),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SportsEsports, null, Modifier.size(18.dp), tint = s.primary)
            Spacer(Modifier.width(6.dp))
            Text(tx("game_title"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(16.dp), tint = s.tertiary)
            Spacer(Modifier.width(4.dp))
            Text("$best", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = s.tertiary)
            Spacer(Modifier.width(12.dp))
            Text("$score", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = s.primary)
        }
        Box(
            Modifier.fillMaxWidth().height(150.dp)
                .onSizeChanged {
                    if (world.w != it.width.toFloat() || world.h != it.height.toFloat()) {
                        world.w = it.width.toFloat(); world.h = it.height.toFloat()
                        world.reset()
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures {
                        when (phase) {
                            1 -> world.jump()
                            else -> if (phase == 0 || (lostAt?.elapsedNow() ?: 1.seconds) > 450.milliseconds) {
                                world.reset()
                                score = 0
                                newBest = false
                                phase = 1
                                world.jump()
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                if (frame < 0L) return@Canvas // read here so the canvas is drawn again at each frame
                val g = world.ground
                drawLine(line, Offset(0f, g), Offset(size.width, g), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), -(world.distance % 24f)))
                for ((i, b) in world.bars.withIndex()) {
                    drawRoundRect(
                        if (i % 2 == 0) bar else bar2, Offset(b[0], g - b[2]), Size(b[1], b[2]),
                        cornerRadius = CornerRadius(b[1] / 2f, b[1] / 2f),
                    )
                }
                // The vinyl: a disc, its grooves, a label that turns
                val r = world.r
                val c = Offset(world.px, g - world.y - r)
                drawCircle(primary, r, c)
                drawCircle(onPrimary.copy(alpha = 0.35f), r * 0.72f, c, style = Stroke(1.5.dp.toPx()))
                drawCircle(onPrimary.copy(alpha = 0.25f), r * 0.55f, c, style = Stroke(1.dp.toPx()))
                drawCircle(onPrimary, r * 0.30f, c)
                val a = world.spin
                drawCircle(primary, r * 0.08f, Offset(c.x + kotlin.math.cos(a) * r * 0.17f, c.y + kotlin.math.sin(a) * r * 0.17f))
            }
            if (phase != 1) {
                Text(
                    when {
                        phase == 0 -> tx("game_start")
                        newBest -> tx("game_best", mapOf("n" to "$score"))
                        else -> tx("game_over", mapOf("n" to "$score"))
                    },
                    Modifier.padding(horizontal = 24.dp).clip(RoundedCornerShape(16.dp)).background(s.surface.copy(alpha = 0.85f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                )
            }
        }
    }
}
