package com.sanobld.laststats.ui.screens.detail

import androidx.compose.runtime.key
import com.sanobld.laststats.ui.theme.M3Reveal
import com.sanobld.laststats.ui.theme.M3Motion
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import com.sanobld.laststats.core.LocalClock
import androidx.compose.foundation.Canvas
import com.sanobld.laststats.ui.components.Glued
import com.sanobld.laststats.ui.components.GluedButtons
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.data.remote.ConcertService
import com.sanobld.laststats.AppContainer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.remote.ArtistEvent
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.data.model.Period
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** How long one point of the trend chart lasts. */
enum class TrendUnit { Day, Week, Month }

/**
 * Plays of one item over the period chosen on the page, in equal slices: days for a week or a month,
 * weeks for 3 months to a year, and for "all time" days, weeks or months depending on how long the item has been played.
 * [first] is the first day of the first slice and [endDay] the last day shown.
 */
data class ItemTrend(
    val unit: TrendUnit,
    val buckets: List<Int>,
    val first: LocalDate,
    val endDay: LocalDate,
    val period: Period,
) {
    val total: Int get() = buckets.sum()

    /** First day of the slice [i]. */
    fun dayOf(i: Int): LocalDate = when (unit) {
        TrendUnit.Day -> first.plus(i, DateTimeUnit.DAY)
        TrendUnit.Week -> first.plus(i * 7, DateTimeUnit.DAY)
        TrendUnit.Month -> first.plus(i, DateTimeUnit.MONTH)
    }

    companion object {
        private const val MAX_MONTHS = 240

        private fun key(s: String) = s.trim().lowercase()

        /**
         * Null when the device has no history, or (for "all time") the item was played less than twice in it.
         * For a fixed period the chart is still built with no plays, so it does not disappear while the
         * person switches between periods.
         */
        suspend fun of(type: String, name: String, artist: String, period: Period): ItemTrend? {
            val last = ScrobblesStore.lastCachedTimestamp()
            if (last <= 0L) return null
            val tz = TimeZone.currentSystemDefault()
            // Fixed periods end today, like the Last.fm periods of the plays shown above the chart
            val nowTs = com.sanobld.laststats.core.nowSeconds()
            val end = if (period == Period.Overall) last else maxOf(last, nowTs)
            val endDay = Instant.fromEpochSeconds(end).toLocalDateTime(tz).date
            val n = key(name)
            val a = key(artist)
            // A long history repeats the same names: each spelling is cleaned once
            val keys = HashMap<String, String>()
            fun k(s: String) = keys.getOrPut(s) { key(s) }

            fun hit(s: com.sanobld.laststats.data.model.Scrobble): Boolean = when (type) {
                "artists" -> k(s.artist) == n
                "albums" -> k(s.album) == n && k(s.artist) == a
                else -> k(s.track) == n && k(s.artist) == a
            }

            val days = period.days
            if (days != null) {
                val unit = if (days <= 31) TrendUnit.Day else TrendUnit.Week
                val step = if (unit == TrendUnit.Day) 1 else 7
                val count = if (unit == TrendUnit.Day) days else (days + 6) / 7
                // Slices are aligned on the last day, so the newest slice is complete
                val first = endDay.plus(-(count * step - 1), DateTimeUnit.DAY)
                val fromTs = first.atStartOfDayIn(tz).epochSeconds
                val counts = IntArray(count)
                val clock = LocalClock(tz)
                for (s in com.sanobld.laststats.data.repository.ScrobblesRepository.playsBetween(fromTs, end + 1)) {
                    if (!hit(s)) continue
                    val d = clock.date(s.ts)
                    counts[(first.daysUntil(d) / step).coerceIn(0, count - 1)]++
                }
                return ItemTrend(unit, counts.toList(), first, endDay, period)
            }

            // All time: from the first saved play of the item
            val hits = ArrayList<LocalDate>()
            val clock = LocalClock(tz)
            for (s in com.sanobld.laststats.data.repository.ScrobblesRepository.playsBetween(1L, end + 1)) {
                if (hit(s)) hits.add(clock.date(s.ts))
            }
            if (hits.size < 2) return null
            val firstHit = hits.minOrNull() ?: return null
            val span = firstHit.daysUntil(endDay) + 1
            return when {
                span <= 120 -> {
                    val counts = IntArray(span)
                    for (d in hits) counts[firstHit.daysUntil(d).coerceIn(0, span - 1)]++
                    ItemTrend(TrendUnit.Day, counts.toList(), firstHit, endDay, period)
                }
                span <= 730 -> {
                    val count = (span + 6) / 7
                    val counts = IntArray(count)
                    for (d in hits) counts[(firstHit.daysUntil(d) / 7).coerceIn(0, count - 1)]++
                    ItemTrend(TrendUnit.Week, counts.toList(), firstHit, endDay, period)
                }
                else -> {
                    val first = LocalDate(firstHit.year, firstHit.monthNumber, 1)
                    val count = (first.monthsUntil(endDay) + 1).coerceIn(2, MAX_MONTHS)
                    // With more months than the cap, the oldest ones are left out
                    val start = first.plus(first.monthsUntil(endDay) + 1 - count, DateTimeUnit.MONTH)
                    val counts = IntArray(count)
                    for (d in hits) {
                        val i = start.monthsUntil(d)
                        if (i in 0 until count) counts[i]++
                    }
                    ItemTrend(TrendUnit.Month, counts.toList(), start, endDay, period)
                }
            }
        }
    }
}

/** A round top for the Y axis, even so its half is a whole number (1, 2, 5, 10, 20…). */
private fun niceTop(max: Int): Int {
    val half = (max + 1) / 2
    var unit = 1
    while (true) {
        for (m in intArrayOf(1, 2, 5)) if (unit * m >= half) return (unit * m * 2).coerceAtLeast(2)
        unit *= 10
    }
}

/** Title row shared by the cards of this file. */
@Composable
private fun CardTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String?) {
    val s = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = s.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = s.onSurface)
            if (!sub.isNullOrEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlainCard(content: @Composable () -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(s.surfaceContainer)
            .padding(18.dp),
    ) { content() }
}

/** Area chart of the person's own plays of the item over the chosen period. Hidden without data. */
@Composable
fun TrendCard(model: DetailModel) {
    val t = model.trend ?: return
    val s = MaterialTheme.colorScheme
    PlainCard {
        CardTitle(
            Icons.Rounded.ShowChart,
            tx("dt_trend_t"),
            "${tx("dt_trend_plays", mapOf("n" to fmtFull(t.total.toLong())))} · ${t.period.label}",
        )
        Spacer(Modifier.height(12.dp))
        val line = s.primary
        val fill = s.primary.copy(alpha = 0.16f)
        val grid = s.outlineVariant.copy(alpha = 0.5f)
        val top = niceTop(t.buckets.maxOrNull() ?: 0)
        fun dayText(d: LocalDate): String = "${d.dayOfMonth} ${L.months.getOrElse(d.monthNumber) { "" }}"
        fun monthText(d: LocalDate): String = "${L.months.getOrElse(d.monthNumber) { "" }} ${d.year % 100}"
        fun bucketText(i: Int): String {
            val d = t.dayOf(i)
            return when (t.unit) {
                // The reading under the finger has room: names in full ("12 novembre 2026", "Novembre 2026")
                TrendUnit.Day -> "${L.dayMonth(d)} ${d.year}"
                TrendUnit.Week -> tx("dt_trend_week", mapOf("d" to "${L.dayMonth(d)} ${d.year}"))
                TrendUnit.Month -> "${L.cap(L.monthsFull.getOrElse(d.monthNumber) { "" })} ${d.year}"
            }
        }
        // Week under the finger (null: none). A press or a slide picks it.
        var sel by remember { mutableStateOf<Int?>(null) }
        val n = t.buckets.size
        fun indexAt(x: Float, width: Float): Int =
            ((x / width.coerceAtLeast(1f)) * (n - 1)).roundToInt().coerceIn(0, n - 1)

        // What the finger points at, or the best slice when nothing is touched
        val shownIndex = (sel ?: t.buckets.indices.maxByOrNull { t.buckets[it] } ?: 0).coerceIn(0, n - 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                bucketText(shownIndex),
                style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                tx("dt_trend_plays", mapOf("n" to fmtFull(t.buckets[shownIndex].toLong()))),
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = if (sel != null) s.primary else s.onSurface,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(120.dp)) {
            // Y axis: plays per week at the top, middle and bottom guide lines
            Column(
                Modifier.width(30.dp).fillMaxHeight().padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                for (v in listOf(top, top / 2, 0)) {
                    Text("$v", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant, maxLines = 1)
                }
            }
            Canvas(
                Modifier.weight(1f).fillMaxHeight()
                    .pointerInput(n) {
                        detectTapGestures(onPress = { o ->
                            sel = indexAt(o.x, size.width.toFloat())
                            tryAwaitRelease()
                            sel = null
                        })
                    }
                    .pointerInput(n) {
                        detectHorizontalDragGestures(
                            onDragStart = { o -> sel = indexAt(o.x, size.width.toFloat()) },
                            onDragEnd = { sel = null },
                            onDragCancel = { sel = null },
                        ) { change, _ ->
                            change.consume()
                            sel = indexAt(change.position.x, size.width.toFloat())
                        }
                    },
            ) {
                val stepX = size.width / (n - 1).coerceAtLeast(1)
                val pad = 6.dp.toPx()
                val h = size.height - pad * 2
                fun y(v: Int) = pad + h * (1f - v.toFloat() / top.coerceAtLeast(1))
                for (k in 0..2) {
                    val gy = pad + h * k / 2f
                    drawLine(grid, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
                }
                val path = Path()
                t.buckets.forEachIndexed { i, v ->
                    val x = i * stepX
                    if (i == 0) path.moveTo(x, y(v)) else {
                        val px = (i - 1) * stepX
                        val mid = (px + x) / 2f
                        path.cubicTo(mid, y(t.buckets[i - 1]), mid, y(v), x, y(v))
                    }
                }
                val area = Path().apply {
                    addPath(path)
                    lineTo(size.width, pad + h)
                    lineTo(0f, pad + h)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(fill, fill.copy(alpha = 0f))))
                drawPath(path, line, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                val si = sel
                if (si != null) {
                    // Guide line and dot on the touched week
                    val x = si * stepX
                    drawLine(line.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5.dp.toPx())
                    drawCircle(line, radius = 6.dp.toPx(), center = Offset(x, y(t.buckets[si])))
                    drawCircle(Color.White, radius = 2.5.dp.toPx(), center = Offset(x, y(t.buckets[si])))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // Dates under the chart: start, two points in between and end of the period shown
        Row(Modifier.fillMaxWidth().padding(start = 30.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            for (k in 0..3) {
                val i = ((n - 1) * k / 3f).roundToInt().coerceIn(0, n - 1)
                val d = t.dayOf(i)
                Text(
                    if (t.unit == TrendUnit.Day) dayText(d) else monthText(d),
                    style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(tx("dt_trend_note2"), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant.copy(alpha = 0.8f))
    }
}

/**
 * Concerts of the artist: upcoming ones from OpenAgenda (near the picked town first, with booking) and from
 * MusicBrainz (worldwide). Also the way to the Concerts page.
 */
@Composable
fun EventsCard(model: DetailModel, nav: NavController) {
    val ev = model.events?.takeIf { !it.isEmpty }
    val shows = model.shows.orEmpty()
    val s = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    var city by remember { mutableStateOf(ConcertService.city(settings)) }
    var askCity by remember { mutableStateOf(false) }
    var all by remember { mutableStateOf(false) }
    // The town may have been changed on the Concerts page
    LaunchedEffect(nav.stack.size) {
        val town = ConcertService.city(settings)
        if (town != city) {
            city = town
            model.loadShows()
        }
    }
    // MusicBrainz knows other countries: its dates are added when OpenAgenda has none that day
    val taken = shows.mapTo(HashSet()) { it.date }
    val others = ev?.upcoming.orEmpty().filter { it.date !in taken }
    val upcoming = shows.size + others.size
    // With nothing coming, the latest past ones
    val old = if (upcoming > 0) emptyList() else ev?.past.orEmpty().take(3)
    val sub = listOfNotNull(
        upcoming.takeIf { it > 0 }?.let { tx("dt_events_upcoming", mapOf("n" to "$it")) },
        ev?.past?.size?.takeIf { it > 0 }?.let { tx("dt_events_past", mapOf("n" to "$it")) },
    ).joinToString(" · ")
    PlainCard {
        CardTitle(Icons.Rounded.Event, tx("dt_events_t"), sub)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().animateContentSize(tween(350, easing = M3Motion.Emphasized))) {
            var i = 0
            fun next() = 120 + 70 * (i++).coerceAtMost(8)
            for (show in if (all) shows.take(30) else shows.take(3)) {
                key(show.id) { M3Reveal(delayMs = next()) { ShowRow(show, nav) } }
            }
            for (e in others.take(if (all) 30 else (3 - shows.size).coerceAtLeast(0))) {
                key(e.url, e.date) { M3Reveal(delayMs = next()) { EventRow(e) } }
            }
            for (e in old) key(e.url, e.date) { M3Reveal(delayMs = next()) { EventRow(e) } }
        }
        if (upcoming == 0 && old.isEmpty()) {
            Text(tx("dt_events_none"), style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        GluedButtons(
            listOfNotNull(
                if (upcoming > 3) Glued(tx(if (all) "dt_events_less" else "dt_events_more"), Icons.Rounded.ExpandMore) { all = !all } else null,
                Glued(city?.takeUnless { ConcertService.isHere(it) }?.name ?: tx("dt_city_t"), Icons.Rounded.Place) { askCity = true },
                Glued(tx("dt_concerts_t"), Icons.Rounded.LibraryMusic, main = true) { openConcerts(model.service, nav) },
                ev?.let { Glued("MusicBrainz", Icons.Rounded.OpenInNew) { M3Overlay.openUrl(it.allUrl) } },
            ),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            listOfNotNull(tx("dt_concerts_src").takeIf { shows.isNotEmpty() }, tx("dt_events_src").takeIf { ev != null }).joinToString("\n"),
            style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant.copy(alpha = 0.8f),
        )
    }
    if (askCity) CityDialog(onDismiss = { askCity = false }) { c ->
        ConcertService.setCity(settings, c)
        city = c
        askCity = false
        model.loadShows()
    }
}

@Composable
private fun EventRow(e: ArtistEvent) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .m3Clickable({ M3Overlay.openUrl(e.url) }, shape = RoundedCornerShape(16.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Date block like a calendar page: month on top, day under it
        Column(Modifier.widthIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val d = e.date
            Text(
                (if (d != null) L.months.getOrElse(d.monthNumber) { "" } else "—").uppercase(),
                style = MaterialTheme.typography.labelMedium, color = s.primary, fontWeight = FontWeight.Bold,
            )
            Text(if (d != null) "${d.dayOfMonth}" else "", fontSize = 24.sp, fontWeight = FontWeight.Medium, color = s.onSurface)
            if (d != null) Text("${d.year}", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                e.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                textDecoration = if (e.cancelled) TextDecoration.LineThrough else null,
            )
            val where = listOf(e.place, e.city).filter { it.isNotEmpty() }.distinct().joinToString(", ")
            if (where.isNotEmpty()) {
                Text(where, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (e.cancelled) Text(tx("dt_events_cancelled"), style = MaterialTheme.typography.labelSmall, color = s.error)
        }
    }
}
