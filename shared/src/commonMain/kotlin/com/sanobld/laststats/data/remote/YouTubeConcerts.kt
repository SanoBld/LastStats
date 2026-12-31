package com.sanobld.laststats.data.remote

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.text
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Worldwide concerts of an artist, as YouTube shows them under the official videos (ticket data from
 * Bandsintown and Ticketmaster). No key and no account. Not an official API: it can change.
 */
internal object YouTubeConcerts {
    private const val VERSION = "2.20261201.00.00"
    private const val TIMEOUT_MS = 12_000L
    /** The list is not under every video: a few are tried. */
    private const val TRIES = 12
    private const val PARALLEL = 4

    private suspend fun call(endpoint: String, field: String, value: String): JsonElement {
        val body = buildJsonObject {
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    // English so that months and times can be read
                    put("clientName", "WEB"); put("clientVersion", VERSION); put("hl", "en"); put("gl", "US")
                })
            })
            put(field, value)
        }
        val res = ApiHttp.postJson(
            ApiHttp.url("www.youtube.com", "/youtubei/v1/$endpoint", mapOf("prettyPrint" to "false")),
            body.toString(),
            headers = mapOf("Origin" to "https://www.youtube.com"),
            timeoutMs = TIMEOUT_MS,
        )
        check(res.status == 200) { "youtube ${res.status}" }
        return parseJsonAsync(res.text) ?: error("youtube: not json")
    }

    /** Every object stored under [name], anywhere in the answer. */
    private fun find(e: JsonElement?, name: String, out: MutableList<JsonObject> = ArrayList()): List<JsonObject> {
        val o = e.asObject()
        if (o != null) {
            for ((k, v) in o) {
                if (k == name) v.asObject()?.let { out.add(it) } else find(v, name, out)
            }
        } else {
            e.asArray()?.forEach { find(it, name, out) }
        }
        return out
    }

    private fun key(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    /** Videos of the artist's own verified channel. */
    private fun ownVideos(search: JsonElement, artist: String): List<String> {
        val want = key(artist)
        return find(search, "videoRenderer").filter { v ->
            val owner = key(find(v, "ownerText").firstOrNull()?.get("runs").asArray()?.firstOrNull().asObject()?.get("text").text())
            val verified = "VERIFIED_ARTIST" in v["ownerBadges"].toString()
            // "Vianney Musique" or "le rappeur damso" are the artist's own channels too
            verified && (owner == want || (want.length >= 4 && want in owner))
        }.map { it["videoId"].text() }.filter { it.isNotEmpty() }
    }

    /** Throws on network trouble; empty when the artist has no announced concert there. */
    suspend fun find(artist: String, today: LocalDate, quick: Boolean = false): List<Show> {
        val search = call("search", "query", "$artist official video")
        val own = ownVideos(search, artist)
        if (own.isEmpty()) return emptyList()
        // YouTube only attaches the dates to some answers, even for the same video: ask several times
        for (batch in List(if (quick) PARALLEL else TRIES) { own[it % own.size] }.chunked(PARALLEL)) {
            val shelf = coroutineScope {
                batch.map { id -> async { runCatching { call("next", "videoId", id) }.getOrNull() } }.awaitAll()
            }.firstNotNullOfOrNull { find(it, "ticketShelfRenderer").firstOrNull() }
            if (shelf != null) return read(shelf, artist, today)
        }
        return emptyList()
    }

    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    private val clock = Regex("(\\d{1,2}):(\\d{2})\\s*([AP])M")

    internal fun read(shelf: JsonObject, artist: String, today: LocalDate): List<Show> {
        // "Nearest event · Lyon" or "Upcoming event · Namur, Belgium": the town of the first one
        val firstTown = shelf["title"].text().substringAfter(" · ", "")
        return shelf["events"].asArray().orEmpty().mapIndexedNotNull { i, item ->
            val e = item.asObject()?.get("ticketEventRenderer").asObject() ?: return@mapIndexedNotNull null
            val month = months.indexOf(e["timeMonth"].text()) + 1
            val day = e["timeDay"].text().toIntOrNull()
            if (month == 0 || day == null) return@mapIndexedNotNull null
            // No year is given: it is the next time this day comes
            fun on(year: Int) = runCatching { LocalDate(year, month, day) }.getOrNull()
            val date = on(today.year)?.takeIf { it >= today } ?: on(today.year + 1) ?: return@mapIndexedNotNull null
            // "City · Venue" (or only a venue), except for the first event: "Fri 8:00 PM · Venue"
            val line = e[if (i == 0) "subtitle1" else "subtitle2"].text()
            var town = if (i == 0) firstTown else ""
            var venue = if (i == 0) line.substringAfter(" · ", "") else line
            if (i > 0 && " · " in line) {
                town = line.substringBefore(" · ")
                venue = line.substringAfter(" · ")
            }
            if (i > 0 && clock.containsMatchIn(venue)) venue = ""
            val time = clock.find(e["timeTime"].text())?.destructured?.let { (h, m, half) ->
                val hour = h.toInt() % 12 + if (half == "P") 12 else 0
                "${hour.toString().padStart(2, '0')}:$m"
            }.orEmpty()
            val url = ticketUrl(e)
            Show(
                id = "yt:" + url.substringBefore('?').substringAfterLast('/').ifEmpty { "${key(artist)}$i" } + ":$date",
                artist = artist, name = artist, date = date, time = time,
                venue = venue, address = "", city = town, summary = "", description = "", price = "", image = "",
                ticketUrl = url, pageUrl = "", lat = null, lon = null,
                soldOut = false, cancelled = false, postponed = false,
            )
        }
    }

    /** The ticket page behind YouTube's redirect link. */
    private fun ticketUrl(e: JsonObject): String {
        val redirect = find(e["buttonCommand"], "urlEndpoint").firstOrNull()?.get("url").text()
        val target = redirect.substringAfter("&q=", "").substringBefore('&')
        return decode(target).takeIf { it.startsWith("https://") }.orEmpty()
    }

    private fun decode(s: String): String {
        val out = ArrayList<Byte>(s.length)
        var i = 0
        while (i < s.length) {
            val hex = if (s[i] == '%' && i + 2 < s.length) s.substring(i + 1, i + 3).toIntOrNull(16) else null
            if (hex != null) {
                out.add(hex.toByte()); i += 3
            } else {
                out.add(s[i].code.toByte()); i++
            }
        }
        return out.toByteArray().decodeToString()
    }
}
