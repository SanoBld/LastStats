package com.sanobld.laststats.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.TiltSensor
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.CardTier
import com.sanobld.laststats.data.model.tierGradient
import com.sanobld.laststats.data.model.tierLabel
import com.sanobld.laststats.data.model.tierOnColor
import com.sanobld.laststats.ui.theme.LocalBlurEnabled
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.M3Motion
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

private const val MIN_ZOOM = 1f
private const val MAX_ZOOM = 1.25f
/** Zoom allowed once the card fills the screen. */
private const val FULL_ZOOM = 4f
private const val RAD_TO_DEG = (180.0 / PI).toFloat()

/** Raw input (targets) and smoothed values (what is drawn) of one card. */
@Stable
private class TiltState {
    var targetRx by mutableFloatStateOf(0f)
    var targetRy by mutableFloatStateOf(0f)
    var targetZoom by mutableFloatStateOf(1f)
    var rx by mutableFloatStateOf(0f)
    var ry by mutableFloatStateOf(0f)
    var zoom by mutableFloatStateOf(1f)
    var dragging = false
    /** Where the zoomed picture was dragged, full screen only. */
    var panX by mutableFloatStateOf(0f)
    var panY by mutableFloatStateOf(0f)

    fun keepPanInside(w: Float, h: Float, pictureW: Float, pictureH: Float) {
        val x = (pictureW * targetZoom - w).coerceAtLeast(0f) / 2f
        val y = (pictureH * targetZoom - h).coerceAtLeast(0f) / 2f
        panX = panX.coerceIn(-x, x)
        panY = panY.coerceIn(-y, y)
    }

    // The sensor tilt is relative to a baseline: holding the phone normally does not lean the card
    var lastAx = 0f
    var lastAy = 0f
    var baseAx = 0f
    var baseAy = 0f
    var calibrated = false

    fun recalibrate() {
        baseAx = lastAx
        baseAy = lastAy
        targetRx = 0f
        targetRy = 0f
    }

    fun tiltFromLocal(x: Float, y: Float, w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        targetRy = ((x / w) - 0.5f) * 2f
        targetRx = -((y / h) - 0.5f) * 2f
    }

    fun resetTilt() {
        dragging = false
        targetRx = 0f
        targetRy = 0f
    }
}

/**
 * 3D flip card, Pokémon-card style, used in the full screen artwork viewer.
 * Drag, tilt the phone or hover with a mouse and the card leans in 3D. Two fingers zoom a little.
 * A soft glass highlight follows the tilt. Tap to flip and read the back.
 * [tier] draws the achievement border (bronze to iridescent) around the card.
 */
@Composable
fun Tilt3DCard(
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    radius: Dp = 28.dp,
    tier: CardTier = CardTier.None,
    showTierChip: Boolean = true,
    /** 0 = a card, 1 = the picture fills the screen: flat corners, a lighter lean and a deeper parallax. */
    full: Float = 0f,
    /** When set the card is in full screen: a tap calls this instead of turning it, and pinching zooms in. */
    onFullTap: (() -> Unit)? = null,
    /** Turns the card back to the picture. */
    showPicture: Boolean = false,
    /** Width / height of the picture, 0 while unknown. In full screen it is laid out whole, to zoom out to all of it. */
    ratio: Float = 0f,
    /** Told which side faces the person, true for the picture. */
    onSide: ((Boolean) -> Unit)? = null,
) {
    val container = AppContainer.instance
    val livingPref by container.settings.collectAsState(Prefs.livingArtwork)
    val enabled = livingPref && !com.sanobld.laststats.core.rememberLiteMode()
    val achievementsOn by container.settings.collectAsState(Prefs.achievementsEnabled)
    val eco by container.state.ecoModeActive.collectFlowAsState()
    val reduced = LocalReducedMotion.current
    val blurOn = LocalBlurEnabled.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val effTier = if (achievementsOn) tier else CardTier.None
    val currentEnabled by rememberUpdatedState(enabled)

    val st = remember { TiltState() }
    val flip = remember { Animatable(0f) }
    val intro = remember { Animatable(if (reduced) 1f else 0f) }
    val widthPx by rememberUpdatedState(with(density) { width.toPx() })
    val heightPx by rememberUpdatedState(with(density) { height.toPx() })
    val fullTap by rememberUpdatedState(onFullTap)
    val inFull = onFullTap != null
    // The picture covers the card at its own shape: what goes past the edges is there when zooming out
    var pictureW = width
    var pictureH = height
    if (ratio > 0f && (inFull || full > 0f)) {
        if (ratio > width / height) pictureW = height * ratio else pictureH = width / ratio
    }
    val pictureWPx by rememberUpdatedState(with(density) { pictureW.toPx() })
    val pictureHPx by rememberUpdatedState(with(density) { pictureH.toPx() })
    // All of it on screen, the parallax enlargement included
    val wholeZoom by rememberUpdatedState((min(width / pictureW, height / pictureH) / 1.17f).coerceAtMost(1f))

    LaunchedEffect(showPicture) {
        if (showPicture && flip.value > 0f) flip.animateTo(0f, tween(420, easing = M3Motion.Emphasized))
    }
    // Back to a card: the zoom is forgotten
    LaunchedEffect(inFull) {
        // It goes in flat, straight ahead
        st.targetRx = 0f
        st.targetRy = 0f
        if (!inFull) {
            // The zoom and the move go back together, on the way out
            st.targetZoom = 1f
            val x = st.panX
            val y = st.panY
            if (x != 0f || y != 0f) {
                animate(1f, 0f, animationSpec = tween(380, easing = M3Motion.Emphasized)) { k, _ ->
                    st.panX = x * k
                    st.panY = y * k
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!reduced) intro.animateTo(1f, tween(650, easing = M3Motion.SpatialDefault))
    }

    // Smoothing: one loop that sleeps while the card is still and wakes when a target moves.
    // (Before, every sensor reading restarted the loop, which skipped frames and looked jerky.)
    LaunchedEffect(Unit) {
        while (true) {
            snapshotFlow {
                abs(st.targetRx - st.rx) + abs(st.targetRy - st.ry) + abs(st.targetZoom - st.zoom) > 0.0008f
            }.first { it }
            var last = 0L
            while (true) {
                var settled = false
                withFrameNanos { now ->
                    if (last != 0L) {
                        val dt = ((now - last) / 1_000_000f).coerceIn(1f, 48f)
                        // Faster when the finger drives the card, softer for the sensor
                        val base = if (st.dragging) 0.70f else 0.86f
                        val t = 1f - base.pow(dt / 16f)
                        val tz = 1f - 0.80f.pow(dt / 16f)
                        st.rx += (st.targetRx - st.rx) * t
                        st.ry += (st.targetRy - st.ry) * t
                        st.zoom += (st.targetZoom - st.zoom) * tz
                    }
                    last = now
                    settled = abs(st.targetRx - st.rx) < 0.0005f &&
                        abs(st.targetRy - st.ry) < 0.0005f &&
                        abs(st.targetZoom - st.zoom) < 0.0005f
                }
                if (settled) break
            }
        }
    }

    // Phone tilt. Off (and the sensor asleep) with battery saver, light mode or reduced animations, and on a
    // computer (the mouse hover drives the tilt there)
    DisposableEffect(eco, reduced, enabled) {
        var stop: () -> Unit = {}
        if (!eco && !reduced && enabled && PlatformCaps.name != "desktop") {
            stop = TiltSensor.start { rawX, rawY ->
                if (!st.calibrated) {
                    st.lastAx = rawX
                    st.lastAy = rawY
                    st.baseAx = rawX
                    st.baseAy = rawY
                    st.calibrated = true
                }
                // Low-pass filter: the raw accelerometer shakes with every small hand move
                st.lastAx += (rawX - st.lastAx) * 0.18f
                st.lastAy += (rawY - st.lastAy) * 0.18f
                val x = st.lastAx
                val y = st.lastAy
                // The rest position follows slowly, so a new way of holding the phone becomes "flat"
                st.baseAx += (x - st.baseAx) * 0.004f
                st.baseAy += (y - st.baseAy) * 0.004f
                if (!st.dragging && currentEnabled) {
                    fun dz(v: Float) = if (abs(v) < 0.04f) 0f else v - 0.04f * kotlin.math.sign(v)
                    st.targetRx = dz(((y - st.baseAy) / 3.6f).coerceIn(-1f, 1f))
                    st.targetRy = dz(((st.baseAx - x) / 3.6f).coerceIn(-1f, 1f))
                }
            }
        }
        onDispose { stop() }
    }

    val introK = M3Motion.SpatialDefault.transform(intro.value.coerceIn(0f, 1f))
    val introBlur = if (blurOn && !reduced) 10f * (1f - intro.value) else 0f
    val shape = RoundedCornerShape(radius)
    val showTier = effTier != CardTier.None
    val innerShape = if (showTier) RoundedCornerShape(max(4f, radius.value - 5f).dp) else shape
    val tierColors = tierGradient(effTier)
    val showFront = flip.value <= 0.5f
    val side by rememberUpdatedState(onSide)
    LaunchedEffect(showFront) { side?.invoke(showFront) }
    // The shine of the card fades as we go in, instead of vanishing at once
    val shine = (1f - full * 2.5f).coerceIn(0f, 1f)
    val d = density.density

    // Zoomed out to the whole picture, it holds still: the lean and the parallax fade away on the way there
    fun motion(): Float {
        if (!inFull || wholeZoom >= 1f) return 1f
        val k = ((st.zoom - wholeZoom) / (1f - wholeZoom)).coerceIn(0f, 1f)
        return if (k < 0.02f) 0f else k
    }

    Box(
        modifier
            .size(width, height)
            .graphicsLayer {
                alpha = (intro.value * 2f).coerceIn(0f, 1f)
                translationY = 48f * d * (1f - introK)
                val sc = 0.86f + 0.14f * introK
                scaleX = sc
                scaleY = sc
            }
            .then(if (introBlur > 0.3f) Modifier.blur(introBlur.dp) else Modifier)
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                awaitPointerEventScope {
                    var zoomStart = 1f
                    var startDist = 0f
                    var downPos: Offset? = null
                    var downTime = 0L
                    var moved = false
                    var startRx = 0f
                    var startRy = 0f
                    while (true) {
                        val ev = awaitPointerEvent()
                        val pressed = ev.changes.filter { it.pressed }
                        val first = ev.changes.firstOrNull()
                        when {
                            fullTap != null && ev.type == PointerEventType.Scroll -> {
                                // Mouse wheel
                                val turn = first?.scrollDelta?.y ?: 0f
                                st.targetZoom = (st.targetZoom * (1f - turn * 0.1f)).coerceIn(wholeZoom, FULL_ZOOM)
                                st.keepPanInside(widthPx, heightPx, pictureWPx, pictureHPx)
                                first?.consume()
                            }
                            pressed.size >= 2 && (currentEnabled || fullTap != null) -> {
                                // Two fingers: pinch zoom
                                st.dragging = true
                                moved = true
                                val dist = (pressed[0].position - pressed[1].position).getDistance()
                                if (startDist == 0f) {
                                    startDist = dist
                                    zoomStart = st.targetZoom
                                } else {
                                    st.targetZoom = (zoomStart * dist / startDist).coerceIn(
                                        if (fullTap != null) wholeZoom else MIN_ZOOM, if (fullTap != null) FULL_ZOOM else MAX_ZOOM,
                                    )
                                    st.keepPanInside(widthPx, heightPx, pictureWPx, pictureHPx)
                                }
                            }
                            pressed.size == 1 -> {
                                val p = pressed[0].position
                                val start = downPos
                                if (start == null) {
                                    // Finger down: the card keeps its lean and follows the finger from there
                                    downPos = p
                                    downTime = pressed[0].uptimeMillis
                                    moved = false
                                    startRx = st.targetRx
                                    startRy = st.targetRy
                                } else {
                                    val dx = p.x - start.x
                                    val dy = p.y - start.y
                                    if (!moved && (dx * dx + dy * dy) > slop * slop) moved = true
                                    if (moved && fullTap != null && st.targetZoom > 1.01f) {
                                        // Zoomed in: the finger moves around the picture
                                        val change = pressed[0].position - pressed[0].previousPosition
                                        st.panX += change.x
                                        st.panY += change.y
                                        st.keepPanInside(widthPx, heightPx, pictureWPx, pictureHPx)
                                    } else if (moved && currentEnabled) {
                                        st.dragging = true
                                        st.targetRy = (startRy + dx / widthPx * 2.2f).coerceIn(-1f, 1f)
                                        st.targetRx = (startRx - dy / heightPx * 2.2f).coerceIn(-1f, 1f)
                                    }
                                }
                                startDist = 0f
                            }
                            else -> {
                                startDist = 0f
                                if (downPos != null) {
                                    // Finger up: a short tap flips the card, a drag springs back
                                    val quick = (first?.uptimeMillis ?: downTime) - downTime < 400
                                    val tap = fullTap
                                    if (!moved && quick && tap != null) {
                                        tap()
                                    } else if (!moved && quick) {
                                        val target = if (flip.value < 0.5f) 1f else 0f
                                        scope.launch { flip.animateTo(target, tween(520, easing = M3Motion.Emphasized)) }
                                    }
                                    downPos = null
                                    st.resetTilt()
                                } else if (currentEnabled && (ev.type == PointerEventType.Move || ev.type == PointerEventType.Enter)) {
                                    // Mouse hover without a button
                                    val p = first?.position
                                    if (p != null) st.tiltFromLocal(p.x, p.y, widthPx, heightPx)
                                } else if (ev.type == PointerEventType.Exit) {
                                    st.resetTilt()
                                }
                            }
                        }
                    }
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    cameraDistance = 625f * d
                    val zoom = if (enabled || inFull) st.zoom else 1f
                    scaleX = zoom
                    scaleY = zoom
                    translationX = st.panX
                    translationY = st.panY
                    // Full screen barely leans, so its edges stay off the screen
                    val lean = (0.62f + (0.07f - 0.62f) * full) * motion()
                    rotationX = if (enabled) st.rx * lean * RAD_TO_DEG else 0f
                    rotationY = flip.value * 180f + (if (enabled) st.ry * lean * RAD_TO_DEG else 0f)
                },
        ) {
            // Depth: a soft drawn shadow that slides opposite to the tilt. The elevation shadow used
            // before broke inside this 3D-turned layer: it showed as a flat light band under the card.
            val glowColor = if (showTier && tierColors != null && tierColors.size > 1) tierColors[1] else null
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        if (full >= 1f) return@drawBehind
                        val r = radius.toPx()
                        val ox = -st.ry * 10f * d
                        val oy = (10f + st.rx * 8f) * d
                        val steps = 10
                        for (i in steps downTo 1) {
                            val grow = i * 1.6f * d
                            val a = 0.022f
                            drawRoundRect(
                                color = (glowColor ?: Color.Black).copy(alpha = if (glowColor != null) a * 1.4f else a),
                                topLeft = Offset(ox - grow, oy - grow),
                                size = androidx.compose.ui.geometry.Size(size.width + grow * 2f, size.height + grow * 2f),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r + grow),
                            )
                        }
                    },
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (full < 1f) Modifier.clip(shape) else Modifier)
                    .drawBehind {
                        if (tierColors != null && full < 1f) {
                            // The shine of the border moves with the tilt
                            val w = size.width
                            val h = size.height
                            val sx = ((-1f - st.ry * 0.7f) + 1f) / 2f * w
                            val sy = ((-1f - st.rx * 0.7f) + 1f) / 2f * h
                            val ex = ((1f - st.ry * 0.7f) + 1f) / 2f * w
                            val ey = ((1f - st.rx * 0.7f) + 1f) / 2f * h
                            val stops = if (tierColors.size == 5) {
                                listOf(0f, 0.3f, 0.5f, 0.7f, 1f)
                            } else {
                                tierColors.indices.map { it.toFloat() / (tierColors.size - 1).coerceAtLeast(1) }
                            }
                            val pairs = Array(tierColors.size) { stops[it] to tierColors[it] }
                            drawRect(
                                Brush.linearGradient(
                                    *pairs,
                                    start = Offset(sx, sy),
                                    end = Offset(ex, ey),
                                ),
                            )
                        }
                    }
                    // A thicker rim so the tier border reads as a real edge
                    .padding(if (showTier) 5.dp * (1f - full) else 0.dp)
                    .then(if (full < 1f) Modifier.clip(innerShape) else Modifier),
            ) {
                if (showFront) {
                    if (enabled) {
                        // Very light parallax: the artwork moves a few dp opposite to the tilt
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                // Deeper in full screen: the picture moves against the title above it
                                val depth = (7f + 17f * full) * motion()
                                translationX = -st.ry * depth * d
                                translationY = -st.rx * depth * d
                                // Going in: the picture pushes forward in the middle of the way, then settles
                                val push = 1.05f + 0.1f * full + 0.14f * kotlin.math.sin(PI.toFloat() * full.coerceIn(0f, 1f))
                                scaleX = push
                                scaleY = push
                            },
                        ) { Box(Modifier.align(Alignment.Center).requiredSize(pictureW, pictureH)) { front() } }
                    } else {
                        Box(Modifier.fillMaxSize()) { Box(Modifier.align(Alignment.Center).requiredSize(pictureW, pictureH)) { front() } }
                    }
                } else {
                    // The back is turned by 180°, so turn it again to read it
                    Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) { back() }
                }
                if (enabled && showFront && shine > 0f) {
                    // Soft glass highlight: it moves opposite to the tilt, like light on glass
                    Box(
                        Modifier.fillMaxSize().graphicsLayer { alpha = shine }.drawBehind {
                            val ax = (-st.ry).coerceIn(-1f, 1f)
                            val ay = (-st.rx * 0.8f - 0.25f).coerceIn(-1f, 1f)
                            val strength = sqrt(st.rx * st.rx + st.ry * st.ry).coerceIn(0f, 1f)
                            val cw = size.width * 1.3f
                            val ch = size.height * 0.6f
                            val center = Offset(
                                size.width / 2f + (size.width - cw) / 2f * ax,
                                size.height / 2f + (size.height - ch) / 2f * ay,
                            )
                            val r = min(cw, ch) / 2f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.22f + strength * 0.16f),
                                        Color.White.copy(alpha = 0f),
                                    ),
                                    center = center,
                                    radius = r,
                                ),
                                radius = r,
                                center = center,
                            )
                        },
                    )
                }
                if (enabled && showFront && shine > 0f) {
                    // Holographic foil: a thin rainbow band that slides across as the card leans
                    Box(
                        Modifier.fillMaxSize().graphicsLayer { alpha = shine }.drawBehind {
                            val strength = sqrt(st.rx * st.rx + st.ry * st.ry).coerceIn(0f, 1f)
                            if (strength < 0.02f) return@drawBehind
                            val shift = (st.ry - st.rx) * 0.6f
                            val cx = size.width * (0.5f + shift)
                            val cy = size.height * (0.5f - shift)
                            val a = 0.10f + 0.16f * strength
                            drawRect(
                                Brush.linearGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color(0xFFFF8AD8).copy(alpha = a),
                                        Color(0xFF8AE3FF).copy(alpha = a),
                                        Color(0xFFFFF59D).copy(alpha = a),
                                        Color.Transparent,
                                    ),
                                    start = Offset(cx - size.width * 0.45f, cy - size.height * 0.45f),
                                    end = Offset(cx + size.width * 0.45f, cy + size.height * 0.45f),
                                ),
                                blendMode = androidx.compose.ui.graphics.BlendMode.Screen,
                            )
                        },
                    )
                }
                if (showFront && shine > 0f) {
                    // Hairline inner edge, like an outlined card
                    Box(Modifier.fillMaxSize().border(1.dp, Color.White.copy(alpha = 0.16f * shine), innerShape))
                }
                if (showFront && showTier && showTierChip && shine > 0f) {
                    Row(
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .shadow(4.dp, CircleShape, clip = false)
                            .background(tierColors?.getOrNull(1) ?: Color.Gray, CircleShape)
                            .padding(start = 8.dp, top = 5.dp, end = 12.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = tierOnColor(effTier),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            tierLabel(effTier),
                            color = tierOnColor(effTier),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
