package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.ui.theme.M3Motion

/**
 * Solid bar under the system status bar that slides in from the top, but only once the content
 * below has been scrolled by more than [threshold] dp. Wrap any vertical scrollable with it.
 * [resetToken] hides the bar again when it changes (for example the selected tab).
 */
@Composable
fun ScrollStatusBarHost(
    color: Color,
    modifier: Modifier = Modifier,
    resetToken: Any? = null,
    threshold: Float = 24f,
    onVisibleChanged: ((Boolean) -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    val onChange = rememberUpdatedState(onVisibleChanged)
    val isEnabled = rememberUpdatedState(enabled)
    val distance = remember { floatArrayOf(0f) }
    val thresholdPx = rememberUpdatedState(threshold * androidx.compose.ui.platform.LocalDensity.current.density)

    fun set(v: Boolean) {
        if (v == visible) return
        visible = v
        onChange.value?.invoke(v)
    }

    LaunchedEffect(resetToken, enabled) {
        distance[0] = 0f
        if (visible) set(false)
    }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Content moves up when the finger moves up (consumed.y < 0), so the scrolled distance grows.
                distance[0] = (distance[0] - consumed.y).coerceAtLeast(0f)
                set(isEnabled.value && distance[0] > thresholdPx.value)
                return Offset.Zero
            }
        }
    }

    val slide by animateFloatAsState(
        if (visible) 0f else -1f, tween(320, easing = M3Motion.EmphasizedDecelerate), label = "slide",
    )
    val fade by animateFloatAsState(if (visible) 1f else 0f, tween(220), label = "fade")

    Box(modifier.fillMaxSize().nestedScroll(connection)) {
        content()
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .graphicsLayer {
                    translationY = slide * size.height
                    alpha = fade
                }
                .background(color),
        )
    }
}
