package com.sanobld.laststats.domain

import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.LbAdapter
import com.sanobld.laststats.data.remote.InternalKeys
import com.sanobld.laststats.data.remote.LfmInLb
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Joins the listening history of Last.fm and ListenBrainz.
 * The main service keeps all its records. A record of the other service is added only when it fills a hole:
 * the same track and artist within [TOLERANCE] seconds of a main record means "same play" (two scrobblers
 * can have different clocks). One main record absorbs one other record, so a real repeat stays.
 * Within that minute, a title or an artist written with one character more, less or different
 * ("Ke$ha" / "Kesha", "Tik Tok" / "TikTok!") still counts as the same: two services rarely write a name
 * exactly alike. An exact match is always preferred to a near one.
 * The same rules run in the website's backup page (site/js/backup.js, fill).
 */
object HistoryMerge {
    const val TOLERANCE = 60L
    private const val PAGE_DELAY_MS = 200L

    private fun title(s: String): String = LibraryMerge.alnum(LibraryMerge.cleanTrack(s))

    private fun artist(s: String): String = LibraryMerge.artistKey(s)

    /** Same text, or (both at least 4 characters) one character added, removed or changed. */
    internal fun near(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.length < 4 || b.length < 4 || abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var diff = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                i++
                j++
                continue
            }
            if (++diff > 1) return false
            when {
                a.length > b.length -> i++
                a.length < b.length -> j++
                else -> {
                    i++
                    j++
                }
            }
        }
        return diff + (a.length - i) + (b.length - j) <= 1
    }

    private fun sameArtist(a: String, b: String): Boolean =
        a == b || (a.length >= 3 && b.length >= 3 && (a.contains(b) || b.contains(a))) || near(a, b)

    /** The records of [extra] that are not already in [base], sorted by time. */
    fun fill(base: List<Scrobble>, extra: List<Scrobble>): List<Scrobble> {
        val sortedBase = base.sortedBy { it.ts }
        val n = sortedBase.size
        val ts = LongArray(n) { sortedBase[it].ts }
        val titles = Array(n) { title(sortedBase[it].track) }
        val artists = Array(n) { artist(sortedBase[it].artist) }
        val used = BooleanArray(n)
        val out = ArrayList<Scrobble>()
        for (r in extra.sortedBy { it.ts }) {
            val k = title(r.track)
            val a = artist(r.artist)
            // First main record not older than the window
            var lo = 0
            var hi = n
            while (lo < hi) {
                val m = (lo + hi) ushr 1
                if (ts[m] < r.ts - TOLERANCE) lo = m + 1 else hi = m
            }
            // Best free record in the window: exact names first, then the closest in time
            var hit = -1
            var bestExact = false
            var best = Long.MAX_VALUE
            var i = lo
            while (i < n && ts[i] <= r.ts + TOLERANCE) {
                if (!used[i] && near(titles[i], k) && sameArtist(artists[i], a)) {
                    val exact = titles[i] == k && artists[i] == a
                    val d = abs(ts[i] - r.ts)
                    if ((exact && !bestExact) || (exact == bestExact && d < best)) {
                        hit = i
                        bestExact = exact
                        best = d
                    }
                }
                i++
            }
            if (hit >= 0) used[hit] = true else out.add(r)
        }
        return out
    }

    /** [main] plus what [other] adds, sorted by time. */
    fun combine(main: List<Scrobble>, other: List<Scrobble>): List<Scrobble> =
        (main + fill(main, other)).sortedBy { it.ts }

    /**
     * History of the service that is not the main one, from [from] to [to] (unix seconds, both optional).
     * Throws when a page fails, so the caller can retry later.
     */
    suspend fun fetchOther(
        settings: SettingsStore,
        from: Long? = null,
        to: Long? = null,
        onProgress: ((Int) -> Unit)? = null,
    ): List<Scrobble> {
        val acc = DataSource.accounts(settings)
        if (!DataSource.lb) {
            // Main is Last.fm, the other one is ListenBrainz.
            return LbAdapter.fetchRange(acc.lbUser, from, to, onProgress)
                .map { Scrobble(it.ts, it.track, it.artist, it.album) }
        }
        // Main is ListenBrainz, the other one is Last.fm.
        val key = settings.get(com.sanobld.laststats.data.local.Prefs.mergeLfmKey).ifEmpty { InternalKeys.pick(settings) }
        if (key.isEmpty()) throw Exception(tx("lbl_key_needed"))
        val svc = LastFmService(apiKey = key, username = acc.lfmUser)
        val out = ArrayList<Scrobble>()
        LfmInLb.allow {
            var page = 1
            var pages = 1
            do {
                val res = svc.getRecentTracks(limit = 200, page = page, from = from, to = to, user = acc.lfmUser)
                pages = res.totalPages
                for (t in res.tracks) {
                    if (t.nowPlaying || t.playedAt <= 0L) continue
                    out.add(Scrobble(t.playedAt, t.name, t.artist, t.album))
                }
                onProgress?.invoke(out.size)
                page++
                if (page <= pages) delay(PAGE_DELAY_MS)
            } while (page <= pages)
        }
        return out
    }
}
