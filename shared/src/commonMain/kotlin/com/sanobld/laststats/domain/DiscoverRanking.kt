package com.sanobld.laststats.domain

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow

/** Which discover sources exist, how they are kept, and in which order the filters appear. */
object DiscoverRanking {
    val personal = listOf("foryou", "onthisday", "fresh", "genre", "deeper", "forgotten", "albums", "country")
    val global = listOf("gt_week", "gt_month", "gt_year", "ga_week", "ga_month", "ga_year", "gb_week", "gb_month", "gb_year")
    val all = personal + global
    val defaults = personal + listOf("gt_week", "gt_month", "ga_week", "ga_month")

    /** Sources that need a top artist to work. */
    private val needsArtist = setOf("foryou", "fresh", "genre", "deeper", "albums")

    private val prior = mapOf(
        "foryou" to 10.0, "fresh" to 8.0, "onthisday" to 6.0, "genre" to 6.0, "albums" to 5.0,
        "deeper" to 5.0, "forgotten" to 4.0, "country" to 3.0,
        "gt_week" to 6.0, "ga_week" to 5.0, "gb_week" to 4.0,
        "gt_month" to 4.0, "ga_month" to 3.0, "gb_month" to 3.0,
        "gt_year" to 2.0, "ga_year" to 2.0, "gb_year" to 2.0,
    )

    /** Old saved values "community" and "artists" become the new global sources. */
    fun migrate(saved: List<String>): List<String> {
        val legacy = mapOf(
            "community" to listOf("gt_week", "gt_month"),
            "artists" to listOf("ga_week", "ga_month"),
        )
        val out = ArrayList<String>()
        for (id in saved) {
            for (n in legacy[id] ?: listOf(id)) {
                if (n in all && n !in out) out += n
            }
        }
        return out
    }

    /** Sources of [group] that can work with this account. */
    fun available(group: List<String>, sources: List<String>, topArtist: String, country: String): List<String> =
        sources.filter { s ->
            s in group &&
                !(s == "country" && (country.isEmpty() || country == "None")) &&
                !(s in needsArtist && topArtist.isEmpty())
        }

    /** One tap record: summed weight and the time of the last tap. */
    data class Tap(val weight: Double, val lastMs: Long)

    /** What the ranking knows about the last visit. */
    data class Memory(
        val taps: Map<String, Tap> = emptyMap(),
        val lastFirst: String = "",
        val lastFirstMs: Long = 0L,
        /** Local day of the last visit, for the "on this day" rule. */
        val lastFirstDate: LocalDate? = null,
        /** Items found for "on this day". -1 when unknown. */
        val todayCount: Int = -1,
        /** Sources that came back empty in this session. */
        val empty: Set<String> = emptySet(),
    )

    private fun context(s: String, now: LocalDateTime, todayCount: Int): Double {
        val h = now.hour
        val morning = h in 5..11
        val evening = h >= 18 || h < 5
        val weekend = now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY
        return when (s) {
            "foryou" -> if (morning) 1.0 else 0.0
            "fresh" -> (if (now.dayOfMonth <= 7) 3.0 else 0.0) + (if (morning) 1.0 else 0.0)
            "forgotten", "deeper" -> (if (evening) 2.0 else 0.0) + (if (weekend) 1.5 else 0.0)
            "albums" -> (if (weekend) 1.5 else 0.0) + (if (evening) 1.0 else 0.0)
            "genre" -> if (h in 12..17) 1.0 else 0.0
            "onthisday" -> when {
                todayCount == 0 -> -100.0
                todayCount > 0 -> 6.0 + min(todayCount, 10) * 0.3
                else -> 0.0
            }
            else -> 0.0
        }
    }

    /** Higher is shown first. [nowMs] is epoch milliseconds, used for the decay of taps. */
    fun score(s: String, now: LocalDateTime, nowMs: Long, memory: Memory): Double {
        var v = (prior[s] ?: 1.0) + context(s, now, memory.todayCount)
        val t = memory.taps[s]
        if (t != null) {
            val days = (nowMs - t.lastMs) / 86_400_000.0
            val decay = 0.5.pow(days / 14.0)
            v += 4 * ln(1 + t.weight * decay)
        }
        if (s == memory.lastFirst) {
            val hours = (nowMs - memory.lastFirstMs) / 3_600_000.0
            if (s == "onthisday") {
                if (memory.lastFirstDate == now.date) v -= 8
            } else if (hours < 6) {
                v -= 3
            }
        }
        if (s in memory.empty) v -= 100
        return v
    }

    /** Filters in the order they are shown. Ties keep their saved order. */
    fun order(sources: List<String>, smart: Boolean, now: LocalDateTime, nowMs: Long, memory: Memory): List<String> {
        if (!smart || sources.size < 2) return sources
        val idx = sources.withIndex().associate { it.value to it.index }
        return sources.sortedWith(
            compareByDescending<String> { score(it, now, nowMs, memory) }.thenBy { idx[it] ?: 0 },
        )
    }
}
