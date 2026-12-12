package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.random.Random

private class ConfettiBurst(val id: Int, val colors: List<Color>)

private class ConfettiPiece(r: Random, colors: List<Color>) {
    val x = 0.2f + r.nextFloat() * 0.6f
    val vx = (r.nextFloat() - 0.5f) * 0.9f
    val vy = -(0.5f + r.nextFloat() * 0.9f)
    val spin = r.nextFloat() * 10f
    val w = 5f + r.nextFloat() * 5f
    val h = 8f + r.nextFloat() * 6f
    val color = colors[r.nextInt(colors.size)]
}

internal object ConfettiBus {
    val tick = mutableIntStateOf(0)
}

/** Starts one confetti burst over the whole screen. Needs [M3ConfettiLayer] (it is part of [M3OverlayHost]). */
fun showM3Confetti() {
    ConfettiBus.tick.intValue = ConfettiBus.tick.intValue + 1
}

/** Draws the bursts. No pointer input: touches go through. Nothing is drawn when motion is reduced. */
@Composable
fun M3ConfettiLayer() {
    val reduced = LocalReducedMotion.current
    val scheme = MaterialTheme.colorScheme
    val colors = listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.primaryContainer)
    val bursts = remember { mutableStateListOf<ConfettiBurst>() }
    val seen = remember { intArrayOf(ConfettiBus.tick.intValue) }
    val tick = ConfettiBus.tick.intValue
    SideEffect {
        if (tick != seen[0]) {
            seen[0] = tick
            if (!reduced) bursts.add(ConfettiBurst(tick, colors))
        }
    }
    for (b in bursts) {
        androidx.compose.runtime.key(b.id) {
            ConfettiView(b.colors) { bursts.remove(b) }
        }
    }
}

@Composable
private fun ConfettiView(colors: List<Color>, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val pieces = remember { val r = Random.Default; List(70) { ConfettiPiece(r, colors) } }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(2600, easing = LinearEasing))
        onDone()
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = progress.value
        val radius = CornerRadius(2f * density)
        for (p in pieces) {
            // Fly up from the lower middle, then fall with gravity.
            val dx = p.x * size.width + p.vx * t * size.width * 0.6f
            val dy = size.height * 0.75f + (p.vy * t + 1.6f * t * t) * size.height * 0.6f
            val alpha = (1f - t * t).coerceIn(0f, 1f)
            translate(dx, dy) {
                rotate(degrees = p.spin * t * 180f / PI.toFloat(), pivot = Offset.Zero) {
                    val w = p.w * density
                    val h = p.h * density
                    drawRoundRect(
                        p.color.copy(alpha = alpha),
                        topLeft = Offset(-w / 2f, -h / 2f),
                        size = Size(w, h),
                        cornerRadius = radius,
                    )
                }
            }
        }
    }
}
