package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.FriendLibrary
import com.sanobld.laststats.data.model.LibraryItem
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.YearFriendTotal
import com.sanobld.laststats.data.model.RecapKind
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.Track
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecapEngineTest {

    private val utc = TimeZone.UTC

    @BeforeTest
    fun reset() {
        LibraryMerge.configure(false, false)
    }

    private fun at(iso: String): Instant = Instant.parse(iso)

    private fun rec(iso: String, track: String, artist: String, album: String = "") =
        Scrobble(at(iso).epochSeconds, track, artist, album)

    private val now = at("2024-03-10T15:30:00Z")

    @Test
    fun dayWindowStartsAtMidnight() {
        val w = RecapEngine.window(RecapKind.Day, now.toEpochMilliseconds(), utc)
        assertEquals(at("2024-03-10T00:00:00Z").epochSeconds, w.startSec)
        assertEquals(at("2024-03-09T00:00:00Z").epochSeconds, w.prevStartSec)
        assertEquals(w.startSec, w.prevEndSec)
        assertEquals(now.epochSeconds + 60, w.endSec)
    }

    @Test
    fun weekWindowCoversSevenDays() {
        val w = RecapEngine.window(RecapKind.Week, now.toEpochMilliseconds(), utc)
        assertEquals(at("2024-03-04T00:00:00Z").epochSeconds, w.startSec)
        assertEquals(at("2024-02-26T00:00:00Z").epochSeconds, w.prevStartSec)
    }

    @Test
    fun monthWindowCoversThirtyDays() {
        val w = RecapEngine.window(RecapKind.Month, now.toEpochMilliseconds(), utc)
        assertEquals(at("2024-02-10T00:00:00Z").epochSeconds, w.startSec)
        assertEquals(at("2024-01-11T00:00:00Z").epochSeconds, w.prevStartSec)
    }

    @Test
    fun cacheLifeTimes() {
        assertNull(RecapEngine.cacheTtlMs(RecapKind.Day))
        assertEquals(20 * 60_000L, RecapEngine.cacheTtlMs(RecapKind.Week))
        assertEquals(120 * 60_000L, RecapEngine.cacheTtlMs(RecapKind.Month))
    }

    @Test
    fun bucketStarts() {
        val w = RecapEngine.window(RecapKind.Week, now.toEpochMilliseconds(), utc)
        val week = RecapEngine.bucketStartsSec(RecapKind.Week, w, utc)
        assertEquals(7, week.size)
        assertEquals(86400L, week[1] - week[0])
        val m = RecapEngine.window(RecapKind.Month, now.toEpochMilliseconds(), utc)
        val month = RecapEngine.bucketStartsSec(RecapKind.Month, m, utc)
        assertEquals(5, month.size)
        assertEquals(6 * 86400L, month[1] - month[0])
        assertTrue(RecapEngine.bucketStartsSec(RecapKind.Day, w, utc).isEmpty())
    }

    @Test
    fun weekLabelsFollowTheRealDays() {
        val tuesday = at("2024-03-12T10:00:00Z").toEpochMilliseconds()
        val w = RecapEngine.window(RecapKind.Week, tuesday, utc)
        val narrow = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
        val labels = RecapEngine.barLabels(RecapKind.Week, w, narrow, "W")
        assertEquals(listOf("We", "Th", "Fr", "Sa", "Su", "Mo", "Tu"), labels)
    }

    @Test
    fun monthAndDayLabels() {
        val w = RecapEngine.window(RecapKind.Month, now.toEpochMilliseconds(), utc)
        assertEquals(listOf("W1", "W2", "W3", "W4", "W5"), RecapEngine.barLabels(RecapKind.Month, w, emptyList(), "W"))
        val labels = RecapEngine.barLabels(RecapKind.Day, w, emptyList(), "")
        assertEquals(8, labels.size)
        assertEquals("0h", labels[0])
        assertEquals("21h", labels[7])
    }

    @Test
    fun barsAreRelativeToMax() {
        assertEquals(listOf(1.0, 0.5, 0.0), RecapEngine.barsOf(listOf(4, 2, 0)))
        assertEquals(listOf(0.0, 0.0), RecapEngine.barsOf(listOf(0, 0)))
        assertTrue(RecapEngine.barsOf(emptyList()).isEmpty())
    }

    @Test
    fun dayBucketsGroupThreeHours() {
        val hours = IntArray(24)
        hours[0] = 1
        hours[2] = 2
        hours[3] = 4
        hours[23] = 5
        val b = RecapEngine.dayBuckets(hours)
        assertEquals(8, b.size)
        assertEquals(3, b[0])
        assertEquals(4, b[1])
        assertEquals(5, b[7])
    }

    private fun track(name: String, artist: String, iso: String?, playing: Boolean = false) =
        Track(name = name, artist = artist, playedAt = iso?.let { at(it).epochSeconds } ?: 0L, nowPlaying = playing)

    @Test
    fun dayRecapRanksArtistsAndTracks() {
        val w = RecapEngine.window(RecapKind.Day, now.toEpochMilliseconds(), utc)
        val tracks = listOf(
            track("T3", "A", null, playing = true),
            track("T2", "B", "2024-03-10T13:00:00Z"),
            track("T1", "A", "2024-03-10T02:00:00Z"),
            track("T1", "A", "2024-03-10T01:00:00Z"),
            track("Ghost", "", "2024-03-10T05:00:00Z"),
        )
        val d = RecapEngine.dayRecap(tracks, 4, 9, w, utc, emptySet())
        assertEquals(4, d.count)
        assertEquals(9, d.prevCount)
        assertEquals(2, d.uniqueArtists)
        assertEquals(3, d.uniqueTracks)
        assertEquals("A", d.topArtists[0].name)
        assertEquals(3, d.topArtists[0].count)
        assertEquals("T1", d.topTracks[0].name)
        assertEquals(2, d.topTracks[0].count)
        assertTrue(d.topAlbums.isEmpty())
        assertEquals(1.0, d.bars[0])
        assertEquals(0.5, d.bars[4])
        assertEquals(w.startMs, d.periodStart)
        assertEquals(now.toEpochMilliseconds(), d.periodEnd)
    }

    @Test
    fun dayRecapOfNothingIsEmptyButValid() {
        val w = RecapEngine.window(RecapKind.Day, now.toEpochMilliseconds(), utc)
        val d = RecapEngine.dayRecap(emptyList(), 0, 0, w, utc, emptySet())
        assertEquals(0, d.count)
        assertTrue(d.topArtists.isEmpty())
        assertEquals(8, d.bars.size)
        assertTrue(d.bars.all { it == 0.0 })
    }

    private val yearA = listOf(
        rec("2024-01-01T10:00:00Z", "S1", "A", "AL1"),
        rec("2024-01-01T11:00:00Z", "S1", "A", "AL1"),
        rec("2024-01-02T23:00:00Z", "S2", "B", "AL2"),
        rec("2024-01-03T02:00:00Z", "S1", "A", "AL1"),
        rec("2024-02-10T12:00:00Z", "S3", "C"),
    )

    private val laterNow = at("2025-06-01T00:00:00Z").toEpochMilliseconds()

    @Test
    fun yearTotalsAndDistributions() {
        val y = RecapEngine.computeYear(yearA, 2024, 2023, emptySet(), null, laterNow, utc)
        assertEquals(5, y.total)
        assertEquals(4, y.activeDays)
        assertEquals(3, y.longestStreak)
        assertEquals("2024-01-01", y.busiestDay)
        assertEquals(2, y.busiestDayCount)
        assertEquals(4, y.monthly[0])
        assertEquals(1, y.monthly[1])
        assertEquals(12, y.monthly.size)
        assertEquals(1, y.hourly[10])
        assertEquals(1, y.hourly[23])
        assertEquals(2, y.weekday[0])
        assertEquals(1, y.weekday[5])
        assertEquals(3, y.uniqueArtists)
        assertEquals(3, y.uniqueTracks)
    }

    @Test
    fun yearRankings() {
        val y = RecapEngine.computeYear(yearA, 2024, 2023, emptySet(), null, laterNow, utc)
        assertEquals("A", y.artists[0].name)
        assertEquals(3, y.artists[0].count)
        assertEquals("S1", y.tracks[0].name)
        assertEquals("A", y.tracks[0].artist)
        assertEquals(2, y.albums.size)
        assertEquals("AL1", y.albums[0].name)
        assertEquals(listOf("A", "B", "C"), y.topArtistNames)
        assertEquals(3, y.tracksAll.size)
    }

    @Test
    fun yearGroupsSpellingsOfOneArtistLikeTheRankings() {
        // "GIMS" and "Gims" are one artist on the rankings page: the year recap counts them together too,
        // under the spelling used most, and a new spelling is not a discovery.
        LibraryMerge.configure(true, false)
        val recs = listOf(
            rec("2024-01-01T10:00:00Z", "T1", "Gims"),
            rec("2024-01-02T10:00:00Z", "T2", "GIMS"),
            rec("2024-01-03T10:00:00Z", "T3", "Gims"),
            rec("2024-01-04T10:00:00Z", "U1", "Other"),
            rec("2024-01-05T10:00:00Z", "U2", "Other"),
        )
        val prior = listOf(listOf(rec("2023-05-01T10:00:00Z", "T0", "gims")))
        val y = RecapEngine.computeYear(recs, 2024, 2023, emptySet(), prior, laterNow, utc)
        assertEquals("Gims", y.artists[0].name)
        assertEquals(3, y.artists[0].count)
        assertEquals(2, y.uniqueArtists)
        assertEquals(1, y.newArtists)
    }

    @Test
    fun yearKeepsSpellingsApartWhenMergeIsOff() {
        // With the "merge spellings" setting off, each spelling is its own artist, even with collabs split.
        LibraryMerge.configure(false, true)
        val recs = listOf(
            rec("2024-01-01T10:00:00Z", "T1", "Gims"),
            rec("2024-01-02T10:00:00Z", "T2", "GIMS"),
            rec("2024-01-03T10:00:00Z", "T3", "Gims"),
        )
        val y = RecapEngine.computeYear(recs, 2024, 2023, emptySet(), null, laterNow, utc)
        LibraryMerge.configure(false, false)
        assertEquals("Gims", y.artists[0].name)
        assertEquals(2, y.artists[0].count)
        assertEquals(2, y.uniqueArtists)
    }

    @Test
    fun yearCumulativeEndsAtTotal() {
        val y = RecapEngine.computeYear(yearA, 2024, 2023, emptySet(), null, laterNow, utc)
        assertEquals(4, y.cumulative["2024-01"])
        assertEquals(5, y.cumulative["2024-02"])
        assertEquals(5, y.cumulative["2024-12"])
        assertEquals(12, y.cumulative.size)
    }

    @Test
    fun yearSlideTracks() {
        val y = RecapEngine.computeYear(yearA, 2024, 2023, emptySet(), null, laterNow, utc)
        assertEquals("S1", y.monthTrack!!.name)
        assertEquals(3, y.monthTrack!!.count)
        assertEquals("S1", y.artistTrack!!.name)
        assertEquals("S1", y.busiestTrack!!.name)
        assertEquals("S2", y.peakTrack!!.name)
        assertEquals("S1", y.streakTrack!!.name)
        assertEquals("S1", y.dayRecord!!.name)
        assertEquals(2, y.dayRecord!!.count)
        assertEquals("01/01/2024", y.dayRecordDate)
        assertNotNull(y.randomTrack)
    }

    @Test
    fun newArtistsAreUnknownWithoutPriorYears() {
        val y = RecapEngine.computeYear(yearA, 2024, 2023, emptySet(), null, laterNow, utc)
        assertNull(y.newArtists)
        assertNull(y.discTrack)
    }

    @Test
    fun newArtistsCountedWithPriorYears() {
        val prior = listOf(listOf(rec("2023-05-05T10:00:00Z", "Old", "A")))
        val y = RecapEngine.computeYear(yearA, 2024, 2023, emptySet(), prior, laterNow, utc)
        assertEquals(2, y.newArtists)
        assertEquals("S2", y.discTrack!!.name)
    }

    @Test
    fun noNewArtistsInRegistrationYear() {
        val y = RecapEngine.computeYear(yearA, 2024, 2024, emptySet(), emptyList(), laterNow, utc)
        assertNull(y.newArtists)
    }

    @Test
    fun daysInRangeOfPastAndCurrentYear() {
        val past = RecapEngine.computeYear(yearA, 2024, 2023, emptySet(), null, laterNow, utc)
        assertEquals(366, past.daysInRange)
        val current = RecapEngine.computeYear(yearA, 2024, 2023, emptySet(), null, now.toEpochMilliseconds(), utc)
        assertEquals(70, current.daysInRange)
    }

    @Test
    fun emptyYearIsEmpty() {
        val y = RecapEngine.computeYear(emptyList(), 2024, 2023, emptySet(), null, laterNow, utc)
        assertEquals(0, y.total)
        assertTrue(y.artists.isEmpty())
        assertNull(y.busiestDay)
    }

    @Test
    fun scrobblesWithoutTrackAreCountedButNotRanked() {
        val recs = listOf(rec("2024-01-01T10:00:00Z", "", "A"), rec("2024-01-01T11:00:00Z", "S", "A"))
        val y = RecapEngine.computeYear(recs, 2024, 2023, emptySet(), null, laterNow, utc)
        assertEquals(2, y.total)
        assertEquals("S", y.dayRecord!!.name)
        assertEquals(1, y.dayRecord!!.count)
    }

    private fun lib(vararg names: String) =
        FriendLibrary(artists = names.map { LibraryItem(name = it, playCount = 1) })

    @Test
    fun twinHasMostSharedArtists() {
        val libs = mapOf("bob" to lib("a", "b"), "cat" to lib("a", "b", "c", "x"))
        val (twin, shared, count) = RecapEngine.findTwin(listOf("A", "B", "C", "D"), listOf("Bob", "Cat", "Dan"), libs)
        assertEquals("Cat", twin)
        assertEquals(listOf("A", "B", "C"), shared)
        assertEquals(3, count)
    }

    @Test
    fun twinIsNullWithoutOverlap() {
        val (twin, shared, count) = RecapEngine.findTwin(listOf("A"), listOf("Bob"), mapOf("bob" to lib("z")))
        assertNull(twin)
        assertTrue(shared.isEmpty())
        assertEquals(0, count)
    }

    @Test
    fun twinSharedListIsCappedAtSix() {
        val names = (1..9).map { "n$it" }
        val (_, shared, count) = RecapEngine.findTwin(names, listOf("Bob"), mapOf("bob" to lib(*names.toTypedArray())))
        assertEquals(6, shared.size)
        assertEquals(9, count)
    }

    @Test
    fun yearRangeOfPastAndCurrentYear() {
        val (from, to) = RecapEngine.yearRangeSec(2023, now.toEpochMilliseconds(), utc)
        assertEquals(at("2023-01-01T00:00:00Z").epochSeconds, from)
        assertEquals(at("2024-01-01T00:00:00Z").epochSeconds, to)
        val (f2, t2) = RecapEngine.yearRangeSec(2024, now.toEpochMilliseconds(), utc)
        assertEquals(at("2024-01-01T00:00:00Z").epochSeconds, f2)
        assertEquals(now.epochSeconds + 60, t2)
    }

    @Test
    fun twinMatchingIgnoresAccentsAndCase() {
        val (twin, shared, count) = RecapEngine.findTwin(listOf("Beyoncé"), listOf("Bob"), mapOf("bob" to lib("beyonce")))
        assertEquals("Bob", twin)
        assertEquals(listOf("Beyoncé"), shared)
        assertEquals(1, count)
    }

    @Test
    fun twinTieGoesToTheFriendWhoSharesMyTopArtists() {
        val libs = mapOf("bob" to lib("c"), "cat" to lib("a"))
        val (twin, _, count) = RecapEngine.findTwin(listOf("A", "B", "C"), listOf("Bob", "Cat"), libs)
        assertEquals("Cat", twin)
        assertEquals(1, count)
    }

    private fun theirTracks(vararg t: Triple<String, String, Long>) =
        t.map { LibraryItem(name = it.first, artist = it.second, playCount = it.third) }

    @Test
    fun linkTrackIsASongBothPlay() {
        val mine = listOf(RankedEntry("Solo", "A", 50), RankedEntry("Duo", "B", 9), RankedEntry("Other", "B", 3))
        val theirs = theirTracks(Triple("duo", "b", 100L), Triple("Other", "B", 1L))
        val pick = RecapEngine.pickLinkTrack(mine, theirs, listOf("B"))!!
        assertEquals("Duo", pick.entry.name)
        assertTrue(pick.both)
    }

    @Test
    fun linkTrackFallsBackToASharedArtist() {
        val mine = listOf(RankedEntry("Solo", "A", 50))
        val pick = RecapEngine.pickLinkTrack(mine, theirTracks(Triple("Zed", "A", 5L)), listOf("A"))!!
        assertEquals("Solo", pick.entry.name)
        assertTrue(!pick.both)
        val theirsOnly = RecapEngine.pickLinkTrack(emptyList(), theirTracks(Triple("Zed", "A", 5L)), listOf("A"))!!
        assertEquals("Zed", theirsOnly.entry.name)
    }

    @Test
    fun linkTrackIsNullWhenNothingIsShared() {
        assertNull(RecapEngine.pickLinkTrack(listOf(RankedEntry("Solo", "A", 5)), theirTracks(Triple("Zed", "Z", 5L)), emptyList()))
    }

    @Test
    fun friendTreeKeepsTheMostActiveAndFriendsWithoutLibrary() {
        val board = listOf(YearFriendTotal("low", 10), YearFriendTotal("top", 900), YearFriendTotal("mid", 400), YearFriendTotal("nolib", 300))
        val libs = mapOf(
            "top" to FriendLibrary(artists = listOf(LibraryItem(name = "A", playCount = 1)), tracks = theirTracks(Triple("Solo", "A", 9L))),
            "mid" to lib("z"),
        )
        val tree = RecapEngine.friendTree(board, listOf("A"), listOf(RankedEntry("Solo", "A", 4)), libs, limit = 3)
        assertEquals(listOf("top", "mid", "nolib"), tree.map { it.name })
        assertEquals("Solo", tree[0].track)
        assertTrue(tree[0].both)
        assertEquals("", tree[1].track)
        assertEquals("", tree[2].track)
    }
}
