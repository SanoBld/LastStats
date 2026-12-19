package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import kotlinx.serialization.json.JsonObject

/**
 * Roots of the music, from MusicBrainz (free, no key): the country of an artist and the first release year of
 * an album. MusicBrainz takes one call a second (ApiHttp spaces them), so the callers keep the answers.
 *
 * Country: an ISO 3166-1 code ("FR", "US", "KR").
 *
 * The artist search already carries a "country" field (the area of the artist when it is a country) and an
 * "area" whose "iso-3166-1-codes" is filled when the area is itself a country. When the area is a city or a
 * region, the begin area is tried the same way. Same name matching as [ArtistEventsService] (name or alias).
 *
 * [country] returns "" when MusicBrainz does not know the artist or its country (that answer can be kept),
 * and throws when the network or MusicBrainz fails (that one must not be kept).
 */
object RootsService {
    private const val TIMEOUT_MS = 8_000L

    private fun key(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    /** A search answer, or a throw when the network or MusicBrainz fails (busy: 503). */
    private suspend fun search(path: String, query: String, list: String): List<JsonObject> {
        val res = ApiHttp.get(
            ApiHttp.url("musicbrainz.org", path, mapOf("query" to query, "limit" to "10", "fmt" to "json")),
            timeoutMs = TIMEOUT_MS,
        )
        if (res.status != 200) throw IllegalStateException("musicbrainz ${res.status}")
        return parseJson(res.text).asObject()?.get(list).asArray()?.mapNotNull { it.asObject() }
            ?: throw IllegalStateException("musicbrainz: no $list")
    }

    /** Lucene needs its quotes and backslashes escaped inside a quoted phrase. */
    private fun phrase(s: String): String = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    suspend fun country(artist: String): String {
        val want = key(artist)
        if (want.isEmpty()) return ""
        val found = search("/ws/2/artist/", "artist:${phrase(artist)}", "artists")
        // Same name, or one of its aliases ("Maître Gims" is listed as "GIMS")
        val hit = found.firstOrNull { key(it["name"].text()) == want }
            ?: found.firstOrNull { a -> a["aliases"].asArray()?.any { key(it.asObject()?.get("name").text()) == want } == true }
            ?: return ""
        val direct = hit["country"].text()
        if (direct.length == 2) return direct.uppercase()
        for (areaKey in listOf("area", "begin-area")) {
            val codes = hit[areaKey].asObject()?.get("iso-3166-1-codes").asArray()
            val c = codes?.firstOrNull()?.text().orEmpty()
            if (c.length == 2) return c.uppercase()
        }
        return ""
    }

    /** "Nevermind (Remastered)" and "Abbey Road - 2019 Mix" are searched as "Nevermind" and "Abbey Road". */
    private val editionTail = Regex("""\s*([(\[][^)\]]*[)\]]|\s-\s.*)\s*$""")

    /**
     * First release year of [album] by [artist]: the "first-release-date" of its release group, so the year the
     * album first came out and never the one of a remaster or a reissue (Deezer and Apple often only have those).
     * 0 when MusicBrainz does not know it; throws when the network or MusicBrainz fails.
     */
    suspend fun firstReleaseYear(album: String, artist: String): Int {
        if (key(album).isEmpty()) return 0
        val titles = listOf(album, editionTail.replace(album, "").trim()).filter { key(it).isNotEmpty() }.distinct()
        for (title in titles) {
            val found = search("/ws/2/release-group/", "releasegroup:${phrase(title)} AND artist:${phrase(artist)}", "release-groups")
            val years = found.filter { rg ->
                ImageService.sameTitle(album, rg["title"].text()) || ImageService.sameTitle(title, rg["title"].text())
            }.filter { rg ->
                val credit = rg["artist-credit"].asArray().orEmpty().joinToString("") {
                    val c = it.asObject()
                    c?.get("name").text() + c?.get("joinphrase").text()
                }
                ImageService.creditMatch(artist, credit)
            }.mapNotNull { it["first-release-date"].text().take(4).toIntOrNull() }.filter { it > 0 }
            if (years.isNotEmpty()) return years.min()
        }
        return 0
    }

    /** The flag of [iso2] as an emoji ("FR" gives 🇫🇷), "" when it is not two letters. */
    fun flag(iso2: String): String {
        if (iso2.length != 2 || !iso2.all { it in 'A'..'Z' }) return ""
        val sb = StringBuilder()
        for (ch in iso2) {
            val cp = 0x1F1E6 + (ch - 'A')
            // a regional indicator is outside the BMP: written as a surrogate pair
            val v = cp - 0x10000
            sb.append((0xD800 + (v shr 10)).toChar())
            sb.append((0xDC00 + (v and 0x3FF)).toChar())
        }
        return sb.toString()
    }
}
