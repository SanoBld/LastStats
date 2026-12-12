package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.LocalDate

/** One concert, festival or show of an artist. [date] is null when MusicBrainz has no day for it. */
data class ArtistEvent(
    val id: String,
    val name: String,
    val date: LocalDate?,
    val place: String,
    val city: String,
    val cancelled: Boolean,
) {
    val url: String get() = "https://musicbrainz.org/event/$id"
}

/** The events of an artist: [upcoming] soonest first, [past] latest first. */
data class ArtistEvents(
    val mbid: String,
    val upcoming: List<ArtistEvent>,
    val past: List<ArtistEvent>,
) {
    val isEmpty: Boolean get() = upcoming.isEmpty() && past.isEmpty()
    val allUrl: String get() = "https://musicbrainz.org/artist/$mbid/events"
}

/**
 * Concerts and festivals from MusicBrainz (free, no key). Last.fm no longer gives events in its
 * API and its web pages refuse apps, so MusicBrainz is the open source used here.
 */
object ArtistEventsService {
    private const val TIMEOUT_MS = 8_000L
    private val cache = HashMap<String, ArtistEvents?>()

    private fun key(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    /** Null when the artist is not found or has no event. */
    suspend fun find(artist: String, mbidHint: String = "", today: LocalDate): ArtistEvents? {
        val k = key(artist)
        if (k.isEmpty()) return null
        if (cache.containsKey(k)) return cache[k]
        val out = try {
            val mbid = mbidHint.ifEmpty { findArtistId(artist) }
            if (mbid.isEmpty()) null else load(mbid, today)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null // network trouble: try again next time
        }
        cache[k] = out
        return out
    }

    private suspend fun getJson(path: String, q: Map<String, String>) =
        ApiHttp.get(ApiHttp.url("musicbrainz.org", path, q + ("fmt" to "json")), timeoutMs = TIMEOUT_MS)
            .takeIf { it.status == 200 }?.let { parseJson(it.text) }

    private suspend fun findArtistId(artist: String): String {
        val found = getJson("/ws/2/artist/", mapOf("query" to "artist:\"$artist\"", "limit" to "5"))
            .asObject()?.get("artists").asArray()?.mapNotNull { it.asObject() } ?: return ""
        val want = key(artist)
        // Same name, or one of its aliases ("Maître Gims" is listed as "GIMS")
        val hit = found.firstOrNull { key(it["name"].text()) == want }
            ?: found.firstOrNull { a -> a["aliases"].asArray()?.any { key(it.asObject()?.get("name").text()) == want } == true }
        return hit?.get("id").text()
    }

    private suspend fun load(mbid: String, today: LocalDate): ArtistEvents? {
        val list = getJson("/ws/2/event", mapOf("artist" to mbid, "inc" to "place-rels+area-rels", "limit" to "100"))
            .asObject()?.get("events").asArray()?.mapNotNull { it.asObject() } ?: return null
        val events = list.mapNotNull { e ->
            val id = e["id"].text()
            if (id.isEmpty()) return@mapNotNull null
            val begin = e["life-span"].asObject()?.get("begin").text()
            val date = runCatching { LocalDate.parse(begin) }.getOrNull()
            var place = ""
            var city = ""
            for (r in e["relations"].asArray().orEmpty()) {
                val o = r.asObject() ?: continue
                val p = o["place"].asObject()
                if (p != null && place.isEmpty()) {
                    place = p["name"].text()
                    city = p["area"].asObject()?.get("name").text()
                }
                val a = o["area"].asObject()
                if (a != null && city.isEmpty()) city = a["name"].text()
            }
            ArtistEvent(id, e["name"].text(), date, place, city, e["cancelled"].bool())
        }
        if (events.isEmpty()) return null
        val upcoming = events.filter { it.date != null && it.date >= today }.sortedBy { it.date }
        val past = events.filter { it.date == null || it.date < today }
            .sortedWith(compareByDescending<ArtistEvent> { it.date })
        return ArtistEvents(mbid, upcoming, past)
    }
}
