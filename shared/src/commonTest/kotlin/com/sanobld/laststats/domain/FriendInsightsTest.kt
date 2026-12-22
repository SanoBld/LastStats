package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.LibraryItem
import com.sanobld.laststats.data.model.Track
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FriendInsightsTest {
    private val utc = TimeZone.UTC
    private val now = LocalDate(2025, 1, 15).atStartOfDayIn(utc).epochSeconds + 20 * 3600

    private fun play(daysAgo: Int, track: String, artist: String, nowPlaying: Boolean = false) =
        Track(name = track, artist = artist, playedAt = now - daysAgo * 86_400L, nowPlaying = nowPlaying)

    @Test
    fun weekCountsSevenDaysUpToToday() {
        val w = FriendInsights.week(listOf(play(0, "a", "x"), play(0, "n", "x", nowPlaying = true), play(6, "a", "x"), play(7, "old", "z")), 4, now, utc)!!
        assertEquals(2, w.total)
        assertEquals(listOf(1, 0, 0, 0, 0, 0, 1), w.days.map { it.second })
        assertEquals("x", w.topArtist?.name)
        assertEquals(TallyRow("a", "x", 2), w.topTrack)
        assertNull(w.peakHour)
    }

    @Test
    fun noWeekWithoutPlays() = assertNull(FriendInsights.week(emptyList(), 0, now, utc))

    private fun counts(artists: Map<String, Int>, tracks: List<LibraryItem> = emptyList()) = TasteCounts(
        artists.mapKeys { LibraryMerge.ckArtist(it.key) }, tracks.associate { TasteCompat.keyOfTrack(it) to 1 }, emptyMap(),
        artists.keys.associateBy { LibraryMerge.ckArtist(it) },
    )

    @Test
    fun togetherSplitsWhatIsSharedAndWhatIsNot() {
        val heard = LibraryItem("Heard", "Damso", 50)
        val mine = counts(mapOf("Damso" to 100, "Gims" to 10, "Mine Only" to 40), listOf(heard))
        val t = FriendInsights.together(
            mine, listOf(LibraryItem("Unknown", playCount = 300), LibraryItem("Damso", playCount = 200), LibraryItem("Gims", playCount = 5)),
            listOf(heard, LibraryItem("Fresh", "Damso", 30), LibraryItem("Second", "Damso", 20), LibraryItem("Other", "Unknown", 90)), complete = true,
        )
        assertEquals(2, t.common)
        assertEquals(3, t.topSize)
        assertEquals("Damso", t.favourite?.name)
        assertEquals(100 to 200, t.favourite?.let { it.mine to it.theirs })
        assertEquals(listOf("Unknown"), t.discover.map { it.name })
        assertEquals(listOf("Fresh"), t.tracks.map { it.name })
        assertEquals(listOf("Mine Only"), t.offer.map { it.name })
    }

    @Test
    fun nothingIsOfferedFromAPartialLibrary() {
        val t = FriendInsights.together(counts(mapOf("A" to 9)), listOf(LibraryItem("B", playCount = 1)), emptyList(), complete = false)
        assertTrue(t.offer.isEmpty())
    }
}
