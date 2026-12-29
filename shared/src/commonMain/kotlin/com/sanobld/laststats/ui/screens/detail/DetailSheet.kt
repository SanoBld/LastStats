package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance
import com.sanobld.laststats.ui.theme.toShape
import com.sanobld.laststats.ui.theme.softBlur
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import kotlinx.coroutines.launch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.sanobld.laststats.ui.components.heroScrollMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.core.encodePng
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.AchievementsEngine
import com.sanobld.laststats.system.AppShare
import com.sanobld.laststats.ui.components.M3ActionRow
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3PillButton
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.components.MotionArtworkVideo
import com.sanobld.laststats.ui.components.NetImageState
import com.sanobld.laststats.ui.components.ShareCardFrame
import com.sanobld.laststats.ui.components.Tilt3DCard
import com.sanobld.laststats.ui.components.rememberNetImage
import com.sanobld.laststats.ui.components.rememberResolvedImage
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.delay

/** Sets the opener of [DetailLauncher] so every list in the app can open a detail page. */
@Composable
fun InstallDetailOpener(nav: NavController) {
    DisposableEffect(nav) {
        DetailLauncher.opener = { type, name, artist ->
            nav.push("detail:$type:$name:$artist") { DetailPage(type, name, artist, it) }
        }
        onDispose { DetailLauncher.opener = null }
    }
}

private fun typeLabel(type: String): String = when (type) {
    "artists" -> tx("ds_type_artist")
    "albums" -> tx("ds_type_album")
    else -> tx("ds_type_track")
}

/** The picture of the page, cropped to fill. Shows [fallback] while loading or when it fails. */
@Composable
internal fun FillImage(url: String, maxPx: Int, modifier: Modifier, fallback: @Composable () -> Unit) {
    val state = rememberNetImage(url, maxPx)
    if (state is NetImageState.Ready) {
        Image(state.bitmap, null, modifier, contentScale = ContentScale.Crop)
    } else {
        fallback()
    }
}

/**
 * Big picture at the top of a detail page. While it is looked up, a loading indicator; then the
 * picture comes in with a fade and a blur that clears (no sudden pop). No picture at all: the
 * type icon in a Material shape instead of an empty gradient.
 */
@Composable
internal fun HeroPicture(url: String, resolved: Boolean, type: String, modifier: Modifier, iconArea: Modifier, name: String = "") {
    val reduced = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    val state = if (url.isNotEmpty()) rememberNetImage(url, 1600) else NetImageState.Failed
    var shown by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    (state as? NetImageState.Ready)?.let { shown = it.bitmap }
    val bitmap = shown
    val k by androidx.compose.animation.core.animateFloatAsState(
        if (bitmap != null) 1f else 0f,
        androidx.compose.animation.core.tween(if (reduced) 150 else 750, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "hero",
    )
    val loading = bitmap == null && (!resolved || state is NetImageState.Loading)
    val s = MaterialTheme.colorScheme
    Box(modifier) {
        GradientFallback(Modifier.fillMaxSize())
        Box(iconArea, contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(
                visible = loading,
                enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(250, delayMillis = 250)),
                exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)),
            ) { com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 56.dp) }
            androidx.compose.animation.AnimatedVisibility(
                visible = !loading && bitmap == null,
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.8f),
                exit = androidx.compose.animation.fadeOut(),
            ) {
                com.sanobld.laststats.ui.components.M3CookieBadge(color = s.primary.copy(alpha = 0.16f), size = 120.dp) {
                    val letters = com.sanobld.laststats.ui.components.initialsOf(name)
                    if (letters.isNotEmpty()) {
                        Text(letters, color = s.primary, fontSize = 44.sp, fontWeight = FontWeight.Black)
                    } else Icon(
                        when (type) {
                            "artists" -> androidx.compose.material.icons.Icons.Rounded.Person
                            "albums" -> androidx.compose.material.icons.Icons.Rounded.Album
                            else -> androidx.compose.material.icons.Icons.Rounded.MusicNote
                        },
                        null, tint = s.primary, modifier = Modifier.size(52.dp),
                    )
                }
            }
        }
        if (bitmap != null) {
            Image(
                bitmap, null,
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = k
                    if (!reduced) {
                        val sc = 1.06f - 0.06f * k
                        scaleX = sc
                        scaleY = sc
                    }
                },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/** The card of a name without a picture: its initials on the colours of the app. */
@Composable
internal fun InitialsCover(name: String, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    Box(modifier, contentAlignment = Alignment.Center) {
        GradientFallback(Modifier.fillMaxSize())
        Text(com.sanobld.laststats.ui.components.initialsOf(name), color = s.onPrimaryContainer, fontSize = 96.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
internal fun GradientFallback(modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    Box(modifier.background(Brush.verticalGradient(listOf(s.primaryContainer, s.tertiaryContainer.copy(alpha = 0.6f)))))
}

/** Full page for an artist, an album or a track. [type] is "artists", "albums" or "tracks". */
@Composable
fun DetailPage(type: String, name: String, artist: String, nav: NavController) {
    val settings = AppContainer.instance.settings
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val scope = rememberCoroutineScope()
    val service = remember(username, apiKey, secret, sessionKey) { LastFmService(apiKey, username, secret, sessionKey) }
    val model = remember(type, name, artist, service) { DetailModel(type, name, artist, service, scope) }
    LaunchedEffect(model) { model.start() }
    DisposableEffect(model) { onDispose { model.releasePreview() } }
    LaunchedEffect(model.previewUrl) {
        if (model.previewUrl != null) {
            while (true) {
                // Nothing to follow while the app is hidden (the preview is paused then)
                com.sanobld.laststats.core.AppVisibility.awaitVisible()
                model.pollPreview()
                // Fast while it plays (progress ring), slow when it is idle.
                delay(if (model.previewPlaying || model.previewBuffering) 200 else 1000)
            }
        }
    }
    // Another page on top, or the app hidden: the preview stops instead of playing in the background.
    val pageActive = com.sanobld.laststats.ui.theme.LocalPageActive.current
    val appVisible by com.sanobld.laststats.core.AppVisibility.visible.collectAsState()
    LaunchedEffect(pageActive, appVisible, model.viewerOpen) {
        val shown = (pageActive || model.viewerOpen) && appVisible
        if (!shown && model.previewPlaying) model.togglePreview()
    }
    val imageStatus by com.sanobld.laststats.ui.components.rememberResolvedImageStatus(type, name, model.artist, model.infoImage)
    // A track without a picture of its own takes the cover of its album
    val albumCover = if (type == "tracks" && imageStatus.second && imageStatus.first.isEmpty() && model.album.isNotEmpty()) {
        rememberResolvedImage("albums", model.album, model.artist).value
    } else ""
    val image = imageStatus.first.ifEmpty { albumCover }
    LaunchedEffect(model, image) { model.shownImage = image }
    // The video and the lower cards wait for the opening animation to end, so it stays smooth
    val ready = com.sanobld.laststats.ui.theme.rememberPageReady()
    // Colours taken from the cover when "Colours from the artwork" is on
    com.sanobld.laststats.ui.theme.ArtworkThemed(image) {
    val s = MaterialTheme.colorScheme
    val favorites = AppContainer.instance.state.favoritesEnabled

    BoxWithConstraints(Modifier.fillMaxSize().background(s.surface)) {
        val imgH: Dp = if (maxWidth > 700.dp) 320.dp else maxHeight * 0.44f
        val hasImage = image.isNotEmpty()
        val scroll = rememberScrollState()
        Box(
            Modifier.fillMaxWidth().height(imgH + 200.dp)
                .heroScrollMotion(scroll, imgH)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0.0f to Color.Black, 0.30f to Color(0xF2000000), 0.42f to Color(0xD9000000),
                            0.54f to Color(0xB0000000), 0.65f to Color(0x80000000), 0.76f to Color(0x52000000),
                            0.86f to Color(0x2B000000), 0.94f to Color(0x0F000000), 1.0f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            HeroPicture(image, imageStatus.second, type, Modifier.fillMaxSize(), Modifier.fillMaxWidth().height(imgH), name)
            val motion = model.motionUrl
            if (ready && model.showMotion && motion != null) {
                MotionArtworkVideo(motion, Modifier.fillMaxSize(), onFailed = { model.motionUrl = null })
            }
        }

        // Material 3 top app bar that appears once the picture has scrolled away:
        // the back button no longer floats over the cards, and the title stays visible.
        val collapseAtPx = with(androidx.compose.ui.platform.LocalDensity.current) { (imgH + 110.dp).toPx() }
        val collapsed by remember(collapseAtPx) { androidx.compose.runtime.derivedStateOf { scroll.value > collapseAtPx } }
        val barK by androidx.compose.animation.core.animateFloatAsState(
            if (collapsed) 1f else 0f,
            com.sanobld.laststats.ui.theme.M3Motion.spatialDefault(),
            label = "detailBar",
        )
        Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            // A name with a logo of its own: the logo takes the place of the label and the name bubble.
            val logo = rememberLogo(type, name, if (type == "artists") "" else artist)
            val viewerTaps = remember { MutableInteractionSource() }
            // Opens with or without a picture: the card then shows the initials, and can still be shared
            val openViewer = Modifier.clickable(interactionSource = viewerTaps, indication = null) {
                nav.push("viewer:$type:$name:$artist") { com.sanobld.laststats.ui.theme.ArtworkThemed(model.shownImage) { DetailViewerPage(model, model.shownImage, it) } }
            }
            Spacer(
                Modifier.fillMaxWidth().height(imgH - 20.dp).then(openViewer),
            )
            // Always the same height, and a plain fade: nothing around moves when the logo arrives.
            androidx.compose.animation.Crossfade(
                logo, Modifier.fillMaxWidth().height(LOGO_SLOT).then(openViewer),
                animationSpec = androidx.compose.animation.core.tween(300), label = "logo",
            ) { shown ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    when (shown) {
                        // The logo alone: the artist of an album or a track is written further down the page.
                        is LogoState.Ready -> ArtistLogo(shown.bitmap, name, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp))
                        // Known from an earlier visit, being read: the written name would only flash.
                        LogoState.Pending -> {}
                        LogoState.None -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(s.primary).padding(horizontal = 10.dp, vertical = 3.dp)) {
                                Text(typeLabel(type), color = s.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            }
                            Spacer(Modifier.height(14.dp))
                            TitleBubble(name, if (type != "artists") artist else "")
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
            // Soft blend from the picture into the body, then a solid body: the cards
            // never sit see-through on top of the picture or the video.
            Box(
                Modifier.fillMaxWidth().height(30.dp).background(
                    Brush.verticalGradient(0f to s.surface.copy(alpha = 0f), 0.7f to s.surface.copy(alpha = 0.35f), 1f to s.surface),
                ),
            )
            Column(Modifier.fillMaxWidth().background(s.surface)) {
            PeriodRow(model.period) { model.changePeriod(it) }
            androidx.compose.material3.HorizontalDivider(thickness = 1.dp, color = s.outlineVariant.copy(alpha = 0.4f))
            StatsRow(model)
            val hasPlay = type == "tracks" && (model.previewUrl != null || model.previewLoading)
            LinksRow(model, leading = if (type == "tracks" && favorites && !hasPlay) ({ LoveButton(model, image) }) else null)
            if (hasPlay) {
                // The play icon booms on each beat of the preview, and the phone follows the beats
                // (the full screen card does it instead while it is open)
                val (beat, boom) = com.sanobld.laststats.ui.components.rememberBeatPulse(
                    model.previewPulse, { model.previewPositionSec }, haptics = !model.viewerOpen,
                )
                M3ActionRow(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    circle = if (favorites) ({ LoveButton(model, image) }) else null,
                    pill = {
                        M3PillButton(
                            icon = if (model.previewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            busy = model.previewLoading || model.previewBuffering,
                            active = model.previewPlaying,
                            progress = model.previewFraction,
                            onTap = { boom(false); model.togglePreview() },
                            tooltip = tx("ui_play_preview"),
                            label = if (model.previewPlaying) tx("pv_pause") else tx("pv_listen"),
                            iconScale = { beat.scale },
                        )
                    },
                )
            }
            if (ready) {
            if (hasPlay) PreviewLyricsCard(model)
            // Also shown when there is no tag (once loaded) so the first tag can be added
            if (model.tags.isNotEmpty() || model.myTags.isNotEmpty() || !model.loadingInfo) TagsRow(model)
            // Artists have it on their "About" page
            if (type != "artists" && model.bio.isNotEmpty()) com.sanobld.laststats.ui.theme.M3FadeIn { BioCard(model) }
            when (type) {
                "artists" -> ArtistSections(model, image) { openArtistAbout(model, image, nav) }
                "albums" -> AlbumSections(model)
                else -> {
                    TrackExtra(model)
                    TrackCreditsCard(model)
                    com.sanobld.laststats.ui.theme.M3FadeIn { LyricsCard(model) }
                }
            }
            // Listening trend and events, then the Last.fm discussion and the sources at the very end
            if (model.trend != null) com.sanobld.laststats.ui.theme.M3FadeIn { TrendCard(model) }
            if (type == "artists" && model.events?.isEmpty == false) com.sanobld.laststats.ui.theme.M3FadeIn { EventsCard(model) }
            com.sanobld.laststats.ui.theme.M3FadeIn { ShoutboxCard(model) }
            SourcesFooter(model)
            }
            Spacer(Modifier.height(48.dp))
            }
        }
        }

        if (barK > 0.01f) {
            val twoButtons = model.motionUrl != null
            Box(
                Modifier.fillMaxWidth()
                    .graphicsLayer {
                        alpha = barK.coerceIn(0f, 1f)
                        translationY = -(1f - barK) * 24.dp.toPx()
                    }
                    .background(s.surfaceContainer)
                    .statusBarsPadding()
                    .height(60.dp),
            ) {
                Text(
                    name,
                    Modifier.align(Alignment.CenterStart).padding(start = if (twoButtons) 132.dp else 80.dp, end = 16.dp),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = s.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Connected buttons that widen when pressed; there is room on their right, so the others barely move
        com.sanobld.laststats.ui.components.M3PressRow(Modifier.statusBarsPadding().padding(top = 8.dp, start = 16.dp), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp) {
            M3TonalButton(
                onClick = { nav.pop() }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                radius = if (model.motionChecked && model.motionUrl != null) M3Corners(24.dp, 8.dp, 8.dp, 24.dp) else M3Corners.all(24.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, tx("svc_back"), tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(24.dp))
            }
            if (model.motionUrl != null) {
                M3TonalButton(
                    onClick = { model.showMotion = !model.showMotion }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                    radius = M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
                ) {
                    Icon(
                        if (model.showMotion) Icons.Rounded.Photo else Icons.Rounded.Videocam, null,
                        tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(22.dp),
                    )
                }
            }
        }
    }
    }
}

/**
 * Full screen picture on a 3D card, as in the original app: the blurred cover fills the
 * background, a tap outside the card closes it, the back of the card shows the plays.
 * Close + share (+ photo/video switch) sit glued top left; a track gets a play button that
 * morphs into a turning cookie while the preview plays, with a soft glow behind the card.
 */
@Composable
fun DetailViewerPage(model: DetailModel, image: String, nav: NavController) {
    val s = MaterialTheme.colorScheme
    var sharing by remember { mutableStateOf(false) }
    var infoOpen by remember { mutableStateOf(false) }
    val tier = AchievementsEngine.tierForPlays(model.userPlays)
    val ready = com.sanobld.laststats.ui.theme.rememberPageReady()
    // The zoom button: the card turns to its picture, then we go into it until it fills the screen
    var zoomed by remember { mutableStateOf(false) }
    var chrome by remember { mutableStateOf(true) }
    val still = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    // Turned on its back, the card first turns over, then we go in; on its picture we go in at once
    var onPicture by remember { mutableStateOf(true) }
    var wait by remember { mutableStateOf(0) }
    val dive by androidx.compose.animation.core.animateFloatAsState(
        if (zoomed) 1f else 0f,
        if (still) androidx.compose.animation.core.snap() else androidx.compose.animation.core.tween(
            if (zoomed) 780 else 560, delayMillis = if (zoomed) wait else 0, easing = com.sanobld.laststats.ui.theme.M3Motion.Emphasized,
        ),
        label = "dive",
    )
    // A new player each time the zoom is left, so a pause of last time does not hold the next one
    var musicRound by remember(model) { mutableStateOf(0) }
    val music = remember(model, musicRound) { com.sanobld.laststats.ui.screens.recap.YrPreview() }
    val scope = rememberCoroutineScope()
    var musicAsked by remember(model) { mutableStateOf(false) }
    var musicOn by remember(model) { mutableStateOf(false) }
    // The song is the one the lyrics were timed on
    var musicOwn by remember(model) { mutableStateOf(false) }
    val visible by com.sanobld.laststats.core.AppVisibility.visible.collectAsState()
    val active = com.sanobld.laststats.ui.theme.LocalPageActive.current
    LaunchedEffect(music, visible, active) { music.appVisible(visible && active) }
    // The song goes round and round, one copy fading into the next, as in the year recap
    LaunchedEffect(music, musicOn) {
        while (musicOn) {
            music.poll()
            delay(100)
        }
    }
    DisposableEffect(music) { onDispose { music.release() } }
    fun toggleMusic() {
        if (!musicAsked) {
            musicAsked = true
            musicOn = true
            if (model.previewPlaying) model.togglePreview()
            scope.launch {
                val own = model.previewUrl?.takeIf { model.type == "tracks" }
                musicOwn = own != null
                if (own != null) {
                    model.preparePreviewLyrics()
                    music.playUrl(own, model.name)
                } else {
                    music.playFor(com.sanobld.laststats.ui.screens.recap.PvReq(model.type, model.name, model.artist))
                }
                // Nothing found, or the zoom was left while it was looked up
                if (!zoomed || music.title.isEmpty()) {
                    music.stop()
                    musicAsked = false
                    musicOn = false
                }
            }
        } else {
            music.toggle()
            musicOn = music.playing
        }
    }
    // Still looked for after the music was stopped by leaving: nothing to show then
    val lyricsWanted by AppContainer.instance.settings.collectAsState(Prefs.previewLyrics)
    val zoomLyrics = lyricsWanted && musicOwn && musicAsked && model.previewLyrics.isNotEmpty()
    // With the buttons hidden, the phone still beats with the song
    if (zoomed && !chrome && musicOn && music.playing) {
        com.sanobld.laststats.ui.components.rememberBeatPulse(music.pulse, { music.positionSec })
    }
    // Shape of the picture and of the video, so zooming out reaches all of it
    val still0 = rememberNetImage(image, 1600)
    var videoRatio by remember(model.motionUrl) { mutableStateOf(0f) }
    val ratio = when {
        model.showMotion && model.motionUrl != null && videoRatio > 0f -> videoRatio
        still0 is NetImageState.Ready -> still0.bitmap.width.toFloat() / still0.bitmap.height
        else -> 0f
    }
    fun enterZoom() {
        wait = if (onPicture) 0 else 280
        zoomed = true
        chrome = true
        // A preview already playing goes on, looped
        if (model.previewPlaying) toggleMusic()
    }
    fun leaveZoom() {
        zoomed = false
        music.stop()
        musicRound++
        musicAsked = false
        musicOn = false
    }
    com.sanobld.laststats.ui.navigation.PlatformPredictiveBackHandler(
        enabled = zoomed, onProgress = { _, _ -> }, onCancel = {}, onBack = { leaveZoom() },
    )
    if (zoomed) com.sanobld.laststats.ui.components.HideSystemBars()
    DisposableEffect(model) {
        model.viewerOpen = true
        onDispose { model.viewerOpen = false }
    }
    val dark = s.surface.luminance() < 0.5f
    val edge = if (dark) androidx.compose.ui.graphics.lerp(s.surface, Color.Black, 0.6f) else s.surface
    val playing = model.previewPlaying
    // Read before the card is turned, so its back is ready.
    val cardLogo = rememberLogo(model.type, model.name, model.artist)
    val canPlay = model.type == "tracks" && (model.previewUrl != null || model.previewLoading)
    BoxWithConstraints(Modifier.fillMaxSize().background(edge)) {
        val screenW = maxWidth
        val screenH = maxHeight
        val w = (maxWidth * 0.8f).coerceAtMost(340.dp)
        val h = (maxHeight * 0.62f).coerceAtMost(w * 1.35f)
        // Blurred cover behind everything. A tiny decode scaled up is already soft on every
        // platform; the real blur is added where the system has it.
        val density = androidx.compose.ui.platform.LocalDensity.current.density
        FillImage(
            image, 48,
            Modifier.fillMaxSize().graphicsLayer {
                softBlur(50f * density)
                // Its soft edges stay off the screen behind the zoomed out picture
                scaleX = 1f + 0.35f * dive
                scaleY = 1f + 0.35f * dive
            },
        ) { Box(Modifier.fillMaxSize().background(edge)) }
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(0f to Color.Transparent, 1f to edge.copy(alpha = 0.93f * (1f - dive)), radius = 1.2f * maxOf(constraints.maxWidth, constraints.maxHeight) / 2f),
            ).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { nav.pop() },
        )
        // With lyrics, the card goes up (and shrinks if the screen is short) to leave them room below
        val lyricsOn by AppContainer.instance.settings.collectAsState(Prefs.previewLyrics)
        val lyricsShown = !zoomed && lyricsOn && canPlay && playing && model.previewLyrics.isNotEmpty()
        val top = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp
        val bottom = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 120.dp
        val lyricsHeight = 120.dp
        val lift by androidx.compose.animation.core.animateFloatAsState(
            if (lyricsShown) 1f else 0f,
            androidx.compose.animation.core.tween(550, easing = com.sanobld.laststats.ui.theme.M3Motion.Emphasized), label = "lift",
        )
        val small = ((maxHeight - top - bottom - lyricsHeight) / h).coerceIn(0.5f, 1f)
        // Its bottom sits just above the lyrics, never higher than the top buttons
        val up = (maxHeight - bottom - lyricsHeight - 24.dp - h * small / 2 - maxHeight / 2)
            .coerceAtLeast(top + h * small / 2 - maxHeight / 2)
        // The beat of the preview, shared by the card and the lyrics. No vibration here: the play button does it.
        val (cardBeat, _) = com.sanobld.laststats.ui.components.rememberBeatPulse(
            if (playing) model.previewPulse else null, { model.previewPositionSec }, haptics = false,
        )
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val k = 1f + (small - 1f) * lift
                scaleX = k
                scaleY = k
                translationY = up.toPx() * lift
            },
            contentAlignment = Alignment.Center,
        ) {
            // Soft pulsing glow behind the card, only while the preview plays.
            val glow by androidx.compose.animation.core.animateFloatAsState(if (playing) 1f else 0f, androidx.compose.animation.core.tween(300), label = "glow")
            val pulse = com.sanobld.laststats.ui.theme.rememberLoop(2800, enabled = playing)
            if (glow > 0.01f && !zoomed) {
                // Radial light instead of a blur effect (the blur crashed some phones while playing)
                Box(
                    Modifier.size(w * 1.25f, h * 1.25f).graphicsLayer {
                        val k = 1f - kotlin.math.abs(pulse.value * 2f - 1f)
                        val sc = 0.85f + 0.15f * k + 0.12f * cardBeat.beat
                        scaleX = sc
                        scaleY = sc
                        alpha = glow
                    }.background(Brush.radialGradient(listOf(s.primary.copy(alpha = 0.45f), Color.Transparent))),
                )
            }
            // Taps on the card do not reach the background (which closes the page).
            Box(
                Modifier
                    .graphicsLayer {
                        val k = 1f + 0.045f * cardBeat.beat * (1f - dive)
                        scaleX = k
                        scaleY = k
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Tilt3DCard(
                    front = {
                        Box(Modifier.fillMaxSize()) {
                            FillImage(image, 1600, Modifier.fillMaxSize()) { InitialsCover(model.name, Modifier.fillMaxSize()) }
                            val motion = model.motionUrl
                            if (ready && model.showMotion && motion != null) {
                                MotionArtworkVideo(motion, Modifier.fillMaxSize(), onFailed = { model.motionUrl = null }, onRatio = { videoRatio = it })
                            }
                        }
                    },
                    back = {
                        Column(
                            Modifier.fillMaxSize().background(s.primaryContainer).padding(24.dp),
                            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.fillMaxWidth().height(144.dp), contentAlignment = Alignment.Center) {
                                when (val logo = cardLogo) {
                                    is LogoState.Ready -> ArtistLogo(logo.bitmap, model.name, surface = s.primaryContainer, text = s.onPrimaryContainer, maxLogoHeight = 144.dp)
                                    LogoState.Pending -> {}
                                    LogoState.None -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(model.name, color = s.onPrimaryContainer, fontWeight = FontWeight.Black, fontSize = 24.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        if (model.type != "artists") Text(model.artist, color = s.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 16.sp)
                                    }
                                }
                            }
                            // Only the numbers that are known: no "—" placeholder on the card
                            if (model.userPlays > 0) {
                                Spacer(Modifier.height(18.dp))
                                Text(fmtCompact(model.userPlays.toLong()), color = s.primary, fontWeight = FontWeight.Black, fontSize = 40.sp)
                                Text(L.detailUserPlays, color = s.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 13.sp)
                            }
                            if (model.globalListeners > 0 || model.globalPlays > 0) {
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                    if (model.globalListeners > 0) CardBackStat(fmtCompact(model.globalListeners), L.detailGlobalListeners)
                                    if (model.globalPlays > 0) CardBackStat(fmtCompact(model.globalPlays), L.detailGlobalPlays)
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            val srcRows = rememberSourceRows(model)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Info, null, tint = s.onPrimaryContainer.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    tx("ui_source", mapOf("source" to srcRows.map { it.first }.distinct().joinToString(" · "))),
                                    color = s.onPrimaryContainer.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 2,
                                )
                            }
                        }
                    },
                    width = w + (screenW - w) * dive, height = h + (screenH - h) * dive, tier = tier, showTierChip = false,
                    radius = 28.dp * (1f - dive), full = dive, showPicture = zoomed,
                    onFullTap = if (zoomed) ({ chrome = !chrome }) else null,
                    ratio = ratio,
                    onSide = { onPicture = it },
                )
            }
        }
        val hasVideo = model.motionUrl != null
        androidx.compose.animation.AnimatedVisibility(
            !zoomed, Modifier.align(Alignment.TopStart),
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(300, delayMillis = 260)) +
                androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(400, delayMillis = 260)) { -it },
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(220)) +
                androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(300)) { -it },
        ) { com.sanobld.laststats.ui.components.M3PressRow(Modifier.statusBarsPadding().padding(top = 8.dp, start = 16.dp), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp) {
            M3TonalButton(
                onClick = { nav.pop() }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(), radius = M3Corners(24.dp, 8.dp, 8.dp, 24.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) { Icon(Icons.Rounded.Close, tx("svc_back"), tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(24.dp)) }
            M3TonalButton(
                onClick = { if (!sharing) sharing = true }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                radius = M3Corners.all(8.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) { Icon(Icons.Rounded.Share, null, tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(23.dp)) }
            M3TonalButton(
                onClick = { enterZoom() }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                radius = M3Corners.all(8.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) { Icon(Icons.Rounded.ZoomIn, null, tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(24.dp)) }
            // Sources and play tier (as in the original app's viewer).
            M3TonalButton(
                onClick = { infoOpen = true }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                radius = if (hasVideo) M3Corners.all(8.dp) else M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) { Icon(Icons.Rounded.Info, tx("src_title"), tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(23.dp)) }
            if (hasVideo) {
                M3TonalButton(
                    onClick = { model.showMotion = !model.showMotion }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                    radius = M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
                ) {
                    Icon(
                        if (model.showMotion) Icons.Rounded.Photo else Icons.Rounded.Videocam, null,
                        tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(22.dp),
                    )
                }
            }
        }
        }
        androidx.compose.animation.AnimatedVisibility(
            lyricsShown, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom),
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(400, delayMillis = 200)),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)),
        ) {
            CardLyrics(
                model.previewLyrics, model.previewPlaying, { model.previewPositionSec }, { cardBeat.beat },
                Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(lyricsHeight),
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            canPlay && !zoomed, Modifier.align(Alignment.BottomCenter),
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(300, delayMillis = 260)) +
                androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(400, delayMillis = 260)) { it / 2 },
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(220)) +
                androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(300)) { it / 2 },
        ) {
            Box(Modifier.navigationBarsPadding().padding(bottom = 24.dp)) { ViewerPlayButton(model) }
        }
        // Kept while going out, so its buttons leave instead of vanishing
        if (zoomed || dive > 0.02f) {
            ZoomControls(
                model, cardLogo, chrome && zoomed, hasVideo, musicOn && music.playing, musicAsked && music.title.isEmpty(),
                music.pulse, { music.positionSec },
                lyrics = if (zoomLyrics) ({
                    val (zoomBeat, _) = com.sanobld.laststats.ui.components.rememberBeatPulse(
                        if (musicOn && music.playing) music.pulse else null, { music.positionSec }, haptics = false,
                    )
                    CardLyrics(
                        model.previewLyrics, musicOn && music.playing, { music.positionSec }, { zoomBeat.beat },
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(lyricsHeight),
                    )
                }) else null,
                onMusic = { toggleMusic() },
            ) { leaveZoom() }
        }
    }
    if (sharing) DetailShare(model, image) { sharing = false }
    if (infoOpen) DetailSourcesSheet(model, tier) { infoOpen = false }
}

/**
 * Over the full screen picture: the way out and photo/video at the top, the title and the music at the
 * bottom. A touch on the picture hides or shows all of them.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.ZoomControls(
    model: DetailModel,
    logo: LogoState,
    shown: Boolean,
    hasVideo: Boolean,
    playing: Boolean,
    searching: Boolean,
    pulse: com.sanobld.laststats.ui.screens.recap.PulseTrack?,
    positionSec: () -> Double,
    /** The line being sung, null when there is none to show. It stays when the buttons are hidden. */
    lyrics: (@Composable () -> Unit)?,
    onMusic: () -> Unit,
    onLeave: () -> Unit,
) {
    val s = MaterialTheme.colorScheme
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val slide = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    // They arrive once we are in the picture
    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(600)
        arrived = true
    }
    // Clear of the camera notch, which stays when the bars are hidden
    val edges = Modifier.windowInsetsPadding(
        androidx.compose.foundation.layout.WindowInsets.displayCutout.union(androidx.compose.foundation.layout.WindowInsets.statusBars),
    )
    androidx.compose.animation.AnimatedVisibility(
        arrived && shown, Modifier.align(Alignment.TopStart),
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(spatial, initialScale = 0.6f) +
            androidx.compose.animation.slideInVertically(slide) { -it },
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { -it },
    ) {
        com.sanobld.laststats.ui.components.M3PressRow(edges.padding(top = 8.dp, start = 16.dp, bottom = 8.dp), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp) {
            M3TonalButton(
                onClick = onLeave, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                radius = if (hasVideo) M3Corners(24.dp, 8.dp, 8.dp, 24.dp) else M3Corners.all(24.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) { Icon(Icons.Rounded.ZoomOut, tx("svc_back"), tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(24.dp)) }
            if (hasVideo) {
                M3TonalButton(
                    onClick = { model.showMotion = !model.showMotion }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                    radius = M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
                ) {
                    Icon(
                        if (model.showMotion) Icons.Rounded.Photo else Icons.Rounded.Videocam, null,
                        tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(22.dp),
                    )
                }
            }
        }
    }
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 28.dp)) {
        if (lyrics != null) lyrics()
        androidx.compose.animation.AnimatedVisibility(
            arrived && shown, Modifier.fillMaxWidth(),
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically() +
                androidx.compose.animation.scaleIn(spatial, initialScale = 0.7f),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically(),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (logo) {
                    is LogoState.Ready -> ArtistLogo(logo.bitmap, model.name, surface = Color.Black, text = Color.White, maxLogoHeight = 120.dp)
                    LogoState.Pending -> {}
                    LogoState.None -> TitleBubble(model.name, "")
                }
                Spacer(Modifier.height(12.dp))
                // The same button as under the card
                RoundPlayButton(playing, searching, pulse, positionSec, onMusic)
            }
        }
    }
}

/** A small number with its label, on the back of the viewer card. */
@Composable
private fun CardBackStat(value: String, label: String) {
    val s = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = s.onPrimaryContainer, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Text(label, color = s.onPrimaryContainer.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
    }
}

/** Where every part of the page comes from, then the play tier of the item and the way to the next one. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DetailSourcesSheet(model: DetailModel, tier: com.sanobld.laststats.data.model.CardTier, onDismiss: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val lb = com.sanobld.laststats.core.DataSource.lb
    val rows = rememberDetailSources(model)
    val achievements = AppContainer.instance.settings.get(Prefs.achievementsEnabled)
    val plays = model.userPlays
    val next = AchievementsEngine.nextPlayThreshold(plays)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = s.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            Text(tx("src_title"), style = MaterialTheme.typography.headlineSmall, color = s.onSurface)
            Spacer(Modifier.height(12.dp))
            rows.forEachIndexed { i, (name, asset, what) ->
                val shape = RoundedCornerShape(
                    topStart = if (i == 0) 24.dp else 6.dp, topEnd = if (i == 0) 24.dp else 6.dp,
                    bottomStart = if (i == rows.lastIndex) 24.dp else 6.dp, bottomEnd = if (i == rows.lastIndex) 24.dp else 6.dp,
                )
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp).clip(shape).background(s.surfaceContainerHigh)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    com.sanobld.laststats.ui.components.BrandIcon(
                        asset, Icons.Rounded.Image, size = 22.dp, color = s.primary,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(what, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                    }
                }
            }
            if (achievements) {
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.sanobld.laststats.ui.screens.achievements.AchvTierBadge(tier, 48.dp, icon = Icons.Rounded.Headphones)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (tier == com.sanobld.laststats.data.model.CardTier.None) tx("tier_none")
                            else com.sanobld.laststats.data.model.tierLabel(tier),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text("$plays ${L.dashScrobbles}", style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(14.dp))
                when {
                    next != null -> {
                        com.sanobld.laststats.ui.components.M3LinearProgress(
                            Modifier.fillMaxWidth(), value = (plays.toFloat() / next).coerceIn(0f, 1f), minHeight = 8.dp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tx("ds_tier_next", mapOf("n" to "$plays", "next" to "$next")),
                            style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant,
                        )
                    }
                    tier != com.sanobld.laststats.data.model.CardTier.None ->
                        Text(tx("ds_tier_max"), style = MaterialTheme.typography.titleSmall)
                    else -> Text(
                        tx("ds_tier_first", mapOf("n" to "${com.sanobld.laststats.data.model.PlayTierThresholds.first()}")),
                        style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Brand logo key of a service name, "" when the app has none (a generic icon is drawn). */
private fun brandAssetOf(name: String): String = when (name) {
    "Last.fm" -> "lastfm"
    "ListenBrainz" -> "listenbrainz"
    "MusicBrainz" -> "musicbrainz"
    "YouTube Music" -> "ytmusic"
    "Apple Music", "iTunes" -> "applemusic"
    "Spotify" -> "spotify"
    "Deezer" -> "deezer"
    "TheAudioDB" -> "audiodb"
    "Wikipedia" -> "wikipedia"
    "LRCLIB" -> "lrclib"
    "BetterLyrics" -> "betterlyrics"
    "Shazam" -> "shazam"
    "Google Translate" -> "googletranslate"
    else -> ""
}

/** Under the card: the 30 second preview of the track. */
@Composable
private fun ViewerPlayButton(model: DetailModel) {
    RoundPlayButton(
        model.previewPlaying, model.previewLoading || model.previewBuffering, model.previewPulse,
        { model.previewPositionSec },
    ) { if (!model.previewLoading) model.togglePreview() }
}

/** Round play button; while the music plays it becomes a slowly turning cookie. */
@Composable
private fun RoundPlayButton(
    playing: Boolean,
    busy: Boolean,
    pulse: com.sanobld.laststats.ui.screens.recap.PulseTrack?,
    positionSec: () -> Double,
    onToggle: () -> Unit,
) {
    val s = MaterialTheme.colorScheme
    val amp by androidx.compose.animation.core.animateFloatAsState(
        if (playing) 0.22f else 0f,
        androidx.compose.animation.core.tween(500, easing = com.sanobld.laststats.ui.theme.M3Motion.Emphasized), label = "amp",
    )
    val spin = com.sanobld.laststats.ui.theme.rememberLoop(9000, enabled = playing)
    // A boom on each beat of the preview and on a press, with the phone vibrating on the beats
    val (beat, boom) = com.sanobld.laststats.ui.components.rememberBeatPulse(pulse, positionSec)
    val still = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
        // Official M3 cookie turning while it plays; no per-frame shape morph (lighter, no crash)
        val cookie = remember { com.sanobld.laststats.ui.theme.MaterialShapes.Cookie9.toShape() }
        // No shadow on the cookie outline: a shadow on that kind of path is the main suspect of the
        // crash when the card opens on a track page. The accent colour shows that it plays.
        val bg by androidx.compose.animation.animateColorAsState(if (playing) s.primary else s.secondaryContainer, label = "vbg")
        val fg = if (playing) s.onPrimary else s.onSecondaryContainer
        Box(
            Modifier.size(76.dp)
                .graphicsLayer {
                    rotationZ = spin.value * 360f
                    val k = (1f + amp * 0.3f) * (if (still) 1f else beat.scale)
                    scaleX = k
                    scaleY = k
                }
                .clip(cookie)
                .background(bg)
                .m3Clickable(onClick = { boom(true); onToggle() }),
        )
        if (busy) {
            com.sanobld.laststats.ui.components.M3Spinner(Modifier.size(26.dp), color = fg)
        } else {
            Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = fg,
                modifier = Modifier.size(34.dp).graphicsLayer {
                    // The icon booms a little more than the shape: a "boom" that reads at a glance
                    val k = if (still) 1f else 1f + 0.25f * beat.beat + 0.3f * beat.tap
                    scaleX = k
                    scaleY = k
                },
            )
        }
    }
}

/**
 * Sharing a page as a picture. A name that has a logo of its own gets the choice first: written
 * plainly, or with its logo.
 */
@Composable
private fun DetailShare(model: DetailModel, image: String, onDone: () -> Unit) {
    val settings = AppContainer.instance.settings
    val me = settings.get(com.sanobld.laststats.data.local.Prefs.displayName).trim()
        .ifEmpty { settings.get(com.sanobld.laststats.data.local.Prefs.username) }
    val logo = rememberLogo(model.type, model.name, model.artist, holdWhileSearching = true)
    var artistStyle by remember { mutableStateOf(settings.get(com.sanobld.laststats.data.local.Prefs.shareArtistStyle)) }
    var chosen by remember { mutableStateOf(false) }
    if (logo == LogoState.Pending) return
    val bitmap = (logo as? LogoState.Ready)?.bitmap
    if (bitmap != null && !chosen) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDone,
            title = { Text(tx("share_style_t")) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // A small live preview: the same card, drawn at a lower density.
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f, fill = false), contentAlignment = Alignment.Center) {
                        val k = minOf(1f, maxWidth / com.sanobld.laststats.ui.components.ShareCardWidth, 380.dp / com.sanobld.laststats.ui.components.ShareCardHeight)
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density * k, 1f),
                        ) { DetailShareCard(model, image, me, bitmap.takeIf { artistStyle }) }
                    }
                    M3TabSwitch(
                        listOf(tx("share_style_basic"), tx(if (model.type == "artists") "share_style_artist" else "share_style_logo")), if (artistStyle) 1 else 0,
                        {
                            artistStyle = it == 1
                            settings.put(com.sanobld.laststats.data.local.Prefs.shareArtistStyle, artistStyle)
                        },
                        padding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp),
                    )
                }
            },
            confirmButton = { com.sanobld.laststats.ui.components.M3DialogButtons(tx("share_style_cancel"), onDone, tx("share_style_go"), { chosen = true }) },
        )
        return
    }
    com.sanobld.laststats.ui.components.ShareCaptureDialog(
        "laststats_${model.name.take(24).replace(' ', '_')}.png", onDone,
    ) { DetailShareCard(model, image, me, bitmap.takeIf { artistStyle }) }
}

/** The picture shared for a page. [logo] replaces the written name when the artist style is chosen. */
@Composable
private fun DetailShareCard(model: DetailModel, image: String, me: String, logo: androidx.compose.ui.graphics.ImageBitmap?) {
    val s = MaterialTheme.colorScheme
    val srcRows = rememberSourceRows(model)
    // Same layout as the "top" cards of the year recap: the picture, the name in the accent, then the numbers
    ShareCardFrame(
        title = typeLabel(model.type), kicker = me, footer = "",
        sources = tx("ui_source", mapOf("source" to srcRows.map { it.first }.distinct().joinToString(" · "))),
        fillContent = true,
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            // The picture takes all the room the text leaves, as big as the card allows
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                com.sanobld.laststats.ui.components.M3NetImage(image, side, seed = model.name)
            }
            Spacer(Modifier.height(14.dp))
            if (logo != null) {
                ArtistLogo(logo, model.name, surface = com.sanobld.laststats.ui.components.shareSolidColor(s), text = s.onSurface, maxLogoHeight = 112.dp)
            } else {
                Text(
                    model.name, color = s.primary, fontSize = 24.sp, fontWeight = FontWeight.Black, lineHeight = 27.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            // With a logo, the picture and the logo speak for themselves.
            val sub = if (logo != null) "" else listOfNotNull(
                model.artist.takeIf { model.type != "artists" && it.isNotEmpty() },
                model.album.takeIf { model.type == "tracks" && it.isNotEmpty() },
            ).joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(
                    sub, color = com.sanobld.laststats.ui.components.shareSoft(s), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))
            val stats = buildList {
                if (model.userPlays > 0) add(L.detailUserPlays to fmtCompact(model.userPlays.toLong()))
                if (model.userRank > 0) add(L.detailUserRank to "#${model.userRank}")
                if (model.globalListeners > 0) add(L.detailGlobalListenersLabel to fmtCompact(model.globalListeners))
                if (size < 3 && model.globalPlays > 0) add(L.detailGlobalPlays to fmtCompact(model.globalPlays))
            }.take(3)
            if (stats.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    stats.forEach { (label, value) -> com.sanobld.laststats.ui.components.ShareStat(label, value, Modifier.weight(1f)) }
                }
            }
            val tags = model.tags.take(4)
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { t ->
                        Text(
                            t, color = s.onSecondaryContainer, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(s.secondaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The title on the picture: one line in a coloured bubble, the artist riding along after
 * a dot. Too long, it scrolls sideways inside the shape instead of being cut.
 * The shape (pill, squircle, leaf or arch) depends on the title, as in the original app.
 */
@Composable
internal fun TitleBubble(title: String, artist: String) {
    val s = MaterialTheme.colorScheme
    val h = 52.dp
    val shape = remember(title) {
        when (com.sanobld.laststats.ui.theme.shapeIndexFor(title) % 4) {
            0 -> RoundedCornerShape(50)
            1 -> RoundedCornerShape(h * 0.32f)
            2 -> RoundedCornerShape(topStart = h * 0.85f, bottomEnd = h * 0.85f, topEnd = h * 0.18f, bottomStart = h * 0.18f)
            else -> RoundedCornerShape(topStart = h * 0.55f, topEnd = h * 0.55f, bottomStart = h * 0.14f, bottomEnd = h * 0.14f)
        }
    }
    val dim = s.onPrimaryContainer.copy(alpha = 0.75f)
    // A title too long for the bubble scrolls by itself (Compose marquee: steady, never stuck)
    val active = com.sanobld.laststats.ui.theme.LocalPageActive.current
    val reduced = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    Box(
        Modifier.height(h).clip(shape).background(s.primaryContainer)
            .animateContentSize(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp).then(
                if (active && !reduced) {
                    Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1500,
                        repeatDelayMillis = 1800,
                        spacing = androidx.compose.foundation.MarqueeSpacing(48.dp),
                        velocity = 34.dp,
                    )
                } else {
                    Modifier.horizontalScroll(rememberScrollState())
                },
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title, color = s.onPrimaryContainer, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
            )
            if (artist.isNotEmpty()) {
                Text("  •  ", color = dim, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    artist, color = dim, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false,
                    modifier = Modifier.m3Clickable({ DetailLauncher.open("artists", artist, "") }, shape = RoundedCornerShape(12.dp)),
                )
            }
        }
    }
}

/** Where each part of a detail page comes from: (name, logo, what it gives). */
@Composable
internal fun rememberSourceRows(model: DetailModel): List<Triple<String, String, String>> {
    val lb = com.sanobld.laststats.core.DataSource.lb
    val artworkSource by androidx.compose.runtime.produceState("", model) {
        val t = when (model.type) {
            "artists" -> "artist"
            "albums" -> "album"
            else -> "track"
        }
        value = try {
            com.sanobld.laststats.data.remote.ImageService.sourceName(
                t, model.artist.ifEmpty { model.name },
                album = if (t == "album") model.name else "",
                track = if (t == "track") model.name else "",
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
    }
    val motion = model.motionUrl.orEmpty()
    val motionSource = when {
        motion.contains("canvaz") || motion.contains("scdn.co") -> "Spotify"
        motion.contains("google") || motion.contains("youtube") -> "YouTube Music"
        else -> "Apple Music"
    }
    val rows = buildList {
        add(Triple(if (lb) "ListenBrainz" else "Last.fm", if (lb) "listenbrainz" else "lastfm", tx("src_scrobbles_meta")))
        val art = artworkSource.ifEmpty { if (lb) "MusicBrainz" else "Last.fm" }
        add(Triple(art, brandAssetOf(art), tx("src_artwork")))
        if (model.previewUrl != null) add(Triple("Deezer", "deezer", tx("src_audio_preview")))
        if (motion.isNotEmpty()) add(Triple(motionSource, brandAssetOf(motionSource), tx("src_video_artwork")))
    }
    return rows
}

/** Everything a detail page shows and where it comes from, one line for each source. */
@Composable
private fun rememberDetailSources(model: DetailModel): List<Triple<String, String, String>> {
    val base = rememberSourceRows(model)
    val rows = buildList {
        addAll(base)
        if (model.lyrics.isNotEmpty()) add(Triple("LRCLIB", "", tx("src_lyrics")))
        if (model.previewLyrics.any { it.words.isNotEmpty() }) add(Triple("BetterLyrics", "", tx("src_lyrics")))
        else if (model.previewLyrics.isNotEmpty()) add(Triple("LRCLIB", "", tx("src_lyrics")))
        if (model.previewLyrics.isNotEmpty()) add(Triple("Shazam", "", tx("src_lyrics")))
        if (model.bio.isNotEmpty()) {
            add(Triple(if (model.bioFromWiki) "Wikipedia" else "Last.fm", "", tx("src_bio")))
            if (model.showTranslated) add(Triple("Google Translate", "", tx("src_bio")))
        }
        if (model.events?.isEmpty == false) add(Triple("MusicBrainz", "", tx("dt_events_t")))
        if (model.origin != null && model.events?.isEmpty != false) add(Triple("MusicBrainz", "", tx("src_origin")))
        if (model.about.monthlyAudience > 0 || model.about.totalViews > 0) add(Triple("YouTube Music", "", tx("src_audience")))
        if (model.about.fans > 0) add(Triple("Deezer", "", tx("src_audience")))
        for (from in model.about.photos.map { it.source }.distinct()) add(Triple(from, "", tx("src_photos")))
        if (model.credits.hasPeople) add(Triple("MusicBrainz", "", tx("dt_credits")))
        if (model.release?.isEmpty == false) add(Triple("Deezer", "", tx("src_release")))
    }
    return rows.groupBy { it.first }.map { (name, of) -> Triple(name, brandAssetOf(name), of.map { it.third }.distinct().joinToString(" · ")) }
}

/** Sources at the bottom of the page, like on the original app's posters and share cards. */
@Composable
internal fun SourcesFooter(model: DetailModel) {
    val s = MaterialTheme.colorScheme
    val rows = rememberDetailSources(model)
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Info, null, tint = s.onSurfaceVariant, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(tx("src_title"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        rows.forEachIndexed { i, (name, asset, what) ->
            val shape = RoundedCornerShape(
                topStart = if (i == 0) 20.dp else 4.dp, topEnd = if (i == 0) 20.dp else 4.dp,
                bottomStart = if (i == rows.lastIndex) 20.dp else 4.dp, bottomEnd = if (i == rows.lastIndex) 20.dp else 4.dp,
            )
            Row(
                Modifier.fillMaxWidth().padding(bottom = 2.dp).clip(shape).background(s.surfaceContainerLow)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.sanobld.laststats.ui.components.BrandIcon(asset, Icons.Rounded.Info, size = 18.dp, color = s.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(what, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(tx("src_rights"), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant.copy(alpha = 0.8f))
    }
}
