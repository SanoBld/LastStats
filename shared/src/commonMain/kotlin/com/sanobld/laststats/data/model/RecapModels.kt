package com.sanobld.laststats.data.model

import kotlinx.serialization.Serializable

/** One line of a ranking in a recap. [artist] is empty for artists. */
@Serializable
data class RankedEntry(
    val name: String,
    val artist: String = "",
    val count: Int = 0,
    val image: String = "",
)

/** Data of the day, week or month recap story. */
@Serializable
data class RecapData(
    val count: Int = 0,
    val prevCount: Int = 0,
    val uniqueArtists: Int = 0,
    val uniqueTracks: Int = 0,
    val topArtists: List<RankedEntry> = emptyList(),
    val topTracks: List<RankedEntry> = emptyList(),
    val topAlbums: List<RankedEntry> = emptyList(),
    val bars: List<Double> = emptyList(),
    val barLabels: List<String> = emptyList(),
    /** Epoch milliseconds of the first and last day covered. */
    val periodStart: Long? = null,
    val periodEnd: Long? = null,
)

/** Data of the year recap. */
data class YearRecapData(
    val total: Int = 0,
    val activeDays: Int = 0,
    val daysInRange: Int = 0,
    val longestStreak: Int = 0,
    /** YYYY-MM-DD. */
    val busiestDay: String? = null,
    val busiestDayCount: Int = 0,
    val monthly: List<Int> = List(12) { 0 },
    val hourly: List<Int> = List(24) { 0 },
    /** Monday to Sunday. */
    val weekday: List<Int> = List(7) { 0 },
    val artists: List<RankedEntry> = emptyList(),
    val tracks: List<RankedEntry> = emptyList(),
    val albums: List<RankedEntry> = emptyList(),
    val uniqueArtists: Int = 0,
    val uniqueTracks: Int = 0,
    /** Null when unknown (older years are not cached). */
    val newArtists: Int? = null,
    /** Top 50 artists (display names, most played first), for taste matching. */
    val topArtistNames: List<String> = emptyList(),
    /** Top 20 artists, for the share donut. */
    val artistsWide: List<RankedEntry> = emptyList(),
    /** YYYY-MM-DD to scrobbles. */
    val calendar: Map<String, Int> = emptyMap(),
    /** YYYY-MM to running total. */
    val cumulative: Map<String, Int> = emptyMap(),
    val tracksAll: List<RankedEntry> = emptyList(),
    val busiestTrack: RankedEntry? = null,
    val peakTrack: RankedEntry? = null,
    val streakTrack: RankedEntry? = null,
    val randomTrack: RankedEntry? = null,
    val dayRecord: RankedEntry? = null,
    val monthTrack: RankedEntry? = null,
    val artistTrack: RankedEntry? = null,
    val discTrack: RankedEntry? = null,
    val dayRecordDate: String = "",
    /** First scrobble of the year and its time (unix seconds). */
    val firstTrack: RankedEntry? = null,
    val firstTs: Long = 0,
    /** Collectible card details of the top 5 items, keyed by [yearCardKey]. */
    val cardInfo: Map<String, YearCardInfo> = emptyMap(),
    /** Most played artist of each month (January first), null for a month without plays. */
    val monthArtists: List<RankedEntry?> = emptyList(),
    /** Plays and artists of the year before, 0 when that year is not on the device. */
    val prevTotal: Int = 0,
    val prevArtists: Int = 0,
)

/** [first] is the first listen (YYYY-MM-DD); [extra] the favourite track, or the favourite month index for a track. */
data class YearCardInfo(val first: String = "", val extra: String = "")

fun yearCardKey(type: String, artist: String, name: String): String = "$type|${if (type == "artists") "" else artist}|$name"

/** One friend with the scrobbles of the year. */
data class YearFriendTotal(
    val name: String,
    val total: Int,
    val image: String = "",
)

/** Friends part of the year recap. */
data class YearFriends(
    /** Friend with the most artists in common. */
    val twin: String? = null,
    /** Shared artists (display names, in my rank order). */
    val shared: List<String> = emptyList(),
    val sharedCount: Int = 0,
    /** Friend name to avatar url. */
    val images: Map<String, String> = emptyMap(),
    val myImage: String = "",
    /** Friends who scrobbled this year, in the order of the friends list. */
    val board: List<YearFriendTotal> = emptyList(),
    /** Track that links you to the twin: one you both play when [linkBoth], else one by an artist you share. */
    val linkTrack: RankedEntry? = null,
    val linkBoth: Boolean = false,
    /** The most active friends with the song that links each of them to you (the friend tree). */
    val tree: List<YearFriendLink> = emptyList(),
)

/**
 * One branch of the friend tree. [track] and [artist] are empty when nothing links you to this friend.
 * [both] is true when [track] is a song that both of you play, false when it only comes from an artist you share.
 */
data class YearFriendLink(
    val name: String,
    val total: Int,
    val image: String = "",
    val track: String = "",
    val artist: String = "",
    val both: Boolean = false,
)

/** Background behind the year recap slides. */
enum class YearBackground { Full, Band, None }
