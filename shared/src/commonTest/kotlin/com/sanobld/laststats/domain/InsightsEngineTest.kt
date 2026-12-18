package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InsightsEngineTest {
    private val utc = TimeZone.UTC

    // 2023-01-02 00:00 UTC (a Monday) and 2024-01-01 00:00 UTC (a Monday)
    private val y2023 = 1672617600L
    private val y2024 = 1704067200L
    private val day = 86_400L

    private fun s(ts: Long, artist: String) = Scrobble(ts, "t$ts", artist, "")

    private fun plays(start: Long, artist: String, n: Int) = List(n) { s(start + it * 60L, artist) }

    @Test
    fun indexGroupsSpellingsAndCountsYears() {
        val idx = InsightsEngine.buildIndex(
            mapOf(
                2023 to plays(y2023, "Daft Punk", 3) + plays(y2023 + day, "daft punk", 2),
                2024 to plays(y2024, "DAFT PUNK", 4),
            ),
        )
        val a = idx.artists.getValue("daft punk")
        assertEquals(9, a.plays)
        assertEquals("Daft Punk", a.name)
        assertEquals(5, a.byYear[2023])
        assertEquals(4, a.byYear[2024])
        assertEquals(2023, a.firstYear)
        assertEquals(9, idx.total)
    }

    @Test
    fun brokenNamesAreLeftOut() {
        val idx = InsightsEngine.buildIndex(mapOf(2024 to listOf(s(y2024, ""), s(y2024 + 1, "[unknown]"), s(y2024 + 2, "Muse"))))
        assertEquals(setOf("muse"), idx.artists.keys)
        assertEquals(1, idx.total)
    }

    @Test
    fun gridPutsPlaysOnWeekdayAndHour() {
        // Monday 00:xx and Tuesday 13:xx
        val grid = InsightsEngine.hourWeekGrid(listOf(s(y2024, "A"), s(y2024 + day + 13 * 3600L, "A")), utc)
        assertEquals(1, grid[0 * 24 + 0])
        assertEquals(1, grid[1 * 24 + 13])
        assertEquals(2, grid.sum())
    }

    @Test
    fun discoveryCountsAnArtistOnceInItsFirstMonth() {
        val idx = InsightsEngine.buildIndex(
            mapOf(
                2023 to plays(y2023, "Old", 5),
                // "New" first heard in March 2024, "Old" again in 2024 is not new
                2024 to plays(y2024 + 70 * day, "New", 3) + plays(y2024, "Old", 2),
            ),
        )
        val year = InsightsEngine.discovery(idx, 2024, utc)
        assertEquals(1, year.total)
        assertEquals(1, year.buckets.first { it.first == 3 }.second)
        assertFalse(year.firstYear)
        // All time leaves the first year out: every artist is new there
        val all = InsightsEngine.discovery(idx, null, utc)
        assertEquals(listOf(2024 to 1), all.buckets)
        assertTrue(InsightsEngine.discovery(idx, 2023, utc).firstYear)
    }

    @Test
    fun loyaltyMeasuresTheTopArtist() {
        val idx = InsightsEngine.buildIndex(mapOf(2024 to plays(y2024, "A", 3) + plays(y2024 + day, "B", 1)))
        val l = InsightsEngine.loyalty(idx, 2024)
        assertEquals(4, l.plays)
        assertEquals(2, l.artists)
        assertEquals("A", l.topArtist)
        assertEquals(0.75, l.topArtistShare, 1e-9)
        assertEquals(1.0, l.top10Share, 1e-9)
    }

    @Test
    fun forgottenNeedsManyPlaysAndALongSilence() {
        val now = y2024 + 400 * day
        val idx = InsightsEngine.buildIndex(
            mapOf(
                2024 to plays(y2024, "Gone", 20) + plays(y2024, "Few", 3) + plays(now - 10 * day, "Still", 20),
            ),
        )
        val list = InsightsEngine.forgotten(idx, now)
        assertEquals(listOf("Gone"), list.map { it.name })
        assertEquals(2024, list.first().peakYear)
        assertEquals(20, list.first().plays)
    }

    @Test
    fun sameYearsAreFullySimilarAndDifferentOnesAreNot() {
        val idx = InsightsEngine.buildIndex(
            mapOf(
                2023 to plays(y2023, "A", 10) + plays(y2023 + day, "B", 10),
                2024 to plays(y2024, "A", 10) + plays(y2024 + day, "B", 10),
                2022 to plays(y2023 - 400 * day, "C", 10),
            ),
        )
        assertEquals(100, InsightsEngine.selfCompare(idx, 2023, 2024).similarity)
        assertEquals(0, InsightsEngine.selfCompare(idx, 2022, 2024).similarity)
    }

    @Test
    fun risersAndFallersFollowTheShareNotTheVolume() {
        // 2024 has twice the plays: A doubles (same share, no move), B rises, C falls
        val idx = InsightsEngine.buildIndex(
            mapOf(
                2023 to plays(y2023, "A", 10) + plays(y2023 + day, "C", 10),
                2024 to plays(y2024, "A", 20) + plays(y2024 + day, "B", 18) + plays(y2024 + 2 * day, "C", 2),
            ),
        )
        val c = InsightsEngine.selfCompare(idx, 2023, 2024)
        assertEquals(listOf("B"), c.risers.map { it.name })
        assertEquals(listOf("C"), c.fallers.map { it.name })
        assertEquals(1, c.newB)
        assertEquals(40, c.playsB)
    }

    @Test
    fun genresAreSplitBetweenTheMainTagsEachYear() {
        val evo = InsightsEngine.genreEvolution(
            mapOf(
                2023 to listOf(10L to listOf("rock"), 10L to listOf("Jazz")),
                2024 to listOf(30L to listOf("Rock")),
            ),
            limit = 2,
        )
        assertEquals(listOf(2023, 2024), evo.years)
        assertEquals(setOf("Rock", "Jazz"), evo.tags.toSet())
        val rock = evo.tags.indexOf("Rock")
        assertEquals(0.5, evo.shares[0][rock], 1e-9)
        assertEquals(1.0, evo.shares[1][rock], 1e-9)
        for (row in evo.shares) assertEquals(1.0, row.sum(), 1e-9)
    }
}
