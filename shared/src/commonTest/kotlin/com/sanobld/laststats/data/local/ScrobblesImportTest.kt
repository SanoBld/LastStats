package com.sanobld.laststats.data.local

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class ScrobblesImportTest {
    private fun s(ts: Long, track: String = "T$ts", artist: String = "A") = Scrobble(ts, track, artist, "")

    @Test
    fun playInBothIsKeptOnce() {
        val out = ScrobblesStore.mergeImported(listOf(s(10), s(20)), listOf(s(20), s(30)))
        assertEquals(listOf(10L, 20L, 30L), out.map { it.ts })
    }

    @Test
    fun twoTracksAtTheSameSecondAreBothKept() {
        val out = ScrobblesStore.mergeImported(listOf(s(10, "One")), listOf(s(10, "Two")))
        assertEquals(listOf("One", "Two"), out.map { it.track })
    }

    @Test
    fun copyWithNamesReplacesOneWithout() {
        val out = ScrobblesStore.mergeImported(listOf(s(10, "", "")), listOf(s(10, "Song", "Band")))
        assertEquals(listOf("Song"), out.map { it.track })
        // and a copy without names never adds a second play next to a named one
        val back = ScrobblesStore.mergeImported(listOf(s(10, "Song", "Band")), listOf(s(10, "", "")))
        assertEquals(listOf("Song"), back.map { it.track })
    }

    @Test
    fun websiteRowsAreRead() {
        // The website writes [ts, track, artist, album], with null when a service gave no album
        val year = Json.parseToJsonElement("""{"v":2,"ts":1,"ok":true,"data":[[1704067200,"Song","Band",null],[1704067300,"B","C",""]]}""")
        val rows = year.jsonObject["data"]!!.jsonArray.mapNotNull { Scrobble.fromJsonArray(it) }
        assertEquals(listOf(Scrobble(1704067200, "Song", "Band", ""), Scrobble(1704067300, "B", "C", "")), rows)
    }
}
