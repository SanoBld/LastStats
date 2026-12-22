package com.sanobld.laststats.domain

import com.sanobld.laststats.core.LocalClock
import com.sanobld.laststats.data.model.LibraryItem
import com.sanobld.laststats.data.model.Track
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

/** The last seven days of somebody, read from their recent plays. */
data class FriendWeek(
    /** Seven days, oldest first, the last one is today. */
    val days: List<Pair<LocalDate, Int>>,
    val total: Int,
    /** Plays of the seven days before that, up to the same time. */
    val before: Int,
    val topArtist: TallyRow?,
    val topTrack: TallyRow?,
    val artists: Int,
    /** The hour they play the most, null with too few plays to tell. */
    val peakHour: Int?,
)

/** An artist both people play, with the plays of each. */
data class SharedArtist(val name: String, val image: String, val mine: Int, val theirs: Int)

/** What the page of a friend says about the two of you. */
data class FriendTogether(
    /** How many of their [topSize] first artists are in my library too. */
    val common: Int,
    val topSize: Int,
    val favourite: SharedArtist?,
    /** Artists of their top I never played. */
    val discover: List<LibraryItem>,
    /** Tracks they play, by artists I play too, that I never played. */
    val tracks: List<LibraryItem>,
    /** Artists of mine they never played, empty while their whole library is not known. */
    val offer: List<ArtistPlays>,
) {
    val isEmpty: Boolean get() = common == 0 && discover.isEmpty() && offer.isEmpty()
}

object FriendInsights {
    const val WEEK_DAYS = 7
    private const val TOP = 50
    private const val PICKS = 8

    /** Fewer plays than this say nothing about the favourite hour. */
    private const val MIN_FOR_HOUR = 15

    /** An artist I played this many times is one I know, not a passer-by. */
    private const val KNOWN_PLAYS = 5

    /** Start of the week that ends now, in Unix seconds. */
    fun weekStart(now: Long, tz: TimeZone): Long {
        val today = Instant.fromEpochSeconds(now).toLocalDateTime(tz).date
        return today.minus(WEEK_DAYS - 1, DateTimeUnit.DAY).atStartOfDayIn(tz).epochSeconds
    }

    /** Sums up [plays], the plays since [weekStart]. Null when there is none in both weeks. */
    fun week(plays: List<Track>, before: Int, now: Long, tz: TimeZone): FriendWeek? {
        val from = weekStart(now, tz)
        val rows = plays.filter { !it.nowPlaying && it.playedAt >= from }
        if (rows.isEmpty() && before == 0) return null
        val clock = LocalClock(tz)
        val today = clock.date(now)
        val perDay = HashMap<LocalDate, Int>()
        val hours = IntArray(24)
        val artists = LocalTally(emptySet())
        val tracks = LocalTally(emptySet())
        for (t in rows) {
            val d = clock.date(t.playedAt)
            perDay[d] = (perDay[d] ?: 0) + 1
            hours[clock.hour(t.playedAt)]++
            if (t.artist.isNotEmpty()) artists.addScrobble(ItemType.Artists, t.artist, "")
            tracks.addScrobble(ItemType.Tracks, t.name, t.artist)
        }
        val ranked = artists.sorted()
        return FriendWeek(
            days = (WEEK_DAYS - 1 downTo 0).map { k -> today.minus(k, DateTimeUnit.DAY).let { it to (perDay[it] ?: 0) } },
            total = rows.size, before = before,
            topArtist = ranked.firstOrNull(), topTrack = tracks.sorted().firstOrNull(), artists = ranked.size,
            peakHour = if (rows.size < MIN_FOR_HOUR) null else hours.indices.maxByOrNull { hours[it] },
        )
    }

    /**
     * Compares my library ([mine]) with theirs, both most played first.
     * [complete] says that [theirArtists] is their whole library and not only its top.
     */
    fun together(mine: TasteCounts, theirArtists: List<LibraryItem>, theirTracks: List<LibraryItem>, complete: Boolean): FriendTogether {
        val top = theirArtists.take(TOP)
        val myTotal = mine.artists.values.sumOf { it.toLong() }.coerceAtLeast(1)
        val theirTotal = theirArtists.sumOf { it.playCount }.coerceAtLeast(1)
        var common = 0
        var best = 0.0
        var favourite: SharedArtist? = null
        val discover = ArrayList<LibraryItem>()
        for (a in top) {
            val my = mine.artists[TasteCompat.keyOfArtist(a)] ?: 0
            if (my == 0) {
                discover.add(a)
                continue
            }
            common++
            // Loved by both: the smaller of the two shares has to be high
            val love = minOf(my.toDouble() / myTotal, a.playCount.toDouble() / theirTotal)
            if (love > best) {
                best = love
                favourite = SharedArtist(a.name, a.image, my, a.playCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            }
        }
        val tracks = ArrayList<LibraryItem>()
        val perArtist = HashSet<String>()
        for (t in theirTracks) {
            if (tracks.size >= PICKS) break
            val artist = LibraryMerge.ckArtist(t.artist)
            if ((mine.artists[artist] ?: 0) < KNOWN_PLAYS || mine.tracks.containsKey(TasteCompat.keyOfTrack(t))) continue
            // One title per artist, or a single favourite would fill the list
            if (perArtist.add(artist)) tracks.add(t)
        }
        val offer = if (!complete) emptyList() else {
            val theirs = theirArtists.mapTo(HashSet()) { TasteCompat.keyOfArtist(it) }
            mine.artists.entries.filter { it.key !in theirs && it.value >= KNOWN_PLAYS }
                .sortedByDescending { it.value }.take(PICKS)
                .map { ArtistPlays(mine.artistNames[it.key] ?: it.key, it.value) }
        }
        return FriendTogether(common, top.size, favourite, discover.take(PICKS), tracks, offer)
    }
}
