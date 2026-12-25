package com.sanobld.laststats.domain

import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.textOrNull
import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** Plays read from the history file of a platform (Spotify first, hence the name; see [ImportFormats]). */
data class SpotifyPlays(
    val plays: List<Scrobble>,
    /** Music plays shorter than [SpotifyHistory.MIN_MS]: they would not have been scrobbled. */
    val tooShort: Int,
    /** Podcast episodes and audiobooks, left out. */
    val podcasts: Int,
    /** Files that were read as a Spotify listening history. */
    val files: Int,
    /** Id of the platform, see [ImportSource]. */
    val source: String = "sp",
    /** Plays the file names no artist for, left out. */
    val noArtist: Int = 0,
    /** The picked file, kept on the device with the import. */
    val fileName: String = "",
    val original: ByteArray? = null,
)

/**
 * Reads the listening history of a Spotify data export (spotify.com, Account, Privacy).
 *
 * Two formats exist:
 * - "Extended streaming history" (Streaming_History_Audio_*.json): every play since the account was made, with
 *   the album. `ts` is when the play ENDED, in UTC.
 * - "Account data" (StreamingHistory_music_*.json): the last year only, without the album. `endTime` is
 *   "yyyy-MM-dd HH:mm", in UTC.
 *
 * A scrobble is dated when the play started, so the time played is taken off the end time.
 */
object SpotifyHistory {
    /** Last.fm scrobbles a track after 30 seconds: shorter plays are left out the same way. */
    const val MIN_MS = 30_000L

    /** True for the names of the files worth reading in the export (music history only, not video). */
    fun isHistoryFile(path: String): Boolean {
        val name = path.substringAfterLast('/').substringAfterLast('\\').lowercase()
        if (!name.endsWith(".json")) return false
        if (name.contains("video") || name.contains("podcast")) return false
        return name.startsWith("streaming_history_audio") || name.startsWith("streaminghistory_music") ||
            name.startsWith("streaminghistory") || name.startsWith("endsong")
    }

    /** Reads several files at once. Files that are not a Spotify history are skipped. */
    fun parseAll(texts: Collection<String>): SpotifyPlays = combine(texts.mapNotNull { parse(it) })

    /** The plays of several files read with [parse], oldest first. */
    fun combine(parts: List<SpotifyPlays>): SpotifyPlays {
        val plays = ArrayList<Scrobble>(parts.sumOf { it.plays.size })
        for (p in parts) plays.addAll(p.plays)
        plays.sortBy { it.ts }
        return SpotifyPlays(plays, parts.sumOf { it.tooShort }, parts.sumOf { it.podcasts }, parts.sumOf { it.files }, noArtist = parts.sumOf { it.noArtist })
    }

    /** Reads one file. Null when it is not a Spotify listening history. */
    fun parse(text: String): SpotifyPlays? {
        val items = parseJson(text.trim().removePrefix("\uFEFF")).asArray() ?: return null
        val plays = ArrayList<Scrobble>(items.size)
        var short = 0
        var pods = 0
        var known = false
        for (el in items) {
            val o = el.asObject() ?: continue
            val extended = o.containsKey("ts") && o.containsKey("ms_played")
            val basic = o.containsKey("endTime") && o.containsKey("msPlayed")
            if (!extended && !basic) continue
            known = true
            val ms = if (extended) o["ms_played"].long() else o["msPlayed"].long()
            val track = (if (extended) o["master_metadata_track_name"] else o["trackName"]).textOrNull()?.trim().orEmpty()
            val artist = (if (extended) o["master_metadata_album_artist_name"] else o["artistName"]).textOrNull()?.trim().orEmpty()
            val album = if (extended) o["master_metadata_album_album_name"].textOrNull()?.trim().orEmpty() else ""
            if (track.isEmpty() || artist.isEmpty()) {
                // Podcast episodes have no track name, only an episode name
                pods++
                continue
            }
            if (ms < MIN_MS) {
                short++
                continue
            }
            val end = (if (extended) parseIso(o["ts"].textOrNull()) else parseBasic(o["endTime"].textOrNull())) ?: continue
            plays.add(Scrobble(ts = end - ms / 1000, track = track, artist = artist, album = album))
        }
        if (!known) return null
        return SpotifyPlays(plays, short, pods, 1)
    }

    private fun parseIso(s: String?): Long? = try {
        if (s.isNullOrBlank()) null else Instant.parse(s).epochSeconds
    } catch (_: Exception) {
        null
    }

    /** "2023-01-05 14:12" in UTC. */
    private fun parseBasic(s: String?): Long? = try {
        if (s.isNullOrBlank()) null
        else LocalDateTime.parse(s.trim().replace(' ', 'T').let { if (it.length == 16) "$it:00" else it })
            .toInstant(TimeZone.UTC).epochSeconds
    } catch (_: Exception) {
        null
    }
}
