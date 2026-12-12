package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Track
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LibraryMergeTest {
    @AfterTest
    fun reset() {
        LibraryMerge.configure(merge = false, split = false)
    }

    @Test
    fun cleanTrackRemovesVersionTags() {
        assertEquals("Song", LibraryMerge.cleanTrack("Song (Remastered 2011)"))
        assertEquals("Song", LibraryMerge.cleanTrack("Song - 2011 Remaster"))
        assertEquals("Song", LibraryMerge.cleanTrack("Song (feat. X)"))
        assertEquals("Song", LibraryMerge.cleanTrack("Song - Radio Edit (feat. X)"))
    }

    @Test
    fun cleanTrackKeepsDifferentRecordings() {
        assertEquals("Song (Remix)", LibraryMerge.cleanTrack("Song (Remix)"))
        assertEquals("Song - Live", LibraryMerge.cleanTrack("Song - Live"))
        assertEquals("(I Can't Get No) Satisfaction", LibraryMerge.cleanTrack("(I Can't Get No) Satisfaction"))
    }

    @Test
    fun cleanAlbumRemovesEditionTags() {
        assertEquals("Album", LibraryMerge.cleanAlbum("Album (Deluxe Edition)"))
        assertEquals("Album", LibraryMerge.cleanAlbum("Album - Remastered"))
    }

    @Test
    fun artistKeyIgnoresTheButNotForShortNames() {
        assertEquals(LibraryMerge.artistKey("The Beatles"), LibraryMerge.artistKey("Beatles"))
        assertNotEquals(LibraryMerge.artistKey("The Who"), LibraryMerge.artistKey("Who"))
        assertEquals(LibraryMerge.artistKey("Beyoncé"), LibraryMerge.artistKey("beyonce"))
    }

    @Test
    fun featAlwaysSplits() {
        assertEquals(listOf("Artist", "Other"), LibraryMerge.artistParts("Artist feat. Other", emptySet(), ambiguous = false))
    }

    @Test
    fun ambiguousSeparatorsNeedAKnownArtist() {
        val known = setOf(LibraryMerge.artistKey("Gims"))
        assertEquals(listOf("Gims", "Damso"), LibraryMerge.artistParts("Gims & Damso", known, ambiguous = true))
        assertEquals(listOf("Simon & Garfunkel"), LibraryMerge.artistParts("Simon & Garfunkel", known, ambiguous = true))
    }

    @Test
    fun trackKeyLinksVersionsOfTheSameSong() {
        val none = emptySet<String>()
        assertEquals(LibraryMerge.trackKey("Song (Remastered)", "A", none), LibraryMerge.trackKey("Song", "A", none))
        assertNotEquals(LibraryMerge.trackKey("Song", "A", none), LibraryMerge.trackKey("Song", "B", none))
        assertNotEquals(LibraryMerge.trackKey("Song (Remix)", "A", none), LibraryMerge.trackKey("Song", "A", none))
    }

    @Test
    fun processTracksAddsUpPlaysAndRanks() {
        LibraryMerge.configure(merge = true, split = false)
        val raw = listOf(
            Track(name = "Song", artist = "A", playCount = 10),
            Track(name = "Song (Remastered)", artist = "A", playCount = 5),
            Track(name = "Other", artist = "B", playCount = 7),
        )
        val out = LibraryMerge.processTracks(raw, emptySet())
        assertEquals(listOf("Song", "Other"), out.map { it.name })
        assertEquals(listOf(15L, 7L), out.map { it.playCount })
        assertEquals(listOf(1, 2), out.map { it.rank })
    }

    @Test
    fun processTracksDoesNothingWithTheOptionOff() {
        val raw = listOf(
            Track(name = "Song", artist = "A", playCount = 10),
            Track(name = "Song (Remastered)", artist = "A", playCount = 5),
        )
        assertEquals(2, LibraryMerge.processTracks(raw, emptySet()).size)
    }

    @Test
    fun processArtistsSplitsCollaborations() {
        LibraryMerge.configure(merge = false, split = true)
        val known = setOf(LibraryMerge.artistKey("Gims"))
        val raw = listOf(
            Artist(name = "Gims", playCount = 10),
            Artist(name = "Gims & Damso", playCount = 4),
        )
        val out = LibraryMerge.processArtists(raw, known)
        assertEquals(listOf("Gims", "Damso"), out.map { it.name })
        assertEquals(listOf(14L, 4L), out.map { it.playCount })
    }

    @Test
    fun dedupeArtistsKeepsTheMostListened() {
        val out = LibraryMerge.dedupeArtists(
            listOf(Artist(name = "GIMS", listeners = 5), Artist(name = "Gims", listeners = 9)),
        )
        assertEquals(1, out.size)
        assertEquals(9L, out.first().listeners)
    }

    @Test
    fun localTallyLinksVersions() {
        LibraryMerge.configure(merge = true, split = false)
        val tally = LocalTally(emptySet())
        tally.addScrobble(ItemType.Tracks, "Song (Remastered)", "A")
        tally.addScrobble(ItemType.Tracks, "Song (Remastered)", "A")
        tally.addScrobble(ItemType.Tracks, "Song", "A")
        tally.addScrobble(ItemType.Tracks, "Other", "B")
        val rows = tally.sorted()
        assertEquals(2, rows.size)
        assertEquals(3, rows.first().plays)
        assertEquals("Song (Remastered)", rows.first().name)
    }
}
