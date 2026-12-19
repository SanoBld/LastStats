package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.int
import com.sanobld.laststats.core.long
import com.sanobld.laststats.data.model.Scrobble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Years that have data and the time of the last sync (epoch milliseconds). */
data class SyncMeta(
    val loadedYears: List<Int>,
    val lastSyncTs: Long,
)

/** Result of checking a backup before importing anything. */
data class ScrobbleImportCheck(
    val validYears: List<Int>,
    val brokenYears: List<Int>,
) {
    val hasErrors: Boolean get() = brokenYears.isNotEmpty()
}

/** True when the scrobble has a track and an artist. An old bug stored a map as text in the artist. */
val Scrobble.hasMetadata: Boolean
    get() = track.isNotEmpty() && artist.isNotEmpty() && !artist.startsWith("{")

/**
 * The full scrobble history, saved in a Room database, one list per year.
 *
 * At start only a summary of each year is read (size, newest time, names missing), plus the scrobbles of
 * this year and the last one. Older years are read from the database the first time a screen asks for them,
 * then stay in memory. Data is never removed by a timer. Only [clear] (logout) empties it.
 * Writes update memory first, then the database.
 */
object ScrobblesStore {
    private const val FILE_VERSION = 2
    private const val META_LAST_SYNC = "last_sync_ts"

    /** Summary of one known year, kept without its scrobbles. */
    private class YearInfo(val size: Int, val lastTs: Long, val full: Boolean)

    private var db: ScrobblesDatabase? = null
    private var loaded = false

    /** Years whose last write to the database failed. They are written again at the next write. */
    private val dirtyYears = HashSet<Int>()
    private val initLock = Mutex()
    private val writeLock = Mutex()
    private val loadLock = Mutex()

    /** Every year that has data on this device, loaded in memory or not. */
    private val _info = MutableStateFlow<Map<Int, YearInfo>>(emptyMap())

    /** The years read in memory so far, each sorted by time. */
    private val _years = MutableStateFlow<Map<Int, List<Scrobble>>>(emptyMap())
    private val _yearOk = MutableStateFlow<Map<Int, Boolean>>(emptyMap())
    private val _meta = MutableStateFlow<SyncMeta?>(null)
    private val _revision = MutableStateFlow(0L)

    /** Goes up on every change, so screens can reload when the history changes. */
    val revision: StateFlow<Long> = _revision

    /** Live meta (loaded years and last sync). */
    val metaFlow: StateFlow<SyncMeta?> = _meta

    private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

    private fun bump() {
        _revision.update { it + 1 }
    }

    private fun playKey(r: Scrobble): String = "${r.ts}\u0001${r.track}\u0001${r.artist}"

    private fun yearOf(ts: Long): Int =
        Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault()).year

    private fun dao(): ScrobblesDao? = db?.dao()

    /** The database, opened again when the first try failed (a full disk, a locked file). Null when it still fails. */
    private suspend fun ensureDb(): ScrobblesDao? {
        dao()?.let { return it }
        return try {
            val database = openScrobblesDatabase()
            db = database
            database.dao()
        } catch (_: Exception) {
            null
        }
    }

    private fun infoOf(records: List<Scrobble>): YearInfo =
        YearInfo(records.size, records.lastOrNull()?.ts ?: 0L, records.all { it.hasMetadata })

    /** Puts a whole year in memory and updates its summary. */
    /**
     * The same list with one copy of each track, artist and album name. A downloaded year holds a new
     * text for every play; sharing them keeps a big history much lighter on modest phones.
     */
    private fun shareTexts(records: List<Scrobble>): List<Scrobble> {
        val pool = HashMap<String, String>()
        fun one(s: String) = pool.getOrPut(s) { s }
        val out = ArrayList<Scrobble>(records.size)
        for (r in records) {
            val t = one(r.track)
            val a = one(r.artist)
            val b = one(r.album)
            out.add(if (t === r.track && a === r.artist && b === r.album) r else r.copy(track = t, artist = a, album = b))
        }
        return out
    }

    private fun putYear(year: Int, records: List<Scrobble>) {
        _years.update { it + (year to records) }
        _info.update { it + (year to infoOf(records)) }
    }

    // ── Start ────────────────────────────────────────────────────────────────

    /**
     * Opens the database and reads the summary of every year, then this year and the last one
     * (the dashboard, recaps and widgets show the last 12 months). Safe to call many times.
     */
    suspend fun init() {
        if (loaded) return
        initLock.withLock {
            if (loaded) return
            try {
                val database = openScrobblesDatabase()
                db = database
                val dao = database.dao()
                val summaries = dao.yearSummaries()
                val statuses = dao.statuses()
                val lastSync = dao.meta(META_LAST_SYNC) ?: 0L
                val info = HashMap<Int, YearInfo>()
                for (s in summaries) info[s.year] = YearInfo(s.plays, s.lastTs, s.missing == 0)
                // A year that finished loading with no scrobble is known too
                for (s in statuses) if (!info.containsKey(s.year)) info[s.year] = YearInfo(0, 0L, true)
                _info.value = info
                _yearOk.value = statuses.associate { it.year to it.complete }
                _meta.value = buildMeta(lastSync)
                val thisYear = yearOf(nowMs() / 1000)
                for (y in listOf(thisYear, thisYear - 1)) loadYear(y)
            } catch (_: Exception) {
                // The history stays empty in memory. The app keeps working and loads it again from the network.
                // The database is opened again by the next write (see [ensureDb]).
            } finally {
                loaded = true
                bump()
            }
        }
    }

    /**
     * The scrobbles of a known year, read from the database the first time. Null when the year is unknown.
     * A failed read gives an empty list that is not kept, so the next call tries again.
     */
    private suspend fun loadYear(year: Int): List<Scrobble>? {
        _years.value[year]?.let { return it }
        val known = _info.value[year] ?: return null
        if (known.size == 0) return emptyList()
        return loadLock.withLock {
            _years.value[year]?.let { return@withLock it }
            val rows = try {
                dao()?.forYear(year)
            } catch (_: Exception) {
                null
            } ?: return@withLock emptyList()
            val list = withContext(Dispatchers.Default) {
                // The same artist and album come back thousands of times: one copy of each text in memory
                val pool = HashMap<String, String>()
                fun one(s: String) = pool.getOrPut(s) { s }
                val out = ArrayList<Scrobble>(rows.size)
                for (r in rows) out.add(Scrobble(r.ts, one(r.track), one(r.artist), one(r.album)))
                out
            }
            // A write made while reading wins: it is newer than the database.
            // A year emptied while reading (logout) is not put back.
            var kept: List<Scrobble> = list
            _years.update { cur ->
                val now = cur[year]
                when {
                    now != null -> cur.also { kept = now }
                    !_info.value.containsKey(year) -> cur.also { kept = emptyList() }
                    else -> cur + (year to list)
                }
            }
            kept
        }
    }

    private fun buildMeta(lastSync: Long): SyncMeta? {
        val keys = _info.value.keys.sorted()
        if (keys.isEmpty() && lastSync == 0L) return null
        return SyncMeta(loadedYears = keys, lastSyncTs = lastSync)
    }

    // ── Reads ────────────────────────────────────────────────────────────────

    /** The scrobbles of one year, oldest first. Null when the year is not on this device. */
    suspend fun getRecords(year: Int): List<Scrobble>? {
        init()
        return loadYear(year)
    }

    suspend fun getTimestamps(year: Int): List<Long>? = getRecords(year)?.map { it.ts }

    /** True when the year is on this device (in memory or still only in the database). */
    fun isYearCached(year: Int): Boolean = _info.value.containsKey(year)

    /** Number of scrobbles of a year on this device, without reading them. Null when the year is not there. */
    fun yearSize(year: Int): Int? = _info.value[year]?.size

    /**
     * True when the year was loaded without error and every scrobble has its track and artist.
     * A year with no scrobble that finished loading counts as complete.
     */
    fun isYearComplete(year: Int): Boolean {
        val info = _info.value[year] ?: return false
        if (_yearOk.value[year] == false) return false
        return info.size == 0 || info.full
    }

    fun getMeta(): SyncMeta? = _meta.value

    fun getTotalScrobbleCount(): Int = _info.value.values.sumOf { it.size }

    fun getCachedYears(): List<Int> = _info.value.keys.sorted()

    /** Every scrobble, oldest first. Reads the years not yet in memory. */
    suspend fun allRecords(): List<Scrobble> {
        init()
        val years = getCachedYears()
        val lists = years.map { loadYear(it).orEmpty() }
        val out = ArrayList<Scrobble>(lists.sumOf { it.size })
        for (l in lists) out.addAll(l)
        return out
    }

    /** Unix seconds of the newest cached scrobble, 0 when the history is empty. */
    fun lastCachedTimestamp(): Long = _info.value.values.maxOfOrNull { it.lastTs } ?: 0L

    /** Years that are cached but not complete. They must be downloaded again. */
    fun incompleteYears(): List<Int> = getCachedYears().filter { !isYearComplete(it) }

    /** Scrobbles between two Unix times (end excluded), oldest first. Reads only the years it needs. */
    suspend fun recordsBetween(fromTs: Long, toTs: Long): List<Scrobble> {
        if (toTs <= fromTs) return emptyList()
        init()
        val out = ArrayList<Scrobble>()
        val yFrom = yearOf(fromTs) - 1
        val yTo = yearOf(toTs - 1) + 1
        for (y in yFrom..yTo) {
            val list = loadYear(y) ?: continue
            // Each year is sorted by time: jump straight to the range instead of reading the whole year
            val start = lowerBound(list, fromTs)
            val end = lowerBound(list, toTs)
            if (start < end) out.addAll(list.subList(start, end))
        }
        // Years can overlap a little (a time zone change): sort only in that rare case
        if (!isSortedByTs(out)) out.sortBy { it.ts }
        return out
    }

    /** First index whose time is at least [ts], in a list sorted by time. */
    private fun lowerBound(list: List<Scrobble>, ts: Long): Int {
        var lo = 0
        var hi = list.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (list[mid].ts < ts) lo = mid + 1 else hi = mid
        }
        return lo
    }

    private fun isSortedByTs(list: List<Scrobble>): Boolean {
        for (i in 1 until list.size) if (list[i - 1].ts > list[i].ts) return false
        return true
    }

    // ── Reads (from the database) ────────────────────────────────────────────

    /** Live total, straight from the database. Empty flow when the database could not open. */
    fun countFlow(): Flow<Int>? = dao()?.countFlow()

    suspend fun search(query: String, limit: Int = 200): List<Scrobble> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return try {
            dao()?.search(q, limit)?.map { it.toScrobble() } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun topArtists(fromTs: Long, toTs: Long, limit: Int): List<NameCount> = try {
        dao()?.topArtists(fromTs, toTs, limit) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun topTracks(fromTs: Long, toTs: Long, limit: Int): List<ItemCount> = try {
        dao()?.topTracks(fromTs, toTs, limit) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    suspend fun topAlbums(fromTs: Long, toTs: Long, limit: Int): List<ItemCount> = try {
        dao()?.topAlbums(fromTs, toTs, limit) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    // ── Writes ───────────────────────────────────────────────────────────────

    /**
     * Saves one year. [complete] is false when the download broke early, so the year is tried again later.
     */
    suspend fun setYear(year: Int, records: List<Scrobble>, complete: Boolean = true) {
        init()
        // Reads rely on each year being sorted by time (binary search in [recordsBetween])
        val sorted = withContext(Dispatchers.Default) {
            shareTexts(if (isSortedByTs(records)) records else records.sortedBy { it.ts })
        }
        putYear(year, sorted)
        _yearOk.update { it + (year to complete) }
        bump()
        persistYear(year, records, complete)
        _meta.update { cur -> buildMeta(cur?.lastSyncTs ?: 0L) }
    }

    private suspend fun persistYear(year: Int, records: List<Scrobble>, complete: Boolean) {
        writeLock.withLock {
            val dao = ensureDb()
            if (dao == null) {
                dirtyYears.add(year)
                return
            }
            try {
                val rows = withContext(Dispatchers.Default) { records.map { it.toEntity(year) } }
                dao.replaceYear(year, rows, complete, nowMs())
                dirtyYears.remove(year)
            } catch (_: Exception) {
                dirtyYears.add(year)
            }
            flushDirty(dao, except = year)
        }
    }

    /** Writes again the years whose earlier write failed. Called with [writeLock] held. */
    private suspend fun flushDirty(dao: ScrobblesDao, except: Int) {
        for (y in dirtyYears.toList()) {
            if (y == except) continue
            val records = _years.value[y]
            if (records == null) {
                dirtyYears.remove(y)
                continue
            }
            try {
                val rows = withContext(Dispatchers.Default) { records.map { it.toEntity(y) } }
                dao.replaceYear(y, rows, _yearOk.value[y] ?: true, nowMs())
                dirtyYears.remove(y)
            } catch (_: Exception) {
                // Still failing: tried again at the next write
            }
        }
    }

    /** Adds rows to a year that is already saved, without writing the whole year again. */
    private suspend fun persistAdded(year: Int, rows: List<Scrobble>) {
        writeLock.withLock {
            val dao = ensureDb()
            if (dao == null || dirtyYears.contains(year)) {
                // The year is not in the database as it should be: write it whole from memory
                val all = _years.value[year].orEmpty()
                if (dao == null) {
                    dirtyYears.add(year)
                    return
                }
                try {
                    val entities = withContext(Dispatchers.Default) { all.map { it.toEntity(year) } }
                    dao.replaceYear(year, entities, _yearOk.value[year] ?: true, nowMs())
                    dirtyYears.remove(year)
                } catch (_: Exception) {
                    dirtyYears.add(year)
                }
                return
            }
            try {
                val entities = withContext(Dispatchers.Default) { rows.map { it.toEntity(year) } }
                dao.insertAll(entities)
            } catch (_: Exception) {
                dirtyYears.add(year)
            }
        }
    }

    /** Saves the time of the last sync (epoch milliseconds). */
    suspend fun setLastSync(timeMs: Long = nowMs()) {
        init()
        _meta.value = SyncMeta(loadedYears = getCachedYears(), lastSyncTs = timeMs)
        writeLock.withLock {
            val dao = ensureDb()
            if (dao != null) {
                try {
                    dao.upsertMeta(SyncMetaEntity(META_LAST_SYNC, timeMs))
                } catch (_: Exception) {
                }
            }
        }
        bump()
    }

    /**
     * Adds new scrobbles to the history. A scrobble that is already there (same time) is kept once.
     * Returns how many were really new.
     */
    suspend fun addNew(records: List<Scrobble>): Int {
        init()
        if (records.isEmpty()) {
            setLastSync()
            return 0
        }
        val byYear = records.groupBy { yearOf(it.ts) }
        var added = 0
        for ((year, incoming) in byYear) {
            // A year still only in the database is read first, so a play already saved is not added twice
            val existing = loadYear(year).orEmpty()
            val knownYear = isYearCached(year)
            // A play is the same time, track and artist (the key of the database)
            val seen = HashSet<String>((existing.size + incoming.size) * 2)
            val noMeta = HashSet<Long>()
            for (r in existing) {
                seen.add(playKey(r))
                if (!r.hasMetadata) noMeta.add(r.ts)
            }
            val fresh = ArrayList<Scrobble>()
            val upgraded = HashSet<Long>()
            for (r in incoming) {
                // A record saved without track and artist (old backups) is replaced by the full one
                if (r.hasMetadata && noMeta.contains(r.ts)) {
                    upgraded.add(r.ts)
                    fresh.add(r)
                } else if (seen.add(playKey(r))) {
                    fresh.add(r)
                }
            }
            if (fresh.isEmpty()) continue
            val merged = ArrayList<Scrobble>(existing.size + fresh.size)
            for (r in existing) if (!(upgraded.contains(r.ts) && !r.hasMetadata)) merged.add(r)
            merged.addAll(fresh)
            merged.sortBy { it.ts }
            added += fresh.size - upgraded.size
            val complete = _yearOk.value[year] ?: true
            if (!knownYear || upgraded.isNotEmpty()) {
                setYear(year, merged, complete)
            } else {
                // Only the new rows are written: a sync does not rewrite a whole year of scrobbles
                _years.update { it + (year to merged) }
                // No upgrade here, so the year stays full only if it was and every new row is full
                val wasFull = _info.value[year]?.full ?: existing.all { it.hasMetadata }
                val full = wasFull && fresh.all { r -> r.hasMetadata }
                _info.update { it + (year to YearInfo(merged.size, merged.last().ts, full)) }
                bump()
                persistAdded(year, fresh)
                _meta.update { cur -> buildMeta(cur?.lastSyncTs ?: 0L) }
            }
        }
        setLastSync()
        return added
    }

    // ── Size ─────────────────────────────────────────────────────────────────

    /** Size of the database file on disk, including its journal files. */
    suspend fun diskUsageBytes(): Long = withContext(Dispatchers.Default) {
        val base = com.sanobld.laststats.core.appDataDirectory() + "/" + SCROBBLES_DB_FILE
        var total = 0L
        for (suffix in listOf("", "-wal", "-shm", "-journal")) {
            total += StorageIo.size(StorageIo.path(base + suffix))
        }
        total
    }

    // ── Backup and restore (same file format as the Flutter version) ─────────

    private fun yearKey(year: Int) = "year_$year"

    private fun encodeYear(records: List<Scrobble>, complete: Boolean): String {
        val obj = buildJsonObject {
            put("v", FILE_VERSION)
            put("ts", nowMs())
            put("ok", complete)
            put("data", JsonArray(records.map { it.toJsonArray() }))
        }
        return obj.toString()
    }

    /**
     * Every year and the meta as raw JSON text, to put in a backup file. The plays imported from a file are
     * added too ([ImportedPlaysStore.BACKUP_PREFIX] entries), so a restored history keeps them on later downloads.
     */
    suspend fun exportRawForBackup(): Map<String, String> = withContext(Dispatchers.Default) {
        init()
        val out = LinkedHashMap<String, String>()
        for (year in getCachedYears()) {
            out[yearKey(year)] = encodeYear(loadYear(year).orEmpty(), _yearOk.value[year] ?: true)
        }
        _meta.value?.let { m ->
            out["meta"] = buildJsonObject {
                put("ts", nowMs())
                put(
                    "data",
                    buildJsonObject {
                        put("loaded_years", JsonArray(m.loadedYears.map { JsonPrimitive(it) }))
                        put("last_sync_ts", m.lastSyncTs)
                    },
                )
            }.toString()
        }
        out.putAll(ImportedPlaysStore.exportRaw())
        out
    }

    private class ParsedYear(val records: List<Scrobble>, val ok: Boolean)

    private fun parseYear(raw: String): ParsedYear? {
        return try {
            val decoded = AppJson.parseToJsonElement(raw).asObject() ?: return null
            val version = decoded["v"].int(1)
            val data = decoded["data"].asArray() ?: return null
            val records: List<Scrobble> = if (version >= 2) {
                data.mapNotNull { Scrobble.fromJsonArray(it) }
            } else {
                data.map { el -> Scrobble(ts = el.long(), track = "", artist = "", album = "") }
            }
            val okEl: JsonElement? = decoded["ok"]
            ParsedYear(records, if (okEl == null) true else okEl.bool(true))
        } catch (_: Exception) {
            null
        }
    }

    /** Reads every year of a backup without writing anything, so the screen can warn first. */
    suspend fun checkRawForImport(raw: Map<String, String>): ScrobbleImportCheck =
        withContext(Dispatchers.Default) {
            val valid = ArrayList<Int>()
            val broken = ArrayList<Int>()
            for ((key, text) in raw) {
                if (!key.startsWith("year_")) continue
                val year = key.substring(5).toIntOrNull() ?: continue
                if (parseYear(text) == null) broken.add(year) else valid.add(year)
            }
            valid.sort()
            broken.sort()
            ScrobbleImportCheck(valid, broken)
        }

    /**
     * Imports the history of a backup. A year already on this device is merged (union by time),
     * and the copy that has a track and an artist wins.
     *
     * [mode] "keep" imports every year. "refetch" skips broken years so the next sync downloads them again.
     */
    suspend fun importRawFromBackup(raw: Map<String, String>, mode: String) {
        init()
        // Each scrobble goes to its year on this device: a file made elsewhere (the website, another time zone)
        // can file a play of the night of December 31 under the next or the previous year.
        val incoming = HashMap<Int, ArrayList<Scrobble>>()
        val fileOk = HashMap<Int, Boolean>()
        for ((key, text) in raw) {
            if (!key.startsWith("year_")) continue
            val year = key.substring(5).toIntOrNull() ?: continue
            val parsed = withContext(Dispatchers.Default) { parseYear(text) } ?: continue
            if (mode == "refetch" && !parsed.ok) continue
            fileOk[year] = (fileOk[year] ?: true) && parsed.ok
            for (r in parsed.records) incoming.getOrPut(yearOf(r.ts)) { ArrayList() }.add(r)
        }

        for ((year, records) in incoming) {
            val merged = withContext(Dispatchers.Default) { mergeImported(loadYear(year).orEmpty(), records) }
            // A year the file does not hold whole (only a few plays from the year next to it) is not complete
            // unless this device already had it whole: the next sync downloads it, so no hole is left.
            val had = if (isYearCached(year)) isYearComplete(year) else null
            val complete = when (val ok = fileOk[year]) {
                null -> had ?: false
                else -> (had ?: true) && ok
            }
            setYear(year, merged, complete)
        }
        // Plays imported from a file (Spotify): they are already in the years above, and are kept apart again so
        // a year downloaded later (a broken one, or "refetch") does not lose them
        ImportedPlaysStore.importRaw(raw)
        // Keep the newest sync time. The restored history is trusted, so the next sync asks only for newer scrobbles.
        val previous = _meta.value?.lastSyncTs ?: 0L
        setLastSync(if (previous > 0L) previous else nowMs())
    }

    /**
     * The plays of a year on the device and of a file, oldest first. A play in both is kept once. At the same
     * second, a copy with its track and artist replaces one without, and two different tracks are both kept.
     */
    internal fun mergeImported(current: List<Scrobble>, imported: List<Scrobble>): List<Scrobble> {
        val byTs = LinkedHashMap<Long, ArrayList<Scrobble>>()
        fun add(r: Scrobble) {
            val same = byTs.getOrPut(r.ts) { ArrayList(1) }
            if (same.any { it.track == r.track && it.artist == r.artist }) return
            if (r.hasMetadata) {
                same.removeAll { !it.hasMetadata }
                same.add(r)
            } else if (same.isEmpty()) {
                same.add(r)
            }
        }
        for (r in current) add(r)
        for (r in imported) add(r)
        return byTs.values.flatten().sortedBy { it.ts }
    }

    // ── Clear ────────────────────────────────────────────────────────────────

    /** Empties the history, in memory and on disk. Used when the account changes or on logout. */
    suspend fun clear() {
        init()
        _years.value = emptyMap()
        _info.value = emptyMap()
        ImportedPlaysStore.clear()
        _yearOk.value = emptyMap()
        _meta.value = null
        writeLock.withLock {
            dirtyYears.clear()
            val dao = ensureDb()
            if (dao != null) {
                try {
                    dao.wipe()
                } catch (_: Exception) {
                }
            }
        }
        bump()
    }
}
