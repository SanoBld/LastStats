package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.text
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.ByteString.Companion.encodeUtf8

/**
 * Short-lived cache of API answers. Each entry is a small JSON file and is also kept in memory.
 * An entry has a life time that depends on its key. When the device is offline, old entries are served too.
 */
object DataCache {
    /** Life time in minutes, by key prefix. The first prefix that matches wins. */
    private val ttlMinutes = linkedMapOf(
        "userinfo" to 60,
        "topartists" to 30,
        "topalbums" to 30,
        "toptracks" to 30,
        "recent" to 2,
        "nowplaying" to 1,
        "monthly" to 360,
        "loved" to 60,
        "friends" to 5,
        "search" to 10,
        // Last.fm answers cached by LastFmService
        "lfm_fast" to 5,
        "lfm_mid" to 15,
        "lfm_chart" to 180,
        "lfm_slow" to 720,
        // Tags of artists for the genres over the years: they barely move
        "genre_tags" to 7 * 24 * 60,
        // Country of artists (MusicBrainz) and release year of albums (Deezer): they never move
        "artist_country" to 90 * 24 * 60,
        "album_year" to 90 * 24 * 60,
        // Tempo (BPM) of songs from Deezer: a song never changes speed
        "track_bpm" to 90 * 24 * 60,
        // Photos and audience of an artist, and who made a song (detail pages)
        "artist_about" to 3 * 24 * 60,
        "track_credits" to 30 * 24 * 60,
        // Logo an artist writes their name with
        "artist_logo" to 30 * 24 * 60,
        // Second of the song where its preview starts: it never moves
        "preview_start" to 90 * 24 * 60,
    )
    private const val DEFAULT_TTL_MINUTES = 30

    /** When true, expired entries are served instead of null. Set it while the device is offline. */
    var offlineMode: Boolean = false

    /** Size limit in bytes chosen by the person. 0 means no limit. The oldest entries go first. */
    var maxBytes: Long = 0L

    private class Entry(val ts: Long, val data: JsonElement, val bytes: Int)

    private val mem = MutableStateFlow<Map<String, Entry>>(emptyMap())
    private val lock = Mutex()
    private var loaded = false
    private var writes = 0

    private val dir by lazy { StorageIo.path(appDataDirectory(), "datacache") }

    private fun fileOf(key: String) = dir / (key.encodeUtf8().md5().hex() + ".json")

    private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

    private fun ttlOf(key: String): Int {
        for ((prefix, minutes) in ttlMinutes) if (key.startsWith(prefix)) return minutes
        return DEFAULT_TTL_MINUTES
    }

    private fun isExpired(e: Entry, key: String): Boolean = nowMs() - e.ts > ttlOf(key) * 60_000L

    // ── Start ────────────────────────────────────────────────────────────────

    /** Loads every saved entry in memory. Expiry is checked when an entry is read. */
    suspend fun init() {
        if (loaded) return
        lock.withLock {
            if (loaded) return
            withContext(IoDispatcher) {
                StorageIo.ensureDir(dir)
                val found = HashMap<String, Entry>()
                for (f in StorageIo.list(dir)) {
                    if (!f.name.endsWith(".json")) continue
                    val raw = StorageIo.readText(f) ?: continue
                    try {
                        val o = AppJson.parseToJsonElement(raw).asObject() ?: continue
                        val key = o["k"].text()
                        val data = o["data"] ?: continue
                        if (key.isEmpty()) continue
                        found[key] = Entry(o["ts"].long(), data, raw.length)
                    } catch (_: Exception) {
                        StorageIo.delete(f)
                    }
                }
                mem.value = found
            }
            loaded = true
        }
    }

    // ── Read ─────────────────────────────────────────────────────────────────

    /** Fresh data from memory, or old data while offline. Null when there is none. */
    fun getSync(key: String): JsonElement? {
        val e = mem.value[key] ?: return null
        // Expired entries stay, so [getStale] can still serve them when the connection drops. [clearExpired] removes them.
        if (isExpired(e, key) && !offlineMode) return null
        return e.data
    }

    suspend fun get(key: String): JsonElement? {
        init()
        return getSync(key)
    }

    /** Cached data whatever its age. For offline fallback. */
    fun getStale(key: String): JsonElement? = mem.value[key]?.data

    /** Time when the entry was written, in epoch milliseconds, or 0. */
    fun savedAt(key: String): Long = mem.value[key]?.ts ?: 0L

    fun <T> getAs(key: String, strategy: DeserializationStrategy<T>): T? {
        val el = getSync(key) ?: return null
        return try {
            AppJson.decodeFromJsonElement(strategy, el)
        } catch (_: Exception) {
            null
        }
    }

    fun <T> getStaleAs(key: String, strategy: DeserializationStrategy<T>): T? {
        val el = getStale(key) ?: return null
        return try {
            AppJson.decodeFromJsonElement(strategy, el)
        } catch (_: Exception) {
            null
        }
    }

    // ── Write ────────────────────────────────────────────────────────────────

    suspend fun set(key: String, data: JsonElement) {
        init()
        val ts = nowMs()
        val text = buildJsonObject {
            put("k", key)
            put("ts", ts)
            put("data", data)
        }.toString()
        val entry = Entry(ts, data, text.length)
        mem.update { it + (key to entry) }
        val ok = withContext(IoDispatcher) { StorageIo.writeText(fileOf(key), text) }
        if (!ok) mem.update { it - key }
        val limit = maxBytes
        if (limit > 0L && ++writes % 20 == 0) enforce()
    }

    suspend fun <T> setAs(key: String, strategy: SerializationStrategy<T>, value: T) {
        set(key, AppJson.encodeToJsonElement(strategy, value))
    }

    suspend fun setText(key: String, value: String) = set(key, JsonPrimitive(value))

    // ── Clean up ─────────────────────────────────────────────────────────────

    /** Removes the oldest entries until the cache fits in [maxBytes]. */
    suspend fun enforce() {
        val limit = maxBytes
        if (limit <= 0L) return
        init()
        var total = estimateDiskBytes()
        if (total <= limit) return
        val oldestFirst = mem.value.entries.sortedBy { it.value.ts }
        for ((key, e) in oldestFirst) {
            if (total <= limit) break
            total -= e.bytes
            invalidate(key)
        }
    }

    suspend fun invalidate(key: String) {
        init()
        mem.update { it - key }
        withContext(IoDispatcher) { StorageIo.delete(fileOf(key)) }
    }

    /** Removes the entries that are past their life time. */
    suspend fun clearExpired() {
        init()
        val old = mem.value.filter { (k, e) -> isExpired(e, k) }.keys
        for (k in old) invalidate(k)
    }

    suspend fun clear() {
        init()
        mem.value = emptyMap()
        withContext(IoDispatcher) { StorageIo.clearDir(dir) }
    }

    // ── Stats ────────────────────────────────────────────────────────────────

    val memEntries: Int get() = mem.value.size

    fun estimateDiskBytes(): Long = mem.value.values.sumOf { it.bytes.toLong() }

    // ── Standard keys ────────────────────────────────────────────────────────

    fun keyUserInfo() = "userinfo"
    fun keyTopArtists(period: String) = "topartists_$period"
    fun keyTopAlbums(period: String) = "topalbums_$period"
    fun keyTopTracks(period: String) = "toptracks_$period"
    fun keyRecentTracks(user: String = "", limit: Int = 10) = "recent_${user}_$limit"
    fun keyNowPlaying() = "nowplaying"
    fun keyMonthlyScrobbles() = "monthly"
    fun keyLovedTracks() = "loved"
    fun keyLovedCount() = "loved_count"
    fun keyFriends() = "friends"
}
