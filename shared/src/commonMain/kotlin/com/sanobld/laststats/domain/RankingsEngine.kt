package com.sanobld.laststats.domain

import com.sanobld.laststats.core.LocalClock
import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Builds a ranking from local scrobbles. */
object RankingsEngine {
    /** Keeps scrobbles of one month (1..12). Month 0 keeps everything. */
    fun filterMonth(records: List<Scrobble>, month: Int, tz: TimeZone = TimeZone.currentSystemDefault()): List<Scrobble> {
        if (month == 0) return records
        val clock = LocalClock(tz)
        return records.filter { clock.date(it.ts).monthNumber == month }
    }

    /** Most played first. Rows without a usable name are skipped. */
    fun top(records: List<Scrobble>, type: ItemType, known: Set<String>): List<TallyRow> {
        val tally = LocalTally(known)
        for (r in records) {
            when (type) {
                ItemType.Artists -> if (r.artist.isNotEmpty()) tally.addScrobble(type, r.artist, "")
                ItemType.Albums -> if (r.album.isNotEmpty() || r.artist.isNotEmpty()) tally.addScrobble(type, r.album, r.artist)
                ItemType.Tracks -> if (r.track.isNotEmpty() || r.artist.isNotEmpty()) tally.addScrobble(type, r.track, r.artist)
            }
        }
        return tally.sorted()
    }
}
