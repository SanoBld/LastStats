package com.sanobld.laststats.data

import com.sanobld.laststats.data.remote.QrLinkService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QrLinkServiceTest {
    @Test
    fun readsTheAppLink() {
        assertEquals("noham", QrLinkService.usernameFromScan("laststats://profile/noham"))
    }

    @Test
    fun readsLastFmAndListenBrainzLinks() {
        assertEquals("noham", QrLinkService.usernameFromScan("https://www.last.fm/user/noham"))
        assertEquals("noham", QrLinkService.usernameFromScan("http://last.fm/user/noham/library"))
        assertEquals("noham", QrLinkService.usernameFromScan("https://listenbrainz.org/user/noham/"))
        assertEquals("noham", QrLinkService.usernameFromScan("https://api.listenbrainz.org/user/noham"))
    }

    @Test
    fun decodesPercentEscapes() {
        assertEquals("a b", QrLinkService.usernameFromScan("laststats://profile/a%20b"))
        assertEquals("é", QrLinkService.usernameFromScan("laststats://profile/%C3%A9"))
    }

    @Test
    fun ignoresSpacesAroundTheText() {
        assertEquals("noham", QrLinkService.usernameFromScan("  laststats://profile/noham \n"))
    }

    @Test
    fun rejectsOtherText() {
        assertNull(QrLinkService.usernameFromScan(""))
        assertNull(QrLinkService.usernameFromScan("hello"))
        assertNull(QrLinkService.usernameFromScan("https://example.com/user/noham"))
    }

    @Test
    fun appLinkReadsBackToTheSameName() {
        for (name in listOf("noham", "a b", "x_y-z", "é")) {
            assertEquals(name, QrLinkService.usernameFromScan(QrLinkService.appLink(name)))
        }
    }
}
