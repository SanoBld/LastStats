package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement

/** Synced lyrics from BetterLyrics then LRCLIB; plain lyrics from LRCLIB then lyrics.ovh. Returns "" when nothing is found. */
object LyricsService {
    private const val TIMEOUT_MS = 8_000L

    /** Seconds two lengths of the same recording may differ by (LRCLIB uses the same margin). */
    private const val MAX_LENGTH_GAP = 2.0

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

    /**
     * Synced lyrics of the recording that lasts [durationSec], empty when there are none.
     * BetterLyrics (word by word, the source Metrolist uses) comes first, then LRCLIB.
     * Another length is another edition, whose lines come at other times: it is never used.
     */
    suspend fun getSynced(artist: String, track: String, durationSec: Int): List<LyricLine> {
        if (artist.isEmpty() || track.isEmpty() || durationSec <= 0) return emptyList()
        val pairs = listOf(artist to track, mainArtist(artist) to cleanTitle(track)).distinct()
        for ((a, t) in pairs) {
            if (t.isEmpty()) continue
            val lines = fromBetterLyrics(a, t, durationSec)
            if (lines.isNotEmpty()) return lines
        }
        for ((a, t) in pairs) {
            if (t.isEmpty()) continue
            val q = mapOf("artist_name" to a, "track_name" to t)
            val exact = attempt {
                val url = ApiHttp.url("lrclib.net", "/api/get", q + ("duration" to "$durationSec"))
                val res = ApiHttp.get(url, timeoutMs = TIMEOUT_MS)
                if (res.status == 200) syncedOf(parseJsonAsync(res.text), durationSec) else ""
            }
            if (exact.isNotEmpty()) return parseLrc(exact)
            val found = attempt {
                val res = ApiHttp.get(ApiHttp.url("lrclib.net", "/api/search", q), timeoutMs = TIMEOUT_MS)
                val items = if (res.status == 200) parseJsonAsync(res.text).asArray() else null
                items.orEmpty().firstNotNullOfOrNull { e -> syncedOf(e, durationSec).ifEmpty { null } }.orEmpty()
            }
            if (found.isNotEmpty()) return parseLrc(found)
        }
        return emptyList()
    }

    private suspend fun fromBetterLyrics(artist: String, track: String, durationSec: Int): List<LyricLine> = try {
        val q = mapOf("s" to track, "a" to artist, "d" to "$durationSec")
        val res = ApiHttp.get(ApiHttp.url("lyrics-api.boidu.dev", "/getLyrics", q), timeoutMs = TIMEOUT_MS)
        val ttml = if (res.status == 200) parseJsonAsync(res.text).asObject()?.get("ttml").text() else ""
        val lines = if (ttml.isEmpty()) emptyList() else parseTtml(ttml)
        // A line sung after the end of the song means another edition
        if (lines.any { it.time > durationSec + MAX_LENGTH_GAP }) emptyList() else lines
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    private fun syncedOf(d: JsonElement?, durationSec: Int): String {
        val o = d.asObject() ?: return ""
        val length = o["duration"].text().toDoubleOrNull() ?: return ""
        return if (kotlin.math.abs(length - durationSec) <= MAX_LENGTH_GAP) o["syncedLyrics"].text().trim() else ""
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
                if (res.status == 200) fromLrclib(parseJsonAsync(res.text)) else ""
            }
            if (r.isNotEmpty()) return r
            r = attempt {
                val res = ApiHttp.get(ApiHttp.url("lrclib.net", "/api/search", q), timeoutMs = TIMEOUT_MS)
                var found = ""
                if (res.status == 200) {
                    for (e in parseJsonAsync(res.text).asArray()?.take(5) ?: emptyList()) {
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
                if (res.status == 200) parseJsonAsync(res.text).asObject()?.get("lyrics").text().trim() else ""
            }
            if (r.isNotEmpty()) return r
        }
        return ""
    }
}
