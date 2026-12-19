package com.sanobld.laststats.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ScrollbarTest {
    @Test
    fun noBarWhenEverythingFits() {
        assertNull(scrollbarMetrics(contentSize = 500, viewportSize = 800, scrollOffset = 0, trackLength = 800f, minThumbLength = 32f))
    }

    @Test
    fun thumbFollowsTheScroll() {
        val top = assertNotNull(scrollbarMetrics(4000, 1000, 0, 1000f, 32f))
        assertEquals(250f, top.thumbLength)
        assertEquals(0f, top.thumbOffset)
        val end = assertNotNull(scrollbarMetrics(4000, 1000, 3000, 1000f, 32f))
        assertEquals(750f, end.thumbOffset)
    }

    @Test
    fun longListsKeepAThumbYouCanGrab() {
        val m = assertNotNull(scrollbarMetrics(1_000_000, 1000, 0, 1000f, 32f))
        assertEquals(32f, m.thumbLength)
    }

    @Test
    fun dragStaysInsideTheList() {
        assertEquals(0f, scrollbarDragTarget(100f, -500f, 3000f, 750f))
        assertEquals(3000f, scrollbarDragTarget(2900f, 500f, 3000f, 750f))
        assertEquals(400f, scrollbarDragTarget(0f, 100f, 3000f, 750f))
    }

    @Test
    fun scrollPositionMapsToAnItem() {
        assertEquals(0 to 0, scrollbarScrollPosition(0f, 3000f, 40, 4000))
        assertEquals(39 to 0, scrollbarScrollPosition(3000f, 3000f, 40, 4000))
        assertEquals(15 to 50, scrollbarScrollPosition(1550f, 3000f, 40, 4000))
    }
}
