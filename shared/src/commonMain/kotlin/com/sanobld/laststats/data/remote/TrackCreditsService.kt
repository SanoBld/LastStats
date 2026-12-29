package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.int
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.DataCache
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** A song another one borrows from. */
@Serializable
data class SampledTrack(val name: String, val artist: String)

/** Who made a song and how it does, from Deezer and MusicBrainz. */
@Serializable
data class TrackCredits(
    /** Deezer's rank brought to 1–100, 0 while unknown. */
    val popularity: Int = 0,
    val explicit: Boolean = false,
    /** Place on its album, 0 while unknown. */
    val position: Int = 0,
    val featuring: List<String> = emptyList(),
    val writers: List<String> = emptyList(),
    val producers: List<String> = emptyList(),
    val mixers: List<String> = emptyList(),
    /** Name, then what they play. */
    val musicians: List<Pair<String, String>> = emptyList(),
    val samples: List<SampledTrack> = emptyList(),
    val musicBrainzId: String = "",
) {
    val hasPeople: Boolean
        get() = writers.isNotEmpty() || producers.isNotEmpty() || mixers.isNotEmpty() || musicians.isNotEmpty() || samples.isNotEmpty()
}

/**
 * Deezer finds the song and gives its ISRC (the id of the recording itself). MusicBrainz turns that id into the exact
 * recording, with its writers, producers and samples: no guess on the title there, so no credits of a cover or a remix.
 */
object TrackCreditsService {
    private const val TIMEOUT_MS = 8_000L

    /** Calls [onUpdate] with Deezer's part first, then again with the MusicBrainz credits. */
    suspend fun load(track: String, artist: String, onUpdate: (TrackCredits) -> Unit) {
        if (track.isBlank() || artist.isBlank()) return
        val key = "track_credits_v1_" + "$artist|$track".lowercase()
        DataCache.getAs(key, TrackCredits.serializer())?.let {
            onUpdate(it)
            return
        }
        try {
            val song = deezerTrack(track, artist)
            val first = if (song == null) TrackCredits() else fromDeezer(song, artist)
            if (song != null) onUpdate(first)
            val id = recordingId(song.path("isrc").text(), track, artist)
            val full = if (id.isEmpty()) first else withCredits(first, recording(id), id)
            if (full != first) onUpdate(full)
            if (full != TrackCredits()) DataCache.setAs(key, TrackCredits.serializer(), full)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Network trouble: what was found stays on screen and nothing is kept, so the next opening tries again
        }
    }

    private suspend fun getJson(host: String, path: String, params: Map<String, String>): JsonElement? {
        val res = ApiHttp.get(ApiHttp.url(host, path, params), timeoutMs = TIMEOUT_MS)
        if (res.status == 404) return null
        if (res.status != 200) throw IllegalStateException("$host ${res.status}")
        val j = parseJsonAsync(res.text)
        if (j.path("error", "code") != null) throw IllegalStateException("$host error")
        return j
    }

    private suspend fun deezerTrack(track: String, artist: String): JsonElement? {
        for (q in listOf("artist:\"$artist\" track:\"$track\"", "$artist $track")) {
            val id = getJson("api.deezer.com", "/search", mapOf("q" to q, "limit" to "10")).path("data").asItems()
                .filter {
                    ImageService.sameTitle(track, it.path("title").text()) &&
                        ImageService.creditMatch(artist, it.path("artist", "name").text())
                }
                // The same song is often there several times (single, album, compilation): the best known one
                .maxByOrNull { it.path("rank").long() }?.path("id").long()
            if (id > 0) return getJson("api.deezer.com", "/track/$id", emptyMap())
        }
        return null
    }

    internal fun fromDeezer(song: JsonElement, artist: String): TrackCredits {
        val rank = song.path("rank").long()
        return TrackCredits(
            popularity = if (rank <= 0) 0 else (rank / 10_000).toInt().coerceIn(1, 100),
            explicit = song.path("explicit_lyrics").bool(),
            position = song.path("track_position").int(),
            featuring = song.path("contributors").asItems().map { it.path("name").text() }
                .filter { it.isNotEmpty() && !ImageService.creditMatch(artist, it) }.distinct(),
        )
    }

    private suspend fun recordingId(isrc: String, track: String, artist: String): String {
        if (isrc.isNotEmpty()) {
            val found = getJson("musicbrainz.org", "/ws/2/isrc/$isrc", mapOf("inc" to "artist-credits", "fmt" to "json"))
            pickRecording(found.path("recordings").asItems(), track, artist)?.let { return it }
        }
        // The id is not known there: by name, keeping only a plain recording (no live, remix or DJ mix)
        val q = "recording:\"${track.replace("\"", "")}\" AND artist:\"${artist.replace("\"", "")}\""
        val found = getJson("musicbrainz.org", "/ws/2/recording", mapOf("query" to q, "limit" to "15", "fmt" to "json"))
        return pickRecording(found.path("recordings").asItems().filter { it.path("disambiguation").text().isEmpty() }, track, artist).orEmpty()
    }

    /** The earliest recording with this title and artist (one ISRC can be given to two songs by mistake). */
    internal fun pickRecording(list: List<JsonElement>, track: String, artist: String): String? = list
        .filter { r ->
            ImageService.sameTitle(track, r.path("title").text()) &&
                r.path("artist-credit").asItems().any {
                    ImageService.creditMatch(artist, it.path("name").text()) ||
                        ImageService.creditMatch(artist, it.path("artist", "name").text())
                }
        }
        .minByOrNull { it.path("first-release-date").text().ifEmpty { "9999" } }
        ?.path("id").text().ifEmpty { null }

    private suspend fun recording(id: String): JsonElement? = getJson(
        "musicbrainz.org", "/ws/2/recording/$id",
        mapOf("inc" to "artist-rels+work-rels+work-level-rels+recording-rels+artist-credits", "fmt" to "json"),
    )

    internal fun withCredits(base: TrackCredits, recording: JsonElement?, id: String): TrackCredits {
        val rels = recording.path("relations").asItems()
        fun people(list: List<JsonElement>, vararg types: String) = list.filter { it.path("type").text() in types }
            .map { it.path("artist", "name").text() }.filter { it.isNotEmpty() }.distinct()

        val works = rels.filter { it.path("type").text() == "performance" }.flatMap { it.path("work", "relations").asItems() }
        val played = LinkedHashMap<String, LinkedHashSet<String>>()
        for (r in rels.filter { it.path("type").text() == "instrument" }) {
            val name = r.path("artist", "name").text()
            if (name.isNotEmpty()) played.getOrPut(name) { LinkedHashSet() } += r.path("attributes").asItems().map { it.text() }
        }
        return base.copy(
            writers = people(works, "writer", "composer", "lyricist"),
            producers = people(rels, "producer"),
            mixers = people(rels.filter { r -> r.path("attributes").asItems().none { it.text() == "assistant" } }, "mix"),
            musicians = played.map { (name, what) -> name to what.joinToString(", ") },
            samples = rels.filter { it.path("type").text() == "samples material" && it.path("direction").text() == "forward" }.map { r ->
                SampledTrack(
                    r.path("recording", "title").text(),
                    r.path("recording", "artist-credit").asItems().joinToString("") { it.path("name").text() + it.path("joinphrase").text() },
                )
            }.filter { it.name.isNotEmpty() }.distinct(),
            musicBrainzId = id,
        )
    }
}
