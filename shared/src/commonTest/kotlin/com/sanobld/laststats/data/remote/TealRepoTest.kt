package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TealRepoTest {
    @Test
    fun cleanAcceptsWhatPeoplePaste() {
        assertEquals("name.bsky.social", TealRepo.clean(" @Name.bsky.social "))
        assertEquals("name.bsky.social", TealRepo.clean("name"))
        assertEquals("example.com", TealRepo.clean("https://bsky.app/profile/example.com/"))
        assertEquals("did:plc:abc", TealRepo.clean("at://did:plc:abc"))
        assertEquals("", TealRepo.clean("  "))
    }

    @Test
    fun parseReadsBothWaysOfNamingArtists() {
        val new = TealRepo.parse(
            parseJson("""{"trackName":"Song","playedTime":"2026-01-02T03:04:05Z","artists":[{"artistName":"A"},{"artistName":"B"}],"releaseName":"Album","duration":200,"releaseMbId":"mbid:x"}"""),
        )!!
        assertEquals("A, B", new.artist)
        assertEquals("Album", new.album)
        assertEquals(200, new.duration)
        assertEquals("x", new.releaseMbid)
        val old = TealRepo.parse(parseJson("""{"trackName":"Song","playedTime":"2026-01-02T03:04:05Z","artistNames":["C"]}"""))!!
        assertEquals("C", old.artist)
    }

    @Test
    fun parseDropsRecordsWithoutTitleOrDate() {
        assertNull(TealRepo.parse(parseJson("""{"playedTime":"2026-01-02T03:04:05Z"}""")))
        assertNull(TealRepo.parse(parseJson("""{"trackName":"Song"}""")))
    }
}
