package com.sanobld.laststats.ui.screens.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtPercent
import com.sanobld.laststats.core.nowSeconds
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.ArtistIndex
import com.sanobld.laststats.domain.Discovery
import com.sanobld.laststats.domain.ForgottenArtist
import com.sanobld.laststats.domain.GenreEvolution
import com.sanobld.laststats.domain.InsightsEngine
import com.sanobld.laststats.domain.Loyalty
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.theme.isDarkColor
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** The personal insights of one period of the charts. [year] null is all time. */
internal class ChartInsights(
    val year: Int?,
    val grid: IntArray,
    val discovery: Discovery,
    val loyalty: Loyalty,
    val forgotten: List<ForgottenArtist>,
)

/**
 * Builds the insights from the local history. The artist index is built once per change of the history
 * ([ScrobblesStore.revision]) and shared by the charts and "you against you".
 */
internal object InsightsLoader {
    private val lock = Mutex()
    private var builtFor = -1L
    private var index: ArtistIndex? = null

    suspend fun index(): ArtistIndex = lock.withLock {
        val rev = ScrobblesStore.revision.value
        index?.takeIf { builtFor == rev }?.let { return@withLock it }
        val byYear = LinkedHashMap<Int, List<Scrobble>>()
        for (y in ScrobblesStore.getCachedYears()) byYear[y] = ScrobblesStore.getRecords(y).orEmpty()
        val built = withContext(Dispatchers.Default) { InsightsEngine.buildIndex(byYear) }
        index = built
        builtFor = rev
        built
    }

    /** Null when the device has no history yet. [year] 0 is all time. */
    suspend fun load(year: Int): ChartInsights? {
        val idx = index()
        if (idx.total == 0) return null
        val y = if (year == 0) null else year
        val lists = if (y == null) ScrobblesStore.getCachedYears().map { ScrobblesStore.getRecords(it).orEmpty() }
        else listOf(ScrobblesStore.getRecords(y).orEmpty())
        return withContext(Dispatchers.Default) {
            val tz = TimeZone.currentSystemDefault()
            ChartInsights(
                year = y,
                grid = InsightsEngine.hourWeekGrid(lists.asSequence().flatten().asIterable(), tz),
                discovery = InsightsEngine.discovery(idx, y, tz),
                loyalty = InsightsEngine.loyalty(idx, y),
                forgotten = InsightsEngine.forgotten(idx, nowSeconds()),
            )
        }
    }

    /**
     * Genres year by year, from the tags of the top artists of each year (last 10 years at most).
     * Null with less than two years. Tags are asked to Last.fm once per artist and kept 7 days.
     */
    suspend fun genres(service: LastFmService): GenreEvolution? {
        val idx = index()
        val years = idx.years.takeLast(10)
        if (years.size < 2) return null
        val tops = years.associateWith { idx.top(it, 12) }
        val names = tops.values.flatten().map { it.first.name }.distinctBy { it.lowercase() }
        val tags = GenreTags.get(names, service)
        val input = tops.mapValues { (_, top) -> top.map { (a, plays) -> plays.toLong() to (tags[a.name.lowercase()] ?: emptyList()) } }
        val evo = withContext(Dispatchers.Default) { InsightsEngine.genreEvolution(input) }
        return evo.takeIf { it.years.size >= 2 && it.tags.isNotEmpty() }
    }
}

/** Top tags of artists, kept on the device in one cache entry (see the "genre_tags" lifetime in DataCache). */
private object GenreTags {
    private const val KEY = "genre_tags_v1"
    private val lock = Mutex()

    suspend fun get(names: List<String>, service: LastFmService): Map<String, List<String>> = lock.withLock {
        val known = HashMap<String, List<String>>()
        (DataCache.get(KEY) as? JsonObject)?.forEach { (k, v) ->
            known[k] = (v as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        }
        val missing = names.filter { !known.containsKey(it.lowercase()) }
        if (missing.isNotEmpty()) {
            val gate = Semaphore(4)
            val fetched = coroutineScope {
                missing.map { n ->
                    async { gate.withPermit { n to runCatching { service.getArtistTopTags(n).map { it.name } }.getOrDefault(emptyList()) } }
                }.awaitAll()
            }
            // An empty answer (no network) is not kept, so it is asked again next time
            var changed = false
            for ((n, t) in fetched) if (t.isNotEmpty()) {
                known[n.lowercase()] = t.take(8)
                changed = true
            }
            if (changed) {
                DataCache.set(KEY, buildJsonObject { for ((k, v) in known) put(k, JsonArray(v.map { JsonPrimitive(it) })) })
            }
        }
        known
    }
}

private fun monthYear(ts: Long): String {
    val d = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${L.months.getOrElse(d.monthNumber) { "" }} ${d.year}"
}

// ── Hour × weekday ──────────────────────────────────────────────────────────

/** Plays by weekday and hour, as a grid of cells: the darker, the more you listen then. */
@Composable
/** [share] is the picture for the share sheet: no tap, no hint. */
internal fun HourWeekHeatmap(grid: IntArray, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val days = L.weekdaysShort
    val max = grid.maxOrNull() ?: 0
    val peak = grid.indices.maxByOrNull { grid[it] } ?: 0
    var sel by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tx("ins_heat_card"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            if (max > 0) PeakChip("🔥 ${days.getOrElse(peak / 24) { "" }} ${peak % 24}h", s.tertiaryContainer, s.onTertiaryContainer)
        }
        Spacer(Modifier.height(12.dp))
        val labelW = 36.dp
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(labelW))
            for (h in listOf(0, 6, 12, 18)) {
                Text("${h}h", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(4.dp))
        for (d in 0 until 7) {
            Row(Modifier.fillMaxWidth().padding(vertical = 1.5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    days.getOrElse(d) { "" }, Modifier.width(labelW), style = MaterialTheme.typography.labelSmall,
                    color = s.onSurfaceVariant, fontWeight = FontWeight.SemiBold, maxLines = 1,
                )
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (h in 0 until 24) {
                        val i = d * 24 + h
                        val v = grid[i]
                        val a = if (max > 0) v.toFloat() / max else 0f
                        val bg = when {
                            sel == i -> s.tertiary
                            v == 0 -> s.surfaceContainerHighest.copy(alpha = 0.6f)
                            else -> s.primary.copy(alpha = 0.18f + 0.82f * a)
                        }
                        val cell = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(3.dp)).background(bg)
                        Box(if (share) cell else cell.m3Clickable(onClick = { sel = if (sel == i) null else i }, shape = RoundedCornerShape(3.dp)))
                    }
                }
            }
        }
        if (share) return@Column
        Spacer(Modifier.height(10.dp))
        val picked = sel
        Text(
            if (picked != null) tx("ins_heat_cell", mapOf("d" to days.getOrElse(picked / 24) { "" }, "h" to "${picked % 24}", "n" to fmtCompact(grid[picked])))
            else tx("ins_heat_hint"),
            style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant,
        )
    }
}

// ── Discovery and loyalty ───────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiscoveryCard(d: Discovery, l: Loyalty) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(16.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipStat(tx("ins_new_artists"), fmtCompact(d.total))
            ChipStat(tx("ins_artists"), fmtCompact(l.artists))
            ChipStat(tx("ins_top10"), "${fmtPercent(l.top10Share * 100)} %")
        }
        if (l.topArtist != null && l.plays > 0) {
            Spacer(Modifier.height(10.dp))
            Text(
                tx("ins_top_artist_share", mapOf("a" to l.topArtist, "p" to fmtPercent(l.topArtistShare * 100))),
                style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant,
            )
        }
        val buckets = d.buckets
        if (buckets.isNotEmpty() && buckets.any { it.second > 0 }) {
            Spacer(Modifier.height(14.dp))
            Text(tx("ins_new_by_period"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            val max = buckets.maxOf { it.second }.coerceAtLeast(1)
            val best = buckets.maxByOrNull { it.second }?.first
            val months = buckets.size == 12 && buckets.first().first == 1
            Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                for ((k, v) in buckets) {
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        if (v > 0) Text(fmtCompact(v), fontSize = 9.sp, color = s.onSurfaceVariant, maxLines = 1)
                        // The bar takes at most 85 % of the height, so the number above it always fits
                        val frac = (v.toFloat() / max).coerceIn(0.03f, 1f) * 0.85f
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(frac)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (k == best) s.tertiary else s.primary.copy(alpha = 0.75f)),
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((k, _) in buckets) {
                    val label = if (months) L.months.getOrElse(k) { "" }.take(3) else if (buckets.size > 6) "'${(k % 100).toString().padStart(2, '0')}" else "$k"
                    Text(label, Modifier.weight(1f), fontSize = 9.sp, color = s.onSurfaceVariant, maxLines = 1, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        if (d.firstYear) {
            Spacer(Modifier.height(10.dp))
            Text(tx("ins_first_year_note"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
        }
    }
}

// ── Forgotten artists ───────────────────────────────────────────────────────

@Composable
/** [share] is the picture for the share sheet: the first 10, without links or the "show all" button. */
internal fun ForgottenCard(list: List<ForgottenArtist>, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    var all by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(vertical = 8.dp)) {
        val shown = if (share) list.take(10) else if (all) list else list.take(6)
        for ((i, a) in shown.withIndex()) {
            val row = Modifier.fillMaxWidth()
            Row(
                (if (share) row else row.m3Clickable(onClick = { DetailLauncher.open("artists", a.name, "") }, shape = RoundedCornerShape(20.dp)))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(s.primaryContainer), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = s.onPrimaryContainer, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        tx("ins_forgot_line", mapOf("n" to fmtCompact(a.plays), "y" to "${a.peakYear}", "d" to monthYear(a.lastTs))),
                        style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, maxLines = 2,
                    )
                }
                if (!share) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = s.onSurfaceVariant)
            }
        }
        if (!share && list.size > 6) {
            TextButton(onClick = { all = !all }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(if (all) tx("ins_show_less") else tx("ins_show_all", mapOf("n" to "${list.size}")))
            }
        }
    }
}

// ── Genres over time ────────────────────────────────────────────────────────

/** Stacked bands, one per genre: each year is split between the main genres of the history. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GenreStreamChart(evo: GenreEvolution) {
    val s = MaterialTheme.colorScheme
    val tones = themePalette(s, isDarkColor(s.surface))
    val colors = evo.tags.indices.map { tones.getOrElse(it) { s.outline } }
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(16.dp)) {
        Canvas(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp))) {
            val n = evo.years.size
            if (n < 2) return@Canvas
            val w = size.width
            val h = size.height
            fun x(i: Int) = w * i / (n - 1)
            val lower = FloatArray(n)
            for (t in evo.tags.indices) {
                val upper = FloatArray(n) { i -> lower[i] + evo.shares[i][t].toFloat() }
                val path = Path().apply {
                    moveTo(x(0), h * (1f - upper[0]))
                    for (i in 1 until n) lineTo(x(i), h * (1f - upper[i]))
                    for (i in n - 1 downTo 0) lineTo(x(i), h * (1f - lower[i]))
                    close()
                }
                drawPath(path, colors[t])
                for (i in 0 until n) lower[i] = upper[i]
            }
            // Thin separators on each year
            for (i in 1 until n - 1) drawLine(Color.White.copy(alpha = 0.25f), Offset(x(i), 0f), Offset(x(i), h), strokeWidth = 1f)
        }
        Spacer(Modifier.height(6.dp))
        // Every year when they fit, else the first, the middle and the last
        val ys = evo.years
        val labels = if (ys.size <= 6) ys else listOf(ys.first(), ys[ys.size / 2], ys.last())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (y in labels) Text("$y", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((t, tag) in evo.tags.withIndex()) {
                val first = evo.shares.first()[t]
                val last = evo.shares.last()[t]
                val arrow = when {
                    last - first > 0.03 -> " ↑"
                    first - last > 0.03 -> " ↓"
                    else -> ""
                }
                Row(
                    Modifier.clip(RoundedCornerShape(28.dp)).background(s.surfaceContainerHighest.copy(alpha = 0.7f)).padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colors[t]))
                    Spacer(Modifier.width(6.dp))
                    Text("$tag · ${fmtPercent(last * 100)} %$arrow", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(tx("ins_genres_note", mapOf("y" to "${evo.years.last()}")), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
    }
}
