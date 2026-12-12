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
 */
object HistoryMerge {
    const val TOLERANCE = 60L
    private const val PAGE_DELAY_MS = 200L

    private fun title(s: String): String = LibraryMerge.alnum(LibraryMerge.cleanTrack(s))

    private fun artist(s: String): String = LibraryMerge.artistKey(s)

    private fun sameArtist(a: String, b: String): Boolean =
        a == b || (a.length >= 3 && b.length >= 3 && (a.contains(b) || b.contains(a)))

    /** The records of [extra] that are not already in [base], sorted by time. */
    fun fill(base: List<Scrobble>, extra: List<Scrobble>): List<Scrobble> {
        val sortedBase = base.sortedBy { it.ts }
        val times = HashMap<String, MutableList<Long>>()
        val artists = HashMap<String, MutableList<String>>()
        val used = HashMap<String, MutableList<Boolean>>()
        for (r in sortedBase) {
            val k = title(r.track)
            times.getOrPut(k) { ArrayList() }.add(r.ts)
            artists.getOrPut(k) { ArrayList() }.add(artist(r.artist))
            used.getOrPut(k) { ArrayList() }.add(false)
        }
        val out = ArrayList<Scrobble>()
        for (r in extra.sortedBy { it.ts }) {
            val k = title(r.track)
            val t = times[k]
            var hit = -1
            if (t != null) {
                var lo = 0
                var hi = t.size
                while (lo < hi) {
                    val m = (lo + hi) ushr 1
                    if (t[m] < r.ts - TOLERANCE) lo = m + 1 else hi = m
                }
                val a = artist(r.artist)
                var best = Long.MAX_VALUE
                val u = used.getValue(k)
                val arts = artists.getValue(k)
                var i = lo
                while (i < t.size && t[i] <= r.ts + TOLERANCE) {
                    if (!u[i] && sameArtist(arts[i], a)) {
                        val d = abs(t[i] - r.ts)
                        if (d < best) {
                            best = d
                            hit = i
                        }
                    }
                    i++
                }
                if (hit >= 0) u[hit] = true
            }
            if (hit < 0) out.add(r)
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
