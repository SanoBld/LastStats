package com.sanobld.laststats.ui.screens.charts

import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.core.LocalClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtPercent
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.ArtistIndex
import com.sanobld.laststats.domain.Discovery
import com.sanobld.laststats.domain.GenreEvolution
import com.sanobld.laststats.domain.InsightsEngine
import com.sanobld.laststats.domain.Loyalty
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
        val rev = ScrobblesRepository.dataRevision()
        index?.takeIf { builtFor == rev }?.let { return@withLock it }
        val byYear = LinkedHashMap<Int, List<Scrobble>>()
        for (y in ScrobblesRepository.localYears()) byYear[y] = ScrobblesRepository.recordsWithImports(y)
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
        val lists = if (y == null) ScrobblesRepository.localYears().map { ScrobblesRepository.recordsWithImports(it) }
        else listOf(ScrobblesRepository.recordsWithImports(y))
        return withContext(Dispatchers.Default) {
            val tz = TimeZone.currentSystemDefault()
            ChartInsights(
                year = y,
                grid = InsightsEngine.hourWeekGrid(lists.asSequence().flatten().asIterable(), tz),
                discovery = InsightsEngine.discovery(idx, y, tz),
                loyalty = InsightsEngine.loyalty(idx, y),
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

/**
 * The genres as a stream graph for the Charts: a [year] month by month, or the whole history (null) year by
 * year (the last 12 years). Same rules as the recap's "Your tags". Null when there is not enough to draw.
 */
internal suspend fun chartTagStream(year: Int?, service: LastFmService): com.sanobld.laststats.ui.screens.recap.RecapTagStream? {
    val tz = TimeZone.currentSystemDefault()
    val years = if (year == null) ScrobblesRepository.localYears().sorted().takeLast(12) else listOf(year)
    if (years.isEmpty() || (year == null && years.size < 2)) return null
    val n = if (year == null) years.size else 12
    val perYear = years.map { ScrobblesRepository.recordsWithImports(it) }
    val (buckets, totals, names) = withContext(Dispatchers.Default) {
        val b = List(n) { HashMap<String, Int>() }
        val tot = IntArray(n)
        val nm = HashMap<String, String>()
        val clock = LocalClock(tz)
        for ((yi, recs) in perYear.withIndex()) for (r in recs) {
            val i = if (year == null) yi else (clock.date(r.ts).monthNumber - 1)
            val k = r.artist.lowercase()
            b[i][k] = (b[i][k] ?: 0) + 1
            tot[i]++
            nm.getOrPut(k) { r.artist }
        }
        Triple(b, tot, nm)
    }
    if (totals.sum() == 0) return null
    val overall = HashMap<String, Int>()
    for (b in buckets) for ((k, v) in b) overall[k] = (overall[k] ?: 0) + v
    val top = overall.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(40).map { it.key }
    val tags = GenreTags.get(top.map { names.getValue(it) }, service)
    val labels = if (year == null) years.map { "$it" } else (1..12).map { L.months.getOrElse(it) { "" } }
    val full = if (year == null) labels else (1..12).map { L.cap(L.monthsFull.getOrElse(it) { "" }) }
    return withContext(Dispatchers.Default) {
        com.sanobld.laststats.ui.screens.recap.RecapDetails.streamOf(labels, buckets, totals, top, tags, fullLabels = full)
    }
}

/** Top tags of artists, kept on the device in one cache entry (see the "genre_tags" lifetime in DataCache). */
internal object GenreTags {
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

/**
 * Country of origin of artists (MusicBrainz), kept on the device: a country does not move, so an answer stays
 * 90 days (see "artist_country" in DataCache). "" means "MusicBrainz does not know", kept too so it is not asked
 * again every time; a network failure is not kept.
 */
internal object ArtistCountries {
    private const val KEY = "artist_country_v1"
    private val lock = Mutex()

    suspend fun get(names: List<String>): Map<String, String> = lock.withLock {
        val known = HashMap<String, String>()
        (DataCache.get(KEY) as? JsonObject)?.forEach { (k, v) -> known[k] = (v as? JsonPrimitive)?.contentOrNull.orEmpty() }
        val missing = names.filter { !known.containsKey(it.lowercase()) }
        var changed = false
        // MusicBrainz takes one call per second: asked one by one, ApiHttp spaces them
        for (n in missing) {
            val c = try {
                com.sanobld.laststats.data.remote.RootsService.country(n)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } ?: continue
            known[n.lowercase()] = c
            changed = true
        }
        if (changed) DataCache.set(KEY, buildJsonObject { for ((k, v) in known) put(k, JsonPrimitive(v)) })
        known
    }
}

/**
 * First release year of albums, kept on the device 90 days. MusicBrainz first: its release groups give the year
 * the album first came out (Deezer often only has a remaster: "Abbey Road" 2015, "Kind of Blue" 2009). Deezer's
 * catalogue (earliest edition, see ReleaseInfoService) fills what MusicBrainz does not know.
 * A year found when MusicBrainz could not be reached is used but not kept, so MusicBrainz is asked next time.
 */
internal object AlbumYears {
    private const val KEY = "album_year_v1"
    private val lock = Mutex()

    fun keyOf(album: String, artist: String): String = "${artist.lowercase()}|${album.lowercase()}"

    private suspend fun deezerYear(a: com.sanobld.laststats.domain.AlbumPlays): Int? =
        com.sanobld.laststats.data.remote.ReleaseInfoService.album(a.album, a.artist)?.date?.take(4)?.toIntOrNull()

    /** (year or null, kept on the device) */
    private suspend fun lookUp(a: com.sanobld.laststats.domain.AlbumPlays): Pair<Int?, Boolean> {
        val mb = try {
            com.sanobld.laststats.data.remote.RootsService.firstReleaseYear(a.album, a.artist)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (mb != null && mb > 0) return mb to true
        val dz = deezerYear(a)
        // MusicBrainz answered (so its "unknown" is sure): kept, 0 when Deezer has nothing either.
        // MusicBrainz unreachable: Deezer's year is used for now only.
        return if (mb != null) (dz ?: 0) to true else dz to false
    }

    suspend fun get(albums: List<com.sanobld.laststats.domain.AlbumPlays>): Map<String, Int> = lock.withLock {
        val known = HashMap<String, Int>()
        (DataCache.get(KEY) as? JsonObject)?.forEach { (k, v) -> known[k] = (v as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0 }
        val missing = albums.filter { !known.containsKey(keyOf(it.album, it.artist)) }
        if (missing.isEmpty()) return@withLock known
        val gate = Semaphore(2)
        val fetched = coroutineScope {
            missing.map { a -> async { gate.withPermit { val (y, keep) = lookUp(a); Triple(keyOf(a.album, a.artist), y, keep) } } }.awaitAll()
        }
        val out = HashMap(known)
        var changed = false
        for ((k, y, keep) in fetched) {
            if (y == null) continue
            // 0: not found anywhere (kept so it is not asked again, read as "unknown")
            out[k] = y
            if (keep) {
                known[k] = y
                changed = true
            }
        }
        if (changed) DataCache.set(KEY, buildJsonObject { for ((k, v) in known) put(k, JsonPrimitive(v)) })
        out
    }
}

/** Where your artists come from and when your albums came out, for one period of the charts. */
internal class ChartRoots(val year: Int?, val origins: com.sanobld.laststats.domain.Origins?, val decades: com.sanobld.laststats.domain.Decades?)

internal object RootsLoader {
    /** Artists and albums looked at: enough to cover most plays, few enough for MusicBrainz' one call a second. */
    private const val TOP_ARTISTS = 25
    private const val TOP_ALBUMS = 30

    /** [year] 0 is all time. Null when the device has no history for the period. */
    suspend fun load(year: Int): ChartRoots? {
        val idx = InsightsLoader.index()
        val y = if (year == 0) null else year
        if (idx.totalIn(y) == 0) return null
        val top = idx.top(y, TOP_ARTISTS).map { it.first.name to it.second }
        val records = if (y == null) ScrobblesRepository.localYears().map { ScrobblesRepository.recordsWithImports(it) }
        else listOf(ScrobblesRepository.recordsWithImports(y))
        val albums = withContext(Dispatchers.Default) { InsightsEngine.topAlbums(records.asSequence().flatten().asIterable(), TOP_ALBUMS) }
        val (countries, years) = coroutineScope {
            val c = async { ArtistCountries.get(top.map { it.first }) }
            val a = async { AlbumYears.get(albums) }
            c.await() to a.await()
        }
        val thisYear = LocalClock(TimeZone.currentSystemDefault()).date(kotlinx.datetime.Clock.System.now().epochSeconds).year
        val origins = InsightsEngine.origins(top, countries).takeIf { it.countries.isNotEmpty() }
        val decades = InsightsEngine.decades(
            albums.map { (years[AlbumYears.keyOf(it.album, it.artist)] ?: 0).takeIf { y -> y > 0 } to it.plays },
            maxYear = thisYear,
        ).takeIf { it.decades.isNotEmpty() }
        return ChartRoots(y, origins, decades)
    }
}

// ── Hour × weekday ──────────────────────────────────────────────────────────

/**
 * Plays by weekday and hour: one rounded cell per hour, the deeper the colour the more you listen then.
 * Tap a cell to read it. [share] is the picture for the share sheet: no tap, the busiest hour is shown.
 */
@Composable
internal fun HourWeekHeatmap(grid: IntArray, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val days = L.weekdaysShort
    val max = grid.maxOrNull() ?: 0
    if (max == 0) return
    val total = grid.sum().coerceAtLeast(1)
    val peak = grid.indices.maxByOrNull { grid[it] } ?: 0
    // A cell picked for another period means nothing here: forgotten when the figures change
    var sel by remember(grid) { mutableStateOf<Int?>(null) }
    val p = rememberReveal(900)
    val cur = sel ?: peak
    // The favourite day and moment of the day, from the same grid
    val dayTotals = (0 until 7).map { d -> (0 until 24).sumOf { grid[d * 24 + it] } }
    val favDay = dayTotals.indices.maxByOrNull { dayTotals[it] } ?: 0
    val parts = listOf(0..5, 6..11, 12..17, 18..23)
    val partNames = listOf(tx("cx_night"), tx("cx_morning"), tx("cx_afternoon"), tx("cx_evening"))
    val partIcons = listOf(Icons.Rounded.Bedtime, Icons.Rounded.WbTwilight, Icons.Rounded.WbSunny, Icons.Rounded.NightsStay)
    val partTotals = parts.map { r -> (0 until 7).sumOf { d -> r.sumOf { grid[d * 24 + it] } } }
    val favPart = partTotals.indices.maxByOrNull { partTotals[it] } ?: 0
    // A ramp of the accent, from a whisper to the full colour
    val tones = com.sanobld.laststats.ui.theme.accentTones(s)
    val dark = isDarkColor(s.surface)
    val ramp = if (dark) listOf(tones[4], tones[3], tones[2], tones[1], tones[0]) else listOf(tones[4], tones[3], tones[2], tones[1], tones[0])
    fun cellColor(v: Int): Color {
        if (v == 0) return s.surfaceContainerHighest
        val a = (v.toFloat() / max).coerceIn(0f, 1f)
        val x = a * (ramp.size - 1)
        val i = x.toInt().coerceAtMost(ramp.size - 2)
        // Laid over the empty colour: a light play is a little brighter than nothing, never a darker hole
        val c = androidx.compose.ui.graphics.lerp(ramp[i], ramp[i + 1], x - i)
        return androidx.compose.ui.graphics.lerp(s.surfaceContainerHighest, c, (0.3f + 0.7f * a) * p)
    }
    Column(Modifier.fillMaxWidth().chartCard(s, s.primaryContainer).padding(16.dp)) {
        // Three figures first: when, which day, which moment
        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeatFigure(
                Icons.Rounded.Schedule, "${L.cap(L.weekdaysFull.getOrElse(peak / 24) { "" })}, ${peak % 24} h", tx("cx_peak_hour"),
                "${fmtCompact(grid[peak])} ${L.commonPlays}", s.tertiary, Modifier.weight(1f),
            )
            HeatFigure(
                Icons.Rounded.CalendarMonth, L.cap(L.weekdaysFull.getOrElse(favDay) { "" }), tx("rc_peak_day"),
                "${(dayTotals[favDay] * 100 / total)} %", s.primary, Modifier.weight(1f),
            )
            HeatFigure(
                partIcons[favPart], partNames[favPart], tx("ins_heat_moment"),
                "${(partTotals[favPart] * 100 / total)} %", s.secondary, Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))
        val labelW = 38.dp
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(labelW))
            for (h in listOf(0, 6, 12, 18)) {
                Text("${h} h", Modifier.weight(1f), fontSize = 10.sp, color = if (cur % 24 / 6 == h / 6) s.primary else s.onSurfaceVariant, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        for (d in 0 until 7) {
            val onRow = cur / 24 == d
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (onRow) s.surfaceContainerHighest.copy(alpha = 0.55f) else Color.Transparent)
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    days.getOrElse(d) { "" }, Modifier.width(labelW).padding(start = 4.dp), style = MaterialTheme.typography.labelSmall,
                    color = if (onRow) s.primary else s.onSurfaceVariant, fontWeight = if (onRow) FontWeight.Black else FontWeight.Bold, maxLines = 1,
                )
                Row(Modifier.weight(1f).padding(end = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (h in 0 until 24) {
                        val i = d * 24 + h
                        val target = if (i == cur && (sel != null || share)) s.tertiary else cellColor(grid[i])
                        val bg by animateColorAsState(target, tween(200), label = "cell")
                        // Rounder cells, a little gap every 6 hours so the day reads in four parts
                        val cell = Modifier.weight(1f).aspectRatio(0.78f)
                            .padding(start = if (h > 0 && h % 6 == 0) 2.dp else 0.dp)
                            .selPop(!share && sel == i, 1.4f).clip(RoundedCornerShape(50)).background(bg)
                        Box(if (share) cell else cell.m3Clickable(onClick = { sel = if (sel == i) null else i }, shape = RoundedCornerShape(50), bounce = false))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // Scale, from quiet to busy
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(tx("ins_heat_less"), fontSize = 10.sp, color = s.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Box(Modifier.width(120.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(s.surfaceContainerHighest) + ramp)))
            Spacer(Modifier.width(6.dp))
            Text(tx("ins_heat_more"), fontSize = 10.sp, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            InfoPill(
                tx("ins_heat_cell", mapOf("d" to L.cap(L.weekdaysFull.getOrElse(cur / 24) { "" }), "h" to "${cur % 24}", "n" to fmtCompact(grid[cur]))),
                icon = true,
            )
        }
    }
}

/** One of the three figures above the week: an icon, the value, what it is. */
@Composable
private fun HeatFigure(icon: ImageVector, value: String, label: String, figure: String, color: Color, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(20.dp)).background(s.surface.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Box(Modifier.size(28.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(15.dp), tint = onColor(color))
        }
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
        Text(label, fontSize = 11.sp, color = s.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 13.sp)
        Spacer(Modifier.weight(1f))
        Text(figure, Modifier.padding(top = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = s.primary, maxLines = 1)
    }
}

// ── Discovery ───────────────────────────────────────────────────────────────

/** A small figure in a pill: a round icon, the value, what it is. */
@Composable
private fun StatPill(icon: ImageVector, value: String, label: String, color: Color, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(s.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(16.dp), tint = onColor(color))
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, maxLines = 1)
            Text(label, fontSize = 11.sp, color = s.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 13.sp)
        }
    }
}

/**
 * Artists heard for the first time, month by month (or year by year for all time): the total in big, the bars
 * with a dashed line at the average, then the artists played and the weight of the top 10.
 * Tap a bar to read it. [share] is the picture for the share sheet.
 */
@Composable
internal fun DiscoveryCard(d: Discovery, l: Loyalty, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val pal = themePalette(s, isDarkColor(s.surface))
    val p = rememberReveal(900)
    val buckets = d.buckets
    val months = buckets.size == 12 && buckets.firstOrNull()?.first == 1
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(18.dp)) {
        // The headline: how many new artists, and what it makes on average
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(s.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Explore, null, Modifier.size(28.dp), tint = s.onPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    fmtCompact((d.total * p).toInt().coerceAtMost(d.total)), style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black, color = s.primary, maxLines = 1,
                )
                Text(tx("ins_disc_headline"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            val active = buckets.count { it.second > 0 }
            if (active > 0 && d.total > 0 && (months || buckets.size >= 2)) {
                val avg = (d.total.toDouble() / buckets.size).let { if (it >= 10) "${it.toInt()}" else fmtPercent(it) }
                Text(
                    tx(if (months) "ins_disc_avg_month" else "ins_disc_avg_year", mapOf("n" to avg)),
                    Modifier.clip(RoundedCornerShape(14.dp)).background(s.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant, maxLines = 1,
                )
            }
        }
        // All time with a single year to compare: one bar would mean nothing, a word says why
        if (!months && buckets.size < 2) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(s.surface.copy(alpha = 0.55f)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Schedule, null, Modifier.size(18.dp), tint = s.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Text(tx("ins_disc_few_years"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
            }
        } else if (buckets.isNotEmpty() && buckets.any { it.second > 0 }) {
            fun name(k: Int) = if (months) L.cap(L.monthsFull.getOrElse(k) { "" }) else "$k"
            fun short(k: Int) = if (months) L.months.getOrElse(k) { "" }.take(1).uppercase() else if (buckets.size > 6) "'${(k % 100).toString().padStart(2, '0')}" else "$k"
            var sel by remember(buckets) { mutableStateOf<Int?>(null) }
            val best = buckets.indices.maxByOrNull { buckets[it].second } ?: 0
            val cur = sel ?: best
            val maxV = buckets.maxOf { it.second }.coerceAtLeast(1)
            val avgRatio = (d.total.toFloat() / buckets.size) / maxV
            val lineColor = s.onSurfaceVariant.copy(alpha = 0.55f)
            val barArea = 120.dp
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth()) {
                // Dashed line at the average, behind the bars
                Box(
                    Modifier.fillMaxWidth().height(barArea).padding(bottom = 0.dp).drawBehind {
                        val y = size.height * (1f - avgRatio * p)
                        drawLine(
                            lineColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y),
                            strokeWidth = 1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                        )
                    },
                )
                Row(Modifier.fillMaxWidth().height(barArea), verticalAlignment = Alignment.Bottom) {
                    for ((i, kv) in buckets.withIndex()) {
                        val v = kv.second
                        val ratio = v.toFloat() / maxV
                        val isCur = i == cur
                        val col = Modifier.weight(1f).fillMaxHeight().selPop(!share && sel == i, 1.06f, androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f))
                        Column(
                            if (share) col else col.m3Clickable(onClick = { sel = if (sel == i) null else i }, bounce = false),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                        ) {
                            val top by animateColorAsState(if (isCur) s.tertiary else s.primary.copy(alpha = 0.45f + 0.55f * ratio), tween(220), label = "discTop")
                            val bottom by animateColorAsState(if (isCur) s.tertiary.copy(alpha = 0.7f) else s.primary.copy(alpha = 0.25f + 0.3f * ratio), tween(220), label = "discBottom")
                            val colors = listOf(top, bottom)
                            Box(
                                Modifier.padding(horizontal = 3.dp).fillMaxWidth()
                                    .fillMaxHeight((0.05f + 0.95f * ratio * p).coerceIn(0.05f, 1f))
                                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                    .background(Brush.verticalGradient(colors)),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                for ((i, kv) in buckets.withIndex()) {
                    val isCur = i == cur
                    Text(
                        short(kv.first), Modifier.weight(1f), fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center,
                        color = if (isCur) s.tertiary else s.onSurfaceVariant, fontWeight = if (isCur) FontWeight.Black else FontWeight.SemiBold,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                InfoPill(tx("ins_disc_cell", mapOf("k" to name(buckets[cur].first), "n" to fmtCompact(buckets[cur].second))))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatPill(Icons.Rounded.Groups, fmtCompact(l.artists), tx("ins_artists"), pal.getOrElse(2) { s.secondary }, Modifier.weight(1f))
            StatPill(Icons.Rounded.Star, "${fmtPercent(l.top10Share * 100)} %", tx("ins_top10_long"), pal.getOrElse(4) { s.tertiary }, Modifier.weight(1f))
        }
        if (l.topArtist != null && l.plays > 0) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(s.tertiaryContainer).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Star, null, Modifier.size(18.dp), tint = s.onTertiaryContainer)
                Spacer(Modifier.width(10.dp))
                Text(
                    tx("ins_top_artist_share", mapOf("a" to l.topArtist, "p" to fmtPercent(l.topArtistShare * 100))),
                    style = MaterialTheme.typography.bodySmall, color = s.onTertiaryContainer, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (d.firstYear) {
            Spacer(Modifier.height(10.dp))
            Text(tx("ins_first_year_note"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
        }
    }
}

// ── Genres over time ────────────────────────────────────────────────────────

/**
 * One rounded bar per year, split between the main genres of the history. Tap a genre to follow it from year
 * to year. [share] is the picture for the share sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GenreYearsChart(evo: GenreEvolution, share: Boolean = false, year: Int? = null) {
    // The year picked at the top of the page, when the chart has it: its bar stands out, the others fade
    val focus = year?.takeIf { it in evo.years }
    val s = MaterialTheme.colorScheme
    val pal = themePalette(s, isDarkColor(s.surface))
    val colors = evo.tags.indices.map { pal.getOrElse(it) { s.outline } }
    var sel by remember(evo) { mutableStateOf<Int?>(null) }
    val p = rememberReveal(900)
    Column(Modifier.fillMaxWidth().chartCard(s, s.tertiaryContainer).padding(16.dp)) {
        // Legend: also the way to pick a genre
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((i, tag) in evo.tags.withIndex()) {
                val on = sel == i
                val chipBg by animateColorAsState(if (on) s.primaryContainer else s.surfaceContainerHighest, tween(200), label = "genreChip")
                val chip = Modifier.selPop(on, 1.06f).clip(RoundedCornerShape(20.dp)).background(chipBg)
                Row(
                    (if (share) chip else chip.m3Clickable(onClick = { sel = if (on) null else i }, shape = RoundedCornerShape(20.dp)))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(10.dp).background(colors[i], CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(tag, style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (on) s.onPrimaryContainer else s.onSurface, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        for ((yi, year) in evo.years.withIndex()) {
            val row = evo.shares[yi]
            val faded = focus != null && focus != year
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).graphicsLayer { alpha = if (faded) 0.45f else 1f },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "$year", Modifier.width(42.dp), style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (focus == year) FontWeight.Black else FontWeight.Bold,
                    color = if (focus == year) s.primary else s.onSurfaceVariant,
                )
                Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(14.dp)).background(s.surfaceContainerHighest)) {
                    Row(Modifier.fillMaxWidth(p.coerceAtLeast(0.01f)).height(26.dp)) {
                        for ((i, v) in row.withIndex()) {
                            if (v <= 0.0) continue
                            val dim = sel != null && sel != i
                            val segBg by animateColorAsState(if (dim) colors[i].copy(alpha = 0.22f) else colors[i], tween(240), label = "genreSeg")
                            Box(
                                Modifier.weight(v.toFloat().coerceAtLeast(0.001f)).height(26.dp).padding(end = 2.dp)
                                    .background(segBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (v >= 0.14 && !dim) Text("${(v * 100).toInt()}%", fontSize = 10.sp, fontWeight = FontWeight.Black, color = onColor(colors[i]), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val first = evo.years.first()
        val last = evo.years.last()
        val pick = sel
        val text = if (pick != null) {
            tx(
                "ins_genre_trend",
                mapOf(
                    "g" to evo.tags[pick], "y1" to "$first", "y2" to "$last",
                    "a" to "${(evo.shares.first()[pick] * 100).toInt()}", "b" to "${(evo.shares.last()[pick] * 100).toInt()}",
                ),
            )
        } else {
            // The main genre of the year picked (else of the last year)
            val y = focus ?: last
            val row = evo.shares[evo.years.indexOf(y)]
            val top = row.indices.maxByOrNull { row[it] } ?: 0
            tx("ins_genre_latest", mapOf("y" to "$y", "g" to evo.tags[top], "p" to "${(row[top] * 100).toInt()}"))
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { InfoPill(text) }
        Spacer(Modifier.height(8.dp))
        Text(tx("ins_genres_src"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

/** Genres of a list of artists (name, plays), from their Last.fm tags kept on the device. Empty when none is known. */
internal suspend fun genreWeights(
    artists: List<Pair<String, Long>>,
    service: LastFmService,
    limit: Int = 8,
): List<com.sanobld.laststats.domain.TagWeight> {
    if (artists.isEmpty()) return emptyList()
    val tags = GenreTags.get(artists.map { it.first }, service)
    return com.sanobld.laststats.domain.ChartsEngine.aggregateTags(
        artists.map { (name, plays) -> plays to (tags[name.lowercase()] ?: emptyList()) },
        limit,
    )
}
