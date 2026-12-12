package com.sanobld.laststats.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GreetingEngineTest {

    private fun pick(
        now: LocalDateTime,
        registered: LocalDate? = null,
        total: Long = 1000,
        avg: Double = 1.0,
        playing: Boolean = false,
        friends: List<GreetingEngine.FriendCount> = emptyList(),
        cc: String = "FR",
        seed: Int = 0,
    ) = GreetingEngine.choose(
        "Sam", now, if (registered == null) 0 else 1, registered, total, avg, playing, friends, cc, seed,
    )

    @Test
    fun easterDates() {
        assertEquals(LocalDate(2024, 3, 31), GreetingEngine.easterSunday(2024))
        assertEquals(LocalDate(2025, 4, 20), GreetingEngine.easterSunday(2025))
        assertEquals(LocalDate(2026, 4, 5), GreetingEngine.easterSunday(2026))
    }

    @Test
    fun christmasAndNewYear() {
        assertEquals("gr_christmas1", pick(LocalDateTime(2026, 12, 25, 10, 0)).key)
        assertEquals("gr_newyear2", pick(LocalDateTime(2026, 1, 1, 10, 0), seed = 1).key)
    }

    @Test
    fun birthdayBeatsEverything() {
        val g = pick(LocalDateTime(2026, 12, 25, 9, 0), registered = LocalDate(2020, 12, 25))
        assertEquals("gr_birthday1", g.key)
        assertEquals("6", g.args["years"])
    }

    @Test
    fun friendCatchingUp() {
        val g = pick(LocalDateTime(2026, 6, 10, 9, 0), friends = listOf(GreetingEngine.FriendCount("bob", 950)))
        assertEquals("gr_catchup1", g.key)
        assertEquals("bob", g.args["friend"])
    }

    @Test
    fun seasonFlipsInSouth() {
        assertEquals("summer", GreetingEngine.season(7, "FR"))
        assertEquals("winter", GreetingEngine.season(7, "AU"))
    }

    @Test
    fun poolDependsOnContext() {
        val g = pick(LocalDateTime(2026, 6, 10, 23, 0), seed = 2)
        assertTrue(g.key.startsWith("gr_summer") || g.key.startsWith("gr_evening"))
        val night = pick(LocalDateTime(2026, 6, 10, 2, 0), seed = 2)
        assertEquals("gr_night1", night.key)
    }
}
