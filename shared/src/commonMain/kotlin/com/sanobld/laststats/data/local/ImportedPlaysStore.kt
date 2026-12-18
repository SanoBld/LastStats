package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.data.model.Scrobble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray

/**
 * Plays imported from a file (a Spotify data export), kept apart from the synced history.
 *
 * They are added to the history once, and also kept here: when a year is downloaded again from Last.fm or
 * ListenBrainz, it replaces the whole year, so its imported plays are merged in again from this store.
 * One file per year, in the format of the history backups ([ts, track, artist, album]).
 */
object ImportedPlaysStore {
    private val dir by lazy { StorageIo.path(appDataDirectory(), "imported_plays") }
    private val lock = Mutex()

    private fun file(year: Int) = dir / "$year.json"

    private fun yearOf(ts: Long): Int = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault()).year

    private fun key(r: Scrobble) = "${r.ts}\u0001${r.track}\u0001${r.artist}"

    private fun read(year: Int): List<Scrobble> {
        val text = StorageIo.readText(file(year)) ?: return emptyList()
        return try {
            AppJson.parseToJsonElement(text).asArray()?.mapNotNull { Scrobble.fromJsonArray(it) } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun write(year: Int, records: List<Scrobble>) {
        StorageIo.writeText(file(year), JsonArray(records.map { it.toJsonArray() }).toString())
    }

    /** Keeps [plays] (a play already kept is not added twice). */
    suspend fun add(plays: List<Scrobble>) = withContext(Dispatchers.Default) {
        lock.withLock {
            for ((year, list) in plays.groupBy { yearOf(it.ts) }) {
                val seen = HashSet<String>()
                val merged = ArrayList<Scrobble>()
                for (r in read(year) + list) if (seen.add(key(r))) merged.add(r)
                merged.sortBy { it.ts }
                write(year, merged)
            }
        }
    }

    /** Kept plays between two Unix times (end excluded), oldest first. */
    suspend fun between(fromTs: Long, toTs: Long): List<Scrobble> = withContext(Dispatchers.Default) {
        if (toTs <= fromTs) return@withContext emptyList()
        lock.withLock {
            val out = ArrayList<Scrobble>()
            for (y in yearOf(fromTs) - 1..yearOf(toTs - 1) + 1) {
                for (r in read(y)) if (r.ts in fromTs until toTs) out.add(r)
            }
            out.sortBy { it.ts }
            out
        }
    }

    /** Every kept play, by the year of its file. */
    suspend fun byYear(): Map<Int, List<Scrobble>> = withContext(Dispatchers.Default) {
        lock.withLock {
            StorageIo.list(dir).mapNotNull { p -> p.name.removeSuffix(".json").toIntOrNull() }
                .sorted().associateWith { read(it) }.filterValues { it.isNotEmpty() }
        }
    }

    /** Number of kept plays. */
    suspend fun count(): Int = byYear().values.sumOf { it.size }

    /** Forgets every imported play (logout, account change, or on request). */
    suspend fun clear() = withContext(Dispatchers.Default) {
        lock.withLock { StorageIo.clearDir(dir) }
    }
}
