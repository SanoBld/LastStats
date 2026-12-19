package com.sanobld.laststats.core

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class LocalClockTest {
    private val zones = listOf("Europe/Paris", "America/New_York", "Asia/Kolkata", "Australia/Lord_Howe", "Asia/Kathmandu", "UTC", "Pacific/Chatham")

    @Test
    fun sameAsToLocalDateTimeEverywhere() {
        val rnd = Random(7)
        for (id in zones) {
            val tz = TimeZone.of(id)
            val clock = LocalClock(tz)
            // Sorted like a history, plus every minute around the summer time changes of 2025
            val times = (List(20_000) { rnd.nextLong(1_000_000_000L, 1_800_000_000L) } +
                (1_743_200_000L..1_743_400_000L step 60L) + (1_761_400_000L..1_761_600_000L step 60L)).sorted()
            for (ts in times) {
                val dt = Instant.fromEpochSeconds(ts).toLocalDateTime(tz)
                assertEquals(dt.date, clock.date(ts), "$id $ts date")
                assertEquals(dt.hour, clock.hour(ts), "$id $ts hour")
                assertEquals(dt.dayOfWeek, clock.dayOfWeek(ts), "$id $ts weekday")
            }
        }
    }

    @Test
    fun beforeNineteenSeventy() {
        val clock = LocalClock(TimeZone.UTC)
        val ts = -90_000L
        val dt = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.UTC)
        assertEquals(dt.date, clock.date(ts))
        assertEquals(dt.hour, clock.hour(ts))
        assertEquals(dt.dayOfWeek, clock.dayOfWeek(ts))
    }
}
