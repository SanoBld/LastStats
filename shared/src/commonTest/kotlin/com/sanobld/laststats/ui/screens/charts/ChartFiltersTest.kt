package com.sanobld.laststats.ui.screens.charts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChartFiltersTest {
    private val all = listOf(0, 1, 2, 3, 4, 6, 13, 15)

    @Test
    fun parseAndFormatRoundTrip() {
        assertEquals(setOf(3, 12), ChartFilters.parse("12, 3,x,"))
        assertEquals("3,12", ChartFilters.format(setOf(12, 3)))
        assertEquals(emptySet(), ChartFilters.parse(""))
    }

    @Test
    fun allPutsPinnedFirstAndDropsHidden() {
        val out = ChartFilters.apply(all, { it }, ChartTab.All, hidden = setOf(1), pinned = setOf(13, 2))
        assertEquals(listOf(2, 13, 0, 3, 4, 6, 15), out)
    }

    @Test
    fun tabsShowTheirOwnCharts() {
        assertEquals(listOf(2, 3), ChartFilters.apply(all, { it }, ChartTab.Tops, emptySet(), emptySet()))
        assertEquals(listOf(4, 13), ChartFilters.apply(all, { it }, ChartTab.Genres, emptySet(), emptySet()))
        assertEquals(listOf(13), ChartFilters.apply(all, { it }, ChartTab.Pinned, setOf(2), setOf(2, 13)))
    }

    @Test
    fun everyChartHasATab() {
        for (c in ChartFilters.charts) assertTrue(ChartTab.of(c.index) != ChartTab.All, "chart ${c.index}")
        assertEquals(18, ChartFilters.charts.map { it.index }.distinct().size)
    }

    @Test
    fun lightModeLoadsOnlyInTheirTab() {
        assertTrue(ChartFilters.loads(15, ChartTab.All, emptySet(), emptySet(), light = false))
        assertFalse(ChartFilters.loads(15, ChartTab.All, emptySet(), emptySet(), light = true))
        assertTrue(ChartFilters.loads(15, ChartTab.Roots, emptySet(), emptySet(), light = true))
        assertTrue(ChartFilters.loads(15, ChartTab.Pinned, emptySet(), setOf(15), light = true))
        assertFalse(ChartFilters.loads(15, ChartTab.Roots, setOf(15), emptySet(), light = false))
    }
}
