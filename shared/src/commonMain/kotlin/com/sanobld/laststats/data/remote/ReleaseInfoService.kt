package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement

/**
 * Release date, record label and genres of an album, or of the album a track comes from.
 *
 * Read from Deezer's public catalogue (no key). Tested on 25 albums of all sizes, from mainstream
 * to small independent ones: all 25 were found with a label, a date and a genre. Deezer's BPM was
 * left out on purpose: only about one track in two has it.
 *
 * A song or an album often exists in several editions (deluxe, remaster, compilation): the
 * matching editions are compared and the earliest one wins, so the date is the first release and
 * the label the original one.
 */
data class ReleaseInfo(
    /** yyyy-mm-dd, or "" */
    val date: String,
    val label: String,
    val genres: List<String>,
    val tracks: Int,
    /** People who saved the album on Deezer, 0 while unknown. */
    val fans: Long = 0,
    /** "album", "single", "ep" or "compile", "" while unknown. */
    val type: String = "",
    val explicit: Boolean = false,
    /** Length in seconds. */
    val seconds: Long = 0,
) {
    val isEmpty: Boolean get() = date.isEmpty() && label.isEmpty() && genres.isEmpty()
}

object ReleaseInfoService {
    private const val HOST = "api.deezer.com"
    private const val TIMEOUT_MS = 6_000L
    /** Editions compared at most (each one is one more call). */
    private const val EDITIONS = 3

    private val lock = Mutex()
    private val cache = LinkedHashMap<String, ReleaseInfo?>()

    suspend fun album(album: String, artist: String): ReleaseInfo? =
        cached("a|$artist|$album") {
            val ids = LinkedHashSet<Long>()
            for (q in listOf("artist:\"$artist\" album:\"$album\"", "$artist $album")) {
                for (it in list("/search/album", q)) {
                    if (!ImageService.sameTitle(album, it.path("title").text())) continue
                    if (!ImageService.creditMatch(artist, it.path("artist", "name").text())) continue
                    ids += it.path("id").long()
                }
                if (ids.isNotEmpty()) break
            }
            earliest(ids)
        }

    suspend fun track(track: String, artist: String): ReleaseInfo? =
        cached("t|$artist|$track") {
            val ids = LinkedHashSet<Long>()
            for (q in listOf("artist:\"$artist\" track:\"$track\"", "$artist $track")) {
                for (it in list("/search", q)) {
                    if (!ImageService.sameTitle(track, it.path("title").text())) continue
                    if (!ImageService.creditMatch(artist, it.path("artist", "name").text())) continue
                    ids += it.path("album", "id").long()
                }
                if (ids.isNotEmpty()) break
            }
            earliest(ids)
        }

    private suspend fun earliest(ids: Set<Long>): ReleaseInfo? {
        var best: ReleaseInfo? = null
        for (id in ids.filter { it > 0 }.take(EDITIONS)) {
            val a = get("/album/$id", emptyMap()) ?: continue
            val info = ReleaseInfo(
                date = a.path("release_date").text().takeIf { it.length == 10 && !it.startsWith("0000") }.orEmpty(),
                label = a.path("label").text().trim(),
                genres = a.path("genres", "data").asItems().map { it.path("name").text() }.filter { it.isNotBlank() }.distinct(),
                tracks = a.path("nb_tracks").long().toInt(),
                fans = a.path("fans").long(),
                type = a.path("record_type").text(),
                explicit = a.path("explicit_lyrics").bool(),
                seconds = a.path("duration").long(),
            )
            if (info.isEmpty) continue
            val b = best
            if (b == null || (info.date.isNotEmpty() && (b.date.isEmpty() || info.date < b.date))) best = info
        }
        return best
    }

    private suspend fun cached(key: String, load: suspend () -> ReleaseInfo?): ReleaseInfo? {
        val k = key.lowercase()
        lock.withLock { if (cache.containsKey(k)) return cache[k] }
        val v = try {
            load()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null // network trouble: not cached, tried again next time
        }
        lock.withLock {
            cache[k] = v
            if (cache.size > 300) cache.remove(cache.keys.first())
        }
        return v
    }

    private suspend fun list(path: String, q: String): List<JsonElement> =
        get(path, mapOf("q" to q, "limit" to "10")).path("data").asItems()

    private suspend fun get(path: String, params: Map<String, String>): JsonElement? {
        val res = ApiHttp.get(ApiHttp.url(HOST, path, params), timeoutMs = TIMEOUT_MS)
        // errors are thrown, not cached: the next opening of the page tries again
        if (res.status != 200) throw IllegalStateException("deezer ${res.status}")
        val j = parseJsonAsync(res.text)
        // Deezer answers 200 with {"error": …} when it is busy (code 4) or the id is gone (800)
        val err = j.path("error") ?: return j
        if (err.path("code").long() == 800L) return null
        throw IllegalStateException("deezer error ${err.path("code").text()}")
    }
}
