package com.sanobld.laststats.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MovieEasterEggTest {

    @Test
    fun carsTrackByTitleAndArtist() {
        assertEquals(MovieEasterEgg.CARS, movieEasterEgg("Real Gone", "Sheryl Crow"))
    }

    @Test
    fun artistMustMatch() {
        assertNull(movieEasterEgg("Real Gone", "Someone Else"))
    }

    @Test
    fun brackets_areIgnoredInTitles() {
        assertEquals(MovieEasterEgg.CARS, movieEasterEgg("Real Gone (From \"Cars\")", "Sheryl Crow"))
    }

    @Test
    fun dragonTrack() {
        assertEquals(MovieEasterEgg.DRAGON, movieEasterEgg("Test Drive", "John Powell"))
        assertEquals(MovieEasterEgg.DRAGON, movieEasterEgg("Where No One Goes", "Jonsi"))
    }

    @Test
    fun walleTrack() {
        assertEquals(MovieEasterEgg.WALLE, movieEasterEgg("Down to Earth", "Peter Gabriel"))
    }

    @Test
    fun accentedArtistMatches() {
        assertEquals(MovieEasterEgg.CARS, movieEasterEgg("Mon cœur fait vroum", "Bénabar"))
    }

    @Test
    fun albumDecidesFirst() {
        assertEquals(MovieEasterEgg.CARS, movieEasterEgg("Anything", "Anyone", "Cars (Original Motion Picture Soundtrack)"))
        assertEquals(MovieEasterEgg.DRAGON, movieEasterEgg("Anything", "Anyone", "How to Train Your Dragon"))
        assertEquals(MovieEasterEgg.WALLE, movieEasterEgg("Anything", "Anyone", "WALL·E"))
    }

    @Test
    fun carsAlbumNeedsSoundtrackWord() {
        assertNull(movieEasterEgg("Anything", "Anyone", "Cars"))
    }

    @Test
    fun plainTrackIsNull() {
        assertNull(movieEasterEgg("Bohemian Rhapsody", "Queen"))
    }
}
