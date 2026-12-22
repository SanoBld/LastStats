package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Material 3 Expressive button group behaviour, as in Metrolist (ButtonGroup + Modifier.animateWidth):
 * the button under the finger widens and its neighbours give it room, then all spring back on release.
 *
 * Unlike the official ButtonGroup, the row watches the touches itself, so any child works (M3 buttons,
 * the app's pill and cookie buttons, cards) without passing interaction sources around.
 */

/** Width rules of one child of [M3PressRow]. */
private data class PressSlot(val weight: Float, val fixed: Boolean)

private class PressSlotModifier(val slot: PressSlot) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = slot
}

/** Scope of [M3PressRow]: children share the width by weight (1 by default) or keep their own width. */
interface M3PressRowScope {
    /** Share of the free width, like RowScope.weight. */
    fun Modifier.weight(weight: Float): Modifier = this.then(PressSlotModifier(PressSlot(weight, fixed = false)))

    /** Keeps the child's own width (for example a 56 dp round button). It still grows when pressed. */
    fun Modifier.ownWidth(): Modifier = this.then(PressSlotModifier(PressSlot(1f, fixed = true)))
}

private object PressRowScopeInstance : M3PressRowScope

/** True inside an [M3PressRow]: buttons there grow with their slot, so they skip their own "shrink when pressed". */
val LocalInPressRow = androidx.compose.runtime.staticCompositionLocalOf { false }

private class PressRowState(private val scope: CoroutineScope) {
    val anims = ArrayList<Animatable<Float, *>>()
    var lefts = IntArray(0)
    var rights = IntArray(0)

    fun ensure(n: Int) {
        while (anims.size < n) anims.add(Animatable(0f))
    }

    fun press(index: Int) {
        anims.forEachIndexed { i, a ->
            val target = if (i == index) 1f else 0f
            scope.launch { a.animateTo(target, PRESS_SPRING) }
        }
    }

    fun release() = press(-1)

    fun indexAt(x: Float): Int {
        for (i in lefts.indices) if (x >= lefts[i] && x < rights[i]) return i
        return -1
    }
}

// Metrolist uses the motion scheme's fast spatial spring: quick, with a small overshoot
private val PRESS_SPRING = spring<Float>(dampingRatio = 0.6f, stiffness = 800f)

/**
 * A row of buttons where the pressed one takes more room (Material 3 Expressive, as Metrolist's play / shuffle).
 * [expandedRatio] is how much wider the pressed child gets (0.15 = 15 %, the Material default), at least [minGrowth].
 */
@Composable
fun M3PressRow(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    expandedRatio: Float = 0.15f,
    minGrowth: Dp = 12.dp,
    /** False: the row is as wide as its children want (not the whole width), and the pressed child widens outwards. */
    fill: Boolean = true,
    /** The most a neighbour gives way, as a share of its width (Metrolist: a little, never squashed). */
    maxShrink: Float = 0.18f,
    content: @Composable M3PressRowScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state = remember { PressRowState(scope) }
    val reduced = LocalReducedMotion.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val slop = LocalViewConfiguration.current.touchSlop
    val watch = if (reduced) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val index = state.indexAt(down.position.x)
            if (index < 0) return@awaitEachGesture
            state.press(index)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    // A drag (scrolling the page, swiping a sheet) is not a press
                    val d = change.position - down.position
                    if (abs(d.x) > slop || abs(d.y) > slop) break
                    if (change.isConsumed && change.positionChanged()) break
                }
            } finally {
                state.release()
            }
        }
    }
    Layout(
        content = {
            androidx.compose.runtime.CompositionLocalProvider(LocalInPressRow provides true) { PressRowScopeInstance.content() }
        },
        modifier = modifier.then(watch),
    ) { measurables, constraints ->
        val n = measurables.size
        state.ensure(n)
        if (n == 0) return@Layout layout(0, 0) {}
        val gap = spacing.roundToPx()
        val total = if (fill && constraints.hasBoundedWidth) constraints.maxWidth
            else (measurables.sumOf { it.maxIntrinsicWidth(constraints.maxHeight) } + gap * (n - 1)).coerceAtMost(constraints.maxWidth)
        val slots = measurables.map { (it.parentData as? PressSlot) ?: PressSlot(1f, fixed = false) }
        // 1. Resting widths: own width for fixed children, the rest shared by weight
        val base = FloatArray(n)
        var fixedSum = 0f
        for (i in 0 until n) if (slots[i].fixed) {
            base[i] = measurables[i].maxIntrinsicWidth(constraints.maxHeight).toFloat()
            fixedSum += base[i]
        }
        val free = (total - gap * (n - 1) - fixedSum).coerceAtLeast(0f)
        val weightSum = slots.filter { !it.fixed }.sumOf { it.weight.toDouble() }.toFloat()
        for (i in 0 until n) if (!slots[i].fixed) {
            base[i] = if (weightSum > 0f) free * slots[i].weight / weightSum else 0f
        }
        // 2. The pressed child grows. Its neighbours give a little room (never more than [maxShrink] of their width,
        //    so they don't get squashed); in a row that hugs its content the rest of the growth goes outwards
        //    (there is room around), in a full row the pressed child only takes what its neighbours can give.
        val widths = base.copyOf()
        // A lone button in a row that hugs it widens outwards too (back button, page actions)
        if (n > 1 || !fill) {
            val min = minGrowth.toPx()
            for (p in 0 until n) {
                val t = state.anims[p].value
                if (t <= 0.001f && t >= -0.001f) continue
                val grow = maxOf(base[p] * expandedRatio, min) * t
                val othersSum = (0 until n).filter { it != p }.sumOf { base[it].toDouble() }.toFloat()
                val canGive = othersSum * maxShrink * kotlin.math.abs(t).coerceAtMost(1f)
                val take = if (fill) grow.coerceAtMost(canGive) else (grow * 0.5f).coerceAtMost(canGive)
                widths[p] += if (fill) take else grow
                if (othersSum > 0f) for (o in 0 until n) if (o != p) widths[o] -= take * base[o] / othersSum
            }
        }
        // 3. Whole pixels that add up exactly to the row
        val px = IntArray(n) { widths[it].roundToInt().coerceAtLeast(0) }
        if (!fill) {
            // Growing outwards, but never past the room the parent gives
            val over = px.sum() + gap * (n - 1) - constraints.maxWidth
            if (over > 0) {
                val last = (n - 1 downTo 0).firstOrNull { !slots[it].fixed } ?: (n - 1)
                px[last] = (px[last] - over).coerceAtLeast(0)
            }
        }
        val drift = if (fill) (total - gap * (n - 1)) - px.sum() else 0
        if (drift != 0 && fixedSum < total) {
            val last = (n - 1 downTo 0).firstOrNull { !slots[it].fixed } ?: (n - 1)
            px[last] = (px[last] + drift).coerceAtLeast(0)
        }
        val placeables = measurables.mapIndexed { i, m ->
            m.measure(Constraints(minWidth = px[i], maxWidth = px[i], minHeight = 0, maxHeight = constraints.maxHeight))
        }
        val height = (placeables.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)
        val width = (if (fill) total else px.sum() + gap * (n - 1)).coerceIn(constraints.minWidth, constraints.maxWidth)
        val lefts = IntArray(n)
        val rights = IntArray(n)
        var x = if (fill) 0 else ((width - (px.sum() + gap * (n - 1))) / 2).coerceAtLeast(0)
        for (i in 0 until n) {
            val left = if (rtl) width - x - px[i] else x
            lefts[i] = left
            rights[i] = left + px[i]
            x += px[i] + gap
        }
        state.lefts = lefts
        state.rights = rights
        layout(width, height) {
            placeables.forEachIndexed { i, p -> p.place(lefts[i], (height - p.height) / 2) }
        }
    }
}

/**
 * Shape of button [i] of [n] glued together (Material 3 Expressive connected button group): fully round on the
 * outside, small corners where two buttons meet.
 */
fun m3GroupShape(i: Int, n: Int, inner: Dp = 8.dp): androidx.compose.ui.graphics.Shape {
    val full = androidx.compose.foundation.shape.CornerSize(50)
    val small = androidx.compose.foundation.shape.CornerSize(inner)
    val start = if (i == 0) full else small
    val end = if (i == n - 1) full else small
    return androidx.compose.foundation.shape.RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
}
