package com.sanobld.laststats.data.repository

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.LibraryMerge
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock

/**
 * Top lists of a user with the merge and split options applied.
 * With both options off the lists come straight from the service.
 * With one on, up to 3 raw pages (600 entries) are merged, kept for 3 minutes and sliced like a plain page.
 * When Last.fm and ListenBrainz are joined, the lists of the account itself are counted from the saved history
 * ([LocalTops]) because a service only knows its own plays. Other users always come from the service.
 */
object LibraryRepository {
    private const val TTL_MS = 180_000L
    private const val RAW_PAGE = 200
    private const val RAW_PAGES = 3
    private const val KNOWN_LIMIT = 500

    /** [rev] is the revision of the saved history a local list was counted from (0 for lists of the service). */
    private class Hit<T>(val at: Long, val list: List<T>, val rev: Long = 0L)

    private val lock = Mutex()
    private val artistHits = HashMap<String, Hit<Artist>>()
    private val albumHits = HashMap<String, Hit<Album>>()
    private val trackHits = HashMap<String, Hit<Track>>()

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()

    private fun keyOf(s: LastFmService, user: String?, type: String, period: Period): String =
        "${(user ?: s.username).lowercase()}|$type|${period.apiValue}|${LibraryMerge.mergeOn}|${LibraryMerge.splitOn}|${useLocal(s, user)}"

    /**
     * True when the list must be counted from the saved history: own account, both services joined,
     * and a history that is fully downloaded (a half history would give wrong numbers).
     */
    private fun useLocal(s: LastFmService, user: String?): Boolean {
        if (user != null && !user.equals(s.username, ignoreCase = true)) return false
        if (!DataSource.mergeActive(AppContainer.instance.settings)) return false
        return ScrobblesStore.getMeta() != null &&
            ScrobblesStore.getTotalScrobbleCount() > 0 &&
            ScrobblesStore.incompleteYears().isEmpty()
    }

    /** Saved scrobbles of the period. The periods of the service are rolling windows ending now. */
    private suspend fun localRecords(period: Period): List<com.sanobld.laststats.data.model.Scrobble> {
        val nowS = now() / 1000L
        val from = period.days?.let { nowS - it * 86_400L } ?: 0L
        return withContext(Dispatchers.Default) { ScrobblesStore.recordsBetween(from, nowS + 1) }
    }

    /** Pictures and links come from the service when it answers; the counts never do. */
    private suspend fun <T> serviceList(call: suspend () -> List<T>): List<T> = try {
        call()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    /** Drops every merged list. Call after the account or the options changed. */
    suspend fun clearCache() {
        lock.withLock {
            artistHits.clear()
            albumHits.clear()
            trackHits.clear()
        }
    }

    /**
     * Artist keys of a user, from the top 500 artists. They help the merge and split rules to tell a band name
     * with an "&" from a collaboration. Remembered per user. Empty set when the request fails.
     */
    suspend fun ensureKnown(s: LastFmService, user: String? = null): Set<String> {
        val u = user ?: s.username
        if (LibraryMerge.hasKnown(u)) return LibraryMerge.knownSync(u)
        return try {
            val raw = s.getTopArtists(Period.Overall, KNOWN_LIMIT, 1, user)
            LibraryMerge.rememberKnown(u, raw.map { it.name })
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun <T> slice(list: List<T>, limit: Int, page: Int): List<T> {
        val from = (page - 1).coerceAtLeast(0) * limit
        if (from >= list.size) return emptyList()
        return list.subList(from, (from + limit).coerceAtMost(list.size))
    }

    private suspend fun <T> raw(call: suspend (Int) -> List<T>): List<T> {
        val all = ArrayList<T>()
        for (p in 1..RAW_PAGES) {
            val chunk = call(p)
            all.addAll(chunk)
            if (chunk.size < RAW_PAGE) break
        }
        return all
    }

    private suspend fun <T> cached(
        hits: HashMap<String, Hit<T>>,
        key: String,
        rev: Long = 0L,
        build: suspend () -> List<T>,
    ): List<T> {
        val hit = lock.withLock { hits[key] }
        if (hit != null && hit.rev == rev && now() - hit.at <= TTL_MS) return hit.list
        val fresh = build()
        lock.withLock { hits[key] = Hit(now(), fresh, rev) }
        return fresh
    }

    suspend fun topArtists(s: LastFmService, period: Period, limit: Int, page: Int = 1, user: String? = null): List<Artist> {
        if (useLocal(s, user)) {
            val list = cached(artistHits, keyOf(s, user, "artists", period), ScrobblesStore.revision.value) {
                val counted = LocalTops.artists(localRecords(period))
                val service = serviceList { s.getTopArtists(period, RAW_PAGE, 1, user) }.associateBy { LocalTops.artistKey(it.name) }
                val withPics = counted.map { a -> service[LocalTops.artistKey(a.name)]?.let { a.copy(image = it.image, url = it.url, mbid = it.mbid) } ?: a }
                if (LibraryMerge.active) LibraryMerge.processArtists(withPics, ensureKnown(s, user)) else withPics
            }
            return slice(list, limit, page)
        }
        if (!LibraryMerge.active) return s.getTopArtists(period, limit, page, user)
        val list = cached(artistHits, keyOf(s, user, "artists", period)) {
            val known = ensureKnown(s, user)
            LibraryMerge.processArtists(raw { p -> s.getTopArtists(period, RAW_PAGE, p, user) }, known)
        }
        return slice(list, limit, page)
    }

    suspend fun topAlbums(s: LastFmService, period: Period, limit: Int, page: Int = 1, user: String? = null): List<Album> {
        if (useLocal(s, user)) {
            val list = cached(albumHits, keyOf(s, user, "albums", period), ScrobblesStore.revision.value) {
                val counted = LocalTops.albums(localRecords(period))
                val service = serviceList { s.getTopAlbums(period, RAW_PAGE, 1, user) }.associateBy { LocalTops.albumKey(it.name, it.artist) }
                val withPics = counted.map { a -> service[LocalTops.albumKey(a.name, a.artist)]?.let { a.copy(image = it.image, url = it.url, mbid = it.mbid) } ?: a }
                if (LibraryMerge.mergeOn) LibraryMerge.processAlbums(withPics, ensureKnown(s, user)) else withPics
            }
            return slice(list, limit, page)
        }
        if (!LibraryMerge.mergeOn) return s.getTopAlbums(period, limit, page, user)
        val list = cached(albumHits, keyOf(s, user, "albums", period)) {
            val known = ensureKnown(s, user)
            LibraryMerge.processAlbums(raw { p -> s.getTopAlbums(period, RAW_PAGE, p, user) }, known)
        }
        return slice(list, limit, page)
    }

    suspend fun topTracks(s: LastFmService, period: Period, limit: Int, page: Int = 1, user: String? = null): List<Track> {
        if (useLocal(s, user)) {
            val list = cached(trackHits, keyOf(s, user, "tracks", period), ScrobblesStore.revision.value) {
                val counted = LocalTops.tracks(localRecords(period))
                val service = serviceList { s.getTopTracks(period, RAW_PAGE, 1, user) }.associateBy { LocalTops.trackKey(it.name, it.artist) }
                val withPics = counted.map { t -> service[LocalTops.trackKey(t.name, t.artist)]?.let { t.copy(image = it.image, url = it.url, mbid = it.mbid, durationSeconds = it.durationSeconds) } ?: t }
                if (LibraryMerge.mergeOn) LibraryMerge.processTracks(withPics, ensureKnown(s, user)) else withPics
            }
            return slice(list, limit, page)
        }
        if (!LibraryMerge.mergeOn) return s.getTopTracks(period, limit, page, user)
        val list = cached(trackHits, keyOf(s, user, "tracks", period)) {
            val known = ensureKnown(s, user)
            LibraryMerge.processTracks(raw { p -> s.getTopTracks(period, RAW_PAGE, p, user) }, known)
        }
        return slice(list, limit, page)
    }
}
