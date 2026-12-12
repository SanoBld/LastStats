package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.text
import kotlinx.coroutines.CancellationException

/** One line of a site-wide ListenBrainz chart. [artist] is empty for artist charts. */
data class ChartEntry(
    val name: String,
    val artist: String,
    val imageUrl: String,
    val listens: Long,
)

/** Public ListenBrainz charts (no account needed). */
object ListenBrainzService {
    private const val HOST = "api.listenbrainz.org"
    private const val TIMEOUT_MS = 15_000L

    /**
     * Site-wide top list. [entity]: "artists", "albums" or "tracks".
     * [range]: "this_week", "this_month", "this_year", "all_time"...
     * Returns an empty list on any problem.
     */
    suspend fun sitewide(entity: String, range: String, limit: Int = 24): List<ChartEntry> {
        val path = when (entity) {
            "tracks" -> "recordings"
            "albums" -> "release-groups"
            else -> "artists"
        }
        val key = when (entity) {
            "tracks" -> "recordings"
            "albums" -> "release_groups"
            else -> "artists"
        }
        try {
            val url = ApiHttp.url(HOST, "/1/stats/sitewide/$path", mapOf("range" to range, "count" to "$limit"))
            val res = ApiHttp.get(url, timeoutMs = TIMEOUT_MS)
            if (res.status != 200) return emptyList()
            val list = ApiHttp.decodeJsonAsync(res).asObject()?.get("payload").asObject()?.get(key).asArray() ?: return emptyList()
            val out = ArrayList<ChartEntry>()
            for (el in list) {
                val e = el.asObject() ?: continue
                val name = when (entity) {
                    "tracks" -> e["track_name"].text()
                    "albums" -> e["release_group_name"].text()
                    else -> e["artist_name"].text()
                }
                if (name.isEmpty()) continue
                val artist = if (entity == "artists") "" else e["artist_name"].text()
                val caaId = e["caa_id"]
                val caaMbid = e["caa_release_mbid"].text()
                val image = if (entity != "artists" && caaId != null && caaMbid.isNotEmpty()) {
                    "https://coverartarchive.org/release/$caaMbid/${caaId.text()}-500.jpg"
                } else ""
                out.add(ChartEntry(name, artist, image, e["listen_count"].long()))
            }
            return out
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return emptyList()
        }
    }
}
