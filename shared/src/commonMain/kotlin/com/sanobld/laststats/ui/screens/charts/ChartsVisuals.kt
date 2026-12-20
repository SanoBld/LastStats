package com.sanobld.laststats.ui.screens.charts

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.domain.TagWeight
import com.sanobld.laststats.ui.theme.isDarkColor
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private fun pct1(v: Double): String = ((v * 10).roundToInt() / 10.0).toString()
private fun hh(h: Int): String = h.toString().padStart(2, '0')

@Composable
internal fun rememberReveal(ms: Int, key: Any? = Unit): Float {
    val capture = com.sanobld.laststats.ui.theme.LocalCapture.current
    val a = remember(key) { Animatable(if (capture) 1f else 0f) }
    LaunchedEffect(key) { if (!capture) a.animateTo(1f, tween(ms, easing = FastOutSlowInEasing)) }
    return a.value
}

@Composable
private fun palette(): List<Color> {
    val s = MaterialTheme.colorScheme
    return themePalette(s, isDarkColor(s.surface))
}

/**
 * The line under a chart that reads the tapped element. When it changes, the new text slides in and the pill
 * grows or shrinks smoothly to its width: a tap feels like the chart answering, not a popup appearing.
 */
@Composable
internal fun InfoPill(text: String, icon: Boolean = false) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.clip(RoundedCornerShape(24.dp)).background(s.tertiaryContainer)
            .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 500f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon) {
            Icon(Icons.Rounded.Schedule, null, Modifier.size(16.dp), tint = s.onTertiaryContainer)
            Spacer(Modifier.width(6.dp))
        }
        androidx.compose.animation.AnimatedContent(
            text,
            transitionSpec = {
                (androidx.compose.animation.fadeIn(tween(180, delayMillis = 60)) + androidx.compose.animation.slideInVertically(tween(220)) { it / 2 }) togetherWith
                    (androidx.compose.animation.fadeOut(tween(120)) + androidx.compose.animation.slideOutVertically(tween(180)) { -it / 2 })
            },
            label = "infoPill",
        ) { shown ->
            Text(shown, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium, color = s.onTertiaryContainer, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/**
 * A small spring "pop" for the element a tap selects: it grows a little, with a light bounce, then stays a bit
 * bigger while selected. [origin] is where it grows from (the bottom for bars, the centre for cells).
 */
@Composable
internal fun Modifier.selPop(on: Boolean, scale: Float = 1.08f, origin: TransformOrigin = TransformOrigin.Center): Modifier {
    val k by animateFloatAsState(if (on) scale else 1f, spring(dampingRatio = 0.45f, stiffness = 520f), label = "selPop")
    return this.graphicsLayer { scaleX = k; scaleY = k; transformOrigin = origin }
}

/**
 * For charts drawn on a canvas: 0 right after the selection [key] changes, springing to 1 (with a small
 * overshoot). Use it to grow and light up the newly selected element. Stays at 1 on the first display.
 */
@Composable
internal fun rememberSelPulse(key: Any?): Float {
    val a = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) { first = false; return@LaunchedEffect }
        a.snapTo(0f)
        a.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 420f))
    }
    return a.value
}

/** 24-hour radial chart. Tap an hour to read it, tap the centre to reset. */
@Composable
fun ClockChart(data: Map<Int, Int>) {
    val s = MaterialTheme.colorScheme
    var sel by remember { mutableStateOf<Int?>(null) }
    val peak = data.entries.maxByOrNull { it.value }?.key ?: 0
    val total = data.values.sum()
    val cur = sel ?: peak
    val cnt = data[cur] ?: 0
    val pct = if (total > 0) cnt * 100.0 / total else 0.0
    val p = rememberReveal(1000)
    val pulse = rememberSelPulse(cur)
    val m = rememberTextMeasurer()
    val bg = chartCardBg(s, s.tertiaryContainer)
    val sub = if (sel == null) tx("cx_peak_hour") else "${fmtCompact(cnt)} ${L.commonPlays}"
    Column(Modifier.fillMaxWidth().chartCard(s, s.tertiaryContainer).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tx("cx_clock"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            PeakChip("🕗 ${hh(peak)}:00", s.tertiaryContainer, s.onTertiaryContainer)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(Unit) {
                detectTapGestures { pos ->
                    val side = size.width.toFloat()
                    val dx = pos.x - side / 2f
                    val dy = pos.y - side / 2f
                    if (sqrt(dx * dx + dy * dy) < side * 0.08f) { sel = null; return@detectTapGestures }
                    var a = atan2(dy, dx) + (PI / 2).toFloat()
                    if (a < 0) a += (2 * PI).toFloat()
                    val h = (a / (2 * PI.toFloat()) * 24f).toInt().coerceIn(0, 23)
                    sel = if (h == sel) null else h
                }
            },
        ) {
            val c = center
            // Every gap in dp: raw pixels made the labels collide on dense screens
            val outer = min(size.width, size.height) / 2f - 20.dp.toPx()
            val r0 = outer * 0.46f
            val maxV = data.values.maxOrNull() ?: 0
            drawCircle(s.outlineVariant.copy(alpha = 0.4f), r0 - 4.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            val bw = (2f * PI.toFloat() * r0 / 24f) * 0.62f
            for (h in 0 until 24) {
                val ratio = if (maxV > 0) (data[h] ?: 0).toFloat() / maxV else 0f
                val ang = -PI.toFloat() / 2f + (h + 0.5f) / 24f * 2f * PI.toFloat()
                val dir = Offset(cos(ang), sin(ang))
                val len = (outer - r0) * (0.1f + 0.9f * ratio) * p
                val isHi = h == cur && maxV > 0
                val base = androidx.compose.ui.graphics.lerp(s.primaryContainer, s.primary, ratio)
                val col = if (isHi) androidx.compose.ui.graphics.lerp(base, s.tertiary, pulse.coerceIn(0f, 1f)) else base
                val grow = if (isHi) 1f + 0.08f * pulse else 1f
                drawLine(col, c + dir * r0, c + dir * (r0 + len * grow), strokeWidth = if (isHi) bw * (1f + 0.25f * pulse) else bw, cap = StrokeCap.Round)
            }
            for (h in listOf(0, 6, 12, 18)) {
                val ang = -PI.toFloat() / 2f + h / 24f * 2f * PI.toFloat()
                paintText(m, hh(h), c + Offset(cos(ang), sin(ang)) * (outer + 10.dp.toPx()), s.onSurfaceVariant, 10f)
            }
            // Hour and caption stacked from their real measured heights, centred together, kept inside the inner ring
            val inner = (r0 - 6.dp.toPx()) * 2f
            var big = 24f
            var bigM = m.measure("${hh(cur)}h", TextStyle(fontSize = big.sp, fontWeight = FontWeight.Black, fontFamily = com.sanobld.laststats.ui.theme.CanvasFont.family))
            while (bigM.size.width > inner * 0.8f && big > 12f) {
                big -= 1f
                bigM = m.measure("${hh(cur)}h", TextStyle(fontSize = big.sp, fontWeight = FontWeight.Black, fontFamily = com.sanobld.laststats.ui.theme.CanvasFont.family))
            }
            val subM = m.measure(sub, TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = com.sanobld.laststats.ui.theme.CanvasFont.family), constraints = androidx.compose.ui.unit.Constraints(maxWidth = inner.toInt().coerceAtLeast(1)), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            val gapY = 2.dp.toPx()
            val totalH = bigM.size.height + gapY + subM.size.height
            val top = c.y - totalH / 2f
            paintText(m, "${hh(cur)}h", Offset(c.x, top + bigM.size.height / 2f), s.onSurface, big, FontWeight.Black)
            drawText(subM, color = s.onSurfaceVariant, topLeft = Offset(c.x - subM.size.width / 2f, top + bigM.size.height + gapY))
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            InfoPill("${hh(cur)}:00 – ${hh((cur + 1) % 24)}:00  ·  ${fmtCompact(cnt)} ${L.commonPlays}  ·  ${pct1(pct)}%", icon = true)
        }
    }
}

/** Seven bars, Monday to Sunday. Keys are 1..7. */
@Composable
fun WeekChart(data: Map<Int, Int>) {
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    var sel by remember { mutableStateOf<Int?>(null) }
    val labels = L.weekdaysFull.map { L.cap(it) }
    val maxV = data.values.maxOrNull() ?: 0
    val total = data.values.sum()
    val peak = data.entries.maxByOrNull { it.value }?.key ?: 1
    val p = rememberReveal(700)
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tx("ui_activity_by_day_of_wee"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            PeakChip("📅 ${labels.getOrElse(peak - 1) { "" }}", s.tertiaryContainer, s.onTertiaryContainer)
        }
        Spacer(Modifier.height(12.dp))
        for (d in 1..7) {
            val v = data[d] ?: 0
            val ratio = if (maxV > 0) v.toFloat() / maxV else 0f
            val isPeak = d == peak && maxV > 0
            val isSel = sel == d
            val pct = if (total > 0) v * 100.0 / total else 0.0
            val fg = if (isPeak) s.tertiary else s.primary
            val rowBg by animateColorAsState(if (isSel) s.surfaceContainerHighest.copy(alpha = 0.7f) else Color.Transparent, tween(200), label = "weekRow")
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp).selPop(isSel, 1.02f)
                    .m3Clickable(onClick = { haptic(M3Haptic.Selection); sel = if (isSel) null else d }, shape = RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(rowBg)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    labels.getOrElse(d - 1) { "" }, Modifier.width(92.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (isPeak) s.tertiary else s.onSurfaceVariant, fontWeight = if (isPeak) FontWeight.ExtraBold else FontWeight.SemiBold,
                )
                BoxWithConstraints(Modifier.weight(1f).height(14.dp)) {
                    Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(s.surfaceContainerHighest.copy(alpha = 0.6f)))
                    Box(
                        Modifier.width(maxOf(14.dp, maxWidth * ratio * p)).height(14.dp).clip(RoundedCornerShape(7.dp))
                            .background(Brush.horizontalGradient(listOf(fg.copy(alpha = 0.45f), fg))),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    if (isSel) "${pct1(pct)}%" else if (v > 0) fmtCompact(v) else "–",
                    Modifier.width(64.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    style = MaterialTheme.typography.labelMedium, color = if (isPeak) s.tertiary else s.onSurface,
                    fontWeight = if (isPeak || isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Ring split between the top five items and the rest. */
@Composable
fun <T> ShareDonut(items: List<T>, label: (T) -> String, plays: (T) -> Long, onTap: ((T) -> Unit)? = null) {
    val s = MaterialTheme.colorScheme
    val top = items.take(5)
    val total = items.sumOf { plays(it) }
    val vals = top.map { plays(it) }
    val rest = total - vals.sum()
    val pal = palette()
    // Text on the card's own container colour, so it reads on any scheme (theme, cover, shared picture)
    val ink = s.onSurface
    val soft = s.onSurfaceVariant
    val segs = vals + (if (rest > 0) listOf(rest) else emptyList())
    val p = rememberReveal(1000)
    fun pct(v: Long): String = if (total > 0) "${(v * 100.0 / total).roundToInt()}%" else ""
    Row(Modifier.fillMaxWidth().chartCard(s, s.primaryContainer).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            val bg = s.onSurface.copy(alpha = 0.1f)
            Canvas(Modifier.size(150.dp)) {
                val stroke = 30.dp.toPx()
                val tl = Offset(stroke / 2f, stroke / 2f)
                val sz = Size(size.width - stroke, size.height - stroke)
                drawArc(bg, 0f, 360f, false, tl, sz, style = Stroke(stroke))
                if (total > 0) {
                    val gap = if (segs.size > 1) 0.05f * 180f / PI.toFloat() else 0f
                    var start = -90f
                    for (i in segs.indices) {
                        val full = segs[i].toFloat() / total * 360f
                        val sweep = max(0f, full - gap) * p
                        if (sweep > 0f) drawArc(pal[i % pal.size], start + gap / 2f, sweep, false, tl, sz, style = Stroke(stroke))
                        start += full
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(fmtCompact(total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = ink)
                Text(L.commonPlays, style = MaterialTheme.typography.labelSmall, color = soft)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            top.forEachIndexed { i, e ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .then(if (onTap == null) Modifier else Modifier.m3Clickable(onClick = { onTap(e) }, shape = RoundedCornerShape(16.dp)))
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(12.dp).background(pal[i], CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(label(e), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = ink)
                    Spacer(Modifier.width(6.dp))
                    Text(pct(vals[i]), style = MaterialTheme.typography.labelSmall, color = soft)
                }
            }
            if (rest > 0) {
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(pal[5], CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(tx("cx_others"), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = soft, fontWeight = FontWeight.SemiBold)
                    Text(pct(rest), style = MaterialTheme.typography.labelSmall, color = soft)
                }
            }
        }
    }
}

/** Radar of the top tags. Falls back to a donut when there are fewer than three. */
@Composable
fun GenreChart(tags: List<TagWeight>) {
    val s = MaterialTheme.colorScheme
    if (tags.size < 3) {
        ShareDonut(tags, { it.name }, { it.count })
        return
    }
    val haptic = rememberHaptics()
    var sel by remember { mutableStateOf<Int?>(null) }
    val radarPulse = rememberSelPulse(sel)
    val top = tags.take(7)
    val n = top.size
    val total = tags.sumOf { it.count }
    val cur = sel?.let { top.getOrNull(it) } ?: top.first()
    val p = rememberReveal(1000)
    val m = rememberTextMeasurer()
    val labels = top.map { if (it.name.length > 14) it.name.take(13) + "…" else it.name }
    val vals = top.map { it.count.toFloat() }
    val currentSel by rememberUpdatedState(sel)
    fun pick(pos: Offset, w: Float, h: Float) {
        val dx = pos.x - w / 2f
        val dy = pos.y - h / 2f
        if (sqrt(dx * dx + dy * dy) < 12f) { if (currentSel != null) sel = null; return }
        var a = atan2(dy, dx) + (PI / 2).toFloat()
        if (a < 0) a += (2 * PI).toFloat()
        val i = (a / (2 * PI.toFloat()) * n).roundToInt() % n
        if (i != currentSel) { haptic(M3Haptic.Selection); sel = i }
    }
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(12.dp)) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1.1f)
                .pointerInput(Unit) { detectTapGestures { pick(it, size.width.toFloat(), size.height.toFloat()) } }
                .pointerInput(Unit) { detectDragGestures { change, _ -> pick(change.position, size.width.toFloat(), size.height.toFloat()) } },
        ) {
            drawRadar(m, labels, vals, p, sel, radarPulse, s.primary, s.primary.copy(alpha = 0.25f), s.tertiary, s.outlineVariant.copy(alpha = 0.5f), s.onSurface)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            InfoPill("${cur.name}  ·  ${fmtCompact(cur.count)}  ·  ${pct1(cur.count * 100.0 / max(total, 1L))}%")
        }
    }
}

private fun DrawScope.drawRadar(
    m: androidx.compose.ui.text.TextMeasurer, labels: List<String>, values: List<Float>, progress: Float, sel: Int?,
    pulse: Float,
    line: Color, fill: Color, dot: Color, grid: Color, text: Color,
) {
    val n = values.size
    val c = center
    val r = min(size.width / 2f - 52f, size.height / 2f - 24f)
    val maxV = values.max()
    fun pt(i: Int, rad: Float): Offset {
        val a = -PI.toFloat() / 2f + i.toFloat() / n * 2f * PI.toFloat()
        return c + Offset(cos(a), sin(a)) * rad
    }
    for (ring in 1..4) {
        val path = Path()
        val first = pt(0, r * ring / 4f)
        path.moveTo(first.x, first.y)
        for (i in 1 until n) { val q = pt(i, r * ring / 4f); path.lineTo(q.x, q.y) }
        path.close()
        drawPath(path, grid, style = Stroke(1f))
    }
    for (i in 0 until n) {
        drawLine(grid, c, pt(i, r), strokeWidth = 1f)
        paintText(m, labels[i], pt(i, r + 26f), text, 10f)
    }
    val pts = List(n) { pt(it, r * (0.12f + 0.88f * (if (maxV > 0f) values[it] / maxV else 0f)) * progress) }
    val poly = Path()
    poly.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until n) poly.lineTo(pts[i].x, pts[i].y)
    poly.close()
    drawPath(poly, fill)
    drawPath(poly, line, style = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round))
    for (i in pts.indices) {
        if (i == sel) {
            drawCircle(dot.copy(alpha = 0.25f), 11f + 8f * (1f - pulse).coerceAtLeast(0f), pts[i])
            drawCircle(dot, 4.5f + 2.5f * pulse, pts[i])
            drawLine(line, c, pt(i, r), strokeWidth = 1.5.dp.toPx())
        } else {
            drawCircle(dot, 4.5f, pts[i])
        }
    }
}

/** Night, morning, afternoon, evening share of the day. */
@Composable
fun DaypartChart(data: Map<Int, Int>) {
    val s = MaterialTheme.colorScheme
    val names = listOf(tx("cx_night"), tx("cx_morning"), tx("cx_afternoon"), tx("cx_evening"))
    val icons = listOf(Icons.Rounded.Bedtime, Icons.Rounded.WbTwilight, Icons.Rounded.WbSunny, Icons.Rounded.NightsStay)
    val ranges = listOf(0..5, 6..11, 12..17, 18..23)
    val sums = ranges.map { r -> r.sumOf { data[it] ?: 0 } }
    val total = sums.sum()
    if (total == 0) return
    var top = 0
    for (i in 1 until 4) if (sums[i] > sums[top]) top = i
    val pal = palette().take(4)
    val p = rememberReveal(900)

    @Composable
    fun Tile(i: Int, modifier: Modifier) {
        val isTop = i == top
        val pct = (sums[i] * 100.0 / total).roundToInt()
        Row(
            modifier.clip(RoundedCornerShape(24.dp)).background(if (isTop) s.primaryContainer else s.surfaceContainerHighest).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp).background(pal[i], CircleShape), contentAlignment = Alignment.Center) {
                Icon(icons[i], null, Modifier.size(18.dp), tint = onColor(pal[i]))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(names[i], maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium, color = if (isTop) s.onPrimaryContainer else s.onSurfaceVariant, fontWeight = FontWeight.Bold)
                Text("$pct%", style = MaterialTheme.typography.titleMedium, color = if (isTop) s.onPrimaryContainer else s.onSurface, fontWeight = FontWeight.Black)
            }
        }
    }

    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(16.dp)) {
        Box(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(20.dp))) {
            Row(Modifier.fillMaxWidth(p).height(34.dp)) {
                for (i in 0 until 4) {
                    if (sums[i] > 0) {
                        Box(
                            Modifier.weight(max(1, (sums[i] * 1000.0 / total).roundToInt()).toFloat()).height(34.dp)
                                .padding(end = if (i < 3) 3.dp else 0.dp).background(pal[i]),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) { Tile(0, Modifier.weight(1f)); Spacer(Modifier.width(10.dp)); Tile(1, Modifier.weight(1f)) }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) { Tile(2, Modifier.weight(1f)); Spacer(Modifier.width(10.dp)); Tile(3, Modifier.weight(1f)) }
    }
}

private val INTENSITY_EDGES = listOf(1, 10, 20, 40, 80)
private val INTENSITY_LABELS = listOf("1–9", "10–19", "20–39", "40–79", "80+")

/** How many days fall in each daily-plays bucket. [data] maps a date key to plays. */
@Composable
fun IntensityChart(data: Map<String, Int>) {
    val s = MaterialTheme.colorScheme
    var sel by remember { mutableStateOf<Int?>(null) }
    val counts = IntArray(5)
    for (v in data.values) {
        if (v < 1) continue
        var b = 0
        for (i in INTENSITY_EDGES.indices) if (v >= INTENSITY_EDGES[i]) b = i
        counts[b]++
    }
    val active = counts.sum()
    if (active == 0) return
    var top = 0
    for (i in 1 until 5) if (counts[i] > counts[top]) top = i
    val cur = sel ?: top
    val maxV = counts[top]
    val pct = (counts[cur] * 100.0 / active).roundToInt()
    val p = rememberReveal(800)
    Column(Modifier.fillMaxWidth().chartCard(s, s.primaryContainer).padding(16.dp)) {
        // Active days, and the record day (its date and plays), also in the shared picture
        val record = data.maxByOrNull { it.value }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PeakChip("$active ${tx("cx_days")}", s.primaryContainer, s.onPrimaryContainer)
            if (record != null && record.value > 0) {
                PeakChip(
                    tx("cx_record_day", mapOf("n" to "${record.value}", "d" to dmy(record.key))),
                    s.tertiaryContainer, s.onTertiaryContainer,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().height(150.dp), verticalAlignment = Alignment.Bottom) {
            for (i in 0 until 5) {
                val ratio = if (maxV > 0) counts[i].toFloat() / maxV else 0f
                val isCur = i == cur
                val tint by animateColorAsState(if (isCur) s.tertiary else s.primary, tween(200))
                Column(
                    Modifier.weight(1f).selPop(isCur && sel != null, 1.06f, TransformOrigin(0.5f, 1f)).m3Clickable(onClick = { sel = if (i == sel) null else i }, bounce = false),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        if (counts[i] > 0) counts[i].toString() else "", fontSize = 10.sp,
                        color = if (isCur) s.tertiary else s.onSurfaceVariant, fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.Medium,
                    )
                    Spacer(Modifier.height(4.dp))
                    val colors = if (isCur) listOf(s.tertiary, s.tertiary.copy(alpha = 0.6f))
                    else listOf(s.primary.copy(alpha = 0.4f + 0.6f * ratio), s.primaryContainer)
                    Box(
                        Modifier.padding(horizontal = 5.dp).fillMaxWidth().height((10f + 100f * ratio * p).dp)
                            .clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(colors)),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(INTENSITY_LABELS[i], fontSize = 10.sp, color = if (isCur) tint else s.onSurfaceVariant, fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            InfoPill("${INTENSITY_LABELS[cur]} ${L.commonPlays}  ·  ${counts[cur]} ${tx("cx_days")}  ·  $pct%")
        }
    }
}

private fun dmy(k: String): String {
    val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(k) ?: return k
    return "${m.groupValues[3]}/${m.groupValues[2]}/${m.groupValues[1]}"
}

/** Top five days by plays. */
@Composable
fun BusiestDays(data: Map<String, Int>) {
    val s = MaterialTheme.colorScheme
    val top = data.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(5)
    if (top.isEmpty()) return
    val maxV = top.first().value
    val p = rememberReveal(900)
    Column(Modifier.fillMaxWidth().chartCard(s, s.tertiaryContainer).padding(16.dp)) {
        top.forEachIndexed { i, e ->
            Row(Modifier.fillMaxWidth().padding(bottom = if (i < top.size - 1) 12.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).background(if (i == 0) s.tertiary else s.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = if (i == 0) s.onTertiary else s.onPrimaryContainer)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(dmy(e.key), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(fmtCompact(e.value), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = if (i == 0) s.tertiary else s.primary)
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(12.dp)).background(s.surfaceContainerHighest)) {
                        val fg = if (i == 0) s.tertiary else s.primary
                        Box(
                            Modifier.fillMaxWidth((e.value.toFloat() / maxV * p).coerceIn(0.02f, 1f)).height(10.dp)
                                .background(Brush.horizontalGradient(listOf(fg.copy(alpha = if (i == 0) 0.7f else 0.55f), fg))),
                        )
                    }
                }
            }
        }
    }
}

/** Weekdays against weekend. Tap a part to see the daily average. */
@Composable
fun WeekendCard(data: Map<Int, Int>) {
    val s = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    var sel by remember { mutableStateOf(-1) }
    val l = L.weekdaysFull
    var wk = 0
    var we = 0
    data.forEach { (d, v) -> if (d >= 6) we += v else wk += v }
    val total = max(wk + we, 1)
    val names = listOf(L.cap("${l.getOrElse(0) { "" }} – ${l.getOrElse(4) { "" }}"), L.cap("${l.getOrElse(5) { "" }} – ${l.getOrElse(6) { "" }}"))
    val sums = listOf(wk, we)
    val days = listOf(5, 2)
    val cols = listOf(s.primary, s.tertiary)
    Column(Modifier.fillMaxWidth().chartCard(s, s.tertiaryContainer).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(20.dp))) {
            for (i in 0 until 2) {
                val segBg by animateColorAsState(cols[i].copy(alpha = if (sel == -1 || sel == i) 1f else 0.4f), tween(220), label = "weekendSeg")
                Box(
                    Modifier.weight(max((sums[i] * 1000.0 / total).roundToInt(), 1).toFloat()).height(28.dp)
                        .padding(end = if (i == 0) 3.dp else 0.dp)
                        .background(segBg)
                        .pointerInput(i) { detectTapGestures { haptic(M3Haptic.Selection); sel = if (sel == i) -1 else i } },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 2) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(names[i], style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
                    Spacer(Modifier.height(2.dp))
                    Text("${pct1(sums[i] * 100.0 / total)}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = cols[i])
                    Text(
                        if (sel == i) tx("ch_per_day", mapOf("n" to fmtCompact((sums[i].toDouble() / days[i]).roundToInt()))) else fmtCompact(sums[i]),
                        style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
