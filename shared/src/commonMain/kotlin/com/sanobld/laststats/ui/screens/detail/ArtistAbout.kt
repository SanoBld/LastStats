package com.sanobld.laststats.ui.screens.detail

import androidx.compose.animation.animateContentSize
import com.sanobld.laststats.ui.components.imageAppear
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.CarouselDefaults
import androidx.compose.material3.carousel.HorizontalCenteredHeroCarousel
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.ArtistPhoto
import com.sanobld.laststats.ui.components.CarouselCaption
import com.sanobld.laststats.ui.components.CarouselCover
import com.sanobld.laststats.ui.components.M3BrowseCarousel
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3PressRow
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.components.NetImageState
import com.sanobld.laststats.ui.components.PageScaffold
import com.sanobld.laststats.ui.components.rememberNetImage
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.ArtworkThemed
import com.sanobld.laststats.ui.theme.m3Clickable

// The card, the gallery and the order of the page follow Metrolist's "About the artist"
// (ArtistScreen.ArtistAboutCard and AboutArtistContent, GPL-3.0, Copyright (C) 2026 Metrolist Project).

private val CardShape = RoundedCornerShape(28.dp)
private val PhotoShape = RoundedCornerShape(24.dp)
private const val GALLERY_RATIO = 0.86f
/** Past this width, the page spreads out. */
private val WIDE = 700.dp

/** The photos to show: those found, or the picture of the page alone while there is none. */
internal fun galleryOf(model: DetailModel, image: String): List<ArtistPhoto> =
    model.about.photos.ifEmpty { if (image.isEmpty()) emptyList() else listOf(ArtistPhoto(image, "")) }

/** Opens the "About" page of the artist, in the colours of its picture like the page under it. */
internal fun openArtistAbout(model: DetailModel, image: String, nav: NavController) {
    nav.push("detail:about:${model.name}") { ArtworkThemed(image) { ArtistAboutPage(model, image, it) } }
}

/** A photo that fills its box, a calm tile while it loads or when it fails. */
@Composable
internal fun Photo(url: String, maxPx: Int, modifier: Modifier, alignment: Alignment = Alignment.Center) {
    val state = rememberNetImage(url, maxPx)
    if (state is NetImageState.Ready) {
        Image(state.bitmap, null, modifier.clipToBounds().imageAppear(), alignment = alignment, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh))
    }
}

/** "About" on the artist page: a large photo, the audience and the first lines of the biography. A tap opens it all. */
@Composable
internal fun ArtistAboutCard(model: DetailModel, image: String, onOpen: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val bio = model.shownBio
    // Another photo than the one already at the top of the page, when there is one
    val photo = model.about.photos.map { it.url }.let { all -> all.firstOrNull { it != image } ?: image }
    if (bio.isEmpty() && model.about.photos.isEmpty()) return
    SectionHeader(tx("dt_about"))
    BoxWithConstraints(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth()
            .m3Clickable(onOpen, shape = CardShape)
            .clip(CardShape).background(s.surfaceContainer),
    ) {
        if (maxWidth > WIDE && photo.isNotEmpty()) {
            // Wide screen: the photo beside the text. Stretched over the whole width, it cut the faces.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Photo(photo, 1200, Modifier.width(360.dp).height(400.dp), BiasAlignment(0f, -0.44f))
                AboutSummary(model, bio, lines = 9, Modifier.weight(1f).padding(horizontal = 32.dp, vertical = 24.dp))
            }
        } else {
            if (photo.isNotEmpty()) {
                Photo(photo, 1200, Modifier.fillMaxWidth().height(400.dp), BiasAlignment(0f, -0.44f))
                // The photo melts into the card so the text under it stays readable on any picture
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            0.25f to s.surfaceContainer.copy(alpha = 0f), 0.62f to s.surfaceContainer.copy(alpha = 0.82f), 1f to s.surfaceContainer,
                        ),
                    ),
                )
            }
            AboutSummary(
                model, bio, lines = 4,
                Modifier.align(Alignment.BottomStart).padding(horizontal = 24.dp, vertical = 22.dp),
            )
        }
    }
}

/** Name, audience and the first lines of the biography, with the arrow that says there is more. */
@Composable
private fun AboutSummary(model: DetailModel, bio: String, lines: Int, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                model.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black,
                color = s.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val audience = when {
                model.about.monthlyAudience > 0 -> tx("dt_monthly_n", mapOf("n" to fmtCompact(model.about.monthlyAudience)))
                model.about.fans > 0 -> tx("dt_fans_n", mapOf("n" to fmtCompact(model.about.fans)))
                else -> ""
            }
            if (audience.isNotEmpty()) Text(audience, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = s.primary)
            if (bio.isNotEmpty()) {
                FadingText(bio, Modifier.animateContentSize()) { shown ->
                    Text(
                        shown, style = MaterialTheme.typography.bodyMedium, lineHeight = 21.sp,
                        color = s.onSurfaceVariant, maxLines = lines, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, tx("dt_about"), Modifier.padding(bottom = 2.dp).size(28.dp), tint = s.primary)
    }
}

/** Everything about the artist: photos, audience, genres, biography, facts and similar artists. */
@Composable
internal fun ArtistAboutPage(model: DetailModel, image: String, nav: NavController) {
    PageScaffold(title = model.name, onBack = { nav.pop() }) { inner ->
        Box(Modifier.fillMaxSize().padding(top = inner.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                val photos = galleryOf(model, image)
                if (photos.isNotEmpty()) {
                    Gallery(photos) { i ->
                        nav.push("viewer:photos:${model.name}") { ArtworkThemed(image) { ArtistPhotosPage(photos, i, it) } }
                    }
                }
                AudienceGrid(model)
                GenreChips(model.tags)
                if (model.bio.isNotEmpty()) BioCard(model)
                ArtistFacts(model)
                SimilarArtists(model)
                val from = (listOf(if (com.sanobld.laststats.core.DataSource.lb) "ListenBrainz" else "Last.fm") + model.about.sources).distinct()
                Text(
                    tx("ui_source", mapOf("source" to from.joinToString(" · "))) + "\n" + tx("src_rights"),
                    Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.navigationBarsPadding().height(24.dp))
            }
        }
    }
}

/** One photo in the middle and a slice of its neighbours on each side (Metrolist's centred hero carousel). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Gallery(photos: List<ArtistPhoto>, onOpen: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
        val small = 32.dp
        val gap = 10.dp
        val peek = 32.dp + (small + gap) * 2
        val focused = minOf(maxWidth - peek, 440.dp)
        if (photos.size == 1) {
            Photo(
                photos[0].url, 1200,
                Modifier.width(focused).aspectRatio(GALLERY_RATIO).m3Clickable({ onOpen(0) }, shape = PhotoShape).clip(PhotoShape),
            )
        } else if (maxWidth > WIDE) {
            // Wide screen: several photos side by side over the whole width.
            val state = rememberCarouselState { photos.size }
            HorizontalMultiBrowseCarousel(
                state = state,
                preferredItemWidth = 360.dp,
                modifier = Modifier.fillMaxWidth().height(440.dp),
                contentPadding = PaddingValues(horizontal = 16.dp), itemSpacing = gap,
            ) { i ->
                Box(Modifier.fillMaxSize().maskClip(PhotoShape).clickable { onOpen(i) }) {
                    Photo(photos[i].url, 1200, Modifier.fillMaxSize(), BiasAlignment(0f, -0.44f))
                }
            }
        } else {
            val state = rememberCarouselState { photos.size }
            HorizontalCenteredHeroCarousel(
                state = state,
                modifier = Modifier.width(focused + peek).height(focused / GALLERY_RATIO),
                minSmallItemWidth = small, maxSmallItemWidth = small,
                contentPadding = PaddingValues(horizontal = 16.dp), itemSpacing = gap,
                flingBehavior = CarouselDefaults.singleAdvanceFlingBehavior(state),
            ) { i ->
                Box(Modifier.fillMaxSize().maskClip(PhotoShape).clickable { onOpen(i) }) {
                    Photo(photos[i].url, 1200, Modifier.fillMaxSize())
                }
            }
        }
    }
}

/** Like fmtCompact, with billions: the views of a channel often go past a thousand millions. */
private fun fmtAudience(n: Long): String {
    if (n < 1_000_000_000) return fmtCompact(n)
    val tenths = n / 100_000_000
    return "${tenths / 10}.${tenths % 10}" + tx("dt_billion")
}

/** The big numbers, two per row: who listens on Last.fm, YouTube Music and Deezer. */
@Composable
private fun AudienceGrid(model: DetailModel) {
    val a = model.about
    val cells = listOf(
        model.globalListeners to L.detailGlobalListeners,
        model.globalPlays to L.detailGlobalPlays,
        a.monthlyAudience to tx("dt_monthly"),
        a.totalViews to tx("dt_views"),
        a.fans to tx("dt_fans"),
        a.subscribers to tx("dt_subscribers"),
        model.userPlays.toLong() to L.detailUserPlays,
    ).filter { it.first > 0 }
    if (cells.isEmpty()) return
    Appear {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Two numbers a row on a phone, more when there is room
        BoxWithConstraints {
            val perRow = if (maxWidth > WIDE) 4 else 2
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for (row in cells.chunked(perRow)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        for ((n, label) in row) {
                            Column(Modifier.weight(1f)) {
                                Text(fmtAudience(n), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = s.primary, maxLines = 1)
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenreChips(tags: List<String>) {
    if (tags.isEmpty()) return
    Appear {
    val s = MaterialTheme.colorScheme
    FlowRow(
        Modifier.padding(horizontal = 16.dp).padding(top = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (t in tags) {
            Text(
                t, style = MaterialTheme.typography.labelLarge, color = s.onSecondaryContainer,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(s.secondaryContainer).padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
    }
}

/** Artists people also listen to, as a carousel of pictures. A tap opens their page. */
@Composable
internal fun SimilarArtists(model: DetailModel) {
    val list = model.about.similar
    if (list.isEmpty()) return
    Appear {
    val s = MaterialTheme.colorScheme
    SectionHeader(tx("dt_similar"))
    M3BrowseCarousel(list, itemWidth = 132.dp) { a, _ ->
        // Artists without a picture (the Last.fm list gives none) are looked up like everywhere else
        val url = com.sanobld.laststats.ui.components.rememberResolvedImage("artists", a.name, a.name, a.image).value
        Column(Modifier.clickable { DetailLauncher.open("artists", a.name, "") }) {
            CarouselCover(url)
            CarouselCaption {
                Text(a.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = s.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    }
}

/** The photos one by one on the whole screen, swiped sideways. */
@Composable
internal fun ArtistPhotosPage(photos: List<ArtistPhoto>, start: Int, nav: NavController) {
    val s = MaterialTheme.colorScheme
    val pager = rememberPagerState(start.coerceIn(photos.indices)) { photos.size }
    val current = photos[pager.currentPage.coerceIn(photos.indices)]
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize(), pageSpacing = 16.dp) { i ->
            val state = rememberNetImage(photos[i].url, 2000)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (state is NetImageState.Ready) {
                    Image(state.bitmap, null, Modifier.fillMaxSize().imageAppear(), contentScale = ContentScale.Fit)
                } else if (state is NetImageState.Loading) {
                    com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 56.dp)
                }
            }
        }
        val hasPage = current.pageUrl.isNotEmpty()
        M3PressRow(Modifier.statusBarsPadding().padding(top = 8.dp, start = 16.dp), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp) {
            M3TonalButton(
                onClick = { nav.pop() }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                radius = if (hasPage) M3Corners(24.dp, 8.dp, 8.dp, 24.dp) else M3Corners.all(24.dp),
                padding = PaddingValues(0.dp), color = s.secondaryContainer,
            ) { Icon(Icons.Rounded.Close, tx("svc_back"), Modifier.align(Alignment.Center).size(24.dp), tint = s.onSecondaryContainer) }
            if (hasPage) {
                M3TonalButton(
                    onClick = { M3Overlay.openUrl(current.pageUrl) }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                    radius = M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                    padding = PaddingValues(0.dp), color = s.secondaryContainer,
                ) { Icon(Icons.Rounded.OpenInNew, current.source, Modifier.align(Alignment.Center).size(22.dp), tint = s.onSecondaryContainer) }
            }
        }
        val place = listOfNotNull("${pager.currentPage + 1} / ${photos.size}".takeIf { photos.size > 1 }, current.source.takeIf { it.isNotEmpty() })
        if (place.isNotEmpty()) {
            Text(
                place.joinToString(" · "), color = Color.White, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}
