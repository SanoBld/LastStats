package com.sanobld.laststats.domain

import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.core.LocalClock
import com.sanobld.laststats.data.repository.LibraryRepository
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.ImageSet
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.Tag
import com.sanobld.laststats.data.model.TasteRec
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.LastFmService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.Instant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Runs [fn] over [items] a few at a time (Last.fm limits bursts) and keeps the order.
 */
internal suspend fun <T, R> tastePool(items: List<T>, size: Int = 4, fn: suspend (T) -> R): List<R> {
    val out = ArrayList<R>(items.size)
    for (chunk in items.chunked(size)) {
        out.addAll(coroutineScope { chunk.map { async { fn(it) } }.awaitAll() })
    }
    return out
}

/** Taste profile built from the person's own listening data. */
internal class TasteProfile {
    /** Artist key (lower case) to weight. */
    val weights = HashMap<String, Double>()

    /** Artist key to share of the last month (or last 3 months when the month is empty). */
    val recent = HashMap<String, Double>()

    /** Artist key to display name. */
    val display = HashMap<String, String>()
    val knownArtists = HashSet<String>()

    /** "artist|track", lower case. */
    val knownTracks = HashSet<String>()

    /** "artist|album", lower case. */
    val knownAlbums = HashSet<String>()

    /** Tracks of the last 3 months. */
    val recentTracks = HashSet<String>()

    /** All-time tracks, in order. */
    var topTracks: List<Track> = emptyList()

    fun seeds(n: Int, from: Map<String, Double> = weights): List<Pair<String, Double>> =
        from.entries
            .sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .take(n)
            .map { it.key to it.value }
}

/** A candidate artist while scoring. */
internal class TasteCand {
    var name: String = ""
    var image: ImageSet = ImageSet.Empty
    var score: Double = 0.0
    var hits: Int = 0
    val reasons = ArrayList<Pair<String, Double>>()
}

/**
 * Pure scoring steps of the taste engine. No network, no clock: everything here is tested.
 *
 * 1. Profile: artist weights = 40% all-time share + 40% last 3 months + 20% last month, plus 0.01 per loved track.
 * 2. Similar: a candidate scores the sum of seedWeight x match, boosted when several seeds point to it.
 * 3. Sources: for you, fresh, genre, deeper cuts, forgotten, albums, on this day.
 */
internal object TasteScoring {
    private val badTag = Regex("""^(\d{4}s?|\d0s)$""")

    private val genericTags = setOf(
        "seen live", "favorites", "favourites", "favorite", "favourite", "all",
        "albums i own", "my music", "love", "loved", "awesome", "good", "beautiful",
        "male vocalists", "female vocalists", "under 2000 listeners", "usa", "uk",
        "american", "british", "french", "german", "japanese", "canadian",
        "singer-songwriter", "cool", "best", "amazing", "epic", "classic",
    )

    fun norm(v: String): String = v.lowercase().trim()

    fun trackKey(artist: String, track: String): String = "${norm(artist)}|${norm(track)}"

    /** Play share of each item. Falls back to a rank based share when no play count is known. */
    fun shares(list: List<Artist>): Map<String, Double> {
        val total = list.sumOf { it.playCount }
        val out = HashMap<String, Double>()
        for ((i, a) in list.withIndex()) {
            val k = norm(a.name)
            if (k.isEmpty()) continue
            out[k] = if (total > 0) a.playCount.toDouble() / total else 1.0 / (i + 2)
        }
        return out
    }

    fun buildProfile(
        artistsAll: List<Artist>,
        artists3m: List<Artist>,
        artists1m: List<Artist>,
        tracksAll: List<Track>,
        tracks3m: List<Track>,
        albumsAll: List<Album>,
        loved: List<Track>,
    ): TasteProfile {
        val p = TasteProfile()
        for (a in artistsAll) {
            val k = norm(a.name)
            if (k.isEmpty()) continue
            p.knownArtists.add(k)
            p.display[k] = a.name
        }
        for (a in artists3m + artists1m) {
            val k = norm(a.name)
            if (k.isEmpty()) continue
            p.knownArtists.add(k)
            p.display.getOrPut(k) { a.name }
        }

        val all = shares(artistsAll)
        val m3 = shares(artists3m)
        val m1 = shares(artists1m)
        for (k in all.keys + m3.keys + m1.keys) {
            p.weights[k] = 0.4 * (all[k] ?: 0.0) + 0.4 * (m3[k] ?: 0.0) + 0.2 * (m1[k] ?: 0.0)
        }
        p.recent.putAll(if (m1.isNotEmpty()) m1 else m3)

        for (t in loved) {
            val k = norm(t.artist)
            if (k.isEmpty()) continue
            p.weights[k] = (p.weights[k] ?: 0.0) + 0.01
            p.display.getOrPut(k) { t.artist }
            p.knownArtists.add(k)
        }

        p.topTracks = tracksAll
        for (t in tracksAll) p.knownTracks.add(trackKey(t.artist, t.name))
        for (t in tracks3m) p.recentTracks.add(trackKey(t.artist, t.name))
        for (t in loved) p.knownTracks.add(trackKey(t.artist, t.name))
        for (a in albumsAll) p.knownAlbums.add("${norm(a.artist)}|${norm(a.name)}")
        return p
    }

    /** [sims] has one similar-artist list per seed, in the same order. */
    fun recommend(
        p: TasteProfile,
        seeds: List<Pair<String, Double>>,
        sims: List<List<Artist>>,
        limit: Int,
    ): List<TasteRec> {
        if (seeds.isEmpty()) return emptyList()
        val seedKeys = seeds.map { it.first }.toSet()
        val cands = LinkedHashMap<String, TasteCand>()

        for (i in seeds.indices) {
            val w = seeds[i].second
            val seedName = p.display[seeds[i].first] ?: seeds[i].first
            for (m in sims.getOrElse(i) { emptyList() }) {
                val k = norm(m.name)
                if (k.isEmpty() || p.knownArtists.contains(k) || seedKeys.contains(k)) continue
                val c = cands.getOrPut(k) { TasteCand() }
                c.name = m.name
                if (c.image.isEmpty) c.image = m.image
                c.score += w * m.match
                c.hits++
                c.reasons.add(seedName to w * m.match)
            }
        }

        val ranked = cands.values.sortedByDescending { it.score * (1 + 0.35 * (it.hits - 1)) }
        return ranked.take(limit).map { c ->
            TasteRec(
                name = c.name,
                type = "artists",
                image = c.image,
                reasons = c.reasons.sortedByDescending { it.second }.take(2).map { it.first },
            )
        }
    }

    /** The 3 best genre tags of the seeds' tag lists, most weighted first. */
    fun topTags(p: TasteProfile, seeds: List<Pair<String, Double>>, tagLists: List<List<Tag>>): List<String> {
        val score = HashMap<String, Double>()
        for (i in seeds.indices) {
            for (t in tagLists.getOrElse(i) { emptyList() }) {
                val name = norm(t.name)
                if (name.isEmpty() || t.count < 20 || genericTags.contains(name) ||
                    badTag.matches(name) || p.knownArtists.contains(name)
                ) {
                    continue
                }
                score[name] = (score[name] ?: 0.0) + seeds[i].second * t.count / 100.0
            }
        }
        return score.entries
            .sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .take(3)
            .map { it.key }
    }

    /** Round robin between the tags, so the tab is a real mix. Artists you know are left out. */
    fun mixTagTracks(p: TasteProfile, tags: List<String>, lists: List<List<Track>>, limit: Int): List<TasteRec> {
        val out = ArrayList<TasteRec>()
        val seen = HashSet<String>()
        var i = 0
        while (out.size < limit) {
            var any = false
            for (j in lists.indices) {
                if (i >= lists[j].size) continue
                any = true
                val m = lists[j][i]
                val key = trackKey(m.artist, m.name)
                if (p.knownArtists.contains(norm(m.artist)) || !seen.add(key)) continue
                out.add(TasteRec(name = m.name, artist = m.artist, type = "tracks", image = m.image, tag = tags.getOrElse(j) { "" }))
                if (out.size >= limit) break
            }
            if (!any) break
            i++
        }
        return out
    }

    /** Tracks of the seed artists that the person has (almost) never played. [lists] is one top track list per seed. */
    fun deeperCuts(p: TasteProfile, seeds: List<Pair<String, Double>>, lists: List<List<Track>>, limit: Int): List<TasteRec> {
        val cands = ArrayList<Pair<Double, TasteRec>>()
        for (i in seeds.indices) {
            val artist = p.display[seeds[i].first] ?: seeds[i].first
            val list = lists.getOrElse(i) { emptyList() }
            var taken = 0
            var r = 0
            while (r < list.size && taken < 5) {
                val m = list[r]
                if (m.name.isNotEmpty() && !p.knownTracks.contains(trackKey(artist, m.name))) {
                    taken++
                    cands.add(
                        (seeds[i].second / (1 + r / 8.0)) to
                            TasteRec(name = m.name, artist = artist, type = "tracks", image = m.image),
                    )
                }
                r++
            }
        }
        return cands.sortedByDescending { it.first }.take(limit).map { it.second }
    }

    /** All-time favorites that are missing from the last 3 months. */
    fun forgotten(p: TasteProfile, limit: Int): List<TasteRec> {
        val out = ArrayList<TasteRec>()
        for (t in p.topTracks) {
            if (out.size >= limit) break
            if (p.recentTracks.contains(trackKey(t.artist, t.name)) || t.playCount < 3) continue
            out.add(
                TasteRec(
                    name = t.name, artist = t.artist, type = "tracks", image = t.image,
                    playCount = t.playCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                ),
            )
        }
        return out
    }

    /**
     * Tracks played on the same day and month in past years, from the local history.
     * [TasteRec.reasons] holds the number of years ago.
     */
    fun onThisDay(history: Map<Int, List<Scrobble>>, today: LocalDate, tz: TimeZone, limit: Int, random: Random): List<TasteRec> {
        val out = ArrayList<TasteRec>()
        val seen = HashSet<String>()
        val clock = LocalClock(tz)
        for (year in history.keys.sorted()) {
            if (year == today.year) continue
            val recs = history[year] ?: continue
            for (r in recs) {
                val d = clock.date(r.ts)
                if (d.monthNumber != today.monthNumber || d.dayOfMonth != today.dayOfMonth) continue
                if (!seen.add(trackKey(r.artist, r.track))) continue
                out.add(
                    TasteRec(name = r.track, artist = r.artist, type = "tracks", reasons = listOf("${today.year - year}")),
                )
            }
        }
        return out.shuffled(random).take(limit)
    }

    /** Best albums of the recommended artists, minus albums already in the library. At most 4 rounds. */
    fun mixAlbums(p: TasteProfile, recs: List<TasteRec>, lists: List<List<Album>>, limit: Int): List<TasteRec> {
        val out = ArrayList<TasteRec>()
        var i = 0
        while (out.size < limit) {
            var any = false
            for (j in recs.indices) {
                if (i >= lists[j].size) continue
                any = true
                val m = lists[j][i]
                if (m.name.isEmpty() || m.name == "(null)" || p.knownAlbums.contains("${norm(recs[j].name)}|${norm(m.name)}")) continue
                out.add(TasteRec(name = m.name, artist = recs[j].name, type = "albums", image = m.image, reasons = recs[j].reasons))
                if (out.size >= limit) break
            }
            if (!any || i >= 3) break
            i++
        }
        return out
    }
}

private class TasteTtlCache<V : Any>(private val max: Int, private val ttlMs: Long) {
    private val mutex = Mutex()
    private val map = LinkedHashMap<String, Pair<Long, V>>()

    suspend fun get(key: String, now: Long): V? = mutex.withLock {
        map[key]?.takeIf { now - it.first < ttlMs }?.second
    }

    suspend fun put(key: String, value: V, now: Long) = mutex.withLock {
        if (map.size >= max) map.remove(map.keys.first())
        map[key] = now to value
    }

    suspend fun clear() = mutex.withLock { map.clear() }
}

/**
 * Personal recommendations for the dashboard "For you" group.
 * Last.fm has no usable "recommended for you" call, so the engine builds a taste profile from the person's
 * own listening and scores the candidates itself. A failing call only shrinks the result: no public method throws.
 * Caches are shared by every tab of the group and last 30 minutes.
 */
class TasteEngine(
    private val s: LastFmService,
    private val history: suspend () -> Map<Int, List<Scrobble>> = {
        ScrobblesRepository.localYears().associateWith { ScrobblesRepository.recordsWithImports(it) }
    },
) {
    companion object {
        private const val TTL_MS = 30L * 60L * 1000L
        private const val CACHE_MAX = 200

        /** The seeds of the recommendations change every few hours, so the list is not always the same. */
        private const val ROTATE_MS = 3L * 60L * 60L * 1000L

        private val profileLock = Mutex()
        private var profile: TasteProfile? = null
        private var profileUser = ""
        private var profileAt = 0L

        private val forYouLock = Mutex()
        private var forYouUser = ""
        private var forYouAt = 0L
        private var forYouSalt = -1L
        private var forYouList: List<TasteRec> = emptyList()

        private val simCache = TasteTtlCache<List<Artist>>(CACHE_MAX, TTL_MS)
        private val tagCache = TasteTtlCache<List<Tag>>(CACHE_MAX, TTL_MS)

        private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

        /** Drops every cache (account or source change). */
        suspend fun clearCache() {
            profileLock.withLock {
                profile = null
                profileUser = ""
                profileAt = 0L
            }
            forYouLock.withLock {
                forYouList = emptyList()
                forYouUser = ""
                forYouAt = 0L
            }
            simCache.clear()
            tagCache.clear()
        }
    }

    private suspend fun <T> safeCall(default: T, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        default
    }

    private suspend fun guarded(block: suspend () -> List<TasteRec>): List<TasteRec> = safeCall(emptyList(), block)

    // ── Profile ──────────────────────────────────────────────────────────────

    private suspend fun getProfile(): TasteProfile = profileLock.withLock {
        val cur = profile
        if (cur != null && profileUser == s.username && nowMs() - profileAt < TTL_MS) return@withLock cur
        val built = buildProfile()
        profile = built
        profileUser = s.username
        profileAt = nowMs()
        built
    }

    private suspend fun buildProfile(): TasteProfile = coroutineScope {
        val aAll = async { safeCall(emptyList<Artist>()) { LibraryRepository.topArtists(s, Period.Overall, 500) } }
        val a3 = async { safeCall(emptyList<Artist>()) { LibraryRepository.topArtists(s, Period.Quarter, 50) } }
        val a1 = async { safeCall(emptyList<Artist>()) { LibraryRepository.topArtists(s, Period.Month, 30) } }
        val tAll = async { safeCall(emptyList<Track>()) { LibraryRepository.topTracks(s, Period.Overall, 500) } }
        val t3 = async { safeCall(emptyList<Track>()) { LibraryRepository.topTracks(s, Period.Quarter, 200) } }
        val alAll = async { safeCall(emptyList<Album>()) { LibraryRepository.topAlbums(s, Period.Overall, 300) } }
        val loved = async { safeCall(emptyList<Track>()) { s.getLovedTracks(200) } }
        TasteScoring.buildProfile(
            artistsAll = aAll.await(),
            artists3m = a3.await(),
            artists1m = a1.await(),
            tracksAll = tAll.await(),
            tracks3m = t3.await(),
            albumsAll = alAll.await(),
            loved = loved.await(),
        )
    }

    private suspend fun similar(artist: String): List<Artist> {
        val now = nowMs()
        simCache.get(artist, now)?.let { return it }
        val l = safeCall(emptyList<Artist>()) { s.getSimilarArtists(artist, 40) }
        if (l.isNotEmpty()) simCache.put(artist, l, nowMs())
        return l
    }

    private suspend fun tags(artist: String): List<Tag> {
        val now = nowMs()
        tagCache.get(artist, now)?.let { return it }
        val l = safeCall(emptyList<Tag>()) { s.getArtistTopTags(artist) }
        if (l.isNotEmpty()) tagCache.put(artist, l, nowMs())
        return l
    }

    private suspend fun recommend(p: TasteProfile, seeds: List<Pair<String, Double>>, limit: Int): List<TasteRec> {
        if (seeds.isEmpty()) return emptyList()
        val sims = tastePool(seeds) { similar(p.display[it.first] ?: it.first) }
        return TasteScoring.recommend(p, seeds, sims, limit)
    }

    // ── Sources ──────────────────────────────────────────────────────────────

    /** Artists close to what you play the most (all-time and recent blend). */
    suspend fun forYou(limit: Int = 24): List<TasteRec> = guarded {
        val salt = nowMs() / ROTATE_MS
        val cached = forYouLock.withLock {
            if (forYouUser == s.username && forYouSalt == salt && nowMs() - forYouAt < TTL_MS && forYouList.size >= limit) forYouList.take(limit) else null
        }
        if (cached != null) return@guarded cached
        val p = getProfile()
        // Two anchors (your biggest artists) and a weighted draw among the next ones, then a mix with at most
        // three picks per seed: the list moves with the hours instead of repeating itself
        val out = TasteRotation.diversify(recommend(p, TasteRotation.pickSeeds(p, 10, salt), 90), 60, salt)
        if (out.isNotEmpty()) {
            forYouLock.withLock {
                forYouUser = s.username
                forYouAt = nowMs()
                forYouSalt = salt
                forYouList = out
            }
        }
        out.take(limit)
    }

    /** Same idea, seeded only by what you played in the last month. */
    suspend fun fresh(limit: Int = 24): List<TasteRec> = guarded {
        val p = getProfile()
        val salt = nowMs() / ROTATE_MS + 1
        TasteRotation.diversify(recommend(p, TasteRotation.pickSeeds(p, 6, salt, p.recent), limit * 2), limit, salt)
    }

    /** Popular tracks in the genres you listen to, from artists you do not know. */
    suspend fun genre(limit: Int = 24): List<TasteRec> = guarded {
        val p = getProfile()
        val seeds = TasteRotation.pickSeeds(p, 8, nowMs() / ROTATE_MS + 2)
        val tagLists = tastePool(seeds) { tags(p.display[it.first] ?: it.first) }
        val top = TasteScoring.topTags(p, seeds, tagLists)
        if (top.isEmpty()) return@guarded emptyList()
        val lists = tastePool(top) { t -> safeCall(emptyList<Track>()) { s.getTagTopTracks(t, 30) } }
        TasteScoring.mixTagTracks(p, top, lists, limit)
    }

    /** Tracks by your favorite artists that you have (almost) never played. */
    suspend fun deeperCuts(limit: Int = 24): List<TasteRec> = guarded {
        val p = getProfile()
        val seeds = TasteRotation.pickSeeds(p, 6, nowMs() / ROTATE_MS + 3)
        val lists = tastePool(seeds) { e -> safeCall(emptyList<Track>()) { s.getArtistTopTracks(p.display[e.first] ?: e.first, 40) } }
        TasteScoring.deeperCuts(p, seeds, lists, limit)
    }

    /** Your all-time favorites that dropped out of your last 3 months. */
    suspend fun forgotten(limit: Int = 24): List<TasteRec> = guarded {
        TasteScoring.forgotten(getProfile(), limit)
    }

    /**
     * Tracks you played on this same day in past years, from the local history (no network).
     * Only years already in the local history are used, so it can return fewer items, or none, until the history is loaded.
     */
    suspend fun onThisDay(limit: Int = 24): List<TasteRec> = guarded {
        val tz = TimeZone.currentSystemDefault()
        val today = Clock.System.todayIn(tz)
        val data = history()
        withContext(Dispatchers.Default) { TasteScoring.onThisDay(data, today, tz, limit, Random.Default) }
    }

    /** Best albums of the artists the engine recommends, minus albums you own. */
    suspend fun albums(limit: Int = 24): List<TasteRec> = guarded {
        val p = getProfile()
        val recs = forYou(12).take(10)
        val lists = tastePool(recs) { r -> safeCall(emptyList<Album>()) { s.getArtistTopAlbums(r.name, 4) } }
        TasteScoring.mixAlbums(p, recs, lists, limit)
    }
}

/** Keeps the recommendations from being the same every time: varied seeds and a mixed list. */
internal object TasteRotation {
    /**
     * [n] seeds: the two biggest artists always, the others drawn (weighted, without repeat) among the top 3 x [n].
     * The same [salt] gives the same draw, so a list stays steady for a few hours.
     */
    fun pickSeeds(p: TasteProfile, n: Int, salt: Long, from: Map<String, Double> = p.weights): List<Pair<String, Double>> {
        val pool = p.seeds(n * 3, from)
        if (pool.size <= n || n <= 2) return pool.take(n)
        val rnd = Random(salt xor 0x5DEECE66DL)
        val anchors = pool.take(2)
        val drawn = pool.drop(2)
            .map { it to rnd.nextDouble().coerceAtLeast(1e-9).pow(1.0 / sqrt(it.second.coerceAtLeast(1e-6))) }
            .sortedByDescending { it.second }
            .take(n - 2)
            .map { it.first }
        return anchors + drawn
    }

    /** At most [cap] picks per first reason (the extra ones go to the end), then a light shuffle of the order. */
    fun diversify(list: List<TasteRec>, limit: Int, salt: Long, cap: Int = 3): List<TasteRec> {
        if (list.size <= 1) return list.take(limit)
        val rnd = Random(salt)
        val perReason = HashMap<String, Int>()
        val kept = ArrayList<TasteRec>()
        val extra = ArrayList<TasteRec>()
        for (r in list) {
            val k = r.reasons.firstOrNull().orEmpty()
            val c = perReason[k] ?: 0
            if (k.isEmpty() || c < cap) {
                kept.add(r)
                perReason[k] = c + 1
            } else {
                extra.add(r)
            }
        }
        return (kept + extra).withIndex()
            .sortedBy { it.index + rnd.nextDouble() * 8.0 }
            .map { it.value }
            .take(limit)
    }
}
