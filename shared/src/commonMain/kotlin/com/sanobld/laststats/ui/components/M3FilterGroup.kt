package com.sanobld.laststats.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.M3Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The period filters of Metrolist's statistics page (PeriodButtons: a connected ButtonGroup whose pressed
 * button widens, then springs back), Copyright (C) 2026 Metrolist Project, GPL-3.0.
 *
 * Two flaws of the original are fixed here:
 * - in a scrolling row the press is only reported once the finger lifts, so a quick tap had no visible
 *   animation: the group watches the touches itself, and a quick tap always plays the whole movement;
 * - the pressed button pushed the row, which jumped when scrolled to its end: what it gains is exactly what
 *   its neighbours give, so the row keeps its width, and labels only lose empty space, never letters.
 */

/** A finger resting this long is a press; one that moves before is a scroll, and nothing widens. */
private const val PRESS_DELAY_MS = 50L

/** The press movement of each child of a [M3PressGroup]: 0 at rest, 1 fully widened. */
private class PressGroupState(private val scope: CoroutineScope) {
    private val values = ArrayList<Animatable<Float, AnimationVector1D>>()
    private val jobs = HashMap<Int, Job>()

    /** Where each child sits: from the left edge for touches, from the start edge for the scroll. */
    var lefts = IntArray(0)
    var widths = IntArray(0)
    var starts by mutableStateOf(IntArray(0))

    fun ensure(n: Int) {
        while (values.size < n) values.add(Animatable(0f))
    }

    fun value(i: Int): Float = values.getOrNull(i)?.value ?: 0f

    fun indexAt(x: Float): Int = lefts.indices.firstOrNull { x >= lefts[it] && x < lefts[it] + widths[it] } ?: -1

    fun press(i: Int) {
        jobs[i]?.cancel()
        jobs[i] = scope.launch { values[i].animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 800f)) }
    }

    /** Springs back; a tap too short to be seen opens fully first. */
    fun release(i: Int) {
        jobs[i]?.cancel()
        jobs[i] = scope.launch {
            val v = values[i]
            if (v.value < 0.9f) v.animateTo(1f, tween(110, easing = FastOutSlowInEasing))
            v.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 420f))
        }
    }
}

/** Follows the finger of [down]: true when it lifts in place, false when it leaves for a scroll. */
private suspend fun AwaitPointerEventScope.liftsInPlace(down: PointerInputChange): Boolean {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: return false
        if (!change.pressed) return true
        val d = change.position - down.position
        if (abs(d.x) > viewConfiguration.touchSlop || abs(d.y) > viewConfiguration.touchSlop) return false
        if (change.isConsumed && change.positionChanged()) return false
    }
}

/**
 * Children side by side, each as wide as it wants (widened evenly to reach [minWidth]). The pressed one grows
 * by what its direct neighbours give, at most [give] each. Children must bear losing [give] of their width.
 */
@Composable
private fun M3PressGroup(
    state: PressGroupState,
    spacing: Dp,
    give: Dp,
    modifier: Modifier = Modifier,
    minWidth: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val watch = if (LocalReducedMotion.current) Modifier else Modifier.pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val i = state.indexAt(down.position.x)
            if (i < 0) return@awaitEachGesture
            when (withTimeoutOrNull(PRESS_DELAY_MS) { liftsInPlace(down) }) {
                true -> state.release(i)
                false -> Unit
                null -> {
                    state.press(i)
                    try {
                        liftsInPlace(down)
                    } finally {
                        state.release(i)
                    }
                }
            }
        }
    }
    Layout(content, modifier.then(watch)) { measurables, constraints ->
        val n = measurables.size
        if (n == 0) return@Layout layout(0, 0) {}
        state.ensure(n)
        val gap = spacing.roundToPx()
        val base = IntArray(n) { measurables[it].maxIntrinsicWidth(constraints.maxHeight) }
        val missing = minWidth.roundToPx() - base.sum() - gap * (n - 1)
        if (missing > 0) for (i in 0 until n) base[i] += missing / n
        val px = base.copyOf()
        for (p in 0 until n) {
            val t = state.value(p)
            if (abs(t) < 0.001f) continue
            // About a fifth wider in all, half from each side
            val share = (base[p] * 0.11f).coerceIn(give.toPx() * 0.6f, give.toPx()) * t
            for (o in intArrayOf(p - 1, p + 1)) {
                if (o !in 0 until n) continue
                val moved = share.roundToInt()
                px[p] += moved
                px[o] -= moved
            }
        }
        val placeables = measurables.mapIndexed { i, m ->
            val w = px[i].coerceAtLeast(0)
            m.measure(Constraints(minWidth = w, maxWidth = w, maxHeight = constraints.maxHeight))
        }
        val width = base.sum() + gap * (n - 1)
        val height = placeables.maxOf { it.height }
        val starts = IntArray(n)
        var x = 0
        for (i in 0 until n) {
            starts[i] = x
            x += placeables[i].width + gap
        }
        val lefts = IntArray(n) { if (rtl) width - starts[it] - placeables[it].width else starts[it] }
        state.lefts = lefts
        state.widths = IntArray(n) { placeables[it].width }
        // Resting places only, so that the scroll does not follow every frame of the press
        val rest = IntArray(n + 1)
        for (i in 0 until n) rest[i + 1] = rest[i] + base[i] + gap
        if (!rest.contentEquals(state.starts)) state.starts = rest
        layout(width, height) {
            placeables.forEachIndexed { i, p -> p.place(lefts[i], (height - p.height) / 2) }
        }
    }
}

/** On a computer, the row also follows a mouse drag (touch screens scroll by themselves). */
fun Modifier.mouseDragScroll(state: ScrollState, rtl: Boolean = false): Modifier = pointerInput(state, rtl) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.type != PointerType.Mouse) return@awaitEachGesture
        var dragging = false
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (dragging) change.consume()
                break
            }
            if (!dragging && abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) dragging = true
            if (dragging) {
                val dx = change.positionChange().x
                state.dispatchRawDelta(if (rtl) dx else -dx)
                change.consume()
            }
        }
    }
}

/** A press group in a scrolling row that brings child [selected] to the middle. */
@Composable
private fun ScrollingPressGroup(
    selected: Int,
    spacing: Dp,
    give: Dp,
    modifier: Modifier,
    contentPadding: PaddingValues,
    minWidth: Dp = 0.dp,
    content: @Composable (press: (Int) -> Float) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state = remember { PressGroupState(scope) }
    val scroll = rememberScrollState()
    val reduced = LocalReducedMotion.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(selected, state.starts, scroll.viewportSize, scroll.maxValue) {
        val starts = state.starts
        if (selected < 0 || selected + 1 >= starts.size || scroll.viewportSize == 0 || scroll.maxValue == Int.MAX_VALUE) return@LaunchedEffect
        // The outer padding is the same before the first child for every one: the middle is close enough without it
        val target = ((starts[selected] + starts[selected + 1]) / 2 - scroll.viewportSize / 2).coerceIn(0, scroll.maxValue)
        if (settled && !reduced) scroll.animateScrollTo(target, spring(dampingRatio = 0.9f, stiffness = 300f)) else scroll.scrollTo(target)
        settled = true
    }
    Box(modifier.fillMaxWidth().mouseDragScroll(scroll, rtl).horizontalScroll(scroll).padding(contentPadding)) {
        M3PressGroup(state, spacing, give, Modifier.selectableGroup(), minWidth) { content(state::value) }
    }
}

/**
 * Single choice filters (a period, a year, a sort of list) as one connected group: round outside, small corners
 * between neighbours, the picked one a full pill. Under the finger a filter widens and its neighbours give way.
 * Scrolls when it does not fit, and keeps the picked filter in view.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> M3FilterGroup(
    options: List<T>,
    selected: T?,
    onSelected: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector?)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
) {
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    ScrollingPressGroup(
        selected = options.indexOfFirst { it == selected },
        spacing = ButtonGroupDefaults.ConnectedSpaceBetween,
        give = 12.dp,
        modifier = modifier,
        contentPadding = contentPadding,
    ) {
        options.forEachIndexed { i, option ->
            val on = option == selected
            val round = 20.dp
            val small = 8.dp
            val shape = animateM3Shape(
                M3Corners.horizontal(
                    start = if (on || i == 0) round else small,
                    end = if (on || i == options.lastIndex) round else small,
                ),
            )
            val bg by animateColorAsState(if (on) s.primary else s.secondaryContainer, M3Motion.effectsDefault(), label = "filterBg")
            val fg by animateColorAsState(if (on) s.onPrimary else s.onSecondaryContainer, M3Motion.effectsDefault(), label = "filterFg")
            Box(
                Modifier.height(40.dp).clip(shape).background(bg).selectable(
                    selected = on,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(),
                    role = Role.RadioButton,
                    onClick = {
                        if (!on) haptic(M3Haptic.Selection)
                        onSelected(option)
                    },
                ),
                contentAlignment = Alignment.Center,
            ) {
                // Unbounded: when a neighbour is pressed only the empty space of the sides shrinks
                Row(Modifier.wrapContentWidth(unbounded = true).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    icon?.invoke(option)?.let {
                        Icon(it, null, Modifier.size(18.dp), tint = fg)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(label(option), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = fg, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * The same press movement for tiles of any look (see the categories of the Charts page): [content] gets one
 * child per option, and reads (while drawing) how far tile i is pressed, 0 to 1. The tiles share [minWidth] when they need less, and scroll when they need more.
 */
@Composable
fun M3PressTiles(
    selected: Int,
    modifier: Modifier = Modifier,
    minWidth: Dp = 0.dp,
    spacing: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    content: @Composable (press: (Int) -> Float) -> Unit,
) = ScrollingPressGroup(selected, spacing, give = 8.dp, modifier, contentPadding, minWidth, content)
