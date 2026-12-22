/*
 * The look and the movement of the lines (dimmed lines, sizes, timings) follow Metrolist's lyrics view
 * (https://github.com/MetrolistGroup/Metrolist), InlineLyricsLine.
 * Metrolist Project (C) 2026 - Licensed under GPL-3.0
 */

package com.sanobld.laststats.ui.screens.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.data.remote.LyricLine
import com.sanobld.laststats.data.remote.activeLine
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlin.math.abs
import kotlinx.coroutines.delay

/** The line lights up a little before it is sung, so the eye arrives with the voice. */
private const val LEAD_SEC = 0.2
private const val DIMMED = 0.35f
private const val LINE_MS = 750

/** Lyrics that follow the preview, under its play button. Only there when their timing is certain. */
@Composable
internal fun PreviewLyricsCard(model: DetailModel) {
    val lines = model.previewLyrics
    AnimatedVisibility(
        lines.isNotEmpty() && model.previewOpen,
        enter = expandVertically(tween(450, easing = FastOutSlowInEasing)) + fadeIn(tween(300, delayMillis = 100)),
        exit = shrinkVertically(tween(350, easing = FastOutSlowInEasing)) + fadeOut(tween(200)),
    ) {
        var active by remember(lines) { mutableStateOf(-1) }
        LaunchedEffect(lines, model.previewPlaying) {
            while (model.previewPlaying) {
                val at = model.previewPositionSec
                // Negative while it loads: the current line stays
                if (at >= 0) active = activeLine(lines, at + LEAD_SEC)
                delay(50)
            }
        }
        AccentCard { SyncedLines(lines, active, 190.dp) }
    }
}

/** The lines, with the one at [active] lit and kept in the middle. */
@Composable
internal fun SyncedLines(lines: List<LyricLine>, active: Int, height: Dp) {
    val s = MaterialTheme.colorScheme
    val reduced = LocalReducedMotion.current
    val centers = remember(lines) { mutableStateMapOf<Int, Float>() }
    val middle = with(LocalDensity.current) { height.toPx() / 2 }
    val scroll = remember(lines) { Animatable(Float.NaN) }
    val target = centers[active.coerceAtLeast(0)]?.let { middle - it }
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        if (scroll.value.isNaN() || reduced) scroll.snapTo(target) else scroll.animateTo(target, tween(LINE_MS, easing = FastOutSlowInEasing))
    }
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
        Column(
            Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).graphicsLayer {
                val y = scroll.value
                translationY = if (y.isNaN()) 0f else y
                alpha = if (y.isNaN()) 0f else 1f
            },
        ) {
            lines.forEachIndexed { i, line ->
                val distance = abs(i - active.coerceAtLeast(0))
                val lit by animateFloatAsState(
                    if (i == active) 1f else DIMMED,
                    if (reduced) snap() else tween(LINE_MS, easing = FastOutSlowInEasing), label = "lyricAlpha",
                )
                val scale by animateFloatAsState(
                    if (i == active) 1f else if (distance <= 1) 0.97f else 0.93f,
                    if (reduced) snap() else tween(LINE_MS + 50, easing = FastOutSlowInEasing), label = "lyricScale",
                )
                Text(
                    line.text.ifEmpty { "♪" },
                    Modifier.fillMaxWidth()
                        .onPlaced { centers[i] = it.positionInParent().y + it.size.height / 2f }
                        .graphicsLayer {
                            alpha = lit
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .padding(vertical = 7.dp),
                    color = s.onPrimaryContainer, fontSize = 22.sp, lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp,
                )
            }
        }
    }
}
