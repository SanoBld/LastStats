package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PeriodStatsTest {
    private val utc = TimeZone.UTC

    // A Wednesday
    private val day = LocalDate(2025, 1, 15)

    private fun at(d: LocalDate, min: Int) = d.atStartOfDayIn(utc).epochSeconds + min * 60L
    private fun s(d: LocalDate, min: Int, track: String, artist: String) = Scrobble(at(d, min), track, artist, "")

    private fun stats(scope: StatScope, all: List<Scrobble>, now: Long = at(LocalDate(2026, 1, 1), 0), current: List<Scrobble>? = null) =
        PeriodStatsEngine.compute(scope, day, all.sortedBy { it.ts }, now, tz = utc, current = current)

    @Test
    fun ranges() {
        assertEquals(LocalDate(2025, 1, 13) to LocalDate(2025, 1, 19), PeriodStatsEngine.range(StatScope.Week, day))
        assertEquals(LocalDate(2024, 2, 1) to LocalDate(2024, 2, 29), PeriodStatsEngine.range(StatScope.Month, LocalDate(2024, 2, 10)))
        assertEquals(LocalDate(2025, 1, 1) to LocalDate(2025, 12, 31), PeriodStatsEngine.range(StatScope.Year, day))
    }

    @Test
    fun shiftStopsToday() {
        assertEquals(day, PeriodStatsEngine.shift(StatScope.Month, LocalDate(2024, 12, 31), 1, day))
        assertEquals(LocalDate(2024, 2, 29), PeriodStatsEngine.shift(StatScope.Month, LocalDate(2024, 3, 31), -1, day))
    }

    @Test
    fun finishedDayAgainstTheWholeDayBefore() {
        val eve = LocalDate(2025, 1, 14)
        val p = stats(StatScope.Day, listOf(s(eve, 10, "a", "x"), s(eve, 1300, "b", "x"), s(day, 60, "a", "x"), s(day, 65, "a", "x"), s(day, 600, "c", "y")))
        assertEquals(3, p.plays)
        assertEquals(2, p.before)
        assertEquals(listOf("y"), p.newArtists?.map { it.name })
        assertEquals(1, p.newTracks)
        assertEquals(TallyRow("a", "x", 2), p.loop)
        assertEquals(2, p.session?.plays)
        assertEquals(8, p.session?.minutes)
        assertEquals(1, p.peakHour)
    }

    @Test
    fun runningDayIsComparedAtTheSameHour() {
        val eve = LocalDate(2025, 1, 14)
        val p = stats(StatScope.Day, listOf(s(eve, 10, "a", "x"), s(eve, 1300, "b", "x"), s(day, 60, "a", "x")), now = at(day, 720))
        assertEquals(1, p.before)
        assertNull(p.usual)
    }

    @Test
    fun usualNeedsSomeWeeksOfHistory() {
        val weeks = (1..8).flatMap { w -> List(4) { s(LocalDate.fromEpochDays(day.toEpochDays() - 7 * w), 600 + it, "t$it", "x") } }
        assertEquals(4, stats(StatScope.Day, weeks + s(day, 1, "a", "x")).usual)
        assertNull(stats(StatScope.Day, weeks.filter { it.ts > at(LocalDate(2025, 1, 1), 0) } + s(day, 1, "a", "x")).usual)
    }

    @Test
    fun nothingIsNewWithoutAPast() {
        val p = stats(StatScope.Day, listOf(s(day, 1, "a", "x")))
        assertNull(p.newArtists)
        assertNull(p.newTracks)
        assertNull(p.session)
    }

    @Test
    fun weekCountsEveryDay() {
        val p = stats(StatScope.Week, listOf(s(LocalDate(2025, 1, 13), 5, "a", "x"), s(day, 5, "a", "x"), s(day, 6, "b", "y")), now = at(LocalDate(2025, 1, 17), 60))
        assertEquals(listOf(1, 0, 2, 0, 0, 0, 0), p.days.map { it.second })
        assertEquals(5, p.elapsedDays)
        assertEquals(2, p.activeDays)
        assertEquals(day to 2, p.bestDay)
    }

    @Test
    fun sameDayOfOtherYears() {
        val p = stats(StatScope.Day, listOf(s(LocalDate(2022, 1, 15), 5, "a", "x"), s(LocalDate(2024, 1, 15), 5, "b", "y"), s(LocalDate(2024, 1, 16), 5, "c", "y")), current = listOf(s(day, 5, "z", "z")))
        assertEquals(listOf(2024 to "b", 2022 to "a"), p.sameDays.map { it.date.year to it.topTrack?.name })
        assertEquals(1, p.plays)
    }

    @Test
    fun leapDayHasNoTwinInOtherYears() {
        val leap = LocalDate(2024, 2, 29)
        val p = PeriodStatsEngine.compute(StatScope.Day, leap, listOf(s(LocalDate(2020, 2, 29), 5, "a", "x"), s(leap, 5, "b", "x")), at(day, 0), tz = utc)
        assertEquals(listOf(2020), p.sameDays.map { it.date.year })
    }

    @Test
    fun emptyPeriod() {
        val p = stats(StatScope.Month, emptyList())
        assertEquals(0, p.plays)
        assertNull(p.bestDay)
        assertNull(p.peakHour)
    }
}
