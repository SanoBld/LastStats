package com.sanobld.laststats.data.repository

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScrobblesRepositoryTest {

    private fun s(ts: Long, track: String = "T") = Scrobble(ts, track, "A", "")

    @Test
    fun dedupeKeepsFirstAndSorts() {
        val out = ScrobblesRepository.dedupeSorted(listOf(s(30, "x"), s(10), s(30, "x"), s(30, "y"), s(20)))
        // Same time, track and artist = one play; two tracks at the same second are both kept.
        assertEquals(listOf(10L, 20L, 30L, 30L), out.map { it.ts })
        assertEquals(listOf("x", "y"), out.takeLast(2).map { it.track })
    }

    @Test
    fun pastYearRangeEndsAtNextJanuary() {
        val now = Instant.parse("2026-06-01T00:00:00Z").epochSeconds
        val (from, to) = ScrobblesRepository.yearRange(2024, now, TimeZone.UTC)
        assertEquals(Instant.parse("2024-01-01T00:00:00Z").epochSeconds, from)
        assertEquals(Instant.parse("2025-01-01T00:00:00Z").epochSeconds, to)
    }

    @Test
    fun currentYearRangeEndsNow() {
        val now = Instant.parse("2026-06-01T12:00:00Z").epochSeconds
        val (from, to) = ScrobblesRepository.yearRange(2026, now, TimeZone.UTC)
        assertEquals(Instant.parse("2026-01-01T00:00:00Z").epochSeconds, from)
        assertEquals(now, to)
    }

    @Test
    fun progressFractionOverYears() {
        val p = SyncProgress(isLoading = true, totalYears = 4, yearIndex = 1, loaded = 50, total = 100)
        assertEquals(0.375, p.fraction)
        assertEquals(0.0, SyncProgress(isLoading = true, totalYears = 0).fraction)
        assertEquals(0.25, SyncProgress(isLoading = true, totalYears = 4, yearIndex = 1).fraction)
    }

    @Test
    fun finishedProgressIsFull() {
        assertEquals(1.0, SyncProgress(finished = true).fraction)
        assertTrue(!SyncProgress(finished = true).isIdle)
        assertTrue(SyncProgress.Idle.isIdle)
    }

    @Test
    fun fractionNeverPassesOne() {
        val p = SyncProgress(isLoading = true, totalYears = 2, yearIndex = 1, loaded = 900, total = 100)
        assertEquals(1.0, p.fraction)
    }
}
