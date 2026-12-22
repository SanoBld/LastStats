package com.sanobld.laststats.ui.screens.charts

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/*
 * Figures behind the charts taken from Metrolist (StatisticsChartData.kt),
 * Copyright (C) 2026 Metrolist Project, GPL-3.0.
 */

/** Round values for the vertical axis, from 0 to just above [maxCount] (five lines at most). */
internal fun listeningCountTicks(maxCount: Int): List<Long> {
    val maximum = maxCount.coerceAtLeast(1).toLong()
    val roughStep = (maximum + 3) / 4
    var magnitude = 1L
    while (magnitude * 10 <= roughStep) magnitude *= 10
    val step = listOf(1L, 2L, 5L, 10L).first { it * magnitude >= roughStep } * magnitude
    val intervals = (maximum + step - 1) / step
    return (0..intervals).map { it * step }
}

/** Height of a bar, 0 to 1. A bar that counts something never gets smaller than [minimumFraction]. */
internal fun listeningBarFraction(count: Int, ceiling: Long, minimumFraction: Float): Float =
    if (count <= 0) 0f else (count.toFloat() / ceiling.coerceAtLeast(1)).coerceIn(minimumFraction.coerceIn(0f, 1f), 1f)

/**
 * Groups of daily plays, one colour each: 0, then up to four. Unlike Metrolist's equal groups they get wider as
 * they go up, so that one record day does not leave all the others in the palest colour.
 */
internal fun listeningCountBuckets(maxCount: Int): List<IntRange> {
    val maximum = maxCount.coerceAtLeast(0)
    val out = arrayListOf(0..0)
    var start = 1
    for (share in listOf(0.0625, 0.25, 0.5625, 1.0)) {
        val end = (maximum * share).toInt()
        if (end >= start) {
            out.add(start..end)
            start = end + 1
        }
    }
    return out
}

internal data class ActivityDay(val date: LocalDate, val count: Int)

/** The days from [start] to [end] in weeks that begin on Monday. Days outside the range are null. */
internal fun listeningActivityWeeks(start: LocalDate, end: LocalDate, count: (LocalDate) -> Int): List<List<ActivityDay?>> {
    if (end < start) return emptyList()
    val monday = start.plus(-start.dayOfWeek.ordinal, DateTimeUnit.DAY)
    val dayCount = monday.daysUntil(end) + 7 - end.dayOfWeek.ordinal
    return (0 until dayCount)
        .map { offset ->
            val date = monday.plus(offset, DateTimeUnit.DAY)
            if (date in start..end) ActivityDay(date, count(date).coerceAtLeast(0)) else null
        }
        .chunked(7)
}
