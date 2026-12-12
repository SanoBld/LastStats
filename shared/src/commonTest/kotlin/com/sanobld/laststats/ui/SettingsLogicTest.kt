package com.sanobld.laststats.ui

import com.sanobld.laststats.ui.screens.settings.SettingsLogic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsLogicTest {
    @Test
    fun foldRemovesAccents() {
        assertEquals("eco batterie", SettingsLogic.fold("Éco Batterie"))
        assertEquals("coeur", SettingsLogic.fold("cœur"))
    }

    @Test
    fun emptyQueryMatchesAll() {
        assertTrue(SettingsLogic.matches("  ", listOf("x")))
    }

    @Test
    fun everyWordMustBeFound() {
        val hay = listOf("Theme", "Dark mode")
        assertTrue(SettingsLogic.matches("dark theme", hay))
        assertFalse(SettingsLogic.matches("dark cache", hay))
    }

    @Test
    fun longEntryInsideQueryMatches() {
        assertTrue(SettingsLogic.matches("mode batterie svp", listOf("batterie")))
    }

    @Test
    fun sectionOrderIsCleaned() {
        assertEquals(SettingsLogic.DefaultSectionOrder, SettingsLogic.migrateSectionOrder(null))
        assertEquals(
            listOf("friends", "stats", "discover", "recent", "chart"),
            SettingsLogic.migrateSectionOrder(listOf("friends", "bogus", "stats", "friends")),
        )
    }

    @Test
    fun moveKeepsOtherItems() {
        assertEquals(listOf("b", "a", "c"), SettingsLogic.move(listOf("a", "b", "c"), 0, 1))
        assertEquals(listOf("a", "b", "c"), SettingsLogic.move(listOf("a", "b", "c"), 0, 9))
    }

    @Test
    fun platformCountReadsList() {
        assertEquals(0, SettingsLogic.platformCount(""))
        assertEquals(0, SettingsLogic.platformCount("all"))
        assertEquals(2, SettingsLogic.platformCount("spotify,ytmusic"))
    }

    @Test
    fun themeKeyDefaultsToSystem() {
        assertEquals("system", SettingsLogic.themeKey("whatever"))
        assertEquals("dark", SettingsLogic.themeKey("dark"))
    }

    @Test
    fun longDateUsesMonthNames() {
        val months = listOf("", "Jan", "Feb", "Mar")
        assertEquals("5 Mar 2026", SettingsLogic.longDate(2026, 3, 5, months))
        assertEquals("5  2026", SettingsLogic.longDate(2026, 9, 5, months))
    }

    @Test
    fun releaseFilterWorks() {
        assertTrue(SettingsLogic.releaseVisible("all", true, "5.0.0-beta", "", ""))
        assertFalse(SettingsLogic.releaseVisible("official", true, "5.0.0-beta", "", ""))
        assertFalse(SettingsLogic.releaseVisible("beta", false, "5.0.0", "", ""))
        assertTrue(SettingsLogic.releaseVisible("all", false, "5.0.0", "Fixed the Charts page", "charts"))
        assertFalse(SettingsLogic.releaseVisible("all", false, "5.0.0", "x", "zzz"))
    }

    @Test
    fun keywordInsideAWordIsNoMatch() {
        assertFalse(SettingsLogic.matches("rapide", listOf("api")))
        assertTrue(SettingsLogic.matchesText("barre onglets", "Style de la barre d'onglets"))
        assertFalse(SettingsLogic.matchesText("x", "Style"))
    }
}
