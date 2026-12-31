package com.sanobld.laststats.data.remote

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WikiBioServiceTest {
    @Test
    fun genreWithTheSameWordIsNotTheArtist() {
        assertFalse(WikiBioService.isArtistPage("Future", "Future garage", "Future garage is a genre of electronic music."))
        assertFalse(WikiBioService.isArtistPage("Future", "Future", "The future is the time after the past and present."))
        assertFalse(WikiBioService.isArtistPage("Europe", "Europe", "Europe is a continent located entirely in the Northern Hemisphere. It is bordered by the Arctic Ocean."))
    }

    @Test
    fun musiciansAreRecognised() {
        assertTrue(WikiBioService.isArtistPage("Future", "Future (rapper)", "Nayvadius DeMun Wilburn, known professionally as Future, is an American rapper."))
        assertTrue(WikiBioService.isArtistPage("Air", "Air (French band)", "Air is a French music duo from Versailles."))
        assertTrue(WikiBioService.isArtistPage("Beatles", "The Beatles", "The Beatles were an English rock band formed in Liverpool in 1960."))
        assertTrue(WikiBioService.isArtistPage("Angèle", "Angèle", "Angèle Van Laeken, dite Angèle, est une chanteuse belge."))
        assertTrue(WikiBioService.isArtistPage("YOASOBI", "YOASOBI", "YOASOBIは、日本の音楽ユニット。"))
    }
}
