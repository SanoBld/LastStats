package com.sanobld.laststats

import com.sanobld.laststats.domain.GreetingEngine
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.plus
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every phrase the dashboard can pick has a translation in every language: a missing one shows its raw key. */
class GreetingStringsTest {
    @Test
    fun everyGreetingIsTranslated() {
        val keys = sortedSetOf<String>()
        var day = LocalDate(2026, 1, 1)
        while (day.year < 2028) {
            // Registered today years ago, a few weeks ago, and long ago: the three account cases
            val registrations = listOf(LocalDate(2015, day.monthNumber, 1), LocalDate(day.year - 1, 1, 1), day)
            for (hour in listOf(2, 8, 12, 15, 20)) for (seed in 0 until 64) for (registered in registrations) {
                for (total in listOf(500L, 9_999L, 123_456L)) {
                    keys += GreetingEngine.choose(
                        "a", LocalDateTime(day.year, day.monthNumber, day.dayOfMonth, hour, 0), 1L, registered, total,
                        if (seed % 3 == 0) 2.0 else 50.0, true, emptyList(), "FR", seed, "x", "y", "z",
                    ).key
                }
            }
            day = day.plus(DatePeriod(days = 1))
        }
        keys += listOf("gr_catchup1", "gr_catchup2", "gr_birthday1", "gr_birthday2")
        val files = File("src/commonMain/composeResources/files/strings").listFiles()!!.filter { it.extension == "json" }
        assertEquals(10, files.size)
        val missing = files.sorted().flatMap { f ->
            val text = f.readText()
            keys.filter { "\"tx_$it\"" !in text }.map { "${f.name}: $it" }
        }
        assertEquals(emptyList(), missing)
    }
}
