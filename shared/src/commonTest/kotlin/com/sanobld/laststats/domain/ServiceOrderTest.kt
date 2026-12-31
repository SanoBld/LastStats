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
        val later = listOf("dz", "am", "yt", "az", "csv")
        assertEquals(listOf("lfm", "lb", "sono", "teal", "sp") + later, ServiceOrder.parse(""))
        assertEquals(listOf("sp", "lfm", "lb", "sono", "teal") + later, ServiceOrder.parse("sp,xx,sp"))
        assertEquals(listOf("lb", "sp", "lfm", "sono", "teal") + later, ServiceOrder.parse("lb,sp,lfm"))
        // An order saved with other platforms keeps their place
        assertEquals(listOf("dz", "lfm", "sp", "lb", "sono", "teal", "am", "yt", "az", "csv"), ServiceOrder.parse("dz,lfm,sp"))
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

    // Three sources that share some plays, each written its own way (other clock, other spelling)
    private val lfm = listOf(s(100, "A", album = "lfm"), s(200, "B", album = "lfm"), s(300, "C", album = "lfm"))
    private val lb = listOf(s(130, "A", album = "lb"), s(400, "D", album = "lb"), s(500, "E", album = "lb"))
    private val sp = listOf(s(160, "A", album = "sp"), s(215, "B!", album = "sp"), s(520, "E", album = "sp"), s(900, "F", album = "sp"))
    private fun all(order: List<String>) = ServiceOrder.combine(mapOf("lfm" to lfm, "lb" to lb, "sp" to sp), order)

    /** What the app does on an order change that does not need the main service again. */
    private fun partial(from: List<String>, to: List<String>): List<Scrobble> {
        val local = all(from)
        val main = ServiceOrder.mainOnly(local, lb, sp)
        return ServiceOrder.combine(mapOf("lfm" to main, "lb" to lb, "sp" to sp), to)
    }

    @Test
    fun partialRebuildEqualsAFullOne() {
        val a = listOf("lfm", "lb", "sp")
        for (to in listOf(listOf("lb", "lfm", "sp"), listOf("sp", "lfm", "lb"), listOf("lfm", "sp", "lb"), listOf("sp", "lb", "lfm"))) {
            assertTrue(!ServiceOrder.needsMainAgain(a, to))
            assertEquals(all(to), partial(a, to), "lfm,lb,sp -> $to")
        }
        // Last.fm stays behind ListenBrainz: still enough
        assertTrue(!ServiceOrder.needsMainAgain(listOf("lb", "lfm", "sp"), listOf("lb", "sp", "lfm")))
        assertEquals(all(listOf("lb", "sp", "lfm")), partial(listOf("lb", "lfm", "sp"), listOf("lb", "sp", "lfm")))
    }

    @Test
    fun mainMovedForwardNeedsItsPlaysAgain() {
        assertTrue(ServiceOrder.needsMainAgain(listOf("lb", "lfm", "sp"), listOf("lfm", "lb", "sp")))
        assertTrue(ServiceOrder.needsMainAgain(listOf("sp", "lfm", "lb"), listOf("lfm", "sp", "lb")))
        // Without its own copies the result would not be the right one: that is why the app downloads it again
        val wrong = partial(listOf("lb", "lfm", "sp"), listOf("lfm", "lb", "sp"))
        assertTrue(wrong != all(listOf("lfm", "lb", "sp")))
        // Every play is still there once, whatever the order
        for (o in listOf(listOf("lfm", "lb", "sp"), listOf("sp", "lb", "lfm"), listOf("lb", "sp", "lfm"))) assertEquals(6, all(o).size)
    }
}
