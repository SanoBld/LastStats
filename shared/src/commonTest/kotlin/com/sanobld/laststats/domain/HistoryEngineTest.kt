package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryEngineTest {
    private val utc = TimeZone.UTC
    private val day = LocalDate(2025, 1, 15)
    private val start = 1_736_899_200L

    private fun s(off: Long, track: String, artist: String, album: String = "") = Scrobble(start + off, track, artist, album)

    @Test
    fun dayBoundsSpan24h() {
        val (a, b) = HistoryEngine.dayBounds(day, utc)
        assertEquals(start, a)
        assertEquals(86400L, b - a)
    }

    @Test
    fun localDayFiltersAndSortsNewestFirst() {
        val l = listOf(s(100, "a", "x"), s(-5, "old", "x"), s(900, "b", "y"), s(86400, "next", "x"))
        assertEquals(listOf("b", "a"), HistoryEngine.localDay(l, day, utc).map { it.name })
    }

    @Test
    fun uniqueCounts() {
        val l = listOf(DayTrack("a", "x", "al", 1), DayTrack("b", "x", "", 2), DayTrack("c", "y", "al", 3))
        assertEquals(2, HistoryEngine.uniqueArtists(l, emptySet()))
        assertEquals(1, HistoryEngine.uniqueAlbums(l))
    }

    @Test
    fun byHourUsesEndOfHour() {
        val l = listOf(DayTrack("a", "x", "", start + 3600 * 9 + 60), DayTrack("b", "x", "", start + 3600 * 14))
        val g = HistoryEngine.byHour(l, utc)
        assertEquals(listOf("15:00", "10:00"), g.map { it.first })
    }

    @Test
    fun timeAndSig() {
        assertEquals("09:05", HistoryEngine.timeString(start + 9 * 3600 + 5 * 60, utc))
        assertEquals("", HistoryEngine.timeString(0, utc))
        assertEquals("0||", HistoryEngine.daySig(emptyList()).replace("0|", "0|"))
    }

    @Test
    fun lastHourOfTheDayComesFirst() {
        val l = listOf(DayTrack("late", "x", "", start + 3600 * 23 + 60), DayTrack("early", "x", "", start + 60))
        assertEquals(listOf("00:00", "01:00"), HistoryEngine.byHour(l, utc).map { it.first })
    }
}
