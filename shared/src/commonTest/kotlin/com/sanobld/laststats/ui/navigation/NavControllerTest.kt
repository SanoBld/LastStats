package com.sanobld.laststats.ui.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavControllerTest {
    @Test
    fun pushThenPopClosesTopPage() {
        val nav = NavController()
        nav.push("a") {}
        nav.push("b") {}
        assertTrue(nav.canPop)
        assertTrue(nav.pop())
        assertTrue(nav.stack.last().closing)
        assertTrue(nav.canPop)
        assertTrue(nav.pop())
        assertFalse(nav.canPop)
        assertFalse(nav.pop())
    }

    @Test
    fun samePageIsNotPushedTwiceInARow() {
        val nav = NavController()
        nav.push("a") {}
        nav.push("a") {}
        assertEquals(1, nav.stack.size)
    }

    @Test
    fun removeDropsOnlyThatPage() {
        val nav = NavController()
        nav.push("a") {}
        nav.push("b") {}
        val first = nav.stack.first().id
        nav.remove(first)
        assertEquals(listOf("b"), nav.stack.map { it.route.key })
    }

    @Test
    fun selectingATabClosesEveryPage() {
        val nav = NavController()
        nav.push("a") {}
        nav.selectTab(AppTab.Charts)
        assertEquals(AppTab.Charts.ordinal, nav.selectedTab)
        assertFalse(nav.canPop)
    }

    @Test
    fun tabIndexIsClamped() {
        val nav = NavController(startTab = 99)
        assertEquals(AppTab.entries.size - 1, nav.selectedTab)
        nav.selectTab(-3)
        assertEquals(0, nav.selectedTab)
    }
}
