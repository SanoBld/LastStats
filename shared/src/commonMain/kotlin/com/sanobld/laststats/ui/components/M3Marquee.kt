package com.sanobld.laststats.ui.components

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay

/** Text that scrolls by itself, only when it is too long for its space. About 30 dp per second, with a pause at both ends. */
@Composable
fun M3Marquee(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
) {
    val reduced = LocalReducedMotion.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.clipToBounds()) {
        val maxPx = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val full = remember(text, style) {
            measurer.measure(text, style, softWrap = false, maxLines = 1, constraints = Constraints()).size.width
        }
        val over = if (maxPx == Int.MAX_VALUE) 0 else full - maxPx
        if (over <= 0 || reduced) {
            Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = style, color = color)
        } else {
            val progress = remember(text) { Animatable(0f) }
            val speedPx = 30f * density.density
            val pageActive = com.sanobld.laststats.ui.theme.LocalPageActive.current
            val visible by com.sanobld.laststats.core.AppVisibility.visible.collectAsState()
            // Stops with the page, the app in the background, and reduced motion (lite mode included)
            val active = pageActive && visible && !com.sanobld.laststats.ui.theme.LocalReducedMotion.current
            LaunchedEffect(text, over, active) {
                if (!active) { progress.snapTo(0f); return@LaunchedEffect }
                val scrollMs = (over / speedPx * 1000f).toInt().coerceAtLeast(300)
                while (true) {
                    progress.snapTo(0f)
                    delay(1500)
                    progress.animateTo(1f, tween(scrollMs, easing = LinearEasing))
                    delay(1500)
                }
            }
            Text(
                text,
                maxLines = 1,
                softWrap = false,
                style = style,
                color = color,
                modifier = Modifier
                    .wrapContentWidth(Alignment.Start, unbounded = true)
                    .graphicsLayer { translationX = -over * progress.value },
            )
        }
    }
}
