package com.sanobld.laststats.ui.screens.charts

import com.sanobld.laststats.data.local.collectAsState
import androidx.compose.material.icons.rounded.ShowChart
import com.sanobld.laststats.data.local.Prefs
import androidx.compose.material.icons.rounded.StackedLineChart
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.domain.ChartLabels
import com.sanobld.laststats.ui.components.M3Segment
import com.sanobld.laststats.ui.components.M3SegmentedButton
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

private const val PAD_L = 38f
private const val PAD_R = 10f
private const val PAD_T = 28f
private const val PAD_B = 24f

private fun maxZoom(n: Int): Float = if (n <= 3) 1f else min(16f, (n - 1) / 2f)
private const val TREND_BARS = 0
private const val TREND_CURVE = 1
private const val TREND_TOTAL = 2

private fun spanOf(n: Int, z: Float): Float = if (n <= 1) 0f else (n - 1) / z
private fun clampLo(n: Int, lo: Float, span: Float): Float = if (n <= 1) 0f else lo.coerceIn(0f, max(0f, (n - 1) - span))

/** Monthly scrobbles as bars or as a curve, or their running total as a smooth line (pinch or use the buttons to zoom, tap to read a month). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TrendChart(monthly: Map<String, Int>) {
    val s = MaterialTheme.colorScheme
    // Bars, curve or running total: the choice is remembered
    val settings = com.sanobld.laststats.AppContainer.instance.settings
    val mode by settings.collectAsState(Prefs.trendMode)
    val cumul = mode == TREND_TOTAL
    val line = mode != TREND_BARS
    var sel by remember { mutableStateOf<Int?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var lo by remember { mutableFloatStateOf(0f) }
    val capture = com.sanobld.laststats.ui.theme.LocalCapture.current
    val still = capture || com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    val anim = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(monthly, mode) {
        if (still) { anim.snapTo(1f); return@LaunchedEffect }
        anim.snapTo(0f)
        anim.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }

    val keys = remember(monthly) { monthly.keys.sorted() }
    val raw = remember(monthly) { keys.map { (monthly[it] ?: 0).toFloat() } }
    val vals = remember(raw, cumul) {
        if (!cumul) raw else {
            var acc = 0f
            raw.map { acc += it; acc }
        }
    }
    val total = raw.sum().toInt()
    val avg = if (raw.isEmpty()) 0 else kotlin.math.round(total.toFloat() / raw.size).toInt()
    var bestI = 0
    for (i in raw.indices) if (raw[i] > raw[bestI]) bestI = i
    val labels = remember(keys) { keys.map(::monthShort) }

    fun zoomTo(n: Int, z0: Float, frac: Float) {
        val z = z0.coerceIn(1f, maxZoom(n))
        val oldSpan = spanOf(n, zoom)
        val anchor = lo + frac * oldSpan
        val span = spanOf(n, z)
        zoom = z
        lo = clampLo(n, anchor - frac * span, span)
        sel = null
    }

    Column(Modifier.fillMaxWidth().chartCard(s, s.primaryContainer).padding(if (capture) PaddingValues(0.dp) else PaddingValues(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 14.dp))) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipStat(tx("ui_total"), fmtCompact(total), s.primaryContainer, s.onPrimaryContainer)
            ChipStat(tx("ui_avg_mo"), fmtCompact(avg), s.secondaryContainer, s.onSecondaryContainer)
            if (raw.isNotEmpty()) ChipStat(tx("cx_best_month"), labels[bestI], s.tertiaryContainer, s.onTertiaryContainer)
        }
        // Buttons only on screen: a shared picture shows the chart, not the controls
        if (!capture) Spacer(Modifier.height(14.dp))
        if (!capture) {
            M3SegmentedButton(
                segments = listOf(
                    M3Segment(TREND_BARS, tx("cx_by_month")),
                    M3Segment(TREND_CURVE, tx("cx_curve")),
                    M3Segment(TREND_TOTAL, tx("cx_cumulative")),
                ),
                selected = setOf(mode),
                onSelectionChanged = { settings.put(Prefs.trendMode, it.first()); zoom = 1f; lo = 0f; sel = null },
                modifier = Modifier.fillMaxWidth(),
            )
            // The curves can be zoomed; their own line, so the three choices keep their names on a phone
            androidx.compose.animation.AnimatedVisibility(line && raw.size > 3, Modifier.align(Alignment.End)) {
                com.sanobld.laststats.ui.components.M3PressRow(Modifier.padding(top = 8.dp), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 12.dp) {
                    FilledTonalIconButton(onClick = { zoomTo(raw.size, zoom / 1.6f, 0.5f) }, enabled = zoom > 1f, modifier = Modifier.ownWidth(), shape = com.sanobld.laststats.ui.components.m3GroupShape(0, 2)) {
                        Icon(Icons.Rounded.ZoomOut, null)
                    }
                    FilledTonalIconButton(onClick = { zoomTo(raw.size, zoom * 1.6f, 0.5f) }, enabled = zoom < maxZoom(raw.size), modifier = Modifier.ownWidth(), shape = com.sanobld.laststats.ui.components.m3GroupShape(1, 2)) {
                        Icon(Icons.Rounded.ZoomIn, null)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        // Month by month: Metrolist's bars, unless a curve was chosen
        if (!line) {
            MonthBars(keys, remember(raw) { raw.map { it.toInt() } })
            return@Column
        }
        val measurer = rememberTextMeasurer()
        val n = vals.size
        val bg = chartCardBg(s, s.primaryContainer)
        val currentN by rememberUpdatedState(n)
        BoxWithConstraints(Modifier.fillMaxWidth().height(230.dp)) {
            val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { maxWidth.toPx() }
            val pw = widthPx - PAD_L - PAD_R
            val span = spanOf(n, zoom)
            val lo2 = clampLo(n, lo, span)
            Canvas(
                Modifier.fillMaxWidth().height(230.dp)
                    .pointerInput(pw) {
                        detectTapGestures(
                            onTap = { p ->
                                val nn = currentN
                                if (nn > 0) {
                                    val sp = spanOf(nn, zoom)
                                    val l = clampLo(nn, lo, sp)
                                    val i = if (nn == 1) 0 else (l + ((p.x - PAD_L) / pw) * sp).let { kotlin.math.round(it).toInt() }.coerceIn(0, nn - 1)
                                    sel = i
                                }
                            },
                            onDoubleTap = { zoomTo(currentN, 1f, 0.5f) },
                        )
                    }
                    .pointerInput(pw) {
                        detectTransformGestures { centroid, pan, gz, _ ->
                            val nn = currentN
                            if (nn < 2 || pw <= 0f) return@detectTransformGestures
                            if (gz != 1f) {
                                val frac = (centroid.x - PAD_L) / pw
                                zoomTo(nn, zoom * gz, frac.coerceIn(0f, 1f))
                            } else if (zoom > 1f) {
                                val sp = spanOf(nn, zoom)
                                lo = clampLo(nn, lo - pan.x / pw * sp, sp)
                            } else {
                                val i = (((centroid.x - PAD_L) / pw) * spanOf(nn, zoom)).let { kotlin.math.round(it).toInt() }.coerceIn(0, nn - 1)
                                sel = i
                            }
                        }
                    },
            ) {
                drawTrend(
                    measurer, vals, labels, anim.value, sel, lo2, lo2 + span,
                    s.primary, s.tertiary, s.outlineVariant.copy(alpha = 0.45f), s.onSurfaceVariant, bg, s.onSurface,
                )
            }
        }
    }
}

/** Draws the line, grid, labels and the selected point. [progress] is 0..1 for the reveal. */
fun DrawScope.drawTrend(
    m: TextMeasurer, v: List<Float>, labels: List<String>, progress: Float, sel: Int?, lo: Float, hi: Float,
    line: Color, accent: Color, grid: Color, text: Color, surface: Color, onSurface: Color,
) {
    val n = v.size
    if (n == 0) return
    // Too small to draw (first frame, size animation): coerceIn below would throw.
    if (size.width < PAD_L + PAD_R + 30f || size.height < PAD_T + PAD_B + 10f) return
    val w = size.width - PAD_L - PAD_R
    val h = size.height - PAD_T - PAD_B
    val i0 = floor(lo).toInt().coerceIn(0, n - 1)
    val i1 = ceil(hi).toInt().coerceIn(0, n - 1)
    var maxV = 0f
    for (i in i0..i1) if (v[i] > maxV) maxV = v[i]
    if (maxV <= 0f) maxV = 1f
    val span = hi - lo
    fun x(i: Int): Float = if (n == 1 || span <= 0f) PAD_L + w / 2f else PAD_L + w * (i - lo) / span
    fun y(value: Float): Float = PAD_T + h * (1f - value / maxV)

    for (g in 0..3) {
        val yy = PAD_T + h * g / 3f
        drawLine(grid, Offset(PAD_L, yy), Offset(size.width - PAD_R, yy), strokeWidth = 1f)
        paintText(m, fmtCompact(kotlin.math.round(maxV * (1f - g / 3f)).toInt()), Offset(PAD_L - 6f, yy), text, 9f, align = 2)
    }
    val pts = List(n) { Offset(x(it), y(v[it])) }
    val path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 0 until n - 1) {
            val p0 = pts[max(i - 1, 0)]
            val p1 = pts[i]
            val p2 = pts[i + 1]
            val p3 = pts[min(i + 2, n - 1)]
            val c1 = p1 + (p2 - p0) / 6f
            val c2 = p2 - (p3 - p1) / 6f
            cubicTo(c1.x, c1.y.coerceIn(PAD_T, PAD_T + h), c2.x, c2.y.coerceIn(PAD_T, PAD_T + h), p2.x, p2.y)
        }
    }
    clipRect(PAD_L - 6f, 0f, min(size.width, PAD_L + w * progress + 6f), size.height) {
        val fill = Path().apply {
            addPath(path)
            lineTo(pts.last().x, PAD_T + h)
            lineTo(pts.first().x, PAD_T + h)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.38f), accent.copy(alpha = 0.02f)), startY = PAD_T, endY = PAD_T + h))
        drawPath(
            path, Brush.horizontalGradient(listOf(line, accent), startX = PAD_L, endX = PAD_L + w),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        if (span <= 24f) {
            for (i in i0..i1) {
                drawCircle(surface, 4.5.dp.toPx(), pts[i])
                drawCircle(line, 3.dp.toPx(), pts[i])
            }
        }
    }
    val idxs = LinkedHashSet<Int>()
    for (k in 0..3) idxs.add(kotlin.math.round(lo + span * k / 3f).toInt().coerceIn(0, n - 1))
    for (i in idxs) {
        paintText(m, labels[i], Offset(pts[i].x.coerceIn(PAD_L + 14f, size.width - PAD_R - 14f), size.height - 8f), text, 9f)
    }
    if (sel != null && sel < n && sel >= lo - 0.5f && sel <= hi + 0.5f) {
        val p = pts[sel]
        drawLine(accent.copy(alpha = 0.4f), Offset(p.x, PAD_T), Offset(p.x, PAD_T + h), strokeWidth = 1.5f)
        drawCircle(surface, 8f, p)
        drawCircle(accent, 5.5f, p)
        val label = "${labels[sel]} · ${ChartLabels.fmtExact(kotlin.math.round(v[sel]).toInt())}"
        val r = m.measure(label, TextStyle(color = surface, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, fontFamily = com.sanobld.laststats.ui.theme.CanvasFont.family))
        val bw = r.size.width + 18f
        val bh = r.size.height + 10f
        val bx = (p.x - bw / 2f).coerceIn(0f, max(0f, size.width - bw))
        val by = max(0f, p.y - bh - 12f)
        drawRoundRect(onSurface, Offset(bx, by), Size(bw, bh), CornerRadius(12f, 12f))
        drawText(r, topLeft = Offset(bx + 9f, by + 5f))
    }
}
