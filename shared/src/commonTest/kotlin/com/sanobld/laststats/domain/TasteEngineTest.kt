package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.Tag
import com.sanobld.laststats.data.model.TasteRec
import com.sanobld.laststats.data.model.Track
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TasteEngineTest {
    private val tol = 1e-9

    private fun profile(vararg artists: Pair<String, String>): TasteProfile {
        val p = TasteProfile()
        for ((key, name) in artists) {
            p.display[key] = name
            p.knownArtists.add(key)
        }
        return p
    }

    private fun sim(name: String, match: Double) = Artist(name = name, match = match)

    @Test
    fun sharesUsePlayShare() {
        val s = TasteScoring.shares(listOf(Artist("A", playCount = 60), Artist("B", playCount = 40)))
        assertEquals(0.6, s.getValue("a"), tol)
        assertEquals(0.4, s.getValue("b"), tol)
    }

    @Test
    fun sharesFallBackToRankWhenNoPlays() {
        val s = TasteScoring.shares(listOf(Artist("A"), Artist("B")))
        assertEquals(0.5, s.getValue("a"), tol)
        assertEquals(1.0 / 3.0, s.getValue("b"), tol)
    }

    @Test
    fun profileBlendsThreePeriodsAndLoves() {
        val p = TasteScoring.buildProfile(
            artistsAll = listOf(Artist("Foo", playCount = 100)),
            artists3m = listOf(Artist("Foo", playCount = 50), Artist("Bar", playCount = 50)),
            artists1m = listOf(Artist("Bar", playCount = 10)),
            tracksAll = listOf(Track("Song", artist = "Foo", playCount = 9)),
            tracks3m = listOf(Track("Recent", artist = "Bar", playCount = 2)),
            albumsAll = listOf(Album("Rec", artist = "Foo")),
            loved = listOf(Track("Loved", artist = "Baz")),
        )
        assertEquals(0.6, p.weights.getValue("foo"), tol)
        assertEquals(0.4, p.weights.getValue("bar"), tol)
        assertEquals(0.01, p.weights.getValue("baz"), tol)
        assertEquals(1.0, p.recent.getValue("bar"), tol)
        assertTrue(p.knownArtists.containsAll(listOf("foo", "bar", "baz")))
        assertTrue(p.knownTracks.contains("foo|song"))
        assertTrue(p.knownTracks.contains("baz|loved"))
        assertTrue(p.recentTracks.contains("bar|recent"))
        assertTrue(p.knownAlbums.contains("foo|rec"))
        assertEquals("Foo", p.display["foo"])
    }

    @Test
    fun recentFallsBackToThreeMonths() {
        val p = TasteScoring.buildProfile(
            artistsAll = emptyList(),
            artists3m = listOf(Artist("Foo", playCount = 5)),
            artists1m = emptyList(),
            tracksAll = emptyList(), tracks3m = emptyList(), albumsAll = emptyList(), loved = emptyList(),
        )
        assertEquals(1.0, p.recent.getValue("foo"), tol)
    }

    @Test
    fun seedsAreSortedByWeight() {
        val p = TasteProfile()
        p.weights["low"] = 0.1
        p.weights["high"] = 0.9
        p.weights["mid"] = 0.5
        assertEquals(listOf("high", "mid"), p.seeds(2).map { it.first })
    }

    @Test
    fun recommendScoresAndExcludesKnown() {
        val p = profile("a" to "A", "b" to "B", "known" to "Known")
        val out = TasteScoring.recommend(
            p,
            seeds = listOf("a" to 0.5, "b" to 0.3),
            sims = listOf(
                listOf(sim("X", 0.8), sim("Known", 0.9), sim("B", 0.5)),
                listOf(sim("X", 0.6), sim("Y", 0.9)),
            ),
            limit = 10,
        )
        assertEquals(listOf("X", "Y"), out.map { it.name })
        assertEquals(listOf("A", "B"), out[0].reasons)
        assertEquals(listOf("B"), out[1].reasons)
        assertTrue(out.all { it.type == "artists" })
    }

    @Test
    fun recommendBoostsCandidatesPointedToByManySeeds() {
        val p = profile("a" to "A", "b" to "B")
        val out = TasteScoring.recommend(
            p,
            seeds = listOf("a" to 0.4, "b" to 0.4),
            sims = listOf(
                listOf(sim("Solo", 1.0), sim("Shared", 0.4)),
                listOf(sim("Shared", 0.4)),
            ),
            limit = 10,
        )
        assertEquals(listOf("Shared", "Solo"), out.map { it.name })
    }

    @Test
    fun recommendRespectsLimitAndEmptySeeds() {
        val p = profile("a" to "A")
        val sims = listOf((1..5).map { sim("C$it", 1.0 / it) })
        assertEquals(2, TasteScoring.recommend(p, listOf("a" to 1.0), sims, 2).size)
        assertTrue(TasteScoring.recommend(p, emptyList(), emptyList(), 5).isEmpty())
    }

    @Test
    fun topTagsSkipNoiseAndRank() {
        val p = profile("a" to "A")
        val tags = TasteScoring.topTags(
            p,
            seeds = listOf("a" to 1.0, "b" to 0.5),
            tagLists = listOf(
                listOf(Tag("rock", 100), Tag("seen live", 90), Tag("1990s", 80), Tag("rare", 10), Tag("a", 70)),
                listOf(Tag("Rock", 50), Tag("indie", 40)),
            ),
        )
        assertEquals(listOf("rock", "indie"), tags)
    }

    @Test
    fun mixTagTracksAlternatesAndSkipsKnownAndDuplicates() {
        val p = profile("a2" to "A2")
        val rock = listOf(Track("r1", artist = "A1"), Track("r2", artist = "A2"))
        val pop = listOf(Track("p1", artist = "A3"), Track("r1", artist = "A1"))
        val out = TasteScoring.mixTagTracks(p, listOf("rock", "pop"), listOf(rock, pop), 24)
        assertEquals(listOf("r1", "p1"), out.map { it.name })
        assertEquals(listOf("rock", "pop"), out.map { it.tag })
        assertTrue(out.all { it.type == "tracks" })
    }

    @Test
    fun mixTagTracksStopsAtLimit() {
        val p = TasteProfile()
        val l1 = (1..5).map { Track("a$it", artist = "X$it") }
        val l2 = (1..5).map { Track("b$it", artist = "Y$it") }
        assertEquals(3, TasteScoring.mixTagTracks(p, listOf("t1", "t2"), listOf(l1, l2), 3).size)
    }

    @Test
    fun deeperCutsSkipKnownTracksAndFavorEarlyRanks() {
        val p = profile("a" to "A")
        p.knownTracks.add("a|t0")
        val list = listOf(Track("T0", artist = "A"), Track("T1", artist = "A"), Track("T2", artist = "A"))
        val out = TasteScoring.deeperCuts(p, listOf("a" to 0.8), listOf(list), 10)
        assertEquals(listOf("T1", "T2"), out.map { it.name })
        assertEquals("A", out[0].artist)
    }

    @Test
    fun deeperCutsTakeAtMostFivePerArtist() {
        val p = profile("a" to "A")
        val list = (0 until 20).map { Track("T$it", artist = "A") }
        assertEquals(5, TasteScoring.deeperCuts(p, listOf("a" to 1.0), listOf(list), 24).size)
    }

    @Test
    fun forgottenKeepsOldFavoritesOnly() {
        val p = TasteProfile()
        p.topTracks = listOf(
            Track("T1", artist = "X", playCount = 10),
            Track("T2", artist = "X", playCount = 2),
            Track("T3", artist = "X", playCount = 8),
            Track("T4", artist = "Y", playCount = 5),
        )
        p.recentTracks.add("x|t3")
        val out = TasteScoring.forgotten(p, 24)
        assertEquals(listOf("T1", "T4"), out.map { it.name })
        assertEquals(10, out[0].playCount)
        assertEquals(1, TasteScoring.forgotten(p, 1).size)
    }

    private fun ts(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        LocalDate(year, month, day).atStartOfDayIn(TimeZone.UTC).epochSeconds + hour * 3600L

    @Test
    fun onThisDayUsesPastYearsOnly() {
        val history = mapOf(
            2024 to listOf(
                Scrobble(ts(2024, 3, 5), "Old", "A", "x"),
                Scrobble(ts(2024, 3, 5, 15), "Old", "A", "x"),
                Scrobble(ts(2024, 3, 6), "Other day", "A", "x"),
            ),
            2025 to listOf(Scrobble(ts(2025, 3, 5), "Last year", "B", "y")),
            2026 to listOf(Scrobble(ts(2026, 3, 5), "Today", "C", "z")),
        )
        val out = TasteScoring.onThisDay(history, LocalDate(2026, 3, 5), TimeZone.UTC, 24, Random(1))
        assertEquals(listOf("Last year", "Old"), out.map { it.name }.sorted())
        val byName: Map<String, TasteRec> = out.associateBy { it.name }
        assertEquals(listOf("2"), byName.getValue("Old").reasons)
        assertEquals(listOf("1"), byName.getValue("Last year").reasons)
    }

    @Test
    fun onThisDayRespectsLimitAndEmptyHistory() {
        val history = mapOf(
            2024 to (1..10).map { Scrobble(ts(2024, 3, 5), "T$it", "A", "x") },
        )
        assertEquals(4, TasteScoring.onThisDay(history, LocalDate(2026, 3, 5), TimeZone.UTC, 4, Random(2)).size)
        assertTrue(TasteScoring.onThisDay(emptyMap(), LocalDate(2026, 3, 5), TimeZone.UTC, 4, Random(2)).isEmpty())
    }

    @Test
    fun mixAlbumsSkipsKnownAndNullAlbums() {
        val p = TasteProfile()
        p.knownAlbums.add("art2|b2")
        val recs = listOf(TasteRec(name = "Art1", reasons = listOf("S")), TasteRec(name = "Art2"))
        val lists = listOf(
            listOf(Album("A1"), Album("(null)")),
            listOf(Album("B1"), Album("B2")),
        )
        val out = TasteScoring.mixAlbums(p, recs, lists, 24)
        assertEquals(listOf("A1", "B1"), out.map { it.name })
        assertEquals(listOf("Art1", "Art2"), out.map { it.artist })
        assertEquals(listOf("S"), out[0].reasons)
        assertTrue(out.all { it.type == "albums" })
    }

    @Test
    fun mixAlbumsStopsAfterFourRounds() {
        val p = TasteProfile()
        val recs = listOf(TasteRec(name = "Art1"))
        val lists = listOf((1..6).map { Album("A$it") })
        assertEquals(4, TasteScoring.mixAlbums(p, recs, lists, 24).size)
    }
}
