package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.RootsService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where the artists come from and when the albums came out (InsightsEngine.origins / topAlbums / decades). */
class RootsEngineTest {
    @Test
    fun originsGroupByCountryAndCountUnknown() {
        val top = listOf("Daft Punk" to 50, "Justice" to 20, "Radiohead" to 30, "Nobody" to 10)
        val countries = mapOf("daft punk" to "FR", "justice" to "fr", "radiohead" to "GB", "nobody" to "")
        val o = InsightsEngine.origins(top, countries)
        assertEquals(listOf("FR", "GB"), o.countries.map { it.code })
        assertEquals(70, o.countries[0].plays)
        assertEquals(listOf("Daft Punk", "Justice"), o.countries[0].artists)
        assertEquals(100, o.known)
        assertEquals(110, o.total)
        assertEquals(100.0 / 110, o.coverage, 1e-9)
    }

    @Test
    fun originsKeepsTheLimit() {
        val top = (0 until 12).map { "A$it" to (100 - it) }
        val countries = top.withIndex().associate { (i, a) -> a.first.lowercase() to ('A' + i).toString() + "Z" }
        assertEquals(8, InsightsEngine.origins(top, countries).countries.size)
        assertEquals(3, InsightsEngine.origins(top, countries, limit = 3).countries.size)
    }

    @Test
    fun topAlbumsGroupsSpellingsAndSkipsEmptyAlbums() {
        val recs = listOf(
            Scrobble(1, "a", "Daft Punk", "Discovery"),
            Scrobble(2, "b", "daft punk", "discovery"),
            Scrobble(3, "c", "Daft Punk", "Homework"),
            Scrobble(4, "d", "Daft Punk", ""),
            Scrobble(5, "e", "Other", "Discovery"),
        )
        val top = InsightsEngine.topAlbums(recs, 10)
        assertEquals(AlbumPlays("Discovery", "Daft Punk", 2), top[0])
        assertEquals(3, top.size)
        assertEquals(1, InsightsEngine.topAlbums(recs, 1).size)
    }

    @Test
    fun decadesSplitPlaysAndFindTheMedian() {
        val d = InsightsEngine.decades(
            listOf(1997 to 10, 2001 to 30, 2009 to 20, null to 15, 1850 to 5, 2031 to 4),
            maxYear = 2026,
        )
        assertEquals(listOf(DecadeShare(1990, 10), DecadeShare(2000, 50)), d.decades)
        assertEquals(60, d.known)
        assertEquals(84, d.total)
        // 10 plays in 1997, 30 in 2001: the 30th play out of 60 falls in 2001
        assertEquals(2001, d.medianYear)
    }

    @Test
    fun decadesWithNothingKnown() {
        val d = InsightsEngine.decades(listOf(null to 3))
        assertTrue(d.decades.isEmpty())
        assertNull(d.medianYear)
        assertEquals(0.0, d.coverage)
    }

    @Test
    fun flagsFromCodes() {
        assertEquals("\uD83C\uDDEB\uD83C\uDDF7", RootsService.flag("FR"))
        assertEquals("\uD83C\uDDEF\uD83C\uDDF5", RootsService.flag("JP"))
        assertEquals("", RootsService.flag("fr"))
        assertEquals("", RootsService.flag("XYZ"))
    }
}
