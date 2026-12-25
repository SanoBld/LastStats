package com.sanobld.laststats.ui.screens.recap

import com.sanobld.laststats.data.repository.ScrobblesRepository
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.RecapKind
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.InsightsEngine
import com.sanobld.laststats.domain.RecapEngine
import com.sanobld.laststats.domain.RecapWindow
import com.sanobld.laststats.ui.screens.charts.GenreTags
import com.sanobld.laststats.ui.screens.charts.InfoPill
import com.sanobld.laststats.ui.screens.charts.chartCard
import com.sanobld.laststats.ui.screens.charts.onColor
import com.sanobld.laststats.ui.screens.charts.paintText
import com.sanobld.laststats.ui.screens.charts.rememberReveal
import com.sanobld.laststats.ui.screens.charts.rememberSelPulse
import com.sanobld.laststats.ui.screens.charts.selPop
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The genres of a recap period, bucket by bucket (hours of the day, days of the week, blocks of the month).
 * [values] is [bucket][tag], in plays: a thicker layer is a genre heard more at that time.
 */
internal class RecapTagStream(
    val labels: List<String>,
    val tags: List<String>,
    val values: List<List<Float>>,
    /** The same buckets written in full ("Tuesday", "12 November"), where there is room for them. */
    val fullLabels: List<String> = labels,
) {
    val totals: List<Float> = values.map { it.sum() }

    /** Share of the period that went to [tag], between 0 and 1. */
    fun share(tag: Int): Double {
        val all = totals.sum().toDouble()
        return if (all > 0.0) values.sumOf { it[tag].toDouble() } / all else 0.0
    }

    /** Bucket where [tag] is the thickest. */
    fun peak(tag: Int): Int = values.indices.maxByOrNull { values[it][tag] } ?: 0
}

/** The highlights of a recap period, read from the local history. */
internal class RecapMoments(
    /** Busiest day (week, month) or busiest 3 hours (day), and its plays. */
    val peakLabel: String,
    val peakCount: Int,
    val peakHour: Int,
    val activeDays: Int,
    val spanDays: Int,
    val topArtist: String?,
    /** Share of the period's plays that went to [topArtist], between 0 and 1. */
    val topShare: Double,
)

/** Extra details of the day, week and month recaps, computed on the device from the saved history. */
internal object RecapDetails {
    private fun span(kind: RecapKind) = when (kind) {
        RecapKind.Day -> 1
        RecapKind.Week -> 7
        RecapKind.Month -> 30
    }

    /** The scrobbles of the period, or null when the history is not on the device (or the period is empty). */
    private suspend fun records(kind: RecapKind, tz: TimeZone): Pair<RecapWindow, List<Scrobble>>? {
        if (ScrobblesStore.getMeta() == null) return null
        val win = RecapEngine.window(kind, Clock.System.now().toEpochMilliseconds(), tz)
        val recs = ScrobblesRepository.playsBetween(win.startSec, win.endSec)
        return if (recs.isEmpty()) null else win to recs
    }

    private fun dayLabel(win: RecapWindow, offset: Int): String =
        L.cap(L.dayLabelNoYear(win.startDate.plus(offset, DateTimeUnit.DAY)))

    suspend fun moments(kind: RecapKind): RecapMoments? {
        val tz = TimeZone.currentSystemDefault()
        val (win, recs) = records(kind, tz) ?: return null
        return withContext(Dispatchers.Default) { momentsOf(kind, win, recs, tz) }
    }

    fun momentsOf(kind: RecapKind, win: RecapWindow, recs: List<Scrobble>, tz: TimeZone): RecapMoments {
        val hours = IntArray(24)
        val days = IntArray(span(kind))
        val artists = HashMap<String, Int>()
        val names = HashMap<String, String>()
        for (r in recs) {
            val dt = Instant.fromEpochSeconds(r.ts).toLocalDateTime(tz)
            hours[dt.hour]++
            val di = win.startDate.daysUntil(dt.date)
            if (di in days.indices) days[di]++
            val k = r.artist.lowercase()
            artists[k] = (artists[k] ?: 0) + 1
            names.getOrPut(k) { r.artist }
        }
        val peakHour = hours.indices.maxByOrNull { hours[it] } ?: 0
        val (label, count) = if (kind == RecapKind.Day) {
            val b = IntArray(8)
            for (h in 0 until 24) b[h / 3] += hours[h]
            val i = b.indices.maxByOrNull { b[it] } ?: 0
            "${i * 3} h – ${(i * 3 + 3) % 24} h" to b[i]
        } else {
            val i = days.indices.maxByOrNull { days[it] } ?: 0
            dayLabel(win, i) to days[i]
        }
        val top = artists.maxByOrNull { it.value }
        return RecapMoments(
            peakLabel = label,
            peakCount = count,
            peakHour = peakHour,
            activeDays = days.count { it > 0 },
            spanDays = span(kind),
            topArtist = top?.let { names[it.key] },
            topShare = if (top != null) top.value.toDouble() / recs.size else 0.0,
        )
    }

    /**
     * The genres of the period over time, from the tags of its 30 most played artists (asked to Last.fm once
     * per artist and kept 7 days, shared with the Charts). Null when there is not enough to draw.
     */
    suspend fun tags(kind: RecapKind, service: LastFmService): RecapTagStream? {
        val tz = TimeZone.currentSystemDefault()
        val (win, recs) = records(kind, tz) ?: return null
        val n = when (kind) {
            RecapKind.Day -> 6
            RecapKind.Week -> 7
            RecapKind.Month -> 6
        }
        val buckets = List(n) { HashMap<String, Int>() }
        val totals = IntArray(n)
        val names = HashMap<String, String>()
        for (r in recs) {
            val dt = Instant.fromEpochSeconds(r.ts).toLocalDateTime(tz)
            val days = win.startDate.daysUntil(dt.date)
            val i = when (kind) {
                RecapKind.Day -> dt.hour / 4
                RecapKind.Week -> days
                RecapKind.Month -> days / 5
            }.coerceIn(0, n - 1)
            val k = r.artist.lowercase()
            buckets[i][k] = (buckets[i][k] ?: 0) + 1
            totals[i]++
            names.getOrPut(k) { r.artist }
        }
        val labels = (0 until n).map { i ->
            when (kind) {
                RecapKind.Day -> "${i * 4}h"
                RecapKind.Week -> L.weekdaysShort.getOrElse(win.startDate.plus(i, DateTimeUnit.DAY).dayOfWeek.ordinal) { "" }
                RecapKind.Month -> win.startDate.plus(i * 5, DateTimeUnit.DAY).let { "${it.dayOfMonth} ${L.months.getOrElse(it.monthNumber) { "" }}" }
            }
        }
        val overall = HashMap<String, Int>()
        for (b in buckets) for ((k, v) in b) overall[k] = (overall[k] ?: 0) + v
        val top = overall.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(30).map { it.key }
        val full = (0 until n).map { i ->
            when (kind) {
                RecapKind.Day -> "${i * 4} h – ${(i * 4 + 4) % 24} h"
                RecapKind.Week -> L.dayLabelNoYear(win.startDate.plus(i, DateTimeUnit.DAY))
                RecapKind.Month -> L.dayMonth(win.startDate.plus(i * 5, DateTimeUnit.DAY))
            }
        }
        val tags = GenreTags.get(top.map { names.getValue(it) }, service)
        return withContext(Dispatchers.Default) { streamOf(labels, buckets, totals, top, tags, fullLabels = full) }
    }

    /**
     * Builds the stream: each bucket is split between the [limit] main genres of the period (from the tags of
     * its [top] artists, keys in lower case), then scaled to the plays of that bucket.
     */
    fun streamOf(
        labels: List<String>,
        buckets: List<Map<String, Int>>,
        totals: IntArray,
        top: List<String>,
        tags: Map<String, List<String>>,
        limit: Int = 6,
        fullLabels: List<String> = labels,
    ): RecapTagStream? {
        val input = LinkedHashMap<Int, List<Pair<Long, List<String>>>>()
        for ((i, b) in buckets.withIndex()) {
            input[i] = top.mapNotNull { k ->
                val plays = b[k] ?: 0
                if (plays > 0) plays.toLong() to (tags[k] ?: emptyList()) else null
            }
        }
        val evo = InsightsEngine.genreEvolution(input, limit)
        if (evo.tags.isEmpty()) return null
        val values = buckets.indices.map { i ->
            val row = evo.years.indexOf(i)
            if (row < 0) List(evo.tags.size) { 0f } else evo.shares[row].map { (it * totals[i]).toFloat() }
        }
        if (values.count { it.sum() > 0f } < 2) return null
        return RecapTagStream(labels, evo.tags, values, fullLabels)
    }
}

/** Colours of the layers: the app's accent in alternating light and deep tones, so neighbours stay apart. */
@Composable
internal fun streamColors(): List<Color> {
    val s = MaterialTheme.colorScheme
    val t = com.sanobld.laststats.ui.theme.accentTones(s)
    return listOf(t[0], t[2], t[4], t[1], t[3], s.tertiary)
}

/** Edges of every layer, in pixels: [top][bucket][tag] and [bottom][bucket][tag]. */
internal class StreamGeometry(val xs: List<Float>, val top: List<List<Float>>, val bottom: List<List<Float>>)

internal fun streamGeometry(stream: RecapTagStream, w: Float, chartTop: Float, chartBottom: Float, padX: Float, progress: Float): StreamGeometry {
    val n = stream.labels.size
    val xs = List(n) { i -> if (n == 1) w / 2f else padX + i * (w - 2f * padX) / (n - 1) }
    val maxT = stream.totals.maxOrNull()?.takeIf { it > 0f } ?: 1f
    val scale = (chartBottom - chartTop) * 0.94f / maxT * progress
    val mid = (chartTop + chartBottom) / 2f
    val top = ArrayList<List<Float>>(n)
    val bottom = ArrayList<List<Float>>(n)
    for (i in 0 until n) {
        var y = mid - stream.totals[i] * scale / 2f
        val t = ArrayList<Float>(stream.tags.size)
        val b = ArrayList<Float>(stream.tags.size)
        for (v in stream.values[i]) {
            t += y
            y += v * scale
            b += y
        }
        top += t
        bottom += b
    }
    return StreamGeometry(xs, top, bottom)
}

/** A smooth band through the points: flat tangents at every bucket, like a stream graph. */
internal fun bandPath(g: StreamGeometry, tag: Int): Path {
    val p = Path()
    val n = g.xs.size
    p.moveTo(g.xs[0], g.top[0][tag])
    for (i in 1 until n) {
        val cx = (g.xs[i - 1] + g.xs[i]) / 2f
        p.cubicTo(cx, g.top[i - 1][tag], cx, g.top[i][tag], g.xs[i], g.top[i][tag])
    }
    p.lineTo(g.xs[n - 1], g.bottom[n - 1][tag])
    for (i in n - 1 downTo 1) {
        val cx = (g.xs[i - 1] + g.xs[i]) / 2f
        p.cubicTo(cx, g.bottom[i][tag], cx, g.bottom[i - 1][tag], g.xs[i - 1], g.bottom[i - 1][tag])
    }
    p.close()
    return p
}

/**
 * "Your tags": the main genres of the period as a stream graph, in the app's colours. Each band is a genre,
 * its thickness how much you listened to it at that time. Tap a band or a genre to follow it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagStreamCard(stream: RecapTagStream, header: Boolean = true) {
    val s = MaterialTheme.colorScheme
    val colors = streamColors()
    var sel by remember(stream) { mutableStateOf<Int?>(null) }
    val p = rememberReveal(1100, stream)
    val pulse = rememberSelPulse(sel)
    val m = rememberTextMeasurer()
    val k = stream.tags.size
    // Each band fades on its own when another one is picked
    val alphas = (0 until k).map { j ->
        animateFloatAsState(if (sel == null || sel == j) 1f else 0.22f, tween(240), label = "band").value
    }
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(16.dp)) {
        if (header) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(s.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Sell, null, Modifier.size(20.dp), tint = s.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tx("rc_tags"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(tx("rc_tags_sub"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
            }
        }
        if (header) Spacer(Modifier.height(12.dp))
        Canvas(
            Modifier.fillMaxWidth().height(210.dp).pointerInput(stream) {
                detectTapGestures { pos ->
                    val padX = 22.dp.toPx()
                    val g = streamGeometry(stream, size.width.toFloat(), 8.dp.toPx(), size.height - 26.dp.toPx(), padX, 1f)
                    val i = g.xs.indices.minByOrNull { abs(g.xs[it] - pos.x) } ?: return@detectTapGestures
                    val hit = (0 until k).firstOrNull { j -> pos.y >= g.top[i][j] - 4f && pos.y <= g.bottom[i][j] + 4f && g.bottom[i][j] - g.top[i][j] > 0.5f }
                    sel = if (hit == null || hit == sel) null else hit
                }
            },
        ) {
            val padX = 22.dp.toPx()
            val chartBottom = size.height - 26.dp.toPx()
            val g = streamGeometry(stream, size.width, 8.dp.toPx(), chartBottom, padX, p)
            // Light guides at every bucket
            for (x in g.xs) drawLine(s.outlineVariant.copy(alpha = 0.25f), Offset(x, 4.dp.toPx()), Offset(x, chartBottom), strokeWidth = 1.dp.toPx())
            for (j in 0 until k) {
                val path = bandPath(g, j)
                drawPath(path, colors[j % colors.size].copy(alpha = alphas[j]))
                drawPath(path, s.surface.copy(alpha = 0.55f * alphas[j]), style = Stroke(1.dp.toPx()))
            }
            sel?.let { j -> drawPath(bandPath(g, j), s.onSurface.copy(alpha = 0.85f * pulse.coerceIn(0f, 1f)), style = Stroke(2.dp.toPx())) }
            // A name inside each band, where it is the widest (only the picked one while one is picked)
            if (p > 0.6f) {
                for (j in 0 until k) {
                    if (sel != null && sel != j) continue
                    val i = stream.peak(j)
                    val thick = g.bottom[i][j] - g.top[i][j]
                    if (thick < 17.dp.toPx()) continue
                    val r = m.measure(stream.tags[j], TextStyle(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, fontFamily = com.sanobld.laststats.ui.theme.CanvasFont.family))
                    if (r.size.width > size.width - 2 * padX) continue
                    val x = g.xs[i].coerceIn(padX + r.size.width / 2f, size.width - padX - r.size.width / 2f)
                    val y = (g.top[i][j] + g.bottom[i][j]) / 2f
                    drawText(r, color = onColor(colors[j % colors.size]), topLeft = Offset(x - r.size.width / 2f, y - r.size.height / 2f))
                }
            }
            val peakAt = sel?.let { stream.peak(it) }
            // Many buckets (12 months, many years): one label out of two, plus the one picked
            val step = if (g.xs.size > 8) 2 else 1
            for ((i, x) in g.xs.withIndex()) {
                val on = peakAt == i
                if (i % step != 0 && !on) continue
                paintText(m, stream.labels[i], Offset(x, size.height - 10.dp.toPx()), if (on) s.primary else s.onSurfaceVariant, 10f, if (on) FontWeight.Black else FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((j, tag) in stream.tags.withIndex()) {
                val on = sel == j
                Row(
                    Modifier.selPop(on, 1.06f).m3Clickable(onClick = { sel = if (on) null else j }, shape = RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
                        .background(if (on) s.primaryContainer else s.surfaceContainerHighest)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).background(colors[j % colors.size], CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(tag, style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (on) s.onPrimaryContainer else s.onSurface, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val pick = sel
        val text = if (pick == null) {
            val main = (0 until k).maxByOrNull { stream.share(it) } ?: 0
            tx("rc_tag_main", mapOf("t" to stream.tags[main], "p" to "${(stream.share(main) * 100).roundToInt()}"))
        } else {
            tx("rc_tag_info", mapOf("t" to stream.tags[pick], "p" to "${(stream.share(pick) * 100).roundToInt()}", "d" to stream.fullLabels.getOrElse(stream.peak(pick)) { "" }))
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { InfoPill(text) }
    }
}
