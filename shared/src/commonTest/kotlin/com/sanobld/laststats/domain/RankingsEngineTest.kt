package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

class RankingsEngineTest {
    private val utc = TimeZone.UTC
    private fun s(ts: Long, track: String, artist: String, album: String = "") = Scrobble(ts, track, artist, album)

    private val jan = 1_736_000_000L
    private val feb = 1_738_700_000L

    @Test
    fun monthZeroKeepsAll() {
        val l = listOf(s(jan, "a", "x"), s(feb, "b", "y"))
        assertEquals(2, RankingsEngine.filterMonth(l, 0, utc).size)
    }

    @Test
    fun monthFilters() {
        val l = listOf(s(jan, "a", "x"), s(feb, "b", "y"))
        assertEquals(listOf("a"), RankingsEngine.filterMonth(l, 1, utc).map { it.track })
        assertEquals(listOf("b"), RankingsEngine.filterMonth(l, 2, utc).map { it.track })
    }

    @Test
    fun topTracksSorted() {
        val l = listOf(s(jan, "a", "x"), s(jan, "b", "y"), s(jan, "b", "y"))
        val t = RankingsEngine.top(l, ItemType.Tracks, emptySet())
        assertEquals("b", t.first().name)
        assertEquals(2, t.first().plays)
    }

    @Test
    fun topArtistsSkipsEmpty() {
        val l = listOf(s(jan, "a", ""), s(jan, "b", "y"))
        val t = RankingsEngine.top(l, ItemType.Artists, emptySet())
        assertEquals(1, t.size)
        assertEquals("y", t.first().name)
    }
}
