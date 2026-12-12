package com.sanobld.laststats.ui

import com.sanobld.laststats.ui.screens.detail.cleanBio
import com.sanobld.laststats.ui.screens.detail.encodeUrl
import com.sanobld.laststats.ui.screens.detail.lastFmUrl
import com.sanobld.laststats.ui.screens.detail.shoutboxUrl
import com.sanobld.laststats.ui.screens.folders.lastEmoji
import kotlin.test.Test
import kotlin.test.assertEquals

class DetailHelpersTest {
    @Test
    fun encodesSpacesAndAccents() {
        assertEquals("Daft%20Punk", encodeUrl("Daft Punk"))
        assertEquals("%C3%A9t%C3%A9", encodeUrl("été"))
        assertEquals("a-b_c.d~e", encodeUrl("a-b_c.d~e"))
    }

    @Test
    fun buildsLastFmUrls() {
        assertEquals("https://www.last.fm/music/Muse", lastFmUrl("artists", "Muse", ""))
        assertEquals("https://www.last.fm/music/Muse/Absolution", lastFmUrl("albums", "Absolution", "Muse"))
        assertEquals("https://www.last.fm/music/Muse/_/Hysteria", lastFmUrl("tracks", "Hysteria", "Muse"))
        assertEquals("https://www.last.fm/music/Muse/+shoutbox", shoutboxUrl("artists", "Muse", ""))
    }

    @Test
    fun cleansLastFmBio() {
        val raw = "Muse are a band.  <a href=\"https://www.last.fm/music/Muse\">Read more on Last.fm</a>"
        assertEquals("Muse are a band.", cleanBio(raw))
        assertEquals("", cleanBio("  "))
    }

    @Test
    fun keepsTheLastEmoji() {
        assertEquals("", lastEmoji(""))
        assertEquals("b", lastEmoji("ab"))
        assertEquals("🎉", lastEmoji("🔥🎉"))
        assertEquals("❤️", lastEmoji("⭐❤️"))
    }
}
