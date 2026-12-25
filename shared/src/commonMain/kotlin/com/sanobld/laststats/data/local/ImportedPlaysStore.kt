package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.AppContainer
import kotlin.concurrent.Volatile
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.domain.HistoryMerge
import com.sanobld.laststats.domain.ServiceOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonArray

/**
 * Plays imported from files (Spotify, Deezer and other data exports), kept apart from the synced history.
 *
 * They are added to the history when their year is on the device, and also kept here: when a year is downloaded again from Last.fm or
 * ListenBrainz, it replaces the whole year, so its imported plays are merged in again from this store.
 * One file per platform and year, in the format of the history backups ([ts, track, artist, album]).
 *
 * Plays of a year not downloaded yet wait here only, and join the history when that year is downloaded.
 *
 * A file is read and parsed once, then kept in memory: a long history holds hundreds of thousands of plays and
 * most screens ask for them.
 */
object ImportedPlaysStore {
    private val dir by lazy { StorageIo.path(appDataDirectory(), "imported_plays") }
    private val lock = Mutex()

    /** Names of the files, listed once until a file changes. */
    @Volatile private var cachedNames: List<String>? = null

    /** Plays of the files already read, sorted by time. Only touched with [lock] held. */
    private val parsed = HashMap<String, List<Scrobble>>()

    /** Grows with every change of the kept plays: what was computed from them is then computed again. */
    @Volatile var revision = 0L
        private set

    /**
     * Held while a year of the history and its imported plays are put together (a download, an import), so a
     * play imported during a download is neither lost nor added twice.
     */
    val mergeLock = Mutex()

    /** Prefix of the entries of a history backup that hold these plays, one per year. */
    const val BACKUP_PREFIX = "imported_"

    /** A year of one platform. Spotify, the first one imported, keeps the bare year of older versions. */
    private fun name(source: String, year: Int) = if (source == "sp") "$year" else "$source-$year"

    private fun file(name: String) = dir / "$name.json"

    private fun sourceOf(name: String) = if ('-' in name) name.substringBefore('-') else "sp"

    private fun yearOfName(name: String) = name.substringAfter('-').toIntOrNull()

    private fun names(): List<String> {
        cachedNames?.let { return it }
        val before = revision
        val list = StorageIo.list(dir).map { it.name }.filter { it.endsWith(".json") }
            .map { it.removeSuffix(".json") }.filter { yearOfName(it) != null }.sorted()
        if (before == revision) cachedNames = list
        return list
    }

    private fun yearOf(ts: Long): Int = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault()).year

    fun key(r: Scrobble) = "${r.ts}\u0001${r.track}\u0001${r.artist}"

    /** The plays of one file, oldest first. Call with [lock] held. */
    private fun read(name: String): List<Scrobble> {
        parsed[name]?.let { return it }
        val text = StorageIo.readText(file(name)) ?: return emptyList()
        val list = try {
            AppJson.parseToJsonElement(text).asArray()?.mapNotNull { Scrobble.fromJsonArray(it) } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        // The same artist and album come back thousands of times: one copy of each text in memory
        val pool = HashMap<String, String>()
        fun one(s: String) = pool.getOrPut(s) { s }
        val shared = list.map { Scrobble(it.ts, one(it.track), one(it.artist), one(it.album)) }.sortedBy { it.ts }
        parsed[name] = shared
        return shared
    }

    /** Call with [lock] held. */
    private fun write(name: String, records: List<Scrobble>) {
        if (records.isEmpty()) StorageIo.delete(file(name))
        else StorageIo.writeText(file(name), JsonArray(records.map { it.toJsonArray() }).toString())
        // Read again from the file next time, so a failed write is not taken for a done one
        parsed.remove(name)
        changed()
    }

    private fun changed() {
        revision++
        cachedNames = null
    }

    /**
     * Keeps [plays] of a platform. A play already kept is not added twice, even written a few seconds apart:
     * the same platform can give two exports of one period (Spotify's one-year and extended histories).
     */
    suspend fun add(source: String, plays: List<Scrobble>) = withContext(Dispatchers.Default) {
        lock.withLock {
            for ((year, list) in plays.groupBy { yearOf(it.ts) }) {
                val n = name(source, year)
                val old = read(n)
                val seen = old.mapTo(HashSet()) { key(it) }
                val fresh = HistoryMerge.fill(old, list.filter { seen.add(key(it)) })
                val merged = ArrayList(old)
                merged.addAll(fresh)
                merged.sortBy { it.ts }
                write(n, merged)
            }
        }
    }

    /** Forgets these plays of a platform. */
    suspend fun remove(source: String, plays: List<Scrobble>) = withContext(Dispatchers.Default) {
        val keys = plays.mapTo(HashSet()) { key(it) }
        lock.withLock {
            for (n in names()) {
                if (sourceOf(n) != source) continue
                val list = read(n)
                val left = list.filter { key(it) !in keys }
                if (left.size != list.size) write(n, left)
            }
        }
    }

    /** Years that have kept plays, without reading them. */
    fun years(): List<Int> = names().mapNotNull { yearOfName(it) }.distinct().sorted()

    /** Platforms that have kept plays, without reading them. */
    fun sources(): List<String> = names().map { sourceOf(it) }.distinct()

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

    /** Kept plays of each platform between two Unix times (end excluded), oldest first. */
    suspend fun bySource(fromTs: Long, toTs: Long): Map<String, List<Scrobble>> = withContext(Dispatchers.Default) {
        if (toTs <= fromTs) return@withContext emptyMap()
        val years = yearOf(fromTs) - 1..yearOf(toTs - 1) + 1
        lock.withLock {
            val out = LinkedHashMap<String, ArrayList<Scrobble>>()
            for (n in names()) {
                if (yearOfName(n)!! !in years) continue
                // Sorted by time: jump straight to the range
                val list = read(n)
                val start = lowerBound(list, fromTs)
                val end = lowerBound(list, toTs)
                if (start < end) out.getOrPut(sourceOf(n)) { ArrayList() }.addAll(list.subList(start, end))
            }
            for (list in out.values) list.sortBy { it.ts }
            out
        }
    }

    /** Kept plays between two Unix times, the same play of two platforms once (first in the saved order). */
    suspend fun between(fromTs: Long, toTs: Long): List<Scrobble> {
        val map = bySource(fromTs, toTs)
        if (map.size <= 1) return map.values.firstOrNull().orEmpty()
        return withContext(Dispatchers.Default) { ServiceOrder.combine(map, ServiceOrder.order(AppContainer.instance.settings)) }
    }

    /** Every kept play, by file: "2020" (Spotify) or "dz-2020". */
    private suspend fun all(): Map<String, List<Scrobble>> = withContext(Dispatchers.Default) {
        lock.withLock { names().associateWith { read(it) }.filterValues { it.isNotEmpty() } }
    }

    /** Every kept play of each platform. */
    suspend fun everything(): Map<String, List<Scrobble>> {
        val out = LinkedHashMap<String, ArrayList<Scrobble>>()
        for ((n, list) in all()) out.getOrPut(sourceOf(n)) { ArrayList() }.addAll(list)
        return out
    }

    /** The kept plays as backup entries ([BACKUP_PREFIX] + year to the JSON text of the year). */
    suspend fun exportRaw(): Map<String, String> =
        all().entries.associate { (n, list) -> "$BACKUP_PREFIX$n" to JsonArray(list.map { it.toJsonArray() }).toString() }

    /** Keeps the plays of the [BACKUP_PREFIX] entries of a backup. Other entries are skipped. */
    suspend fun importRaw(raw: Map<String, String>) {
        for ((k, text) in raw) {
            if (!k.startsWith(BACKUP_PREFIX)) continue
            val list = try {
                AppJson.parseToJsonElement(text).asArray()?.mapNotNull { Scrobble.fromJsonArray(it) }
            } catch (_: Exception) {
                null
            }
            if (!list.isNullOrEmpty()) add(sourceOf(k.removePrefix(BACKUP_PREFIX)), list)
        }
    }

    // What the services had before a file said the same: removing the file must not take it away. Kept in two
    // files that are not years, so [names] leaves them out.

    /** Keys ([key]) of the plays of the history a service brought and a file has too, word for word. */
    suspend fun serviceKeys(): Set<String> = withContext(Dispatchers.Default) {
        lock.withLock { read("shared").mapTo(HashSet()) { key(it) } }
    }

    /** Plays of a service that left the history because a file, placed before it, won. */
    suspend fun hidden(): List<Scrobble> = withContext(Dispatchers.Default) { lock.withLock { read("hidden") } }

    /**
     * Notes what the files cover of the services: [service] are plays a service brought, [history] is the
     * history after the join, [files] the kept plays of the same time.
     */
    suspend fun remember(service: List<Scrobble>, history: List<Scrobble>, files: List<Scrobble>) {
        if (service.isEmpty()) return
        withContext(Dispatchers.Default) {
            val there = history.mapTo(HashSet()) { key(it) }
            val inFiles = files.mapTo(HashSet()) { key(it) }
            addTo("shared", service.filter { key(it) in inFiles && key(it) in there })
            addTo("hidden", service.filter { key(it) !in there })
        }
    }

    private suspend fun addTo(name: String, plays: List<Scrobble>) {
        if (plays.isEmpty()) return
        lock.withLock {
            val old = read(name)
            val seen = old.mapTo(HashSet()) { key(it) }
            val fresh = plays.filter { seen.add(key(it)) }
            if (fresh.isNotEmpty()) write(name, (old + fresh).sortedBy { it.ts })
        }
    }

    /** Number of kept plays. */
    suspend fun count(): Int = withContext(Dispatchers.Default) { lock.withLock { names().sumOf { read(it).size } } }

    /** Forgets every imported play (logout, account change, or on request). */
    suspend fun clear() = withContext(Dispatchers.Default) {
        lock.withLock {
            StorageIo.clearDir(dir)
            parsed.clear()
            changed()
        }
        ImportFilesStore.clear()
    }
}
