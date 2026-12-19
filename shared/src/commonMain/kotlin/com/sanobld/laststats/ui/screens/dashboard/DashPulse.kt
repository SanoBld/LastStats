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

/** The first card of the dashboard: how the listening goes right now, from the history on the device. */
data class Pulse(
    val today: Int,
    /** Plays of the last 7 days, today included. */
    val week: Int,
    /** Plays of the 7 days before. */
    val lastWeek: Int,
    /** The last 7 days, oldest first, with their plays. */
    val days: List<Pair<LocalDate, Int>>,
    /** Days in a row with at least one play, up to today (or yesterday when nothing played yet today). */
    val streak: Int,
    val topArtist: String?,
    val topArtistPlays: Int,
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

/** Counts the pulse from the history on the device, null when there is none yet. */
internal suspend fun computePulse(tz: TimeZone): Pulse? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
    if (ScrobblesStore.getMeta() == null) return@withContext null
    val today = Clock.System.now().toLocalDateTime(tz).date
    val dayStart = { d: LocalDate -> d.atStartOfDayIn(tz).epochSeconds }
    val from = dayStart(today.minus(STREAK_DAYS, DateTimeUnit.DAY))
    val rows = ScrobblesStore.recordsBetween(from, Clock.System.now().epochSeconds + 1)
    val perDay = HashMap<LocalDate, Int>()
    val weekArtists = HashMap<String, Int>()
    val weekStart = dayStart(today.minus(6, DateTimeUnit.DAY))
    val clock = LocalClock(tz)
    for (r in rows) {
        val d = clock.date(r.ts)
        perDay[d] = (perDay[d] ?: 0) + 1
        if (r.ts >= weekStart && r.artist.isNotEmpty()) weekArtists[r.artist] = (weekArtists[r.artist] ?: 0) + 1
    }
    val days = (6 downTo 0).map { k -> today.minus(k, DateTimeUnit.DAY).let { it to (perDay[it] ?: 0) } }
    val lastWeek = (7..13).sumOf { perDay[today.minus(it, DateTimeUnit.DAY)] ?: 0 }
    var d = if ((perDay[today] ?: 0) > 0) today else today.minus(1, DateTimeUnit.DAY)
    var streak = 0
    while (streak < STREAK_DAYS && (perDay[d] ?: 0) > 0) {
        streak++
        d = d.minus(1, DateTimeUnit.DAY)
    }
    val top = weekArtists.maxByOrNull { it.value }
    Pulse(
        today = perDay[today] ?: 0, week = days.sumOf { it.second }, lastWeek = lastWeek, days = days,
        streak = streak, topArtist = top?.key, topArtistPlays = top?.value ?: 0,
    )
}

/** Loads the pulse and shows it; nothing at all while there is no history on the device. */
@Composable
internal fun DashPulseSection(total: Long, onOpenWeek: () -> Unit) {
    val tz = remember { TimeZone.currentSystemDefault() }
    val revision by ScrobblesStore.revision.collectFlowAsState()
    val pulse by produceState<Pulse?>(null, revision) { value = computePulse(tz) ?: value }
    val p = pulse ?: return
    DashPulseCard(p, total, onOpenWeek)
}

@Composable
internal fun DashPulseCard(p: Pulse, total: Long, onOpenWeek: () -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // ── The week: big number, how it compares, a bar per day ──
        M3PressCard(Modifier.fillMaxWidth(), color = s.primaryContainer, padding = 0.dp, onClick = onOpenWeek) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tx("dash_pulse_week"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, color = s.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                    Icon(Icons.Rounded.ArrowOutward, null, Modifier.size(18.dp), tint = s.onPrimaryContainer.copy(alpha = 0.7f))
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    val shown = remember { Animatable(0f) }
                    LaunchedEffect(p.week) { shown.animateTo(p.week.toFloat(), tween(900, easing = FastOutSlowInEasing)) }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrendChip(p.week, p.lastWeek)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        tx("dash_pulse_today", mapOf("n" to fmtFull(p.today))), style = MaterialTheme.typography.labelLarge,
                        color = s.onPrimaryContainer.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(14.dp))
                WeekBars(p.days, s.primary, s.onPrimaryContainer)
            }
        }
        // ── Three small tiles: streak, artist of the week, next milestone ──
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PulseTile(
                Modifier.weight(1f), s.tertiaryContainer, s.onTertiaryContainer,
                icon = { Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(22.dp), tint = s.tertiary) },
                value = if (p.streak >= STREAK_DAYS) "$STREAK_DAYS+" else fmtFull(p.streak),
                label = if (p.streak == 0) tx("dash_pulse_streak_none") else tx("dash_pulse_streak"),
            )
            val artist = p.topArtist
            PulseTile(
                Modifier.weight(1f), s.secondaryContainer, s.onSecondaryContainer,
                icon = {
                    if (artist != null) {
                        val art by com.sanobld.laststats.ui.components.rememberResolvedImage("artists", artist, "")
                        M3NetImage(url = art, size = 30.dp, seed = artist, shapeIndex = 0)
                    } else {
                        Icon(Icons.Rounded.TrendingFlat, null, Modifier.size(22.dp), tint = s.secondary)
                    }
                },
                value = artist ?: "—",
                label = if (artist != null) tx("dash_pulse_artist", mapOf("n" to fmtFull(p.topArtistPlays))) else tx("dash_pulse_artist_none"),
                onClick = artist?.let { a -> { com.sanobld.laststats.ui.navigation.DetailLauncher.open("artists", a, "") } },
            )
            if (total > 0) {
                val (prev, next) = nextMilestone(total)
                PulseTile(
                    Modifier.weight(1f), s.surfaceContainerHigh, s.onSurface,
                    icon = { Icon(Icons.Rounded.Flag, null, Modifier.size(22.dp), tint = s.primary) },
                    value = fmtCompact(next),
                    label = tx("dash_pulse_goal", mapOf("n" to fmtFull(next - total))),
                    progress = ((total - prev).toFloat() / (next - prev)).coerceIn(0f, 1f),
                )
            }
        }
    }
}

/** "+12 %" in a pill, coloured by the direction. */
@Composable
private fun TrendChip(now: Int, before: Int) {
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
        Text(tx("dash_pulse_vs"), fontSize = 12.sp, color = s.onPrimary.copy(alpha = 0.8f), maxLines = 1)
    }
}

/** Seven rounded bars, today in full colour, each day named underneath; they grow in once. */
@Composable
private fun WeekBars(days: List<Pair<LocalDate, Int>>, accent: Color, ink: Color) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    val max = (days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column {
        Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { i, (_, n) ->
                val last = i == days.lastIndex
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                    Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
                        val h = if (n == 0) 4.dp.toPx() else (size.height * n / max * grow.value).coerceAtLeast(6.dp.toPx())
                        val r = (size.width / 2f).coerceAtMost(10.dp.toPx())
                        drawRoundRect(ink.copy(alpha = 0.08f), Offset.Zero, size, CornerRadius(r, r))
                        drawRoundRect(
                            if (last) accent else accent.copy(alpha = 0.45f),
                            Offset(0f, size.height - h), Size(size.width, h), CornerRadius(r, r),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEachIndexed { i, (d, _) ->
                Text(
                    L.weekdaysShort.getOrElse(d.dayOfWeek.ordinal) { "" }, Modifier.weight(1f),
                    fontSize = 11.sp, color = ink.copy(alpha = if (i == days.lastIndex) 1f else 0.6f),
                    fontWeight = if (i == days.lastIndex) FontWeight.ExtraBold else FontWeight.Medium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1,
                )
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
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
