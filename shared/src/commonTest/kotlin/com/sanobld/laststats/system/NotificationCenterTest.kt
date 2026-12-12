package com.sanobld.laststats.system

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NotificationCenterTest {

    @Test
    fun fmt_groupsThousands() {
        assertEquals("0", NotificationCenter.fmt(0))
        assertEquals("999", NotificationCenter.fmt(999))
        assertEquals("1,000", NotificationCenter.fmt(1_000))
        assertEquals("12,345", NotificationCenter.fmt(12_345))
        assertEquals("1,234,567", NotificationCenter.fmt(1_234_567))
    }

    @Test
    fun payload_emptyOrBrokenGivesNull() {
        assertNull(NotificationCenter.decodePayload(null))
        assertNull(NotificationCenter.decodePayload(""))
        assertNull(NotificationCenter.decodePayload("{bad"))
    }

    @Test
    fun payload_simpleRoundTrip() {
        val data = NotificationCenter.decodePayload(NotificationCenter.simplePayload("install", "/cache/update/update.apk"))
        assertNotNull(data)
        assertEquals("install", data["type"])
        assertEquals("/cache/update/update.apk", data["path"])
        assertEquals("", data["title"])
    }

    @Test
    fun payload_oldFormatIsAnUpdateAddress() {
        val data = NotificationCenter.decodePayload("https://example.com/app.apk")
        assertNotNull(data)
        assertEquals("update", data["type"])
        assertEquals("https://example.com/app.apk", data["url"])
    }

    @Test
    fun markdown_marksAreRemoved() {
        assertEquals("Bold and code", NotificationCenter.plainMarkdown("**Bold** and `code`"))
        assertEquals("gone", NotificationCenter.plainMarkdown("~~gone~~"))
    }

    @Test
    fun markdown_linksAndImagesKeepTheirText() {
        assertEquals("link and img", NotificationCenter.plainMarkdown("[link](http://a.b) and ![img](x.png)"))
    }

    @Test
    fun markdown_leadingMarkersAreRemoved() {
        assertEquals("Title\nitem\nquote", NotificationCenter.plainMarkdown("# Title\n- item\n> quote"))
    }

    @Test
    fun news_idIsStableAndInItsRange() {
        val a = NotifId.news("abc")
        assertEquals(a, NotifId.news("abc"))
        assertTrue(a >= 1000)
    }

    @Test
    fun actions_areFoundById() {
        assertEquals(NotifAction.MarkRead, NotifAction.of("mark_read"))
        assertEquals(NotifAction.Install, NotifAction.of("install"))
        assertNull(NotifAction.of("nope"))
        assertNull(NotifAction.of(null))
    }
}
