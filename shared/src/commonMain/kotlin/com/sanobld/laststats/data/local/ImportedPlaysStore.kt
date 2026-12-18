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
 * They are added to the history when their year is on the device, and also kept here: when a year is downloaded again from Last.fm or
 * ListenBrainz, it replaces the whole year, so its imported plays are merged in again from this store.
 * One file per year, in the format of the history backups ([ts, track, artist, album]).
 *
 * Plays of a year not downloaded yet wait here only, and join the history when that year is downloaded.
 */
object ImportedPlaysStore {
    private val dir by lazy { StorageIo.path(appDataDirectory(), "imported_plays") }
    private val lock = Mutex()

    /**
     * Held while a year of the history and its imported plays are put together (a download, an import), so a
     * play imported during a download is neither lost nor added twice.
     */
    val mergeLock = Mutex()

    /** Prefix of the entries of a history backup that hold these plays, one per year. */
    const val BACKUP_PREFIX = "imported_"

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

    /**
     * Forgets the kept plays between two Unix times (end excluded) that are not in [keep]: they were found in
     * the history of the service, so they are not needed any more.
     */
    suspend fun keepOnly(fromTs: Long, toTs: Long, keep: List<Scrobble>) = withContext(Dispatchers.Default) {
        if (toTs <= fromTs) return@withContext
        val keys = keep.mapTo(HashSet()) { key(it) }
        lock.withLock {
            for (y in yearOf(fromTs) - 1..yearOf(toTs - 1) + 1) {
                val list = read(y)
                if (list.isEmpty()) continue
                val left = list.filter { it.ts !in fromTs until toTs || key(it) in keys }
                if (left.size == list.size) continue
                if (left.isEmpty()) StorageIo.delete(file(y)) else write(y, left)
            }
        }
    }

    /** Every kept play, by the year of its file. */
    suspend fun byYear(): Map<Int, List<Scrobble>> = withContext(Dispatchers.Default) {
        lock.withLock {
            StorageIo.list(dir).mapNotNull { p -> p.name.removeSuffix(".json").toIntOrNull() }
                .sorted().associateWith { read(it) }.filterValues { it.isNotEmpty() }
        }
    }

    /** The kept plays as backup entries ([BACKUP_PREFIX] + year to the JSON text of the year). */
    suspend fun exportRaw(): Map<String, String> =
        byYear().entries.associate { (y, list) -> "$BACKUP_PREFIX$y" to JsonArray(list.map { it.toJsonArray() }).toString() }

    /** Keeps the plays of the [BACKUP_PREFIX] entries of a backup. Other entries are skipped. */
    suspend fun importRaw(raw: Map<String, String>) {
        val plays = ArrayList<Scrobble>()
        for ((k, text) in raw) {
            if (!k.startsWith(BACKUP_PREFIX)) continue
            val list = try {
                AppJson.parseToJsonElement(text).asArray()?.mapNotNull { Scrobble.fromJsonArray(it) }
            } catch (_: Exception) {
                null
            }
            if (list != null) plays.addAll(list)
        }
        if (plays.isNotEmpty()) add(plays)
    }

    /** Number of kept plays. */
    suspend fun count(): Int = byYear().values.sumOf { it.size }

    /** Forgets every imported play (logout, account change, or on request). */
    suspend fun clear() = withContext(Dispatchers.Default) {
        lock.withLock { StorageIo.clearDir(dir) }
    }
}
