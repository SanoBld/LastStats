package com.sanobld.laststats.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import com.sanobld.laststats.ui.theme.toShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.ui.theme.CookieShape
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.ui.theme.M3Motion
import com.sanobld.laststats.ui.theme.M3Switcher
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.core.rememberHaptics

/** Round cookie button (56 dp), for example the heart. Off is a circle, on is a vivid cookie. */
@Composable
fun M3CircleButton(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    busy: Boolean = false,
    active: Boolean = false,
    tooltip: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val reduced = LocalReducedMotion.current
    val buzz = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val isDown = down && !reduced
    val enabled = onTap != null && !busy
    // Official M3 shapes: a circle at rest, a cookie when on (no more hand-made morph, which looked cut)
    val circle = remember { com.sanobld.laststats.ui.theme.MaterialShapes.Circle.toShape() }
    val cookie = remember { com.sanobld.laststats.ui.theme.MaterialShapes.Cookie9.toShape() }
    val turn by animateFloatAsState(if (active) 1f else 0f, M3Motion.spatialFast(), label = "turn")
    val scale by animateFloatAsState(if (isDown) 0.96f else 1f, M3Motion.spatialFast(), label = "scale")
    val bg by animateColorAsState(
        if (active) scheme.primary else scheme.primaryContainer, M3Motion.effectsFast(), label = "bg",
    )
    val fg = if (active) scheme.onPrimary else scheme.primary
    val shape = if (active) cookie else circle
    // In an M3PressRow the slot can widen (pressed: the button stretches into a pill, as Material 3 Expressive
    // icon buttons in a group) or narrow (a neighbour is pressed): the circle follows the slot, the cookie
    // stays a square in its middle so it never looks squashed.
    val stadium = RoundedCornerShape(percent = 50)
    Box(
        modifier
            .width(56.dp)
            .height(56.dp)
            .alpha(if (onTap == null) 0.6f else 1f)
            .semantics {
                role = Role.Button
                if (tooltip != null) contentDescription = tooltip
            }
            .m3Clickable(
                onClick = { buzz(M3Haptic.Light); onTap?.invoke() },
                onLongClick = onLongPress?.let { l -> { buzz(M3Haptic.Medium); l() } },
                shape = stadium,
                enabled = enabled || onLongPress != null,
                bounce = false,
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .then(if (active) Modifier.fillMaxHeight().aspectRatio(1f) else Modifier.fillMaxSize())
                .graphicsLayer { rotationZ = 45f * turn }
                .background(bg, if (active) shape else stadium),
        )
        M3Switcher(if (busy) null else icon, durationMs = 250) { ic ->
            if (ic == null) {
                M3Spinner(Modifier.size(20.dp), color = fg)
            } else {
                Icon(ic, null, tint = fg, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/**
 * Wide pill button (56 dp high), for example play / pause.
 * [progress] (0..1) fills the pill from the left, like a progress bar.
 */
@Composable
fun M3PillButton(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    busy: Boolean = false,
    progress: Float = 0f,
    active: Boolean = false,
    tooltip: String? = null,
    label: String? = null,
    /** Scale of the icon, read while drawing: a play icon that booms with the music (see BeatPulse). */
    iconScale: (() -> Float)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val reduced = LocalReducedMotion.current
    val buzz = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val isDown = down && !reduced
    val enabled = onTap != null && !busy
    val rest = M3Corners.all(if (active) 16.dp else 28.dp)
    val pressed = M3Corners.all(if (active) 10.dp else 18.dp)
    val shape = animateM3Shape(if (isDown) pressed else rest)
    val scale = 1f // the button grows in its row instead of shrinking (M3PressRow)
    // Tonal at rest, the accent colour once it plays (Material You toggle: on = accent)
    val bg by animateColorAsState(
        if (active) scheme.primary else scheme.secondaryContainer, M3Motion.effectsFast(), label = "bg",
    )
    val fg = if (active) scheme.onPrimary else scheme.onSecondaryContainer
    // The player reports its position a few times a second: a linear glide as long as one report
    // makes the fill move smoothly; a jump back (restart) snaps with a spring
    val target = progress.coerceIn(0f, 1f)
    var lastTarget by remember { mutableStateOf(target) }
    val forward = target >= lastTarget
    androidx.compose.runtime.SideEffect { lastTarget = target }
    val fill by animateFloatAsState(
        target,
        if (forward) androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.LinearEasing) else M3Motion.effectsFast(),
        label = "fill",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .then(modifier)
            .widthIn(min = 132.dp)
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (onTap == null) 0.6f else 1f)
            .semantics {
                role = Role.Button
                if (tooltip != null) contentDescription = tooltip
            }
            .m3Clickable(
                onClick = { buzz(M3Haptic.Light); onTap?.invoke() },
                shape = shape,
                enabled = enabled,
                bounce = false,
            )
            .background(bg, shape)
            .clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        // Loading: a soft light sweeps across the pill again and again
        androidx.compose.animation.AnimatedVisibility(
            visible = busy && !reduced,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier.matchParentSize(),
        ) {
            val sweep = androidx.compose.animation.core.rememberInfiniteTransition(label = "sweep")
            val x by sweep.animateFloat(
                -0.4f, 1.4f,
                androidx.compose.animation.core.infiniteRepeatable<Float>(
                    androidx.compose.animation.core.tween<Float>(1300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                ),
                label = "x",
            )
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val c = size.width * x
                val half = size.width * 0.35f
                drawRect(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        0f to Color.Transparent, 0.5f to fg.copy(alpha = 0.22f), 1f to Color.Transparent,
                        startX = c - half, endX = c + half,
                    ),
                )
            }
        }
        // Progress fills the whole pill from the left (as before), clipped by the pill's shape
        if (fill > 0f) {
            // Progress fills the whole pill from the left, clipped by the pill's shape
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(fill)
                    .background(fg.copy(alpha = 0.2f)),
            )
        }
        Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            M3Switcher(if (busy) null else icon, durationMs = 250) { ic ->
                if (ic == null) {
                    // Expressive loading shape (morphs between Material shapes)
                    M3LoadingIndicator(size = 30.dp, color = fg)
                } else {
                    Icon(
                        ic, null, tint = fg,
                        modifier = Modifier.size(28.dp).then(
                            if (iconScale != null && !reduced) {
                                Modifier.graphicsLayer {
                                    val k = iconScale()
                                    scaleX = k
                                    scaleY = k
                                }
                            } else Modifier,
                        ),
                    )
                }
            }
            if (label != null) {
                androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
                androidx.compose.material3.Text(label, color = fg, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

/**
 * Round button and wide pill on one row. Any of the two can be null.
 * The pressed one takes more room, its neighbour gives way (Material 3 Expressive button group, as Metrolist's play button).
 */
@Composable
fun M3ActionRow(
    modifier: Modifier = Modifier,
    circle: (@Composable () -> Unit)? = null,
    pill: (@Composable () -> Unit)? = null,
) {
    if (circle == null && pill == null) return
    // As wide as the two buttons want (the pill is no longer stretched over the whole width): still wider than
    // the round button, and the pressed one grows further while the other gives way
    // Centred, like Metrolist's play / shuffle pair
    M3PressRow(modifier.fillMaxWidth(), spacing = 8.dp, expandedRatio = 0.25f, minGrowth = 24.dp, fill = false) {
        if (circle != null) Box(Modifier.ownWidth(), propagateMinConstraints = true) { circle() }
        if (pill != null) Box(Modifier.ownWidth(), propagateMinConstraints = true) { pill() }
    }
}
