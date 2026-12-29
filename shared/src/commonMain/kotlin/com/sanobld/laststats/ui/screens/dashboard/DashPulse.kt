package com.sanobld.laststats.ui.screens.dashboard

import com.sanobld.laststats.core.LocalClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.sanobld.laststats.data.local.collectAsState
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import androidx.compose.runtime.collectAsState as collectFlowAsState
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3PressCard
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

/** Periods the activity card can cover, in the order of the settings. */
val PulsePeriods = listOf("7d", "30d", "month", "year")

/** Tiles under the activity card, in the order of the settings. */
val PulseTileIds = listOf("streak", "top_artist", "top_track", "top_album", "milestone", "avg_day", "best_day", "artists")

/** Three tiles a new user sees. */
val DefaultPulseTiles = listOf("streak", "top_artist", "milestone")

/** One bar of the activity card. [future] bars (days or months still to come) are drawn empty. */
data class PulseBar(val label: String, val value: Int, val now: Boolean = false, val future: Boolean = false)

/** The first card of the dashboard: how the listening goes right now, from the history on the device. */
data class Pulse(
    val period: String,
    val today: Int,
    /** Plays of the period, up to now. */
    val total: Int,
    /** Plays of the same stretch of the period before. */
    val before: Int,
    val bars: List<PulseBar>,
    /** Days in a row with at least one play, up to today (or yesterday when nothing played yet today). */
    val streak: Int,
    val topArtist: Pair<String, Int>? = null,
    val topTrack: Triple<String, String, Int>? = null,
    val topAlbum: Triple<String, String, Int>? = null,
    /** Different artists of the period. */
    val artists: Int = 0,
    /** Days of the period so far, today included. */
    val elapsedDays: Int = 1,
    val bestDay: Pair<LocalDate, Int>? = null,
)

/** Milestones the counter heads for: round numbers, closer together at the start. */
internal fun nextMilestone(total: Long): Pair<Long, Long> {
    val step = when {
        total < 1_000 -> 250L
        total < 10_000 -> 1_000L
        total < 50_000 -> 5_000L
        total < 200_000 -> 10_000L
        total < 1_000_000 -> 50_000L
        else -> 100_000L
    }
    val next = (total / step + 1) * step
    return (next - step) to next
}

private const val STREAK_DAYS = 400

/** Same day in another month, kept inside that month (31 → 30, 29 February → 28). */
private fun clampDay(year: Int, month: Int, day: Int): LocalDate {
    val first = LocalDate(year, month, 1)
    val len = first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).dayOfMonth
    return LocalDate(year, month, day.coerceAtMost(len))
}

/** Counts the activity card for [period] from the history on the device, null when there is none yet. */
internal suspend fun computePulse(tz: TimeZone, period: String = "7d"): Pulse? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
    if (ScrobblesStore.getMeta() == null) return@withContext null
    val today = Clock.System.now().toLocalDateTime(tz).date
    // First day of the period and of the period before, and the last day of that earlier stretch
    val (curFrom, prevFrom, prevTo) = when (period) {
        "30d" -> Triple(today.minus(29, DateTimeUnit.DAY), today.minus(59, DateTimeUnit.DAY), today.minus(30, DateTimeUnit.DAY))
        "month" -> {
            val first = LocalDate(today.year, today.monthNumber, 1)
            val prev = first.minus(1, DateTimeUnit.MONTH)
            Triple(first, prev, clampDay(prev.year, prev.monthNumber, today.dayOfMonth))
        }
        "year" -> Triple(LocalDate(today.year, 1, 1), LocalDate(today.year - 1, 1, 1), clampDay(today.year - 1, today.monthNumber, today.dayOfMonth))
        else -> Triple(today.minus(6, DateTimeUnit.DAY), today.minus(13, DateTimeUnit.DAY), today.minus(7, DateTimeUnit.DAY))
    }
    val streakFrom = today.minus(STREAK_DAYS, DateTimeUnit.DAY)
    val readFrom = minOf(prevFrom, streakFrom).atStartOfDayIn(tz).epochSeconds
    val rows = com.sanobld.laststats.data.repository.ScrobblesRepository.playsBetween(readFrom, Clock.System.now().epochSeconds + 1)
    val curStart = curFrom.atStartOfDayIn(tz).epochSeconds
    val clock = LocalClock(tz)
    val perDay = HashMap<LocalDate, Int>()
    val artists = HashMap<String, Int>()
    val tracks = HashMap<Pair<String, String>, Int>()
    val albums = HashMap<Pair<String, String>, Int>()
    for (r in rows) {
        val d = clock.date(r.ts)
        perDay[d] = (perDay[d] ?: 0) + 1
        if (r.ts < curStart || r.artist.isEmpty()) continue
        artists[r.artist] = (artists[r.artist] ?: 0) + 1
        if (r.track.isNotEmpty()) (r.track to r.artist).let { tracks[it] = (tracks[it] ?: 0) + 1 }
        if (r.album.isNotEmpty()) (r.album to r.artist).let { albums[it] = (albums[it] ?: 0) + 1 }
    }
    fun sum(from: LocalDate, to: LocalDate): Int {
        var n = 0
        var d = from
        while (d <= to) { n += perDay[d] ?: 0; d = d.plus(1, DateTimeUnit.DAY) }
        return n
    }
    val bars = when (period) {
        "year" -> (1..12).map { m ->
            val first = LocalDate(today.year, m, 1)
            val last = first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
            PulseBar(L.months.getOrElse(m) { "" }, if (m > today.monthNumber) 0 else sum(first, minOf(last, today)), m == today.monthNumber, m > today.monthNumber)
        }
        "month" -> {
            val len = LocalDate(today.year, today.monthNumber, 1).plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).dayOfMonth
            (1..len).map { day ->
                val d = LocalDate(today.year, today.monthNumber, day)
                PulseBar(day.toString(), perDay[d] ?: 0, d == today, d > today)
            }
        }
        else -> {
            val n = if (period == "30d") 30 else 7
            (n - 1 downTo 0).map { k ->
                val d = today.minus(k, DateTimeUnit.DAY)
                PulseBar(if (n == 7) L.weekdaysShort.getOrElse(d.dayOfWeek.ordinal) { "" } else d.dayOfMonth.toString(), perDay[d] ?: 0, k == 0)
            }
        }
    }
    var d = if ((perDay[today] ?: 0) > 0) today else today.minus(1, DateTimeUnit.DAY)
    var streak = 0
    while (streak < STREAK_DAYS && (perDay[d] ?: 0) > 0) {
        streak++
        d = d.minus(1, DateTimeUnit.DAY)
    }
    val best = perDay.entries.filter { it.key >= curFrom }.maxByOrNull { it.value }
    Pulse(
        period = period, today = perDay[today] ?: 0, total = sum(curFrom, today), before = sum(prevFrom, prevTo), bars = bars,
        streak = streak,
        topArtist = artists.maxByOrNull { it.value }?.let { it.key to it.value },
        topTrack = tracks.maxByOrNull { it.value }?.let { Triple(it.key.first, it.key.second, it.value) },
        topAlbum = albums.maxByOrNull { it.value }?.let { Triple(it.key.first, it.key.second, it.value) },
        artists = artists.size,
        elapsedDays = curFrom.daysUntil(today) + 1,
        bestDay = best?.let { it.key to it.value },
    )
}

/** Loads the activity card and shows it; nothing at all while there is no history on the device. */
@Composable
internal fun DashPulseSection(total: Long, onOpen: (String) -> Unit) {
    val settings = com.sanobld.laststats.AppContainer.instance.settings
    val period by settings.collectAsState(com.sanobld.laststats.data.local.Prefs.pulsePeriod)
    val tiles by settings.collectAsState(com.sanobld.laststats.data.local.Prefs.pulseTiles)
    val tz = remember { TimeZone.currentSystemDefault() }
    val revision by ScrobblesStore.revision.collectFlowAsState()
    val pulse by produceState<Pulse?>(null, revision, period) {
        // Another period: the old numbers are not kept, they would be wrong for a moment
        if (value?.period != period) value = null
        value = computePulse(tz, period) ?: value
    }
    val p = pulse ?: return
    DashPulseCard(p, total, pulseTilesOf(tiles), onOpen = { onOpen(period) })
}

/** The three tiles picked in the settings, filled up with the defaults. */
fun pulseTilesOf(saved: List<String>): List<String> {
    val out = saved.filter { it in PulseTileIds }.take(3).toMutableList()
    for (d in DefaultPulseTiles + PulseTileIds) if (out.size < 3 && d !in out) out.add(d)
    return out
}

/** Title of the activity card for a period. */
fun pulseTitle(period: String): String = when (period) {
    "30d" -> tx("dash_pulse_30d")
    "month" -> tx("dash_pulse_month")
    "year" -> tx("dash_pulse_year")
    else -> tx("dash_pulse_week")
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun DashPulseCard(
    p: Pulse, total: Long, tiles: List<String> = DefaultPulseTiles,
    /** Replaces the title of the period (the page of a friend: it is not about you). */
    title: String? = null,
    onOpen: (() -> Unit)?,
) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // ── The period: big number, how it compares, a bar per day or month ──
        M3PressCard(Modifier.fillMaxWidth(), color = s.primaryContainer, padding = 0.dp, onClick = onOpen) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title ?: pulseTitle(p.period), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, color = s.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                    if (onOpen != null) Icon(Icons.Rounded.ArrowOutward, null, Modifier.size(18.dp), tint = s.onPrimaryContainer.copy(alpha = 0.7f))
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    val shown = remember { Animatable(0f) }
                    LaunchedEffect(p.total) { shown.animateTo(p.total.toFloat(), tween(900, easing = FastOutSlowInEasing)) }
                    Text(
                        fmtFull(shown.value.toLong()), Modifier.padding(end = 8.dp), style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Black, color = s.onPrimaryContainer, maxLines = 1,
                    )
                    Text(
                        L.commonPlays, Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodyMedium,
                        color = s.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                // The pill and today's plays share the line when they fit, today goes below otherwise
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    TrendChip(p.total, p.before, p.period)
                    Text(
                        tx("dash_pulse_today", mapOf("n" to fmtFull(p.today))), style = MaterialTheme.typography.labelLarge,
                        color = s.onPrimaryContainer.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(14.dp))
                PeriodBars(p.bars, s.primary, s.onPrimaryContainer)
            }
        }
        // ── Three tiles picked in the settings ──
        val colours = listOf(
            Triple(s.tertiaryContainer, s.onTertiaryContainer, s.tertiary),
            Triple(s.secondaryContainer, s.onSecondaryContainer, s.secondary),
            Triple(s.surfaceContainerHigh, s.onSurface, s.primary),
        )
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.take(3).forEachIndexed { i, id ->
                val (bg, fg, accent) = colours[i % 3]
                PulseTileFor(id, p, total, Modifier.weight(1f), bg, fg, accent)
            }
        }
    }
}

/** One tile of the activity card, by its id. */
@Composable
private fun PulseTileFor(id: String, p: Pulse, total: Long, modifier: Modifier, bg: Color, fg: Color, accent: Color) {
    val icon: (ImageVector) -> (@Composable () -> Unit) = { v -> { Icon(v, null, Modifier.size(22.dp), tint = accent) } }
    @Composable
    fun picture(type: String, name: String, artist: String): @Composable () -> Unit = {
        val art by com.sanobld.laststats.ui.components.rememberResolvedImage(type, name, artist)
        M3NetImage(url = art, size = 30.dp, seed = name + artist, shapeIndex = 0, label = name)
    }
    val open = com.sanobld.laststats.ui.navigation.DetailLauncher
    val none = tx("dash_pulse_artist_none")
    when (id) {
        "streak" -> PulseTile(
            modifier, bg, fg, icon(Icons.Rounded.LocalFireDepartment),
            value = if (p.streak >= STREAK_DAYS) "$STREAK_DAYS+" else fmtFull(p.streak),
            label = if (p.streak == 0) tx("dash_pulse_streak_none") else tx("dash_pulse_streak"),
        )
        "top_artist" -> {
            val a = p.topArtist
            PulseTile(
                modifier, bg, fg, if (a != null) picture("artists", a.first, "") else icon(Icons.Rounded.Mic),
                value = a?.first ?: "—", label = if (a != null) tx("dash_tile_artist", mapOf("n" to fmtFull(a.second))) else none,
                onClick = a?.let { { open.open("artists", it.first, "") } },
            )
        }
        "top_track" -> {
            val t = p.topTrack
            PulseTile(
                modifier, bg, fg, if (t != null) picture("tracks", t.first, t.second) else icon(Icons.Rounded.MusicNote),
                value = t?.first ?: "—", label = if (t != null) tx("dash_tile_track", mapOf("n" to fmtFull(t.third))) else none,
                onClick = t?.let { { open.open("tracks", it.first, it.second) } },
            )
        }
        "top_album" -> {
            val a = p.topAlbum
            PulseTile(
                modifier, bg, fg, if (a != null) picture("albums", a.first, a.second) else icon(Icons.Rounded.Album),
                value = a?.first ?: "—", label = if (a != null) tx("dash_tile_album", mapOf("n" to fmtFull(a.third))) else none,
                onClick = a?.let { { open.open("albums", it.first, it.second) } },
            )
        }
        "milestone" -> {
            val (prev, next) = nextMilestone(total.coerceAtLeast(0))
            PulseTile(
                modifier, bg, fg, icon(Icons.Rounded.Flag),
                value = fmtCompact(next),
                label = tx("dash_pulse_goal", mapOf("n" to fmtFull(next - total))),
                progress = ((total - prev).toFloat() / (next - prev)).coerceIn(0f, 1f),
            )
        }
        "avg_day" -> {
            val v = p.total.toDouble() / p.elapsedDays.coerceAtLeast(1)
            PulseTile(
                modifier, bg, fg, icon(Icons.Rounded.Speed),
                value = if (v >= 10) fmtFull(kotlin.math.round(v).toLong()) else (kotlin.math.round(v * 10) / 10.0).toString(),
                label = tx("dash_tile_avg"),
            )
        }
        "best_day" -> {
            val b = p.bestDay
            PulseTile(
                modifier, bg, fg, icon(Icons.Rounded.EmojiEvents),
                value = b?.let { "${it.first.dayOfMonth} ${L.months.getOrElse(it.first.monthNumber) { "" }}" } ?: "—",
                label = if (b != null) tx("dash_tile_best", mapOf("n" to fmtFull(b.second))) else none,
            )
        }
        "artists" -> PulseTile(
            modifier, bg, fg, icon(Icons.Rounded.Groups),
            value = fmtFull(p.artists), label = tx("dash_tile_artists"),
        )
    }
}

/** "+12 %" in a pill, coloured by the direction. */
@Composable
private fun TrendChip(now: Int, before: Int, period: String) {
    val s = MaterialTheme.colorScheme
    val (icon, text) = when {
        before == 0 && now == 0 -> Icons.Rounded.TrendingFlat to "="
        before == 0 -> Icons.Rounded.TrendingUp to tx("dash_pulse_new")
        else -> {
            val pct = ((now - before) * 100.0 / before).let { kotlin.math.round(it).toInt() }
            when {
                pct > 0 -> Icons.Rounded.TrendingUp to "+$pct %"
                pct < 0 -> Icons.Rounded.TrendingDown to "$pct %"
                else -> Icons.Rounded.TrendingFlat to "="
            }
        }
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(s.primary).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = s.onPrimary)
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = s.onPrimary, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        Text(tx(if (period == "7d") "dash_pulse_vs" else "dash_pulse_vs_$period"), fontSize = 12.sp, color = s.onPrimary.copy(alpha = 0.8f), maxLines = 1)
    }
}

/**
 * Rounded bars, the current day or month in full colour, those still to come left empty. With many
 * bars (a month) the labels thin out so they stay readable. They grow in once.
 */
@Composable
private fun PeriodBars(bars: List<PulseBar>, accent: Color, ink: Color) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    val max = (bars.maxOfOrNull { it.value } ?: 0).coerceAtLeast(1)
    val many = bars.size > 12
    val gap = when {
        bars.size > 20 -> 2.dp
        many -> 4.dp
        else -> 8.dp
    }
    // Labels: all of them up to 12 bars, otherwise one in five (and the current one)
    val every = if (many) 5 else 1
    Column {
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            val g = gap.toPx()
            val w = (size.width - g * (bars.size - 1)) / bars.size
            val r = (w / 2f).coerceAtMost(10.dp.toPx())
            bars.forEachIndexed { i, b ->
                val x = i * (w + g)
                drawRoundRect(ink.copy(alpha = if (b.future) 0.04f else 0.08f), Offset(x, 0f), Size(w, size.height), CornerRadius(r, r))
                if (b.future) return@forEachIndexed
                val h = if (b.value == 0) minOf(4.dp.toPx(), w) else (size.height * b.value / max * grow.value).coerceAtLeast(minOf(6.dp.toPx(), size.height))
                drawRoundRect(
                    if (b.now) accent else accent.copy(alpha = 0.45f),
                    Offset(x, size.height - h), Size(w, h), CornerRadius(r, r),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            bars.forEachIndexed { i, b ->
                val shown = !many || b.now || (i % every == 0 && bars.withIndex().none { (j, o) -> o.now && kotlin.math.abs(j - i) in 1..2 })
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (shown) {
                        Text(
                            b.label, fontSize = 11.sp, softWrap = false, maxLines = 1,
                            color = ink.copy(alpha = if (b.now) 1f else 0.6f),
                            fontWeight = if (b.now) FontWeight.ExtraBold else FontWeight.Medium,
                            modifier = Modifier.wrapContentWidth(unbounded = true),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PulseTile(
    modifier: Modifier, bg: Color, fg: Color, icon: @Composable () -> Unit, value: String, label: String,
    progress: Float? = null, onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxHeight().clip(shape).background(bg)
            .then(if (onClick != null) Modifier.m3Clickable(onClick = onClick, shape = shape) else Modifier)
            .padding(12.dp),
    ) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.CenterStart) { icon() }
        Spacer(Modifier.height(8.dp))
        // A long name (a track, an album) gets two smaller lines instead of being cut after a few letters
        val long = value.length > 9
        Text(
            value, style = if (long) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black, color = fg, maxLines = if (long) 2 else 1, overflow = TextOverflow.Ellipsis,
            lineHeight = if (long) 17.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
        )
        Text(label, fontSize = 11.sp, lineHeight = 13.sp, color = fg.copy(alpha = 0.75f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (progress != null) {
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(fg.copy(alpha = 0.12f))) {
                Box(
                    Modifier.fillMaxWidth(progress).fillMaxHeight().clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), MaterialTheme.colorScheme.primary))),
                )
            }
        }
    }
}
