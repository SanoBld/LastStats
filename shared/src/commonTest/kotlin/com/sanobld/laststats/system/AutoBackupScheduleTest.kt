package com.sanobld.laststats.system

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class AutoBackupScheduleTest {
    private val utc = TimeZone.UTC

    private fun ms(text: String) = Instant.parse(text).toEpochMilliseconds()

    @Test
    fun daily() {
        assertEquals(ms("2026-02-01T00:00:00Z"), AutoBackupService.nextDue(ms("2026-01-31T00:00:00Z"), "daily", utc))
    }

    @Test
    fun weeklyIsTheDefault() {
        val last = ms("2026-01-31T00:00:00Z")
        assertEquals(ms("2026-02-07T00:00:00Z"), AutoBackupService.nextDue(last, "weekly", utc))
        assertEquals(ms("2026-02-07T00:00:00Z"), AutoBackupService.nextDue(last, "anything", utc))
    }

    @Test
    fun monthlyClampsToTheEndOfShortMonths() {
        assertEquals(ms("2026-02-28T00:00:00Z"), AutoBackupService.nextDue(ms("2026-01-31T00:00:00Z"), "monthly", utc))
    }

    @Test
    fun yearlyHandlesLeapDay() {
        assertEquals(ms("2025-02-28T00:00:00Z"), AutoBackupService.nextDue(ms("2024-02-29T00:00:00Z"), "yearly", utc))
    }

    @Test
    fun keepsTimeOfDay() {
        assertEquals(ms("2026-03-11T18:30:00Z"), AutoBackupService.nextDue(ms("2026-03-10T18:30:00Z"), "daily", utc))
    }
}
