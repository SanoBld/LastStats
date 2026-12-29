package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException

data class WikiBio(val text: String, val url: String, val lang: String = "en")

/** Short biography from Wikipedia, in the app language first and English as a fallback. */
object WikiBioService {
    private const val TIMEOUT_MS = 6_000L
    private val langs = setOf("fr", "en", "de", "es", "it", "pt", "ru", "ja", "zh", "ar")
    private val cache = HashMap<String, WikiBio?>()
    private val parens = Regex("\\(.*?\\)")
    private val artistSplit = Regex(",|\\s+feat\\.?\\s+|\\s+ft\\.?\\s+|\\s+&\\s+", RegexOption.IGNORE_CASE)

    private val hints = listOf(
        "music", "singer", "band", "rapper", "album", "song", "single", "musician",
        "record", "group", "duo", "dj", "composer",
        "chant", "musique", "groupe", "chanson", "rappeu", "musicien", "disque",
        "sänger", "musik", "lied", "cantante", "música", "canción", "canzone",
        "musica", "cantor", "певец", "песня", "альбом", "музык",
        "歌手", "音楽", "アルバム", "专辑", "歌曲", "مغني", "ألبوم", "أغنية",
    )

    private fun norm(s: String): String = parens.replace(s.lowercase(), "").filter { it.isLetterOrDigit() }

    private fun similar(a: String, b: String, exact: Boolean = false): Boolean {
        val x = norm(a)
        val y = norm(b)
        if (x.isEmpty() || y.isEmpty()) return false
        if (x == y) return true
        if (exact) return false
        val s = if (x.length <= y.length) x else y
        val l = if (x.length <= y.length) y else x
        return s.length >= 4 && l.contains(s)
    }

    /** [type]: "artists", "albums" or "tracks". Null when nothing trustworthy is found. */
    suspend fun find(type: String, name: String, artist: String, lang: String): WikiBio? {
        val key = "$type|$artist|$name|$lang"
        if (cache.containsKey(key)) return cache[key]
        val query = when (type) {
            "albums" -> "$name $artist album"
            "tracks" -> "$name $artist song"
            else -> name
        }
        val hosts = buildList {
            if (langs.contains(lang) && lang != "en") add(lang)
            add("en")
        }
        var out: WikiBio? = null
        for (h in hosts) {
            out = search(h, query, name, if (type == "artists") "" else artist)
            if (out != null) break
        }
        cache[key] = out
        return out
    }

    private suspend fun search(host: String, query: String, expect: String, artist: String): WikiBio? {
        val mainArtist = artist.split(artistSplit).first()
        try {
            val url = ApiHttp.url(
                "$host.wikipedia.org", "/w/api.php",
                mapOf(
                    "action" to "query", "generator" to "search", "gsrsearch" to query,
                    "gsrlimit" to "3", "prop" to "extracts|info", "inprop" to "url",
                    "exintro" to "1", "explaintext" to "1", "exsentences" to "8",
                    "format" to "json", "origin" to "*",
                ),
            )
            val res = ApiHttp.get(url, timeoutMs = TIMEOUT_MS)
            if (res.status != 200) return null
            val pages = parseJsonAsync(res.text).asObject()?.get("query").asObject()?.get("pages").asObject() ?: return null
            val list = pages.values.mapNotNull { it.asObject() }.sortedBy { it["index"].text().toIntOrNull() ?: 9 }
            for (p in list) {
                val title = p["title"].text()
                val extract = p["extract"].text().trim()
                if (extract.length < 60 || !similar(expect, title, exact = artist.isNotEmpty())) continue
                val low = extract.lowercase()
                if (hints.none { low.contains(it) }) continue
                if (norm(mainArtist).isNotEmpty() && !norm("$title $extract").contains(norm(mainArtist))) continue
                return WikiBio(extract, p["fullurl"].text().ifEmpty { "https://$host.wikipedia.org" }, host)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        return null
    }
}
