package com.sanobld.laststats.data.repository

import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.ItemStats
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
 * When Last.fm and ListenBrainz are joined, or Spotify plays were imported, the lists of the account itself are
 * counted from the saved history ([LocalTops]) because a service only knows its own plays. While that history is
 * not fully downloaded, each item keeps the larger of the two counts. Other users always come from the service.
 */
object LibraryRepository {
    private const val TTL_MS = 180_000L
    private const val RAW_PAGE = 200
    private const val RAW_PAGES = 3
    private const val KNOWN_LIMIT = 500
    private const val EVERYTHING = 10_000_000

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
     * True when the list must be counted from the saved history: own account, both services joined or
     * files imported.
     */
    private fun useLocal(s: LastFmService, user: String?): Boolean {
        if (user != null && !user.equals(s.username, ignoreCase = true)) return false
        return ScrobblesRepository.localIsRicher()
    }

    /** Changes when the saved history or the imported plays do: local lists are then counted again. */
    private fun localRev(): Long = ScrobblesStore.revision.value * 1_000_003L + ImportedPlaysStore.revision

    /**
     * [local] as it is when the whole history is on the device. Before that, each item takes the larger of
     * its local count and the one of the service, which knows the years still to download.
     */
    private fun <T> withService(local: List<T>, service: List<T>, key: (T) -> String, plays: (T) -> Long, set: (T, Long) -> T): List<T> {
        if (ScrobblesRepository.historyComplete()) return local
        val out = LinkedHashMap<String, T>()
        for (item in local) out[key(item)] = item
        for (item in service) {
            val k = key(item)
            val mine = out[k]
            if (mine == null) out[k] = item else if (plays(item) > plays(mine)) out[k] = set(mine, plays(item))
        }
        return out.values.sortedByDescending(plays)
    }

    /** Saved scrobbles of the period. The periods of the service are rolling windows ending now. */
    private suspend fun localRecords(period: Period): List<com.sanobld.laststats.data.model.Scrobble> {
        val nowS = now() / 1000L
        val from = period.days?.let { nowS - it * 86_400L } ?: 0L
        return ScrobblesRepository.playsBetween(from, nowS + 1)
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
        // A list of the whole history counted from the device only changes with it (see [localRev]): kept, as
        // counting it again takes time on a small device
        val lasting = rev != 0L && "|${Period.Overall.apiValue}|" in key && ScrobblesRepository.historyComplete()
        if (hit != null && hit.rev == rev && (lasting || now() - hit.at <= TTL_MS)) return hit.list
        val fresh = build()
        lock.withLock { hits[key] = Hit(now(), fresh, rev) }
        return fresh
    }

    /**
     * Rank and plays of one item of the account, counted like its rankings. Null when the device knows no more
     * than the service, or does not know the item. [type]: "artists", "albums" or "tracks".
     */
    suspend fun ownItemStats(s: LastFmService, type: String, name: String, artist: String, period: Period): ItemStats? {
        if (!useLocal(s, null)) return null
        val wanted = when (type) {
            "artists" -> LocalTops.artistKey(name)
            "albums" -> LocalTops.albumKey(name, artist)
            else -> LocalTops.trackKey(name, artist)
        }
        val list: List<Pair<String, Long>> = withContext(Dispatchers.Default) {
            when (type) {
                "artists" -> topArtists(s, period, EVERYTHING).map { LocalTops.artistKey(it.name) to it.playCount }
                "albums" -> topAlbums(s, period, EVERYTHING).map { LocalTops.albumKey(it.name, it.artist) to it.playCount }
                else -> topTracks(s, period, EVERYTHING).map { LocalTops.trackKey(it.name, it.artist) to it.playCount }
            }
        }
        val i = list.indexOfFirst { it.first == wanted }
        if (i < 0) return null
        return ItemStats(i + 1, list[i].second.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    }

    /**
     * Plays of an album or a track counted from the history saved on the device, for a service that
     * gives no number for them (ListenBrainz). Null when the device has none.
     */
    suspend fun devicePlays(type: String, name: String, artist: String, period: Period): Int? {
        val records = localRecords(period)
        return withContext(Dispatchers.Default) {
            val n = when (type) {
                "albums" -> LocalTops.albumKey(name, artist).let { k -> LocalTops.albums(records).firstOrNull { LocalTops.albumKey(it.name, it.artist) == k }?.playCount }
                "tracks" -> LocalTops.trackKey(name, artist).let { k -> LocalTops.tracks(records).firstOrNull { LocalTops.trackKey(it.name, it.artist) == k }?.playCount }
                else -> null
            }
            n?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt()
        }
    }

    suspend fun topArtists(s: LastFmService, period: Period, limit: Int, page: Int = 1, user: String? = null): List<Artist> {
        if (useLocal(s, user)) {
            val list = cached(artistHits, keyOf(s, user, "artists", period), localRev()) {
              withContext(Dispatchers.Default) {
                val counted = LocalTops.artists(localRecords(period))
                val service = serviceList { s.getTopArtists(period, RAW_PAGE, 1, user) }.associateBy { LocalTops.artistKey(it.name) }
                val withPics = counted.map { a -> service[LocalTops.artistKey(a.name)]?.let { a.copy(image = it.image, url = it.url, mbid = it.mbid) } ?: a }
                val all = withService(withPics, service.values.toList(), { LocalTops.artistKey(it.name) }, { it.playCount }) { a, n -> a.copy(playCount = n) }
                if (LibraryMerge.active) LibraryMerge.processArtists(all, ensureKnown(s, user)) else all
              }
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
            val list = cached(albumHits, keyOf(s, user, "albums", period), localRev()) {
              withContext(Dispatchers.Default) {
                val counted = LocalTops.albums(localRecords(period))
                val service = serviceList { s.getTopAlbums(period, RAW_PAGE, 1, user) }.associateBy { LocalTops.albumKey(it.name, it.artist) }
                val withPics = counted.map { a -> service[LocalTops.albumKey(a.name, a.artist)]?.let { a.copy(image = it.image, url = it.url, mbid = it.mbid) } ?: a }
                val all = withService(withPics, service.values.toList(), { LocalTops.albumKey(it.name, it.artist) }, { it.playCount }) { a, n -> a.copy(playCount = n) }
                if (LibraryMerge.mergeOn) LibraryMerge.processAlbums(all, ensureKnown(s, user)) else all
              }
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
            val list = cached(trackHits, keyOf(s, user, "tracks", period), localRev()) {
              withContext(Dispatchers.Default) {
                val counted = LocalTops.tracks(localRecords(period))
                val service = serviceList { s.getTopTracks(period, RAW_PAGE, 1, user) }.associateBy { LocalTops.trackKey(it.name, it.artist) }
                val withPics = counted.map { t -> service[LocalTops.trackKey(t.name, t.artist)]?.let { t.copy(image = it.image, url = it.url, mbid = it.mbid, durationSeconds = it.durationSeconds) } ?: t }
                val all = withService(withPics, service.values.toList(), { LocalTops.trackKey(it.name, it.artist) }, { it.playCount }) { t, n -> t.copy(playCount = n) }
                if (LibraryMerge.mergeOn) LibraryMerge.processTracks(all, ensureKnown(s, user)) else all
              }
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
