package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** One scrobble of the selected day. [ts] is in Unix seconds. */
data class DayTrack(val name: String, val artist: String, val album: String, val ts: Long, val image: String = "")

object HistoryEngine {
    /** Start (inclusive) and end (exclusive) of [date] in Unix seconds. */
    fun dayBounds(date: LocalDate, tz: TimeZone = TimeZone.currentSystemDefault()): Pair<Long, Long> {
        val a = date.atStartOfDayIn(tz).epochSeconds
        val b = date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(tz).epochSeconds
        return a to b
    }

    /** Scrobbles of [date] from the records of its year, newest first. */
    fun localDay(records: List<Scrobble>, date: LocalDate, tz: TimeZone = TimeZone.currentSystemDefault()): List<DayTrack> {
        val (a, b) = dayBounds(date, tz)
        return records.filter { it.ts in a until b }
            .sortedByDescending { it.ts }
            .map { DayTrack(it.track, it.artist, it.album, it.ts) }
    }

    /** Cheap fingerprint to know if two lists of the same day differ. */
    fun daySig(l: List<DayTrack>): String =
        "${l.size}|${l.firstOrNull()?.ts ?: ""}|${l.lastOrNull()?.ts ?: ""}"

    fun uniqueAlbums(l: List<DayTrack>): Int = l.map { it.album }.filter { it.isNotEmpty() }.toSet().size

    fun uniqueArtists(l: List<DayTrack>, known: Set<String>): Int {
        val set = HashSet<String>()
        for (t in l) {
            if (t.artist.isEmpty()) continue
            val parts = if (LibraryMerge.splitOn) LibraryMerge.artistParts(t.artist, known, ambiguous = true) else listOf(t.artist)
            for (p in parts) set.add(if (LibraryMerge.active) LibraryMerge.artistKey(p) else p)
        }
        return set.size
    }

    /** "HH:mm" in the given zone. */
    fun timeString(ts: Long, tz: TimeZone = TimeZone.currentSystemDefault()): String {
        if (ts <= 0L) return ""
        val t = Instant.fromEpochSeconds(ts).toLocalDateTime(tz)
        return "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
    }

    /** Tracks grouped by the end of their hour ("HH:00"), latest key first. */
    fun byHour(l: List<DayTrack>, tz: TimeZone = TimeZone.currentSystemDefault()): List<Pair<String, List<DayTrack>>> {
        val map = LinkedHashMap<String, MutableList<DayTrack>>()
        for (t in l) {
            val key = if (t.ts > 0L) {
                val h = Instant.fromEpochSeconds(t.ts).toLocalDateTime(tz).hour
                "${((h + 1) % 24).toString().padStart(2, '0')}:00"
            } else "—"
            map.getOrPut(key) { ArrayList() }.add(t)
        }
        return map.entries.sortedByDescending { it.key }.map { it.key to it.value.toList() }
    }

    /** The [limit] most frequent non-empty values. */
    fun topCounts(values: List<String>, limit: Int = 10): List<Pair<String, Int>> {
        val map = LinkedHashMap<String, Int>()
        for (v in values) if (v.isNotEmpty()) map[v] = (map[v] ?: 0) + 1
        return map.entries.sortedByDescending { it.value }.take(limit).map { it.key to it.value }
    }
}
