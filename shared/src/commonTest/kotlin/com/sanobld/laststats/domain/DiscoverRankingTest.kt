package com.sanobld.laststats.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiscoverRankingTest {
    private val noon = LocalDateTime(2026, 6, 17, 13, 0)
    private val nowMs = 1_800_000_000_000L

    @Test
    fun migrateLegacyAndDedupe() {
        assertEquals(
            listOf("gt_week", "gt_month", "ga_week", "ga_month", "foryou"),
            DiscoverRanking.migrate(listOf("community", "artists", "foryou", "gt_week", "unknown")),
        )
    }

    @Test
    fun availableSkipsMissingData() {
        val src = listOf("foryou", "country", "gt_week", "onthisday")
        assertEquals(listOf("onthisday"), DiscoverRanking.available(DiscoverRanking.personal, src, "", ""))
        assertEquals(
            listOf("foryou", "country", "onthisday"),
            DiscoverRanking.available(DiscoverRanking.personal, src, "Muse", "France"),
        )
        assertEquals(listOf("onthisday"), DiscoverRanking.available(DiscoverRanking.personal, src, "Muse", "None").filter { it == "onthisday" })
    }

    @Test
    fun notSmartKeepsOrder() {
        val src = listOf("gt_year", "foryou")
        assertEquals(src, DiscoverRanking.order(src, false, noon, nowMs, DiscoverRanking.Memory()))
    }

    @Test
    fun smartPutsBestPriorFirst() {
        val src = listOf("gt_year", "foryou", "country")
        assertEquals("foryou", DiscoverRanking.order(src, true, noon, nowMs, DiscoverRanking.Memory()).first())
    }

    @Test
    fun emptyAndZeroTodaySinkToBottom() {
        val src = listOf("onthisday", "foryou", "fresh")
        val out = DiscoverRanking.order(src, true, noon, nowMs, DiscoverRanking.Memory(todayCount = 0, empty = setOf("fresh")))
        assertEquals("foryou", out.first())
        assertEquals(setOf("onthisday", "fresh"), out.drop(1).toSet())
    }

    @Test
    fun tapsLiftASourceAndDecay() {
        val fresh = DiscoverRanking.Memory(taps = mapOf("gt_year" to DiscoverRanking.Tap(40.0, nowMs)))
        val old = DiscoverRanking.Memory(taps = mapOf("gt_year" to DiscoverRanking.Tap(40.0, nowMs - 140L * 86_400_000L)))
        val a = DiscoverRanking.score("gt_year", noon, nowMs, fresh)
        val b = DiscoverRanking.score("gt_year", noon, nowMs, old)
        assertTrue(a > b)
        assertTrue(b > DiscoverRanking.score("gt_year", noon, nowMs, DiscoverRanking.Memory()))
    }

    @Test
    fun lastFirstIsPenalised() {
        val m = DiscoverRanking.Memory(lastFirst = "foryou", lastFirstMs = nowMs - 3_600_000L)
        val plain = DiscoverRanking.score("foryou", noon, nowMs, DiscoverRanking.Memory())
        assertEquals(plain - 3, DiscoverRanking.score("foryou", noon, nowMs, m), 1e-9)
        val day = DiscoverRanking.Memory(lastFirst = "onthisday", lastFirstMs = nowMs, lastFirstDate = LocalDate(2026, 6, 17), todayCount = 5)
        val base = DiscoverRanking.score("onthisday", noon, nowMs, day.copy(lastFirst = ""))
        assertEquals(base - 8, DiscoverRanking.score("onthisday", noon, nowMs, day), 1e-9)
    }
}
