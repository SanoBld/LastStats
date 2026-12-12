package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChartsEngineTest {

    private val utc = TimeZone.UTC

    // 2024-01-01 is a Monday. 1704067200 = 2024-01-01 00:00:00 UTC.
    private val base = 1704067200L
    private val hour = 3600L
    private val day = 86400L

    private fun s(ts: Long, track: String = "t", artist: String = "a", album: String = "al") =
        Scrobble(ts, track, artist, album)

    @Test
    fun hourlyHasAllHours() {
        val h = ChartsEngine.hourly(listOf(s(base + 5 * hour), s(base + 5 * hour + 10), s(base + 23 * hour)), utc)
        assertEquals(24, h.size)
        assertEquals(2, h[5])
        assertEquals(1, h[23])
        assertEquals(0, h[0])
    }

    @Test
    fun weekdayStartsOnMonday() {
        val w = ChartsEngine.weekday(listOf(s(base), s(base + 6 * day)), utc)
        assertEquals(7, w.size)
        assertEquals(1, w[1])
        assertEquals(1, w[7])
    }

    @Test
    fun calendarKeysAreIsoDays() {
        val c = ChartsEngine.calendar(listOf(s(base), s(base + 10), s(base + day)), utc)
        assertEquals(2, c["2024-01-01"])
        assertEquals(1, c["2024-01-02"])
    }

    @Test
    fun monthlyKeysAreYearMonth() {
        val m = ChartsEngine.monthly(listOf(s(base), s(base + 40 * day)), utc)
        assertEquals(1, m["2024-01"])
        assertEquals(1, m["2024-02"])
    }

    @Test
    fun cumulativeCoversTwelveMonths() {
        val c = ChartsEngine.yearCumulative(listOf(s(base), s(base + 40 * day), s(base + 41 * day)), 2024, utc)
        assertEquals(12, c.size)
        assertEquals(1, c["2024-01"])
        assertEquals(3, c["2024-02"])
        assertEquals(3, c["2024-12"])
    }

    @Test
    fun habitsSumLists() {
        val h = ChartsEngine.habits(listOf(listOf(s(base)), listOf(s(base + hour), s(base + 2 * hour))), utc)
        assertEquals(3, h.total)
        assertEquals(1, h.hours[0])
        assertEquals(1, h.hours[1])
        assertEquals(3, h.weekdays[1])
    }

    @Test
    fun habitsOfNothingAreZero() {
        val h = ChartsEngine.habits(emptyList(), utc)
        assertEquals(0, h.total)
        assertEquals(24, h.hours.size)
        assertEquals(7, h.weekdays.size)
    }

    @Test
    fun localTopCountsArtistsAndSkipsEmpty() {
        val rec = listOf(s(1, artist = "A"), s(2, artist = "A"), s(3, artist = "B"), s(4, artist = ""))
        val top = ChartsEngine.localTop(rec, ItemType.Artists, emptySet())
        assertEquals("A", top[0].name)
        assertEquals(2, top[0].plays)
        assertEquals(2, top.size)
    }

    @Test
    fun localTopAlbumsKeepsArtist() {
        val rec = listOf(s(1, album = "X", artist = "A"), s(2, album = "X", artist = "A"), s(3, album = "", artist = "A"))
        val top = ChartsEngine.localTop(rec, ItemType.Albums, emptySet())
        assertEquals(1, top.size)
        assertEquals("A", top[0].artist)
    }

    @Test
    fun localTopHonoursLimit() {
        val rec = (1..30).map { s(it.toLong(), artist = "A$it") }
        assertEquals(10, ChartsEngine.localTop(rec, ItemType.Artists, emptySet()).size)
        assertEquals(3, ChartsEngine.localTop(rec, ItemType.Artists, emptySet(), 3).size)
    }

    @Test
    fun currentStreakCountsBackFromToday() {
        val data = mapOf("2024-03-10" to 2, "2024-03-09" to 1, "2024-03-08" to 4, "2024-03-05" to 1)
        val r = ChartsEngine.streaks(data, LocalDate(2024, 3, 10))
        assertEquals(3, r.current)
        assertEquals(3, r.best)
        assertEquals("2024-03-08", r.bestStart)
    }

    @Test
    fun currentStreakIsZeroWhenTodayIsEmpty() {
        val r = ChartsEngine.streaks(mapOf("2024-03-09" to 1), LocalDate(2024, 3, 10))
        assertEquals(0, r.current)
        assertEquals(1, r.best)
    }

    @Test
    fun bestStreakStartsAtFirstRunDay() {
        val data = mapOf("2023-12-31" to 1, "2024-01-01" to 1, "2024-01-02" to 1, "2024-01-10" to 1)
        val r = ChartsEngine.streaks(data, LocalDate(2024, 6, 1))
        assertEquals(3, r.best)
        assertEquals("2023-12-31", r.bestStart)
    }

    @Test
    fun streaksOfEmptyAreZero() {
        val r = ChartsEngine.streaks(emptyMap(), LocalDate(2024, 1, 1))
        assertEquals(0, r.current)
        assertEquals(0, r.best)
        assertEquals("", r.bestStart)
    }

    @Test
    fun parseDayRejectsBadInput() {
        assertNull(ChartsEngine.parseDay("nope"))
        assertNull(ChartsEngine.parseDay("2024-13-01"))
        assertNull(ChartsEngine.parseDay("2024-02-31"))
        assertNotNull(ChartsEngine.parseDay("2024-02-29"))
    }

    @Test
    fun dayPartsSplitHours() {
        val hours = (0..23).associateWith { 1 }
        val p = ChartsEngine.dayParts(hours)
        assertEquals(7, p.night)
        assertEquals(7, p.morning)
        assertEquals(6, p.day)
        assertEquals(4, p.evening)
    }

    @Test
    fun weekendSplitUsesSaturdayAndSunday() {
        val w = ChartsEngine.weekendSplit((1..7).associateWith { 10 })
        assertEquals(50, w.weekday)
        assertEquals(20, w.weekend)
        assertTrue(w.weekendShare > 0.28 && w.weekendShare < 0.29)
        assertEquals(0.0, ChartsEngine.weekendSplit(emptyMap()).weekendShare)
    }

    @Test
    fun busiestDayKeepsEarliestOnTie() {
        val b = ChartsEngine.busiestDay(mapOf("2024-01-05" to 3, "2024-01-02" to 3, "2024-01-09" to 1))
        assertEquals("2024-01-02", b!!.first)
        assertEquals(3, b.second)
        assertNull(ChartsEngine.busiestDay(emptyMap()))
    }

    @Test
    fun averagePerActiveDayIgnoresEmptyDays() {
        assertEquals(3.0, ChartsEngine.averagePerActiveDay(mapOf("a" to 2, "b" to 4, "c" to 0)))
        assertEquals(0.0, ChartsEngine.averagePerActiveDay(emptyMap()))
    }

    @Test
    fun tagValidityRule() {
        assertTrue(ChartsEngine.isValidTag("rock"))
        assertTrue(!ChartsEngine.isValidTag("   "))
        assertTrue(!ChartsEngine.isValidTag("a very very long tag name here"))
    }

    @Test
    fun tagsAreWeightedByPlays() {
        val tags = ChartsEngine.aggregateTags(
            listOf(
                100L to listOf("rock", "indie"),
                50L to listOf("rock", "pop"),
                10L to listOf("this tag name is far too long"),
            ),
        )
        assertEquals("rock", tags[0].name)
        assertEquals(150L, tags[0].count)
        assertEquals(3, tags.size)
    }

    @Test
    fun tagsUseOnlyFirstFiveAndLimit() {
        val many = listOf("a", "b", "c", "d", "e", "f")
        val tags = ChartsEngine.aggregateTags(listOf(5L to many))
        assertTrue(tags.none { it.name == "f" })
        assertEquals(2, ChartsEngine.aggregateTags(listOf(5L to many), 2).size)
    }

    @Test
    fun zeroPlaysCountAsOne() {
        val tags = ChartsEngine.aggregateTags(listOf(0L to listOf("x")))
        assertEquals(1L, tags[0].count)
    }

    @Test
    fun mergeCountsAddsKeys() {
        val m = ChartsEngine.mergeCounts(mapOf("a" to 1, "b" to 2), mapOf("b" to 3, "c" to 4))
        assertEquals(mapOf("a" to 1, "b" to 5, "c" to 4), m)
    }
}
