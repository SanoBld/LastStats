package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.asItems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Reading of the answers behind the artist and track pages (photos, audience, credits). */
class PosterInfoTest {
    @Test
    fun audienceNumbersAreRead() {
        assertEquals(7_460_000, ArtistAboutService.audienceCount("7.46M subscribers"))
        assertEquals(5_432_100_000, ArtistAboutService.audienceCount("5,432,100,000 views"))
        assertEquals(912_000, ArtistAboutService.audienceCount("912K monthly audience"))
        assertEquals(1_200_000_000, ArtistAboutService.audienceCount("1.2B"))
        assertEquals(35, ArtistAboutService.audienceCount("35 monthly audience"))
        assertEquals(0, ArtistAboutService.audienceCount("No views"))
    }

    @Test
    fun lastFmGalleryGivesFullSizePhotosOnce() {
        val a = "0123456789abcdef0123456789abcdef"
        val star = "2a96cbd8b46e442fc41c2b86b821562f"
        fun item(id: String) = "<li class=\"image-list-item-wrapper\">\n<a class=\"image-list-item\" href=\"#\">\n" +
            "<img src=\"https://lastfm.freetls.fastly.net/i/u/avatar170s/$id\" alt=\"\"></a></li>"
        val photos = ArtistAboutService.parseLastFmGallery(item(a) + item(star) + item(a), "https://www.last.fm/music/GIMS/+images")
        assertEquals(1, photos.size)
        assertEquals("https://lastfm.freetls.fastly.net/i/u/ar0/$a", photos[0].url)
        assertEquals("https://www.last.fm/music/GIMS/+images/$a", photos[0].pageUrl)
    }

    @Test
    fun youTubeArtistPageIsRead() {
        val page = parseJson(
            """{"header":{"musicImmersiveHeaderRenderer":{"monthlyListenerCount":{"runs":[{"text":"4.5M monthly audience"}]},
            "subscriptionButton":{"subscribeButtonRenderer":{"subscriberCountText":{"runs":[{"text":"7.4M"}]}}}}},
            "contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[
            {"musicShelfRenderer":{}},{"musicDescriptionShelfRenderer":{"subheader":{"runs":[{"text":"5,100,200,300 views"}]}}}]}}}}]}}}""",
        )
        val a = ArtistAboutService.parseYtArtist(page)
        assertEquals(4_500_000, a.monthlyAudience)
        assertEquals(7_400_000, a.subscribers)
        assertEquals(5_100_200_300, a.totalViews)
        assertEquals(ArtistAbout(), ArtistAboutService.parseYtArtist(null))
    }

    @Test
    fun latestReleaseIgnoresMissingDates() {
        val list = parseJson(
            """[{"title":"Old","release_date":"2013-05-20","record_type":"album"},{"title":"None","release_date":"0000-00-00"},
            {"title":"New","release_date":"2026-12-17","record_type":"single"}]""",
        ).asItems()
        assertEquals("New", ArtistAboutService.latestRelease(list)?.title)
        assertNull(ArtistAboutService.latestRelease(emptyList()))
    }

    // As answered by MusicBrainz for "Stronger" (shortened)
    private val stronger = """{"relations":[
        {"type":"producer","direction":"backward","attributes":[],"artist":{"name":"Ye"}},
        {"type":"producer","direction":"backward","attributes":["co"],"artist":{"name":"Mike Dean"}},
        {"type":"producer","direction":"backward","attributes":["additional"],"artist":{"name":"Mike Dean"}},
        {"type":"mix","direction":"backward","attributes":[],"artist":{"name":"Manny Marroquin"}},
        {"type":"mix","direction":"backward","attributes":["assistant"],"artist":{"name":"Someone"}},
        {"type":"instrument","direction":"backward","attributes":["guitar","keyboard"],"artist":{"name":"Mike Dean"}},
        {"type":"instrument","direction":"backward","attributes":["keyboard"],"artist":{"name":"Mike Dean"}},
        {"type":"samples material","direction":"backward","recording":{"title":"Other","artist-credit":[{"name":"X"}]}},
        {"type":"samples material","direction":"forward","recording":{"title":"Harder, Better, Faster, Stronger","artist-credit":[{"name":"Daft Punk","joinphrase":""}]}},
        {"type":"performance","direction":"forward","work":{"title":"Stronger","relations":[
            {"type":"writer","artist":{"name":"Ye"}},{"type":"writer","artist":{"name":"Thomas Bangalter"}},{"type":"based on","work":{"title":"Cola Bottle Baby"}}]}}]}"""

    @Test
    fun creditsAreGroupedByRole() {
        val c = TrackCreditsService.withCredits(TrackCredits(popularity = 64), parseJson(stronger), "id")
        assertEquals(64, c.popularity)
        assertEquals(listOf("Ye", "Thomas Bangalter"), c.writers)
        assertEquals(listOf("Ye", "Mike Dean"), c.producers)
        assertEquals(listOf("Manny Marroquin"), c.mixers)
        assertEquals(listOf("Mike Dean" to "guitar, keyboard"), c.musicians)
        assertEquals(listOf(SampledTrack("Harder, Better, Faster, Stronger", "Daft Punk")), c.samples)
    }

    @Test
    fun recordingOfAnotherSongIsRefused() {
        // One ISRC really is given to these two songs on MusicBrainz
        val list = parseJson(
            """{"recordings":[{"id":"b","title":"Hard Work","first-release-date":"2005","artist-credit":[{"name":"Yelawolf"}]},
            {"id":"a","title":"Harder, Better, Faster, Stronger","first-release-date":"2001-02-26","artist-credit":[{"name":"Daft Punk"}]}]}""",
        ).path("recordings").asItems()
        assertEquals("a", TrackCreditsService.pickRecording(list, "Harder, Better, Faster, Stronger", "Daft Punk"))
        assertNull(TrackCreditsService.pickRecording(list, "One More Time", "Daft Punk"))
    }
}
