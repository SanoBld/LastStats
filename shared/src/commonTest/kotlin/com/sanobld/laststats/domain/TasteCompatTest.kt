package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.LibraryItem
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.Tag
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TasteCompatTest {
    private val tol = 1e-9

    @BeforeTest
    fun before() {
        LibraryMerge.configure(merge = false, split = false)
    }

    @AfterTest
    fun after() {
        LibraryMerge.configure(merge = false, split = false)
    }

    private fun artist(name: String, plays: Long = 0) = LibraryItem(name = name, playCount = plays)

    private fun track(name: String, artist: String, plays: Long = 0) = LibraryItem(name = name, artist = artist, playCount = plays)

    // ── Weights ──────────────────────────────────────────────────────────────

    @Test
    fun dampedWeightsUseSquareRoot() {
        val w = TasteCompat.dampedWeights(mapOf("a" to 4, "b" to 1))
        assertEquals(1.0, w.getValue("a"), tol)
        assertEquals(0.5, w.getValue("b"), tol)
    }

    @Test
    fun dampedWeightsAreEmptyWithoutData() {
        assertTrue(TasteCompat.dampedWeights(emptyMap()).isEmpty())
        assertTrue(TasteCompat.dampedWeights(mapOf("a" to 0)).isEmpty())
    }

    @Test
    fun rankWeightsFallInEqualSteps() {
        val w = TasteCompat.rankWeights(listOf("a", "b", "c", "d"))
        assertEquals(1.0, w.getValue("a"), tol)
        assertEquals(0.75, w.getValue("b"), tol)
        assertEquals(0.5, w.getValue("c"), tol)
        assertEquals(0.25, w.getValue("d"), tol)
        assertTrue(TasteCompat.rankWeights(emptyList()).isEmpty())
    }

    @Test
    fun weightsFromCountsFallBackToRank() {
        val rank = TasteCompat.weightsFromCounts(mapOf("a" to 0, "b" to 0), listOf("a", "b"))
        assertEquals(1.0, rank.getValue("a"), tol)
        assertEquals(0.5, rank.getValue("b"), tol)
        val damped = TasteCompat.weightsFromCounts(mapOf("a" to 4, "b" to 1), listOf("b", "a"))
        assertEquals(1.0, damped.getValue("a"), tol)
    }

    @Test
    fun itemWeightsSumDuplicatesAndUseRankWhenNoPlays() {
        val key = { i: LibraryItem -> i.name.lowercase() }
        val summed = TasteCompat.itemWeights(listOf(artist("A", 4), artist("a", 5), artist("B", 1)), key)
        assertEquals(1.0, summed.getValue("a"), tol)
        assertEquals(1.0 / 3.0, summed.getValue("b"), tol)

        val ranked = TasteCompat.itemWeights(listOf(artist("A"), artist("B")), key)
        assertEquals(1.0, ranked.getValue("a"), tol)
        assertEquals(0.5, ranked.getValue("b"), tol)
    }

    @Test
    fun topWeightsKeepTheHeaviest() {
        val w = mapOf("a" to 1.0, "b" to 0.5, "c" to 0.2)
        assertEquals(setOf("a", "b"), TasteCompat.topWeights(w, 2).keys)
        assertEquals(w, TasteCompat.topWeights(w, 5))
        assertEquals(listOf("a", "b"), TasteCompat.topKeys(w, 2))
    }

    @Test
    fun cosineBasics() {
        val a = mapOf("x" to 1.0, "y" to 1.0)
        assertEquals(1.0, TasteCompat.cosine(a, a), tol)
        assertEquals(0.0, TasteCompat.cosine(a, mapOf("z" to 1.0)), tol)
        assertEquals(0.0, TasteCompat.cosine(a, emptyMap()), tol)
        assertEquals(1.0 / sqrt(2.0), TasteCompat.cosine(a, mapOf("x" to 1.0)), tol)
    }

    @Test
    fun similarityIsNullWithoutDataAndCurved() {
        assertNull(TasteCompat.similarity(emptyMap(), mapOf("x" to 1.0), 10, 0.5))
        assertNull(TasteCompat.similarity(mapOf("x" to 1.0), emptyMap(), 10, 0.5))
        val s = TasteCompat.similarity(mapOf("x" to 1.0, "y" to 1.0), mapOf("x" to 1.0), 10, 0.5)
        assertNotNull(s)
        assertEquals((1.0 / sqrt(2.0)).pow(0.5), s, tol)
    }

    @Test
    fun genreWeightsSpreadArtistWeightOverFiveTags() {
        val tags = mapOf(
            "a" to listOf(Tag("Rock", 100), Tag("indie", 90)),
            "b" to listOf(Tag("rock", 100)),
        )
        val w = TasteCompat.buildGenreWeights(listOf("a", "b"), mapOf("a" to 1.0, "b" to 0.5), tags)
        assertEquals(1.0, w.getValue("rock"), tol)
        assertEquals(1.0 / 1.5, w.getValue("indie"), tol)

        val many = mapOf("a" to (1..6).map { Tag("t$it", 50) })
        val five = TasteCompat.buildGenreWeights(listOf("a"), emptyMap(), many)
        assertEquals(5, five.size)
        assertTrue(!five.containsKey("t6"))
        assertTrue(TasteCompat.buildGenreWeights(listOf("zzz"), emptyMap(), many).isEmpty())
    }

    // ── History counts ───────────────────────────────────────────────────────

    @Test
    fun countsFromHistoryCountsAndSkipsEmptyArtists() {
        val years = mapOf(
            2024 to listOf(
                Scrobble(1, "Song", "Foo", "Alb"),
                Scrobble(2, "Song", "Foo", "Alb"),
                Scrobble(3, "Other", "Bar", ""),
                Scrobble(4, "X", "", "Y"),
            ),
        )
        val c = TasteCompat.countsFromHistory(years, emptySet())
        assertEquals(2, c.artists.getValue("foo"))
        assertEquals(1, c.artists.getValue("bar"))
        assertEquals(2, c.tracks.getValue("foo::song"))
        assertEquals(1, c.tracks.getValue("bar::other"))
        assertEquals(2, c.albums.getValue("foo::alb"))
        assertEquals(1, c.albums.size)
        assertEquals(2, c.tracks.size)
        assertEquals("Foo", c.artistNames.getValue("foo"))
    }

    @Test
    fun countsFromHistorySplitsCollaborationsWhenOn() {
        LibraryMerge.configure(merge = false, split = true)
        val years = mapOf(2024 to listOf(Scrobble(1, "Song", "Foo feat. Bar", "Alb")))
        val c = TasteCompat.countsFromHistory(years, emptySet())
        assertEquals(1, c.artists.getValue("foo"))
        assertEquals(1, c.artists.getValue("bar"))
        assertEquals("Bar", c.artistNames.getValue("bar"))
        assertEquals(1, c.tracks.getValue("foo::song"))
    }

    // ── Analysis ─────────────────────────────────────────────────────────────

    private fun analyze(
        myArtists: Map<String, Int>,
        myTracks: Map<String, Int>,
        myAlbums: Map<String, Int>,
        theirArtists: List<LibraryItem>,
        theirTracks: List<LibraryItem>,
        theirAlbums: List<LibraryItem>,
        myGenres: Map<String, Double> = emptyMap(),
        theirGenres: Map<String, Double> = emptyMap(),
    ) = TasteCompat.analyze(
        myArtistW = TasteCompat.dampedWeights(myArtists),
        myTrackW = TasteCompat.dampedWeights(myTracks),
        myAlbumW = TasteCompat.dampedWeights(myAlbums),
        myArtistCounts = myArtists,
        myTrackCounts = myTracks,
        myAlbumCounts = myAlbums,
        theirArtists = theirArtists,
        theirTracks = theirTracks,
        theirAlbums = theirAlbums,
        myGenreW = myGenres,
        theirGenreW = theirGenres,
        dataLabel = "label",
    )

    @Test
    fun identicalTasteScoresOne() {
        val r = analyze(
            myArtists = mapOf("a" to 4, "b" to 1),
            myTracks = mapOf("a::t1" to 9, "b::t2" to 4),
            myAlbums = mapOf("a::al" to 4),
            theirArtists = listOf(artist("A", 4), artist("B", 1)),
            theirTracks = listOf(track("T1", "A", 9), track("T2", "B", 4)),
            theirAlbums = listOf(track("Al", "A", 4)),
        )
        assertEquals(1.0, r.score, tol)
        assertEquals("label", r.dataLabel)
        assertEquals(listOf("artists", "tracks", "albums"), r.breakdown.keys.toList())

        val top = assertNotNull(r.topMatch)
        assertEquals("track", top.type)
        assertEquals("T1", top.name)
        assertEquals("A", top.artist)
        assertEquals(9, top.myPlays)
        assertEquals(9, top.theirPlays)

        assertEquals(2, r.totalSharedTracks)
        assertEquals(listOf("T2"), r.sharedTracks.map { it.name })
        assertEquals(2, r.totalSharedArtists)
        assertEquals(listOf("A", "B"), r.sharedArtists.map { it.name })
        assertEquals(1, r.totalSharedAlbums)
        assertEquals("album", r.sharedAlbums.single().type)
        assertEquals("A", r.sharedAlbums.single().artist)
    }

    @Test
    fun nothingInCommonScoresZero() {
        val r = analyze(
            myArtists = mapOf("a" to 4),
            myTracks = emptyMap(),
            myAlbums = emptyMap(),
            theirArtists = listOf(artist("Z", 5)),
            theirTracks = emptyList(),
            theirAlbums = emptyList(),
        )
        assertEquals(0.0, r.score, tol)
        assertNull(r.topMatch)
        assertEquals(0, r.totalSharedArtists)
        assertEquals(0, r.totalSharedTracks)
        assertEquals(0, r.totalSharedAlbums)
        assertTrue(r.sharedArtists.isEmpty())
        assertEquals(listOf("artists"), r.breakdown.keys.toList())
    }

    @Test
    fun noDataAtAllScoresZero() {
        val r = analyze(emptyMap(), emptyMap(), emptyMap(), emptyList(), emptyList(), emptyList())
        assertEquals(0.0, r.score, tol)
        assertTrue(r.breakdown.isEmpty())
    }

    @Test
    fun topMatchFallsBackToAnArtist() {
        val r = analyze(
            myArtists = mapOf("a" to 4),
            myTracks = emptyMap(),
            myAlbums = emptyMap(),
            theirArtists = listOf(artist("A", 4)),
            theirTracks = listOf(track("T1", "A", 3)),
            theirAlbums = emptyList(),
        )
        val top = assertNotNull(r.topMatch)
        assertEquals("artist", top.type)
        assertEquals("A", top.name)
        assertEquals(1, r.totalSharedArtists)
        assertTrue(r.sharedArtists.isEmpty())
    }

    @Test
    fun missingCategoryDoesNotLowerTheScore() {
        val withAlbums = analyze(
            myArtists = mapOf("a" to 4), myTracks = emptyMap(), myAlbums = mapOf("a::al" to 4),
            theirArtists = listOf(artist("A", 4)), theirTracks = emptyList(), theirAlbums = listOf(track("Al", "A", 4)),
        )
        val without = analyze(
            myArtists = mapOf("a" to 4), myTracks = emptyMap(), myAlbums = emptyMap(),
            theirArtists = listOf(artist("A", 4)), theirTracks = emptyList(), theirAlbums = emptyList(),
        )
        assertEquals(1.0, withAlbums.score, tol)
        assertEquals(1.0, without.score, tol)
    }

    @Test
    fun sharedGenresAreSortedAndCapitalised() {
        val r = analyze(
            myArtists = mapOf("a" to 4), myTracks = emptyMap(), myAlbums = emptyMap(),
            theirArtists = listOf(artist("A", 4)), theirTracks = emptyList(), theirAlbums = emptyList(),
            myGenres = mapOf("rock" to 1.0, "pop" to 0.5, "jazz" to 0.2),
            theirGenres = mapOf("rock" to 0.6, "pop" to 0.9, "metal" to 1.0),
        )
        assertEquals(listOf("Rock", "Pop"), r.sharedGenres)
        assertTrue(r.breakdown.containsKey("genres"))
    }

    @Test
    fun sharedListsAreCapped() {
        val names = (1..30).map { "A$it" }
        val mine = names.associate { it.lowercase() to 4 }
        val r = analyze(
            myArtists = mine, myTracks = emptyMap(), myAlbums = emptyMap(),
            theirArtists = names.map { artist(it, 4) }, theirTracks = emptyList(), theirAlbums = emptyList(),
        )
        assertEquals(20, r.sharedArtists.size)
        assertEquals(30, r.totalSharedArtists)
    }

    @Test
    fun tiersFollowTheScore() {
        assertEquals("ui_musical_soulmates", TasteCompat.tierKey(1.0))
        assertEquals("ui_musical_soulmates", TasteCompat.tierKey(0.9))
        assertEquals("ui_great_compatibility", TasteCompat.tierKey(0.7))
        assertEquals("ui_some_common_ground", TasteCompat.tierKey(0.5))
        assertEquals("ui_fairly_different_taste", TasteCompat.tierKey(0.3))
        assertEquals("ui_worlds_apart_musically", TasteCompat.tierKey(0.1))
        assertEquals("ui_worlds_apart_musically", TasteCompat.tierKey(0.0))
    }
}
