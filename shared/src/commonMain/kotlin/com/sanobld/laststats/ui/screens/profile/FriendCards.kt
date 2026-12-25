package com.sanobld.laststats.ui.screens.profile

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtDateDmy
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.fmtPercent
import com.sanobld.laststats.core.nowSeconds
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.repository.LibraryRepository
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.LibraryItem
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.model.UserProfile
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.ChartsEngine
import com.sanobld.laststats.domain.FriendInsights
import com.sanobld.laststats.domain.FriendTogether
import com.sanobld.laststats.domain.FriendWeek
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.domain.SharedArtist
import com.sanobld.laststats.domain.TasteCompat
import com.sanobld.laststats.domain.TasteCounts
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.components.rememberResolvedImage
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.screens.dashboard.DashPulseCard
import com.sanobld.laststats.ui.screens.dashboard.Pulse
import com.sanobld.laststats.ui.screens.dashboard.PulseBar
import com.sanobld.laststats.ui.screens.detail.AccentCard
import com.sanobld.laststats.ui.screens.detail.Fact
import com.sanobld.laststats.ui.screens.detail.FactsCard
import com.sanobld.laststats.ui.screens.detail.ItemTile
import com.sanobld.laststats.ui.screens.detail.PeriodRow
import com.sanobld.laststats.ui.screens.detail.SectionHeader
import com.sanobld.laststats.ui.screens.detail.TopList
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import androidx.compose.runtime.collectAsState as collectFlowAsState

/** Rows of a top list of a profile. */
private const val TOPS = 10
private const val PAGE = 200

/** Pages of [PAGE] plays read for the week: 2 000 plays in seven days is more than anybody listens to. */
private const val WEEK_PAGES = 10

/** First artists whose tags give the genres of a profile. */
private const val GENRE_ARTISTS = 8

/** The most played artists, albums and tracks of somebody over a period. */
internal class ProfileTops(val artists: List<Artist>, val albums: List<Album>, val tracks: List<Track>)

/** [block], or null when it fails: every part of a profile is optional (a history can be private). */
internal suspend fun <T> optional(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

internal suspend fun loadTops(service: LastFmService, user: String, period: Period): ProfileTops = coroutineScope {
    // One's own profile is counted like the rankings, imported files included
    val own = user.equals(service.username, ignoreCase = true)
    val a = async { optional { if (own) LibraryRepository.topArtists(service, period, TOPS) else service.getTopArtists(period, TOPS, user = user) }.orEmpty() }
    val b = async { optional { if (own) LibraryRepository.topAlbums(service, period, TOPS) else service.getTopAlbums(period, TOPS, user = user) }.orEmpty() }
    val c = async { optional { if (own) LibraryRepository.topTracks(service, period, TOPS) else service.getTopTracks(period, TOPS, user = user) }.orEmpty() }
    ProfileTops(a.await(), b.await(), c.await())
}

internal suspend fun loadWeek(service: LastFmService, user: String): FriendWeek? = optional {
    val tz = TimeZone.currentSystemDefault()
    val now = nowSeconds()
    val from = FriendInsights.weekStart(now, tz)
    val length = FriendInsights.WEEK_DAYS * 86_400L
    val plays = ArrayList<Track>()
    var page = 1
    do {
        val r = service.getRecentTracks(limit = PAGE, page = page, from = from, to = now, user = user)
        plays.addAll(r.tracks)
    } while (page++ < minOf(r.totalPages, WEEK_PAGES))
    val before = optional { service.getRecentTracks(limit = 1, from = from - length, to = now - length, user = user).total } ?: 0L
    withContext(Dispatchers.Default) { FriendInsights.week(plays, before.toInt(), now, tz) }
}

internal suspend fun loadGenres(service: LastFmService, artists: List<Artist>): List<String> = coroutineScope {
    val top = artists.take(GENRE_ARTISTS)
    val tags = top.map { a -> async { optional { service.getArtistTopTags(a.name).map { it.name } }.orEmpty() } }.awaitAll()
    ChartsEngine.aggregateTags(top.indices.map { top[it].playCount to tags[it] }, 3).map { L.cap(it.name) }
}

/** My library: the history on the device, or my top lists when it is not there. */
private suspend fun myCounts(service: LastFmService): TasteCounts = withContext(Dispatchers.Default) {
    val years = (ScrobblesStore.getCachedYears() + com.sanobld.laststats.data.local.ImportedPlaysStore.years()).distinct().sorted()
    if (years.isNotEmpty()) {
        val history = years.associateWith { com.sanobld.laststats.data.repository.ScrobblesRepository.recordsWithImports(it) }
        TasteCompat.countsFromHistory(history, LibraryMerge.knownSync(service.username))
    } else {
        coroutineScope {
            val a = async { TasteCompat.itemsOfArtists(service.getTopArtists(Period.Overall, 1000)) }
            val t = async { TasteCompat.itemsOfTracks(service.getTopTracks(Period.Overall, 1000)) }
            val artists = a.await()
            TasteCounts(
                artists.associate { TasteCompat.keyOfArtist(it) to it.playCount.toInt() },
                t.await().associate { TasteCompat.keyOfTrack(it) to it.playCount.toInt() }, emptyMap(),
                artists.associate { TasteCompat.keyOfArtist(it) to it.name },
            )
        }
    }
}

/** "5 min ago", "3 h ago", "2 d ago", then the date. */
internal fun agoText(uts: Long): String {
    val min = ((nowSeconds() - uts) / 60).coerceAtLeast(1)
    return when {
        min < 60 -> tx("ago_min", mapOf("n" to "$min"))
        min < 1440 -> tx("ago_h", mapOf("n" to "${min / 60}"))
        min < 30 * 1440 -> tx("ago_d", mapOf("n" to "${min / 1440}"))
        else -> fmtDateDmy(uts * 1000)
    }
}

/** The activity card of the dashboard, for the last seven days of somebody. */
@Composable
internal fun WeekCard(week: FriendWeek, info: UserProfile, isMe: Boolean) {
    val short = L.weekdaysShort
    val pulse = remember(week, short) {
        Pulse(
            period = "7d", today = week.days.last().second, total = week.total, before = week.before,
            bars = week.days.mapIndexed { i, (d, n) -> PulseBar(short.getOrElse(d.dayOfWeek.ordinal) { "" }, n, now = i == week.days.lastIndex) },
            streak = 0,
            topArtist = week.topArtist?.let { it.name to it.plays },
            topTrack = week.topTrack?.let { Triple(it.name, it.artist, it.plays) },
            artists = week.artists, elapsedDays = week.days.size, bestDay = week.days.maxByOrNull { it.second },
        )
    }
    Box(Modifier.padding(top = 10.dp)) {
        DashPulseCard(pulse, info.playCount, listOf("top_artist", "top_track", "milestone"), title = if (isMe) null else tx("fp_week"), onOpen = null)
    }
}

/** What sums somebody up: genres, favourite hour, first artist, size of the library. */
@Composable
internal fun ProfileFacts(info: UserProfile, tops: ProfileTops?, week: FriendWeek?, genres: List<String>) {
    val facts = ArrayList<Fact>()
    if (genres.isNotEmpty()) facts += Fact(Icons.Rounded.Category, tx("fp_genres"), genres.joinToString(" · "))
    week?.peakHour?.let { h ->
        fun two(n: Int) = n.toString().padStart(2, '0')
        facts += Fact(Icons.Rounded.Schedule, tx("ins_heat_moment"), "${two(h)}:00 – ${two((h + 1) % 24)}:00")
    }
    val first = tops?.artists?.firstOrNull()
    if (first != null && first.playCount > 0 && info.playCount > 0) {
        val share = fmtPercent(first.playCount * 100.0 / info.playCount)
        facts += Fact(Icons.Rounded.EmojiEvents, tx("cx_top_artist"), tx("fp_share", mapOf("a" to first.name, "p" to share))) { DetailLauncher.open("artists", first.name, "") }
    }
    if (week != null && week.artists > 0) facts += Fact(Icons.Rounded.Groups, tx("fp_week_artists"), fmtFull(week.artists))
    if (info.artistCount > 0) facts += Fact(Icons.Rounded.Mic, L.commonArtists, fmtFull(info.artistCount))
    if (info.albumCount > 0) facts += Fact(Icons.Rounded.Album, L.commonAlbums, fmtFull(info.albumCount))
    if (info.trackCount > 0) facts += Fact(Icons.Rounded.MusicNote, L.commonTracks, fmtFull(info.trackCount))
    FactsCard(facts)
}

/** Top artists, albums and tracks over the period picked. [overall] is already loaded with the page. */
@Composable
internal fun TopsSection(service: LastFmService, user: String, overall: ProfileTops, isMe: Boolean) {
    val loaded = remember(user, overall) { mutableStateMapOf(Period.Overall to overall) }
    var period by remember(user) { mutableStateOf(Period.Overall) }
    var tab by remember(user) { mutableStateOf(0) }
    LaunchedEffect(user, period, loaded) {
        if (period !in loaded) loaded[period] = loadTops(service, user, period)
    }
    SectionHeader(if (isMe) L.navRankings else tx("fp_tops"))
    M3TabSwitch(
        labels = listOf(L.commonArtists, L.commonAlbums, L.commonTracks), selectedIndex = tab, onSelect = { tab = it },
        icons = listOf(Icons.Rounded.Mic, Icons.Rounded.Album, Icons.Rounded.MusicNote),
        padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
    )
    PeriodRow(period) { period = it }
    Crossfade(loaded[period] to tab, label = "tops") { (tops, t) ->
        if (tops == null) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { M3Spinner(Modifier.size(32.dp)) }
            return@Crossfade
        }
        when (t) {
            0 -> TopRows("artists", tops.artists.map { LibraryItem(it.name, "", it.playCount, it.image.real) })
            1 -> TopRows("albums", tops.albums.map { LibraryItem(it.name, it.artist, it.playCount, it.image.real) })
            else -> TopRows("tracks", tops.tracks.map { LibraryItem(it.name, it.artist, it.playCount, it.image.real) })
        }
    }
}

@Composable
private fun TopRows(type: String, rows: List<LibraryItem>) {
    if (rows.isEmpty()) {
        Text(
            tx("ui_no_data_for_this_perio"), Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val max = rows.maxOf { it.playCount }
    TopList(rows, Modifier.padding(horizontal = 16.dp)) { i, r ->
        ItemTile(
            i, r.name, r.artist, if (r.playCount > 0) fmtCompact(r.playCount) else "", r.image,
            if (max > 0) r.playCount.toFloat() / max else null, type = type,
        ) { DetailLauncher.open(type, r.name, r.artist) }
    }
}

/** What I share with a friend and what we could show each other. Computed again once their whole library is there. */
@Composable
internal fun rememberTogether(me: LastFmService, service: LastFmService, user: String, enabled: Boolean): FriendTogether? {
    val libraries by AppContainer.instance.friendsLibrary.libraries.collectFlowAsState()
    val lib = libraries[user.lowercase()]
    var mine by remember(me) { mutableStateOf<TasteCounts?>(null) }
    var out by remember(user) { mutableStateOf<FriendTogether?>(null) }
    LaunchedEffect(user, me, enabled, lib?.lastSync) {
        if (!enabled) return@LaunchedEffect
        val r = optional {
            val counts = mine ?: myCounts(me).also { mine = it }
            if (counts.artists.isEmpty()) return@optional null
            coroutineScope {
                val a = async { lib?.artists ?: TasteCompat.itemsOfArtists(service.getTopArtists(Period.Overall, PAGE, user = user)) }
                val t = async { lib?.tracks ?: TasteCompat.itemsOfTracks(service.getTopTracks(Period.Overall, PAGE, user = user)) }
                val artists = a.await()
                val tracks = t.await()
                withContext(Dispatchers.Default) { FriendInsights.together(counts, artists, tracks, complete = lib != null) }
            }
        }
        if (r != null) out = r
    }
    return out?.takeIf { !it.isEmpty }
}

@Composable
internal fun TogetherSection(t: FriendTogether, name: String) {
    val s = MaterialTheme.colorScheme
    val who = mapOf("name" to name)
    AccentCard {
        Text(tx("fp_together", who), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = s.onPrimaryContainer)
        Text(
            tx("fp_common", mapOf("n" to "${t.common}", "t" to "${t.topSize}")), Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.bodyMedium, color = s.onPrimaryContainer.copy(alpha = 0.8f),
        )
        t.favourite?.let {
            Spacer(Modifier.height(14.dp))
            Duel(it, name)
        }
    }
    Picks(tx("fp_discover", who), tx("fp_discover_sub"), "artists", t.discover)
    Picks(tx("fp_tracks"), tx("fp_tracks_sub"), "tracks", t.tracks)
    Picks(tx("fp_offer", who), tx("fp_offer_sub"), "artists", t.offer.map { LibraryItem(it.name, "", it.plays.toLong()) })
}

/** The artist both love, and how the plays split between the two. */
@Composable
private fun Duel(a: SharedArtist, name: String) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val art by rememberResolvedImage("artists", a.name, "", a.image)
    Column(
        Modifier.fillMaxWidth().m3Clickable({ DetailLauncher.open("artists", a.name, "") }, shape = shape)
            .clip(shape).background(s.surface.copy(alpha = 0.72f)).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M3NetImage(art, 52.dp, seed = a.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tx("fp_favourite"), style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(a.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = s.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        // Never thinner than a twelfth, or the smaller side would vanish
        val mine = (a.mine.toFloat() / (a.mine + a.theirs).coerceAtLeast(1)).coerceIn(0.08f, 0.92f)
        Row(Modifier.fillMaxWidth().height(12.dp)) {
            Box(Modifier.weight(mine).fillMaxHeight().clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 2.dp, bottomEnd = 2.dp)).background(s.primary))
            Spacer(Modifier.width(3.dp))
            Box(Modifier.weight(1f - mine).fillMaxHeight().clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 6.dp, bottomEnd = 6.dp)).background(s.tertiary))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("${tx("yr_you")} · ${fmtFull(a.mine)}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = s.primary, maxLines = 1)
            Text("$name · ${fmtFull(a.theirs)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = s.tertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Picks(title: String, sub: String, type: String, rows: List<LibraryItem>) {
    if (rows.isEmpty()) return
    SectionHeader(title, Modifier.padding(bottom = 0.dp))
    Text(
        sub, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    TopList(rows, Modifier.padding(horizontal = 16.dp)) { i, r ->
        ItemTile(i, r.name, r.artist, "${fmtCompact(r.playCount)}×", r.image, null, type = type) { DetailLauncher.open(type, r.name, r.artist) }
    }
}
