package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServiceOrderTest {
    private fun s(ts: Long, track: String, artist: String = "Artist", album: String = "") = Scrobble(ts, track, artist, album)

    @Test
    fun parseCompletesAndDropsUnknown() {
        // DataSource.lb is false in tests: Last.fm is the main service
        assertEquals(listOf("lfm", "lb", "sp"), ServiceOrder.parse(""))
        assertEquals(listOf("sp", "lfm", "lb"), ServiceOrder.parse("sp,xx,sp"))
        assertEquals(listOf("lb", "sp", "lfm"), ServiceOrder.parse("lb,sp,lfm"))
    }

    @Test
    fun firstSourceKeepsItsCopy() {
        val lfm = listOf(s(100, "Song", album = "From Last.fm"))
        val sp = listOf(s(120, "Song", album = "From Spotify"), s(500, "Other"))
        val a = ServiceOrder.combine(mapOf("lfm" to lfm, "sp" to sp), listOf("lfm", "lb", "sp"))
        assertEquals(listOf("From Last.fm", ""), a.map { it.album })
        val b = ServiceOrder.combine(mapOf("lfm" to lfm, "sp" to sp), listOf("sp", "lfm", "lb"))
        assertEquals(listOf("From Spotify", ""), b.map { it.album })
        assertEquals(listOf(120L, 500L), b.map { it.ts })
    }

    @Test
    fun mainOnlyTakesOutTheJoinedCopies() {
        val main = listOf(s(100, "A"), s(200, "B"))
        val other = listOf(s(102, "A"), s(300, "C"))
        val imported = listOf(s(400, "D"))
        val local = ServiceOrder.combine(mapOf("lfm" to main, "lb" to other, "sp" to imported), listOf("lfm", "lb", "sp"))
        assertEquals(4, local.size)
        assertEquals(main, ServiceOrder.mainOnly(local, other, imported))
        // Rebuilt with ListenBrainz first: its copy of "A" wins, nothing is lost or doubled
        val again = ServiceOrder.combine(
            mapOf("lfm" to ServiceOrder.mainOnly(local, other, imported), "lb" to other, "sp" to imported),
            listOf("lb", "lfm", "sp"),
        )
        assertEquals(listOf(102L, 200L, 300L, 400L), again.map { it.ts })
    }

    @Test
    fun addOnFillsOnlyNewPlays() {
        val base = listOf(s(100, "A"))
        val main = listOf(s(100, "A"), s(200, "B"))
        val other = listOf(s(205, "B"), s(300, "C"))
        val add = ServiceOrder.addOn(base, mapOf("lfm" to main, "lb" to other), listOf("lfm", "lb", "sp"))
        assertEquals(listOf(200L, 300L), add.map { it.ts }.sorted())
        val add2 = ServiceOrder.addOn(base, mapOf("lfm" to main, "lb" to other), listOf("lb", "lfm", "sp"))
        assertTrue(add2.any { it.ts == 205L } && add2.none { it.ts == 200L })
    }
}
