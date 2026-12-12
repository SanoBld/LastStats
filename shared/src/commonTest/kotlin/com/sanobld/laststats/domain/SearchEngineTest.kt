package com.sanobld.laststats.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchEngineTest {
    private fun h(cat: Int, name: String) = SearchHit(cat, name)

    @Test
    fun nameScoreLevels() {
        assertEquals(3, SearchEngine.nameScore("Muse", "muse"))
        assertEquals(2, SearchEngine.nameScore("Museum", "muse"))
        assertEquals(1, SearchEngine.nameScore("Amuse", "muse"))
        assertEquals(0, SearchEngine.nameScore("Queen", "muse"))
        assertEquals(0, SearchEngine.nameScore("", "muse"))
    }

    @Test
    fun sectionOrderBestMatchFirst() {
        val all = mapOf(
            SearchTab.ARTISTS to listOf(h(1, "Queens of the Stone Age")),
            SearchTab.TRACKS to listOf(h(3, "queen")),
        )
        assertEquals(listOf(SearchTab.TRACKS, SearchTab.ARTISTS), SearchEngine.sectionOrder(all, "queen"))
    }

    @Test
    fun sectionOrderTieUsesPriorAndSkipsEmpty() {
        val all = mapOf(
            SearchTab.PROFILES to listOf(h(0, "abc")),
            SearchTab.ALBUMS to listOf(h(2, "abc")),
            SearchTab.ARTISTS to emptyList(),
        )
        assertEquals(listOf(SearchTab.ALBUMS, SearchTab.PROFILES), SearchEngine.sectionOrder(all, "abc"))
    }

    @Test
    fun suggestionsDedupeAndLimit() {
        val s = SearchEngine.suggestions("mu", listOf("Muse", "other", "mute"), listOf("MUSE", "Music", "Mumford", "Mu", "Mud"))
        assertEquals(listOf("Muse", "mute", "Music", "Mumford", "Mu"), s)
    }

    @Test
    fun recentsMoveToFrontAndCap() {
        var l = listOf<String>()
        for (i in 1..12) l = SearchEngine.addRecent(l, "q$i")
        assertEquals(10, l.size)
        assertEquals("q12", l.first())
        l = SearchEngine.addRecent(l, "Q5")
        assertEquals("Q5", l.first())
        assertEquals(10, l.size)
        assertEquals(1, l.count { it.lowercase() == "q5" })
    }

    @Test
    fun recentItemsRoundTrip() {
        val a = RecentItem("tracks", "x", "y", "u")
        val l = SearchEngine.addRecentItem(SearchEngine.addRecentItem(emptyList(), a), RecentItem("tracks", "x", "z"))
        assertEquals(1, l.size)
        assertEquals(l, SearchEngine.decodeItems(SearchEngine.encodeItems(l)))
        assertEquals(emptyList(), SearchEngine.decodeItems(listOf("not json")))
    }

    @Test
    fun mergeUniqueDropsRepeats() {
        val m = SearchEngine.mergeUnique(listOf(h(1, "a")), listOf(h(1, "a"), h(1, "b")))
        assertEquals(listOf("a", "b"), m.map { it.name })
    }

    @Test
    fun matchIgnoresAccentsAndAllowsOneTypo() {
        assertEquals(100, SearchEngine.match("Beyoncé", "beyonce"))
        assertTrue(SearchEngine.match("Daft Punk", "punk daft") >= 40)
        assertTrue(SearchEngine.match("Radiohead", "radiohed") > 0)
        assertEquals(0, SearchEngine.match("Muse", "zzz"))
    }

    @Test
    fun rerankPutsWhatTheUserListensToFirst() {
        val a = SearchHit(SearchTab.TRACKS, "Halo", "Someone", listeners = 1000)
        val b = SearchHit(SearchTab.TRACKS, "Halo", "Beyoncé", listeners = 1000, mine = 40)
        assertEquals(listOf(b, a), SearchEngine.rerank(listOf(a, b), "halo"))
    }
}
