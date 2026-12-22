package com.sanobld.laststats.ui.screens.charts

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetroChartDataTest {
    @Test
    fun ticksAreRoundAndCoverTheHighestBar() {
        assertEquals(listOf(0L, 1L), listeningCountTicks(0))
        assertEquals(listOf(0L, 20L, 40L, 60L), listeningCountTicks(60))
        for (max in listOf(1, 3, 7, 99, 101, 4321, 98765)) {
            val t = listeningCountTicks(max)
            assertTrue(t.last() >= max && t.size <= 5, "max $max: $t")
        }
    }

    @Test
    fun smallBarsStayVisible() {
        assertEquals(0f, listeningBarFraction(0, 100, 0.05f))
        assertEquals(0.05f, listeningBarFraction(1, 1000, 0.05f))
        assertEquals(1f, listeningBarFraction(100, 100, 0.05f))
    }

    @Test
    fun bucketsCoverEveryCountOnce() {
        for (max in listOf(0, 1, 2, 5, 17, 80, 999)) {
            val b = listeningCountBuckets(max)
            assertEquals((0..max).toList(), b.flatMap { it.toList() }, "max $max")
            assertTrue(b.size <= 5)
        }
    }

    @Test
    fun weeksStartOnMondayAndKeepTheRange() {
        // 2026-12-02 is a Wednesday, 2026-12-15 a Tuesday
        val weeks = listeningActivityWeeks(LocalDate(2026, 12, 2), LocalDate(2026, 12, 15)) { it.dayOfMonth }
        assertEquals(3, weeks.size)
        assertTrue(weeks.all { it.size == 7 })
        assertEquals(listOf(null, null), weeks.first().take(2))
        assertEquals((2..15).toList(), weeks.flatten().filterNotNull().map { it.count })
        assertEquals(emptyList(), listeningActivityWeeks(LocalDate(2026, 12, 15), LocalDate(2026, 12, 2)) { 0 })
    }
}
