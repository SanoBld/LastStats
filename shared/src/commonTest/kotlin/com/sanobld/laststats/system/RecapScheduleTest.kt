package com.sanobld.laststats.system

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecapScheduleTest {

    @Test
    fun milestone_firstRunOnlyRecords() {
        assertNull(RecapSchedule.milestoneCrossed(0, 5_000, 1_000))
    }

    @Test
    fun milestone_crossingGivesNewMultiple() {
        assertEquals(1_000, RecapSchedule.milestoneCrossed(999, 1_001, 1_000))
        assertEquals(3_000, RecapSchedule.milestoneCrossed(1_999, 3_050, 1_000))
    }

    @Test
    fun milestone_noCrossing() {
        assertNull(RecapSchedule.milestoneCrossed(1_500, 1_999, 1_000))
        assertNull(RecapSchedule.milestoneCrossed(2_000, 2_000, 1_000))
    }

    @Test
    fun milestone_zeroIntervalIsSafe() {
        assertEquals(11, RecapSchedule.milestoneCrossed(10, 11, 0))
    }

    @Test
    fun grand_picksHighestNotAnnounced() {
        assertEquals(1_000, RecapSchedule.grandToAnnounce(1_200, 0))
        assertEquals(100_000, RecapSchedule.grandToAnnounce(120_000, 0))
        assertEquals(5_000, RecapSchedule.grandToAnnounce(5_000, 1_000))
    }

    @Test
    fun grand_nothingToAnnounce() {
        assertNull(RecapSchedule.grandToAnnounce(999, 0))
        assertNull(RecapSchedule.grandToAnnounce(5_000, 5_000))
        assertNull(RecapSchedule.grandToAnnounce(7_000, 5_000))
    }

    @Test
    fun isoWeek_yearBoundaries() {
        assertEquals(2026 to 1, RecapSchedule.isoWeekYear(LocalDate(2026, 1, 1)))
        assertEquals(2026 to 1, RecapSchedule.isoWeekYear(LocalDate(2025, 12, 29)))
        assertEquals(2025 to 1, RecapSchedule.isoWeekYear(LocalDate(2024, 12, 30)))
        assertEquals(2020 to 53, RecapSchedule.isoWeekYear(LocalDate(2021, 1, 3)))
    }

    @Test
    fun isoWeek_middleOfYear() {
        assertEquals(25, RecapSchedule.isoWeek(LocalDate(2026, 6, 15)))
        assertEquals(202601, RecapSchedule.isoWeekId(LocalDate(2025, 12, 29)))
    }

    @Test
    fun topName_mostFrequent() {
        assertEquals("A", RecapSchedule.topName(listOf("A", "B", "A", " ")))
    }

    @Test
    fun topName_tieKeepsFirstAndEmptyGivesDash() {
        assertEquals("X", RecapSchedule.topName(listOf("X", "Y")))
        assertEquals("—", RecapSchedule.topName(emptyList()))
        assertEquals("—", RecapSchedule.topName(listOf("", "  ")))
    }

    @Test
    fun isNear_windowIsThirtyMinutes() {
        assertTrue(RecapSchedule.isNear(480, 500))
        assertTrue(RecapSchedule.isNear(480, 510))
        assertFalse(RecapSchedule.isNear(480, 511))
    }

    @Test
    fun yearRecap_onlyOnJanuaryFirstAndOnce() {
        assertTrue(RecapSchedule.yearRecapDue(LocalDate(2027, 1, 1), 2026))
        assertFalse(RecapSchedule.yearRecapDue(LocalDate(2027, 1, 1), 2027))
        assertFalse(RecapSchedule.yearRecapDue(LocalDate(2027, 1, 2), 2026))
        assertFalse(RecapSchedule.yearRecapDue(LocalDate(2027, 6, 1), 2026))
    }

    @Test
    fun dates_helpers() {
        assertEquals(LocalDate(2026, 11, 30), RecapSchedule.mondayOf(LocalDate(2026, 12, 2)))
        assertEquals(LocalDate(2026, 11, 30), RecapSchedule.mondayOf(LocalDate(2026, 11, 30)))
        assertEquals(20260305, RecapSchedule.dateId(LocalDate(2026, 3, 5)))
        assertEquals(825, RecapSchedule.timeMinutes(LocalDateTime(2026, 1, 1, 13, 45)))
        assertEquals("Jan", RecapSchedule.monthAbbr(0))
        assertEquals("Dec", RecapSchedule.monthAbbr(12))
    }
}
