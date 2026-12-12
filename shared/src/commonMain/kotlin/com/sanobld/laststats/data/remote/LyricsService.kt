package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement

/** Lyrics from LRCLIB, then lyrics.ovh. Returns "" when nothing is found. */
object LyricsService {
    private const val TIMEOUT_MS = 8_000L

    private val brackets = Regex("\\s*[(\\[][^)\\]]*[)\\]]")
    private val suffix = Regex("\\s+-\\s+(remaster(ed)?|live|radio edit|single version|mono|stereo|version|deluxe).*$", RegexOption.IGNORE_CASE)
    private val artistSplit = Regex(",|\\s+feat\\.?\\s+|\\s+ft\\.?\\s+|\\s+&\\s+|\\s+x\\s+", RegexOption.IGNORE_CASE)
    private val lrcStamp = Regex("^\\s*(\\[[0-9:.]+\\])+\\s*")

    private fun cleanTitle(t: String): String = suffix.replace(brackets.replace(t, ""), "").trim()

    private fun mainArtist(a: String): String = a.split(artistSplit).first().trim()

    private fun stripLrc(s: String): String =
        s.split('\n').joinToString("\n") { lrcStamp.replace(it, "").trimEnd() }.trim()

    private fun fromLrclib(d: JsonElement?): String {
        val o = d.asObject() ?: return ""
        if (o["instrumental"].bool()) return ""
        val plain = o["plainLyrics"].text().trim()
        if (plain.isNotEmpty()) return plain
        val synced = o["syncedLyrics"].text().trim()
        return if (synced.isEmpty()) "" else stripLrc(synced)
    }

    private suspend inline fun attempt(block: () -> String): String = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        ""
    }

    suspend fun getLyrics(artist: String, track: String): String {
        if (artist.isEmpty() || track.isEmpty()) return ""
        val pairs = mutableListOf(artist to track)
        val cA = mainArtist(artist)
        val cT = cleanTitle(track)
        if ((cA to cT) != (artist to track) && cT.isNotEmpty()) pairs.add(cA to cT)

        for ((a, t) in pairs) {
            val q = mapOf("artist_name" to a, "track_name" to t)
            var r = attempt {
                val res = ApiHttp.get(ApiHttp.url("lrclib.net", "/api/get", q), timeoutMs = TIMEOUT_MS)
                if (res.status == 200) fromLrclib(parseJson(res.text)) else ""
            }
            if (r.isNotEmpty()) return r
            r = attempt {
                val res = ApiHttp.get(ApiHttp.url("lrclib.net", "/api/search", q), timeoutMs = TIMEOUT_MS)
                var found = ""
                if (res.status == 200) {
                    for (e in parseJson(res.text).asArray()?.take(5) ?: emptyList()) {
                        found = fromLrclib(e)
                        if (found.isNotEmpty()) break
                    }
                }
                found
            }
            if (r.isNotEmpty()) return r
            r = attempt {
                val url = "https://api.lyrics.ovh/v1/${ApiHttp.encode(a)}/${ApiHttp.encode(t)}"
                val res = ApiHttp.get(url, api = "lrclib", timeoutMs = TIMEOUT_MS)
                if (res.status == 200) parseJson(res.text).asObject()?.get("lyrics").text().trim() else ""
            }
            if (r.isNotEmpty()) return r
        }
        return ""
    }
}
