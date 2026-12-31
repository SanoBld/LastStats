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

    /** Words that say a page is about people who make music, not about a genre, a thing or a place with the same name. */
    private val performers = listOf(
        "singer", "band", "rapper", "musician", "songwriter", "composer", "producer", "duo", "trio",
        "dj", "disc jockey", "group", "collective", "orchestra", "musical project", "vocalist", "pianist", "guitarist",
        "chanteu", "groupe", "rappeu", "musicien", "compositeu", "compositrice", "producteur", "orchestre", "auteur-compositeur",
        "sänger", "musiker", "komponist", "produzent", "gruppe",
        "cantante", "banda", "rapero", "músico", "compositor", "productor", "grupo", "dúo",
        "cantautor", "gruppo", "musicista", "compositore", "produttore",
        "cantor", "cantora", "produtor",
        "певец", "певица", "группа", "рэпер", "музыкант", "композитор", "исполнител", "продюсер", "дуэт",
        "歌手", "バンド", "ラッパー", "ミュージシャン", "音楽家", "作曲家", "グループ", "ユニット",
        "乐队", "樂隊", "说唱", "饶舌", "音乐人", "组合", "制作人", "作曲",
        "مغني", "مغنية", "فرقة", "رابر", "موسيقي", "ملحن",
    )
    /** Latin words are matched from the start of a word ("dj" is not in "adjective"). */
    private val performerWords = Regex(
        "(^|[^\\p{L}])(" + performers.filter { it.first() < '\u3000' }.joinToString("|") { Regex.escape(it) } + ")",
    )

    /**
     * Is this Wikipedia page about the artist [name]? The title must be the name itself (a note in brackets and a
     * leading "The" aside), so "Future garage" is not "Future", and the opening must present someone who makes music.
     */
    internal fun isArtistPage(name: String, title: String, extract: String): Boolean {
        fun bare(s: String) = norm(s.trim().replace(Regex("^the\\s+", RegexOption.IGNORE_CASE), ""))
        if (bare(name).isEmpty() || bare(name) != bare(title)) return false
        val opening = extract.take(320).lowercase()
        return performerWords.containsMatchIn(opening) ||
            performers.any { it.first() >= '\u3000' && opening.contains(it) }
    }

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
        // A common word as a name ("Future", "Air") is not the first hit: ask again for the musician
        val queries = if (type == "artists") listOf(query, "$query musician") else listOf(query)
        for (h in hosts) {
            for (q in queries) {
                out = search(h, q, name, if (type == "artists") "" else artist, type == "artists")
                if (out != null) break
            }
            if (out != null) break
        }
        cache[key] = out
        return out
    }

    private suspend fun search(host: String, query: String, expect: String, artist: String, person: Boolean): WikiBio? {
        val mainArtist = artist.split(artistSplit).first()
        try {
            val url = ApiHttp.url(
                "$host.wikipedia.org", "/w/api.php",
                mapOf(
                    "action" to "query", "generator" to "search", "gsrsearch" to query,
                    "gsrlimit" to if (person) "10" else "3", "exlimit" to "max", "prop" to "extracts|info", "inprop" to "url",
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
                if (extract.length < 60) continue
                if (person) {
                    if (!isArtistPage(expect, title, extract)) continue
                } else if (!similar(expect, title, exact = artist.isNotEmpty())) continue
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
