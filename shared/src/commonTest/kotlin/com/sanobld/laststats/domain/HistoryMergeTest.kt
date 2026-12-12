package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HistoryMergeTest {

    @BeforeTest
    fun reset() {
        LibraryMerge.configure(false, false)
    }

    private fun s(ts: Long, track: String = "Song", artist: String = "Band") = Scrobble(ts, track, artist, "")

    @Test
    fun samePlayInsideToleranceIsNotAdded() {
        val out = HistoryMerge.fill(listOf(s(1000)), listOf(s(1030)))
        assertTrue(out.isEmpty())
    }

    @Test
    fun toleranceIsInclusive() {
        assertTrue(HistoryMerge.fill(listOf(s(1000)), listOf(s(1060))).isEmpty())
        assertEquals(1, HistoryMerge.fill(listOf(s(1000)), listOf(s(1061))).size)
    }

    @Test
    fun differentTrackIsAdded() {
        val out = HistoryMerge.fill(listOf(s(1000)), listOf(s(1010, track = "Other")))
        assertEquals(1, out.size)
    }

    @Test
    fun differentArtistIsAdded() {
        val out = HistoryMerge.fill(listOf(s(1000)), listOf(s(1010, artist = "Someone Else")))
        assertEquals(1, out.size)
    }

    @Test
    fun oneMainRecordAbsorbsOnlyOne() {
        val out = HistoryMerge.fill(listOf(s(1000)), listOf(s(1005), s(1010)))
        assertEquals(1, out.size)
    }

    @Test
    fun twoMainRecordsAbsorbTwo() {
        val out = HistoryMerge.fill(listOf(s(1000), s(1020)), listOf(s(1005), s(1015)))
        assertTrue(out.isEmpty())
    }

    @Test
    fun missingPlaysAreFilled() {
        val out = HistoryMerge.fill(listOf(s(1000)), listOf(s(5000), s(1001)))
        assertEquals(listOf(5000L), out.map { it.ts })
    }

    @Test
    fun resultIsSortedByTime() {
        val out = HistoryMerge.fill(emptyList(), listOf(s(30), s(10), s(20)))
        assertEquals(listOf(10L, 20L, 30L), out.map { it.ts })
    }

    @Test
    fun emptyBaseKeepsEverything() {
        assertEquals(2, HistoryMerge.fill(emptyList(), listOf(s(1), s(2))).size)
    }

    @Test
    fun emptyExtraAddsNothing() {
        assertTrue(HistoryMerge.fill(listOf(s(1)), emptyList()).isEmpty())
    }

    @Test
    fun titleSpellingIsIgnored() {
        val out = HistoryMerge.fill(listOf(s(1000, track = "Song (Remastered 2011)")), listOf(s(1002, track = "song")))
        assertTrue(out.isEmpty())
    }

    @Test
    fun combineKeepsMainAndSorts() {
        val all = HistoryMerge.combine(listOf(s(100), s(300)), listOf(s(101), s(200, track = "New")))
        assertEquals(listOf(100L, 200L, 300L), all.map { it.ts })
    }

    @Test
    fun nearestRecordIsChosen() {
        val base = listOf(s(1000), s(1050))
        val out = HistoryMerge.fill(base, listOf(s(1048), s(1049)))
        assertEquals(0, out.size)
        val out2 = HistoryMerge.fill(base, listOf(s(1048), s(1049), s(1051)))
        assertEquals(1, out2.size)
    }
}
