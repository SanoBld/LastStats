package com.sanobld.laststats.core

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt

/**
 * Fast local time of many Unix times in one time zone, for loops over a whole history.
 *
 * Converting through the time-zone rules for each play is the slow part of the charts. The offset
 * only changes at a few moments a year (summer time), so it is looked up once per day (exactly on
 * the days it changes) and the rest is plain arithmetic. Same results as
 * `Instant.toLocalDateTime(tz)`. Not thread safe: one instance per loop.
 */
class LocalClock(private val tz: TimeZone) {
    private val dates = HashMap<Long, LocalDate>()
    /** Offset of each UTC day, or [MIXED] on the days the clock changes. */
    private val dayOffsets = HashMap<Long, Int>()
    private var lastDay = Long.MIN_VALUE
    private var lastOffset = MIXED

    private fun exact(ts: Long) = tz.offsetAt(Instant.fromEpochSeconds(ts)).totalSeconds

    private fun offset(ts: Long): Int {
        val day = ts.floorDiv(86_400L)
        // Plays come sorted: most of the time it is the same day as the one before
        val o = if (day == lastDay) lastOffset else {
            val v = dayOffsets.getOrPut(day) {
                val start = day * 86_400L
                val a = exact(start)
                // Same offset at both ends of the day: it holds the whole day (clocks change at most once a day)
                if (a == exact(start + 86_399L)) a else MIXED
            }
            lastDay = day
            lastOffset = v
            v
        }
        return if (o == MIXED) exact(ts) else o
    }

    /** Seconds since 1970 on the local wall clock. */
    fun localSeconds(ts: Long): Long = ts + offset(ts)

    /** Whole local days since 1970-01-01. */
    fun epochDay(ts: Long): Long = (localSeconds(ts)).floorDiv(86_400L)

    /** Local hour, 0..23. */
    fun hour(ts: Long): Int = ((localSeconds(ts)).mod(86_400L) / 3_600L).toInt()

    /** Local day of the week. */
    fun dayOfWeek(ts: Long): DayOfWeek = dayOfWeekOf(epochDay(ts))

    /** Local date. */
    fun date(ts: Long): LocalDate = dateOfDay(epochDay(ts))

    fun dateOfDay(day: Long): LocalDate = dates.getOrPut(day) { LocalDate.fromEpochDays(day.toInt()) }

    companion object {
        private const val MIXED = Int.MIN_VALUE

        /** 1970-01-01 was a Thursday. */
        fun dayOfWeekOf(epochDay: Long): DayOfWeek = DayOfWeek.entries[(epochDay + 3L).mod(7L).toInt()]
    }
}
