package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject

/** A song of an artist, newest first. [date] is yyyy-MM-dd. */
data class ReleasedTrack(val name: String, val artist: String, val album: String, val date: String, val image: String)

/** Latest songs of an artist, from the iTunes search. */
object ArtistTracksService {
    private val cache = HashMap<String, List<ReleasedTrack>>()
    private val brackets = Regex("\\(.*?\\)|\\[.*?\\]")
    private val credit = Regex("\\s+(?:&|and|feat\\.?|ft\\.?|x|with)\\s+|,", RegexOption.IGNORE_CASE)

    private fun norm(s: String): String = brackets.replace(s.lowercase(), "").filter { it.isLetterOrDigit() }

    private fun credited(raw: String, want: String): Boolean =
        norm(raw) == want || raw.split(credit).any { norm(it) == want }

    suspend fun recent(artist: String, limit: Int = 10): List<ReleasedTrack> {
        val key = artist.lowercase()
        cache[key]?.let { return it }
        val out = ArrayList<ReleasedTrack>()
        try {
            val url = ApiHttp.url(
                "itunes.apple.com", "/search",
                mapOf("term" to artist, "entity" to "song", "attribute" to "artistTerm", "limit" to "200"),
            )
            val res = ApiHttp.get(url, timeoutMs = 8_000)
            if (res.status == 200) {
                val results = parseJsonAsync(res.text).asObject()?.get("results")?.let { (it as? kotlinx.serialization.json.JsonArray) } ?: emptyList()
                val want = norm(artist)
                val seen = HashSet<String>()
                val rows = ArrayList<JsonObject>()
                for (e in results) {
                    val r = e.asObject() ?: continue
                    val an = r["artistName"].text()
                    if (norm(an).isEmpty() || !credited(an, want)) continue
                    val n = norm(r["trackName"].text())
                    if (n.isEmpty() || !seen.add(n)) continue
                    rows.add(r)
                }
                rows.sortByDescending { it["releaseDate"].text() }
                for (r in rows.take(limit)) {
                    out.add(
                        ReleasedTrack(
                            name = r["trackName"].text(),
                            artist = r["artistName"].text(),
                            album = r["collectionName"].text(),
                            date = r["releaseDate"].text().substringBefore('T'),
                            image = r["artworkUrl100"].text().replace("100x100bb", "300x300bb"),
                        ),
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        cache[key] = out
        return out
    }
}
