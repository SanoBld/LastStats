package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.theme.ImageShape
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.M3Motion
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Makes everything inside it pulse softly. No pulse when motion is reduced. */
@Composable
fun SkeletonPulse(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val reduced = LocalReducedMotion.current
    if (reduced) {
        Box(modifier) { content() }
        return
    }
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(
        initialValue = 1f,
        targetValue = 0.5f,
        animationSpec = infiniteRepeatable(tween(1100, easing = M3Motion.EaseInOut), RepeatMode.Reverse),
        label = "alpha",
    )
    Box(modifier.graphicsLayer { alpha = a }) { content() }
}

/** One grey rounded box. [width] null fills the width. */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    width: Dp? = null,
    height: Dp = 14.dp,
    radius: Dp = 10.dp,
) {
    Box(
        modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .height(height)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), RoundedCornerShape(radius)),
    )
}

/** A big pulsing card with the loader on top. Good for a chart or a picture while it loads. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, height: Dp = 160.dp, radius: Dp = 16.dp) {
    Box(modifier, contentAlignment = Alignment.Center) {
        SkeletonPulse { SkeletonBox(height = height, radius = radius) }
        M3Loader(size = 44.dp, shrink = true)
    }
}

/** Which page the grey background imitates. */
enum class SkeletonLayout { List, Charts, Ranking, History, Search, Favorites, Detail }

private object Sk {
    @Composable
    fun bone(w: Dp? = null, h: Dp = 14.dp, r: Dp = 10.dp, modifier: Modifier = Modifier) {
        val s = MaterialTheme.colorScheme
        Box(
            modifier
                .then(if (w != null) Modifier.width(w) else Modifier.fillMaxWidth())
                .height(h)
                .background(s.onSurface.copy(alpha = 0.13f), RoundedCornerShape(r)),
        )
    }

    @Composable
    fun card(h: Dp?, color: Color? = null, r: Dp = 16.dp, modifier: Modifier = Modifier) {
        val s = MaterialTheme.colorScheme
        val shape = RoundedCornerShape(r)
        Box(
            modifier
                .fillMaxWidth()
                .then(if (h != null) Modifier.height(h) else Modifier)
                .background(color ?: s.surfaceContainerHighest.copy(alpha = 0.7f), shape)
                .border(1.dp, s.outlineVariant.copy(alpha = 0.3f), shape),
        )
    }

    @Composable
    fun title(w: Dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            bone(20.dp, 20.dp, 10.dp)
            Spacer(Modifier.width(8.dp))
            bone(w, 14.dp, 7.dp)
        }
    }

    @Composable
    fun chips(n: Int) {
        Row {
            for (i in 0 until n) {
                if (i > 0) Spacer(Modifier.width(8.dp))
                bone((64 + (i % 2) * 14).dp, 32.dp, 16.dp)
            }
        }
    }

    @Composable
    fun row(img: Dp = 48.dp, rank: Boolean = false, trailing: Boolean = false, round: Boolean = false) {
        Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (rank) {
                bone(22.dp, 14.dp, 7.dp)
                Spacer(Modifier.width(10.dp))
            }
            bone(img, img, if (round) img / 2 else 10.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                bone(150.dp, 13.dp, 6.dp)
                Spacer(Modifier.height(6.dp))
                bone(90.dp, 10.dp, 5.dp)
            }
            if (trailing) bone(36.dp, 12.dp, 6.dp)
        }
    }

    @Composable
    fun pair(h: Dp) {
        Row {
            Box(Modifier.weight(1f)) { card(h) }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) { card(h) }
        }
    }

    @Composable
    fun left(content: @Composable () -> Unit) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) { content() }
    }

    @Composable
    fun layout(kind: SkeletonLayout, s: ColorScheme, rows: Int) {
        val gap = Modifier.height(12.dp)
        when (kind) {
            SkeletonLayout.Charts -> Column {
                chips(4)
                Spacer(Modifier.height(16.dp))
                card(200.dp, color = s.primaryContainer.copy(alpha = 0.35f))
                Spacer(Modifier.height(10.dp))
                pair(90.dp)
                Spacer(Modifier.height(10.dp))
                pair(90.dp)
                Spacer(Modifier.height(20.dp))
                left { title(110.dp) }
                Spacer(gap)
                card(160.dp)
                Spacer(gap)
                card(160.dp, color = s.secondaryContainer.copy(alpha = 0.4f))
            }
            SkeletonLayout.Ranking -> Column {
                left { chips(3) }
                Spacer(Modifier.height(16.dp))
                for (i in 0 until rows + 2) row(img = 52.dp, rank = true, trailing = true)
            }
            SkeletonLayout.History -> Column {
                card(56.dp, color = s.secondaryContainer.copy(alpha = 0.4f))
                Spacer(Modifier.height(18.dp))
                left { bone(110.dp, 12.dp, 6.dp) }
                Spacer(gap)
                for (i in 0 until 4) row(img = 46.dp, trailing = true)
                Spacer(Modifier.height(8.dp))
                left { bone(90.dp, 12.dp, 6.dp) }
                Spacer(gap)
                for (i in 0 until rows) row(img = 46.dp, trailing = true)
            }
            SkeletonLayout.Search -> Column {
                card(56.dp, r = 28.dp)
                Spacer(Modifier.height(14.dp))
                left { chips(3) }
                Spacer(Modifier.height(20.dp))
                left { title(100.dp) }
                Spacer(gap)
                for (i in 0 until rows) row(img = 48.dp, round = i % 3 == 0)
            }
            SkeletonLayout.Favorites -> Column {
                card(52.dp, r = 26.dp)
                Spacer(Modifier.height(16.dp))
                for (r in 0 until 3) {
                    Row {
                        Box(Modifier.weight(1f).aspectRatio(1.25f)) { card(null, modifier = Modifier.fillMaxSize()) }
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.weight(1f).aspectRatio(1.25f)) { card(null, modifier = Modifier.fillMaxSize()) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
            SkeletonLayout.Detail -> Column {
                card(230.dp, color = s.primaryContainer.copy(alpha = 0.35f), r = 24.dp)
                Spacer(Modifier.height(16.dp))
                left { bone(200.dp, 20.dp, 8.dp) }
                Spacer(Modifier.height(8.dp))
                left { bone(120.dp, 12.dp, 6.dp) }
                Spacer(Modifier.height(18.dp))
                Row {
                    Box(Modifier.weight(1f)) { card(70.dp) }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) { card(70.dp) }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) { card(70.dp) }
                }
                Spacer(Modifier.height(20.dp))
                left { title(100.dp) }
                Spacer(gap)
                for (i in 0 until 4) row(img = 44.dp)
            }
            SkeletonLayout.List -> Column {
                for (i in 0 until rows) row(img = 48.dp)
            }
        }
    }
}

/**
 * Full page loading background: grey shapes laid out like the page that is loading,
 * with the loader in the middle. [header] is the old flag for [SkeletonLayout.Charts].
 */
@Composable
fun SkeletonList(
    modifier: Modifier = Modifier,
    rows: Int = 8,
    header: Boolean = false,
    layout: SkeletonLayout? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val kind = layout ?: if (header) SkeletonLayout.Charts else SkeletonLayout.List
    Box(modifier.fillMaxSize()) {
        SkeletonPulse(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 900.dp)
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
                ) {
                    Sk.layout(kind, scheme, rows)
                }
            }
        }
        // No spinner on top: the pulsing skeleton already says "loading" (two loaders at once looked broken).
    }
}

// ── Loading indicator: Material 3 Expressive (shapes that morph while they turn) ──

/**
 * The loader of the whole app: the Material 3 Expressive loading indicator.
 * [color] null draws the shape in a round container; a colour draws only the shape (for buttons).
 * [progress] drives it from outside (pull to refresh).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3LoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color? = null,
    progress: (() -> Float)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val description = tx("a11y_loading")
    val m = modifier.size(size).semantics { contentDescription = description }
    // Nothing: three dots lighting up in turn (dot-matrix), or a thin ring for a known progress
    if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) {
        if (progress == null) {
            NothingDots(m, color ?: scheme.onSurface)
        } else {
            androidx.compose.material3.CircularProgressIndicator(
                progress = progress, modifier = m.padding(size / 6), color = color ?: scheme.onSurface,
                strokeWidth = 2.dp, trackColor = (color ?: scheme.onSurface).copy(alpha = 0.15f),
            )
        }
        return
    }
    when {
        color == null && progress == null -> androidx.compose.material3.ContainedLoadingIndicator(
            modifier = m, containerColor = scheme.primaryContainer, indicatorColor = scheme.onPrimaryContainer,
        )
        color == null -> androidx.compose.material3.ContainedLoadingIndicator(
            progress = progress!!, modifier = m,
            containerColor = scheme.primaryContainer, indicatorColor = scheme.onPrimaryContainer,
        )
        progress == null -> androidx.compose.material3.LoadingIndicator(modifier = m, color = color)
        else -> androidx.compose.material3.LoadingIndicator(progress = progress, modifier = m, color = color)
    }
}

/** The loader of the Nothing style: three dots lighting up one after the other, like a dot-matrix display. */
@Composable
fun NothingDots(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    val still = LocalReducedMotion.current
    val t = rememberInfiniteTransition(label = "dots")
    val phase by t.animateFloat(
        0f, 3f, infiniteRepeatable(tween(1050, easing = LinearEasing)), label = "dotsPhase",
    )
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = if (maxWidth.value.isFinite()) maxWidth else 32.dp
        val dot = (w / 5).coerceIn(3.dp, 10.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(dot * 0.7f), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until 3) {
                val on = still || phase.toInt() == i
                Box(Modifier.size(dot).background(if (on) color else color.copy(alpha = 0.25f), CircleShape))
            }
        }
    }
}

/** Small loader that takes the size of the box around it (32 dp when there is none). */
@Composable
fun M3Spinner(modifier: Modifier = Modifier, color: Color? = null) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val tight = minWidth == maxWidth && minHeight == maxHeight
        val size = if (tight) min(maxWidth.value, maxHeight.value).dp else 32.dp
        M3LoadingIndicator(size = size, color = color)
    }
}

/** Soft box with a small loader. For pictures that are still loading. */
@Composable
fun M3ImagePlaceholder(modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val w = if (maxWidth.value.isFinite() && maxWidth.value < 10000f) maxWidth.value else 48f
        val h = if (maxHeight.value.isFinite() && maxHeight.value < 10000f) maxHeight.value else 48f
        val size = (min(w, h) * 0.5f).coerceIn(16f, 56f).dp
        M3LoadingIndicator(size = size)
    }
}

/**
 * One loader for the whole app: same shape, same size and the same fade and scale entrance on every page.
 * [shrink] true takes only the space of its content (inside a card or dialog).
 */
@Composable
fun M3Loader(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    label: (@Composable () -> Unit)? = null,
    color: Color? = null,
    shrink: Boolean = false,
) {
    val v = remember { Animatable(0f) }
    LaunchedEffect(Unit) { v.animateTo(1f, tween(260, easing = M3Motion.EmphasizedDecelerate)) }
    val inner: @Composable () -> Unit = {
        Column(
            Modifier.graphicsLayer {
                alpha = v.value.coerceIn(0f, 1f)
                val sc = 0.8f + 0.2f * v.value
                scaleX = sc
                scaleY = sc
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            M3LoadingIndicator(size = size, color = color)
            if (label != null) {
                Spacer(Modifier.height(16.dp))
                label()
            }
        }
    }
    if (shrink) {
        Box(modifier) { inner() }
    } else {
        Box(modifier, contentAlignment = Alignment.Center) { inner() }
    }
}

/**
 * The Material 3 Expressive wavy line, or a plain thin line in the Nothing style (no waves there).
 * [progress] null: indeterminate.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppWavyProgress(progress: (() -> Float)?, modifier: Modifier = Modifier, trackColor: Color? = null) {
    val scheme = MaterialTheme.colorScheme
    if (com.sanobld.laststats.ui.theme.LocalNothingUi.current) {
        // A thick bar with square ends, as the Nothing OS battery gauge
        val track = trackColor ?: scheme.onSurface.copy(alpha = 0.15f)
        val bar = modifier.height(10.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
        if (progress == null) {
            androidx.compose.material3.LinearProgressIndicator(
                modifier = bar, color = scheme.onSurface, trackColor = track,
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Butt, gapSize = 3.dp,
            )
        } else {
            androidx.compose.material3.LinearProgressIndicator(
                progress = progress, modifier = bar, color = scheme.onSurface, trackColor = track,
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Butt, gapSize = 3.dp, drawStopIndicator = {},
            )
        }
        return
    }
    when {
        progress == null -> androidx.compose.material3.LinearWavyProgressIndicator(modifier)
        trackColor != null -> androidx.compose.material3.LinearWavyProgressIndicator(progress = progress, modifier = modifier, trackColor = trackColor)
        else -> androidx.compose.material3.LinearWavyProgressIndicator(progress = progress, modifier = modifier)
    }
}

/** One progress bar for the whole app: rounded pill, 6 or 8 dp, value changes are animated. */
@Composable
fun M3LinearProgress(
    modifier: Modifier = Modifier,
    value: Float? = null,
    minHeight: Dp = 6.dp,
    color: Color? = null,
    backgroundColor: Color? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val h = if (minHeight >= 8.dp) 8.dp else 6.dp
    val fg = color ?: scheme.primary
    val bg = backgroundColor ?: scheme.primary.copy(alpha = 0.15f)
    if (value == null) {
        androidx.compose.material3.LinearProgressIndicator(
            modifier = modifier.fillMaxWidth().height(h).clip(CircleShape),
            color = fg,
            trackColor = bg,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    } else {
        val v by animateFloatAsState(
            value.coerceIn(0f, 1f), tween(400, easing = M3Motion.EmphasizedDecelerate), label = "progress",
        )
        androidx.compose.material3.LinearProgressIndicator(
            progress = { v },
            modifier = modifier.fillMaxWidth().height(h).clip(CircleShape),
            color = fg,
            trackColor = bg,
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

/** Pull to refresh: Material 3 PullToRefreshBox with the expressive loading indicator, as in Metrolist. */
@Composable
fun M3Refresh(
    onRefresh: suspend () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val state = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    // A tick when the pull passes the point where letting go refreshes (and back), like the system lists
    val armed by remember { androidx.compose.runtime.derivedStateOf { state.distanceFraction >= 1f } }
    androidx.compose.runtime.LaunchedEffect(armed) {
        if (armed && !refreshing) haptic(com.sanobld.laststats.core.M3Haptic.Selection)
    }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            if (!refreshing) {
                haptic(com.sanobld.laststats.core.M3Haptic.Medium)
                // Pulled: download fresh data instead of the cached answers
                com.sanobld.laststats.data.remote.LfmCache.refreshNow()
                refreshing = true
                scope.launch {
                    try {
                        onRefresh()
                    } finally {
                        refreshing = false
                    }
                }
            }
        },
        state = state,
        modifier = modifier,
        indicator = {
            RefreshIndicator(
                state = state,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding(),
            )
        },
    ) {
        content()
    }
}
