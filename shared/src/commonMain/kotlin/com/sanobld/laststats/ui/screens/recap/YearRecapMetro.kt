/*
 * The poster parts of the year story, copied from Metrolist's Wrapped (WrappedVisuals.kt and WrappedScreen.kt):
 * animated patterns behind a stage, tilted stickers, huge fitted headlines, count-up figures, pills, artwork that
 * pops from a circle into a Material shape and keeps turning, the spinning rank badge, the outlined data card.
 * Metrolist Project (C) 2026, GPL-3.0. Adapted for LastStats: the palette comes from [LocalYrPoster], the pictures
 * from the story's own image lookup, and shared pictures ([LocalYrInstant]) show every part in its final state.
 */
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sanobld.laststats.ui.screens.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.ui.screens.detail.FillImage
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** How far the slide being drawn is from the page on screen (0 when settled): patterns turn with the swipe. */
internal val LocalYrSpin = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * The page a slide is drawn on. Patterns run from edge to edge of their own page, measured on it: while the
 * pager slides sideways, the place on screen moves and is cut by the screen edges.
 */
internal class YrPage {
    var coords: LayoutCoordinates? = null
}

internal val LocalYrPage = staticCompositionLocalOf<YrPage?> { null }

/** The page is wider than tall (computer, tablet): rankings go beside the art instead of under it. */
internal val LocalYrWide = staticCompositionLocalOf { false }

/** Height of the stage of a slide (the square that holds the art over its pattern). */
internal val LocalYrStage = staticCompositionLocalOf { 360.dp }

/** Motion is on: not in a shared picture, not with reduced motion or lite mode. */
@Composable
internal fun yrMotion(): Boolean =
    !LocalYrInstant.current && !LocalReducedMotion.current && !com.sanobld.laststats.core.rememberLiteMode()

/** The poster palette of the slide, or one made from the colour scheme (slides over a picture). */
@Composable
internal fun yrPoster(): YrPalette {
    LocalYrPoster.current?.let { return it }
    val c = MaterialTheme.colorScheme
    return YrPalette(c.surface, c.onSurface, c.primary, c.tertiary, c.primary, c.onPrimary, c.onSurface, c.surface, c.onSurface)
}

internal enum class YrPattern(val periodMillis: Int) {
    RAYS(48_000),
    DIAL(6_000),
    GROOVES(5_000),
    RINGS(2_600),
    STRIPES(1_800),
    WAVES(3_200),
    CHEVRONS(2_400),
}

@Composable
private fun rememberPhase(cycleMillis: Int, running: Boolean): State<Float> =
    if (running && cycleMillis > 0) {
        rememberInfiniteTransition(label = "yrPhase").animateFloat(
            0f, 1f, infiniteRepeatable(tween(cycleMillis, easing = LinearEasing)), label = "yrPhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

/** Draws [pattern] centred on this element, bleeding [bleed] past each edge and [bottomBleed] below it. */
@Composable
internal fun Modifier.yrPattern(
    pattern: YrPattern,
    palette: YrPalette,
    motion: Boolean,
    spin: () -> Float,
    bleed: Dp = 24.dp,
    bottomBleed: Dp = 64.dp,
): Modifier {
    val phase = rememberPhase(pattern.periodMillis, motion)
    val page = LocalYrPage.current
    // How far the page goes past this element on the left and the right (in its own, maybe scaled, units):
    // the band of pattern always runs from one edge of the page to the other, whatever the slide's margins
    var sides by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    val ink = palette.pattern
    return onGloballyPositioned { c ->
        val w = c.size.width
        if (w > 0) {
            val on = page?.coords?.takeIf { it.isAttached }
            val b = on?.localBoundingBoxOf(c, clipBounds = false) ?: c.boundsInRoot()
            val scale = (b.width / w).takeIf { it > 0.01f } ?: 1f
            val rootW = (on ?: c.findRootCoordinates()).size.width
            val next = (b.left / scale).coerceAtLeast(0f) to ((rootW - b.right) / scale).coerceAtLeast(0f)
            if (next != sides) sides = next
        }
    }.drawBehind {
        val edge = bleed.toPx()
        val s = sides
        // 2 px more on each side so no hairline of ground shows at the screen edge
        val left = if (s != null) s.first + 2f else edge
        val right = if (s != null) s.second + 2f else edge
        val bottom = size.height + bottomBleed.toPx()
        val area = Rect(-left, -edge, size.width + right, bottom)
        // The pattern fades out at its top and bottom instead of ending in a hard cut.
        val fade = 40.dp.toPx() / area.height
        val tail = bottomBleed.toPx() / area.height
        drawContext.canvas.saveLayer(area, Paint())
        clipRect(area.left, area.top, area.right, area.bottom) {
            val swipe = if (motion) spin() else 0f
            drawYrPattern(pattern, palette.copy(ink = ink), phase.value, swipe, max(edge, max(left, right)), bottomBleed.toPx())
        }
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                fade to Color.Black,
                (1f - tail).coerceAtLeast(fade) to Color.Black,
                1f to if (tail > 0f) Color.Transparent else Color.Black,
                startY = area.top,
                endY = area.bottom,
            ),
            area.topLeft,
            area.size,
            blendMode = BlendMode.DstIn,
        )
        drawContext.canvas.restore()
    }
}

private fun DrawScope.drawYrPattern(pattern: YrPattern, palette: YrPalette, phase: Float, swipe: Float, edge: Float, bottomEdge: Float) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val reach = hypot(size.width / 2f + edge, size.height / 2f + max(edge, bottomEdge))
    val side = min(size.width, size.height)
    val ink = palette.ink
    when (pattern) {
        YrPattern.RAYS -> {
            val count = 16
            val sweep = 360f / count
            rotate(phase * 360f + swipe * 90f, center) {
                repeat(count / 2) {
                    drawArc(ink, it * sweep * 2f, sweep, true, center - Offset(reach, reach), Size(reach * 2, reach * 2))
                }
            }
        }
        YrPattern.DIAL -> {
            val radius = side * 0.47f
            val hand = phase * 360f + swipe * 120f
            repeat(60) {
                val angle = it * 6f
                val distance = abs(((angle - hand) % 360f + 540f) % 360f - 180f)
                val wave = (1f - distance / 180f).pow(10)
                val length = 10.dp.toPx() + (if (it % 5 == 0) 10.dp.toPx() else 0f) + wave * 34.dp.toPx()
                val radians = (angle - 90f) * PI.toFloat() / 180f
                val direction = Offset(cos(radians), sin(radians))
                drawLine(ink, center + direction * radius, center + direction * (radius - length), if (it % 5 == 0) 6.dp.toPx() else 3.dp.toPx(), StrokeCap.Round)
            }
        }
        YrPattern.GROOVES -> {
            val radius = side * 0.49f
            drawCircle(ink, radius, center)
            val groove = palette.background.copy(alpha = 0.22f)
            var r = side * 0.25f
            while (r < radius - 3.dp.toPx()) {
                drawCircle(groove, r, center, style = Stroke(1.dp.toPx()))
                r += 5.dp.toPx()
            }
            rotate(phase * 360f + swipe * 180f, center) {
                val sheen = palette.background.copy(alpha = 0.16f)
                val box = Size(radius * 2, radius * 2)
                drawArc(sheen, -20f, 40f, true, center - Offset(radius, radius), box)
                drawArc(sheen, 160f, 40f, true, center - Offset(radius, radius), box)
            }
        }
        YrPattern.RINGS -> {
            val width = 16.dp.toPx()
            val period = width * 2f
            // Rings are born at the centre, under the artwork, so none appears out of nowhere.
            var r = ((phase + swipe) % 1f + 1f) % 1f * period
            while (r < reach + width) {
                drawCircle(ink, r, center, style = Stroke(width))
                r += period
            }
        }
        YrPattern.STRIPES -> {
            val width = 22.dp.toPx()
            val period = width * 2f
            rotate(-32f, center) {
                var x = center.x - reach - period + ((phase + swipe) % 1f + 1f) % 1f * period
                while (x < center.x + reach) {
                    drawRect(ink, Offset(x, center.y - reach), Size(width, reach * 2))
                    x += period
                }
            }
        }
        YrPattern.WAVES -> {
            val spacing = 30.dp.toPx()
            val amplitude = 7.dp.toPx()
            val wavelength = 72.dp.toPx()
            val shift = (phase + swipe) * 2f * PI.toFloat()
            val stroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            var y = -edge + spacing / 2f
            var row = 0
            while (y < size.height + bottomEdge) {
                val path = Path()
                var x = -edge
                val offset = if (row % 2 == 0) shift else -shift
                path.moveTo(x, y + sin(x / wavelength * 2f * PI.toFloat() + offset) * amplitude)
                while (x < size.width + edge) {
                    x += 6.dp.toPx()
                    path.lineTo(x, y + sin(x / wavelength * 2f * PI.toFloat() + offset) * amplitude)
                }
                drawPath(path, ink, style = stroke)
                y += spacing
                row++
            }
        }
        YrPattern.CHEVRONS -> {
            val spacing = 34.dp.toPx()
            val depth = 12.dp.toPx()
            val run = 22.dp.toPx()
            val shift = ((phase + swipe) % 1f + 1f) % 1f * run * 2f
            val stroke = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            var y = -edge + spacing / 2f
            while (y < size.height + bottomEdge) {
                val path = Path()
                var x = -edge - run * 2f + shift
                var up = true
                path.moveTo(x, y)
                while (x < size.width + edge) {
                    x += run
                    path.lineTo(x, if (up) y - depth else y)
                    up = !up
                }
                drawPath(path, ink, style = stroke)
                y += spacing
            }
        }
    }
}

/** A one-shot 0-to-1 bouncy reveal that runs when the slide shows. */
@Composable
internal fun rememberYrReveal(
    motion: Boolean,
    delayMillis: Long = 0,
    stiffness: Float = Spring.StiffnessMediumLow,
    damping: Float = 0.52f,
    onLanded: (() -> Unit)? = null,
): Animatable<Float, AnimationVector1D> {
    val reveal = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (!motion) {
            reveal.snapTo(1f)
        } else if (reveal.value < 1f) {
            delay(delayMillis)
            launch {
                delay(70)
                onLanded?.invoke()
            }
            reveal.animateTo(1f, spring(damping, stiffness))
        }
    }
    return reveal
}

@Composable
internal fun Modifier.yrEntrance(order: Int = 0): Modifier {
    val reveal = rememberYrReveal(yrMotion(), order * 60L)
    val distance = with(LocalDensity.current) { 48.dp.toPx() }
    return graphicsLayer {
        val v = reveal.value
        translationY = distance * (1f - v)
        scaleX = 0.86f + v * 0.14f
        scaleY = scaleX
        alpha = (v * 2.5f).coerceIn(0f, 1f)
    }
}

@Composable
internal fun yrLabelStyle(): TextStyle =
    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 26.sp)

@Composable
internal fun yrNumberStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum")

/** A poster headline: as large as fits ([maxFontSize] down to [minFontSize]), on one line or two. */
@Composable
internal fun YrHeadline(
    text: String,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 96.sp,
    minFontSize: TextUnit = 28.sp,
    maxLines: Int = 2,
    textAlign: TextAlign = TextAlign.Start,
    color: Color = yrPoster().fill,
) {
    val reveal = rememberYrReveal(yrMotion(), 60, Spring.StiffnessLow, 0.32f)
    val finalStyle = MaterialTheme.typography.displayLarge.copy(
        fontWeight = FontWeight.Black,
        lineHeight = 1.0.em,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = "tnum",
        textAlign = textAlign,
    )
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        // A small margin keeps rounding in the text layout from tipping an exact fit into an ellipsis.
        val room = (constraints.maxWidth * 0.96f).toInt()
        val (lines, size, pivot) = remember(measurer, text, finalStyle, maxFontSize, minFontSize, room, maxLines) {
            fun measure(value: String) = measurer.measure(value, finalStyle.copy(fontSize = maxFontSize), softWrap = false, maxLines = 1)
            fun fit(width: Int) = if (width > room && room > 0) maxFontSize.value * room / width else maxFontSize.value
            val headline = measure(text)
            val pivot = if (textAlign == TextAlign.Center) 0.5f else 0f
            val single = fit(headline.size.width)
            // One line reads best; a second line is used only when one line would shrink the text too far.
            if (maxLines == 1 || single >= max(minFontSize.value, maxFontSize.value * 0.4f)) {
                Triple(1, single, pivot)
            } else {
                // Never split a word: the widest word sets the ceiling. Then shrink until the whole title fits the lines.
                var size = fit(text.split(' ').filter { it.isNotEmpty() }.maxOfOrNull { measure(it).size.width } ?: 0)
                while (size > minFontSize.value &&
                    measurer.measure(text, finalStyle.copy(fontSize = size.sp), maxLines = maxLines, constraints = Constraints(maxWidth = room.coerceAtLeast(1))).hasVisualOverflow
                ) {
                    size -= 2f
                }
                Triple(maxLines, size, pivot)
            }
        }
        Text(
            text,
            Modifier.fillMaxWidth().graphicsLayer {
                transformOrigin = TransformOrigin(pivot, 0.5f)
                scaleX = (0.8f + reveal.value * 0.2f).coerceAtMost(1.04f)
            },
            color = color,
            style = finalStyle.copy(fontSize = max(size, minFontSize.value).sp),
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A count-up figure set as a poster headline. */
@Composable
internal fun YrFigure(
    value: Long,
    format: (Long) -> String,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 104.sp,
    textAlign: TextAlign = TextAlign.Start,
) {
    val motion = yrMotion()
    val progress = remember(value) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(value, motion) {
        if (!motion) progress.snapTo(1f) else progress.animateTo(1f, tween(1_100))
    }
    YrHeadline(
        format((value * progress.value).toLong().coerceIn(0L, value)),
        modifier,
        maxFontSize = maxFontSize,
        maxLines = 1,
        textAlign = textAlign,
    )
}

/** A slightly tilted label that lands on the poster with a short bounce and a haptic tick. */
@Composable
internal fun YrSticker(text: String, modifier: Modifier = Modifier, tilt: Float = -2f, delayMillis: Long = 260) {
    val palette = yrPoster()
    val buzz = com.sanobld.laststats.core.rememberHaptics()
    val hapticsOn = LocalYrHaptics.current
    val reveal = rememberYrReveal(yrMotion(), delayMillis, Spring.StiffnessMedium, 0.6f) {
        if (hapticsOn) buzz(M3Haptic.Selection)
    }
    Text(
        text,
        modifier
            .graphicsLayer {
                val v = reveal.value
                scaleX = 1.25f - 0.25f * v
                scaleY = scaleX
                rotationZ = tilt - 6f * (1f - v)
                alpha = (v * 4f).coerceIn(0f, 1f)
            }.background(palette.sticker, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        color = palette.onSticker,
        style = yrLabelStyle(),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun YrPills(labels: List<String>, modifier: Modifier = Modifier, delayMillis: Long = 420, center: Boolean = false) {
    val palette = yrPoster()
    val motion = yrMotion()
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val reveal = rememberYrReveal(motion, delayMillis + index * 80L, Spring.StiffnessMedium, 0.5f)
            Text(
                label,
                Modifier
                    .graphicsLayer {
                        scaleX = reveal.value
                        scaleY = reveal.value
                    }.background(palette.pill, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                color = palette.onPill,
                style = yrNumberStyle(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The stage that holds a slide's artwork over its animated pattern; content receives the stage side. */
@Composable
internal fun YrStage(pattern: YrPattern, bottomBleed: Dp = 56.dp, content: @Composable BoxScope.(side: Dp) -> Unit) {
    val palette = yrPoster()
    val stage = LocalYrStage.current
    val spin = LocalYrSpin.current
    val motion = yrMotion()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val side = minOf(maxWidth, stage)
        Box(
            Modifier.fillMaxWidth().height(side).yrPattern(pattern, palette, motion, spin, bottomBleed = bottomBleed),
            contentAlignment = Alignment.Center,
        ) { content(side) }
    }
}

/** The card the data slides draw on, outlined so it reads over the stage pattern. */
internal fun Modifier.yrCard(palette: YrPalette, shape: Shape): Modifier =
    background(palette.background, shape).border(4.dp, palette.ink, shape)

/** Clips to [morph] at [progress], rotated by [rotation] degrees around the centre. */
private class YrMorphShape(private val morph: Morph, private val progress: Float, private val rotation: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = progress.coerceIn(0f, 1f)
        // Rotated corners of a unit-square shape reach past the box and get cut flat by the image edge,
        // so shrink the shape until its farthest point fits the box's inscribed circle at any angle.
        val points = morph.asCubics(p).flatMap { cubic ->
            (0..8).map { step ->
                val t = step / 8f
                val u = 1f - t
                val a = u * u * u
                val b = 3f * u * u * t
                val c = 3f * u * t * t
                val d = t * t * t
                Offset(
                    a * cubic.anchor0X + b * cubic.control0X + c * cubic.control1X + d * cubic.anchor1X,
                    a * cubic.anchor0Y + b * cubic.control0Y + c * cubic.control1Y + d * cubic.anchor1Y,
                )
            }
        }
        val centerX = (points.minOf { it.x } + points.maxOf { it.x }) / 2f
        val centerY = (points.minOf { it.y } + points.maxOf { it.y }) / 2f
        val reach = points.maxOf { hypot(it.x - centerX, it.y - centerY) }
        val fit = if (reach > 0.5f) 0.5f / reach else 1f
        val path = morph.toPath(p, Path())
        path.transform(
            Matrix().apply {
                scale(size.width, size.height)
                translate(0.5f, 0.5f)
                rotateZ(rotation)
                scale(fit, fit)
                translate(-centerX, -centerY)
            },
        )
        path.getBounds()
        return Outline.Generic(path)
    }
}

/** Picture of an item of the year, looked up like everywhere in the story. */
@Composable
internal fun YrArtImage(type: String, name: String, artist: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val wait = com.sanobld.laststats.ui.components.LocalShareWait.current
    val url = produceState(YrUrls.map[YrUrls.key(type, name, artist)] ?: "", name, artist, type) {
        if (value.isNotEmpty()) return@produceState
        wait?.begin()
        try {
            value = yrResolveUrl(type, name, artist)
        } finally {
            wait?.end()
        }
    }
    FillImage(url.value, 720, modifier) {
        Box(modifier.background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(typeIcon(type), null, Modifier.size(40.dp), tint = scheme.onSecondaryContainer)
        }
    }
}

/**
 * Artwork that pops in from a circle into [polygon], keeps its outline turning while the image stays upright,
 * and squishes and spins when poked.
 */
@Composable
internal fun YrShapedArtwork(
    type: String,
    name: String,
    artist: String,
    polygon: RoundedPolygon,
    modifier: Modifier = Modifier,
    delayMillis: Long = 0,
    turnMillis: Int = 0,
    tilt: Float = 0f,
) = YrShapedBox(polygon, modifier, delayMillis, turnMillis, tilt) { YrArtImage(type, name, artist, Modifier.fillMaxSize()) }

/** A profile picture (or the first letter of [label]) in a turning shape, as the artworks. */
@Composable
internal fun YrShapedAvatar(
    url: String,
    label: String,
    polygon: RoundedPolygon,
    modifier: Modifier = Modifier,
    delayMillis: Long = 0,
    turnMillis: Int = 0,
    tilt: Float = 0f,
) = YrShapedBox(polygon, modifier, delayMillis, turnMillis, tilt) {
    val palette = yrPoster()
    FillImage(url, 480, Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().background(palette.sticker), contentAlignment = Alignment.Center) {
            Text(
                label.take(1).uppercase().ifEmpty { "?" }, color = palette.onSticker, maxLines = 1,
                style = TextStyle(
                    fontFamily = MaterialTheme.typography.headlineLarge.fontFamily, fontWeight = FontWeight.Black,
                    fontSize = with(LocalDensity.current) { (maxWidth * 0.42f).toSp() },
                ),
            )
        }
    }
}

/** What both share: the box that morphs from a circle into [polygon], turns and squishes. */
@Composable
internal fun YrShapedBox(
    polygon: RoundedPolygon,
    modifier: Modifier = Modifier,
    delayMillis: Long = 0,
    turnMillis: Int = 0,
    tilt: Float = 0f,
    content: @Composable () -> Unit,
) {
    val motion = yrMotion()
    val morph = remember(polygon) { Morph(com.sanobld.laststats.ui.theme.MaterialShapes.Circle, polygon) }
    val reveal = rememberYrReveal(motion, delayMillis, Spring.StiffnessLow, 0.48f)
    val turn = rememberPhase(turnMillis, motion && turnMillis > 0)
    val poke = remember { Animatable(0f) }
    val squish = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val buzz = com.sanobld.laststats.core.rememberHaptics()
    val hapticsOn = LocalYrHaptics.current
    Box(
        modifier
            .then(
                if (motion) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                if (hapticsOn) buzz(M3Haptic.Light)
                                scope.launch { squish.animateTo(0.86f, spring(0.6f, Spring.StiffnessHigh)) }
                                val released = tryAwaitRelease()
                                scope.launch { squish.animateTo(1f, spring(0.3f, Spring.StiffnessMedium)) }
                                if (released) {
                                    if (hapticsOn) buzz(M3Haptic.Medium)
                                    scope.launch { poke.animateTo(poke.targetValue + 120f, spring(0.55f, Spring.StiffnessLow)) }
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                },
            ).graphicsLayer {
                val v = reveal.value
                val scale = (0.35f + 0.65f * v) * squish.value
                scaleX = scale
                scaleY = scale
                rotationZ = tilt - 50f * (1f - v)
                alpha = (v * 3f).coerceIn(0f, 1f)
            }.graphicsLayer {
                shape = YrMorphShape(morph, reveal.value, turn.value * 360f + poke.value)
                clip = true
            }.background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** A spinning burst badge carrying a rank. */
@Composable
internal fun YrRankBadge(rank: String, modifier: Modifier = Modifier, fontSize: TextUnit = 34.sp) {
    val palette = yrPoster()
    val motion = yrMotion()
    val reveal = rememberYrReveal(motion, 520, Spring.StiffnessMedium, 0.4f)
    val turn = rememberPhase(14_000, motion)
    val burst = com.sanobld.laststats.ui.theme.MaterialShapes.SoftBurst
    val morph = remember { Morph(burst, burst) }
    Box(
        modifier
            .graphicsLayer {
                scaleX = reveal.value
                scaleY = reveal.value
                rotationZ = -12f
            }.graphicsLayer {
                shape = YrMorphShape(morph, 1f, turn.value * 360f)
                clip = true
            }.background(palette.sticker),
        contentAlignment = Alignment.Center,
    ) {
        Text(rank, color = palette.onSticker, style = TextStyle(fontFamily = MaterialTheme.typography.headlineLarge.fontFamily, fontWeight = FontWeight.Black, fontSize = fontSize), maxLines = 1)
    }
}

/** An album sleeve with its record sliding out to the end side, kept inside the stage. */
@Composable
internal fun BoxScope.YrRecordSleeve(type: String, name: String, artist: String, side: Dp) {
    val palette = yrPoster()
    val motion = yrMotion()
    BoxWithConstraints(Modifier.matchParentSize()) {
        val sleeve = minOf(side * 0.84f, maxWidth * 0.6f)
        val travel = sleeve * 0.4f
        val start = (maxWidth - sleeve - travel) / 2
        val reveal = rememberYrReveal(motion, 120, Spring.StiffnessLow, 0.6f)
        val slide = rememberYrReveal(motion, 520, Spring.StiffnessVeryLow, 0.7f)
        val turn = rememberPhase(4_000, motion)
        val disc = sleeve * 0.94f
        val dens = LocalDensity.current
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    translationX = with(dens) { (start + (sleeve - disc) / 2 + travel * slide.value).toPx() }
                    rotationZ = turn.value * 360f
                    alpha = slide.value.coerceIn(0f, 1f)
                }
                .size(disc)
                .drawBehind {
                    drawCircle(palette.vinyl)
                    var r = size.minDimension * 0.22f
                    while (r < size.minDimension / 2f - 3.dp.toPx()) {
                        drawCircle(palette.background.copy(alpha = 0.18f), r, style = Stroke(1.dp.toPx()))
                        r += 4.dp.toPx()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(disc * 0.36f).clip(CircleShape)) { YrArtImage(type, name, artist, Modifier.fillMaxSize()) }
        }
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    translationX = with(dens) { start.toPx() }
                    val v = reveal.value
                    scaleX = 0.4f + 0.6f * v
                    scaleY = scaleX
                    rotationZ = -3f - 20f * (1f - v)
                    alpha = (v * 3f).coerceIn(0f, 1f)
                }
                .size(sleeve)
                .clip(RoundedCornerShape(6.dp)),
        ) { YrArtImage(type, name, artist, Modifier.fillMaxSize()) }
    }
}

/** Shapes of the artist collage (Metrolist's WrappedMixShapes). */
internal val YrMixShapes: List<RoundedPolygon>
    get() {
        val g = androidx.compose.material3.MaterialShapes
        return listOf(g.Cookie9Sided, g.Sunny, g.Clover4Leaf, g.Cookie6Sided, g.Puffy, g.Cookie4Sided, g.Clover8Leaf, g.Cookie12Sided, g.Bun, g.Cookie7Sided, g.SoftBurst, g.Circle)
    }

/** A circle with a big number on the stage (listening age, discoveries). */
@Composable
internal fun YrBigDisc(text: String, size: Dp, modifier: Modifier = Modifier) {
    val palette = yrPoster()
    Box(modifier.size(size).background(palette.sticker, CircleShape), contentAlignment = Alignment.Center) {
        Text(
            text, color = palette.onSticker, maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Black, fontSize = (size.value * 0.34f).coerceAtMost(64f).sp),
        )
    }
}
