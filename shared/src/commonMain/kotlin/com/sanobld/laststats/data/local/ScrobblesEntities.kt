package com.sanobld.laststats.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sanobld.laststats.data.model.Scrobble

/** One scrobble. [year] is the local calendar year of [ts], kept to read and replace one year at a time. */
@Entity(
    tableName = "scrobbles",
    primaryKeys = ["ts", "track", "artist"],
    indices = [Index(value = ["year"]), Index(value = ["artist"]), Index(value = ["ts"])],
)
data class ScrobbleEntity(
    val ts: Long,
    val track: String,
    val artist: String,
    val album: String,
    val year: Int,
) {
    fun toScrobble(): Scrobble = Scrobble(ts = ts, track = track, artist = artist, album = album)
}

fun Scrobble.toEntity(year: Int): ScrobbleEntity =
    ScrobbleEntity(ts = ts, track = track, artist = artist, album = album, year = year)

/** Download state of one year. [complete] is false when the download broke early and must be retried. */
@Entity(tableName = "year_status")
data class YearStatusEntity(
    @PrimaryKey val year: Int,
    val complete: Boolean,
    val writtenAt: Long,
)

/** Small numbers kept next to the history, such as the time of the last sync. */
@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val name: String,
    val number: Long,
)

/** Result row of the grouped queries. */
data class NameCount(
    val name: String,
    val plays: Long,
)

/** Result row of the grouped track and album queries. */
data class ItemCount(
    val name: String,
    val artist: String,
    val plays: Long,
)

/** Result row of the per-year summary. */
data class YearSummary(
    val year: Int,
    val plays: Int,
    /** Unix seconds of the newest scrobble of the year. */
    val lastTs: Long,
    /** Scrobbles without a track or an artist (see hasMetadata). */
    val missing: Int,
)

/** Result row of the per-day count. [day] is the number of whole days since 1970 in UTC. */
data class DayCount(
    val day: Long,
    val plays: Long,
)
