package com.sanobld.laststats.ui.screens.recap

import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Check
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.text.TextStyle
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.MaterialShapes
import com.sanobld.laststats.ui.components.AppLogo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.encodePng
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.YearFriends
import com.sanobld.laststats.data.model.YearRecapData
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.domain.RecapEngine
import com.sanobld.laststats.domain.YEAR_ALL
import com.sanobld.laststats.domain.yearArgb
import com.sanobld.laststats.domain.YearFriendsLoader
import com.sanobld.laststats.system.AppShare
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.components.rememberNetImage
import com.sanobld.laststats.ui.components.NetImageState
import com.sanobld.laststats.ui.components.showM3Confetti
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.material.icons.rounded.FastForward
import com.sanobld.laststats.ui.theme.toShape
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.max
import kotlin.math.min

fun openYearRecap(nav: NavController) {
    nav.push("year_recap") { YearRecapPage(it) }
}

private sealed interface ShareJob {
    class Summary(val kind: String) : ShareJob
    class Slide(val index: Int) : ShareJob
}

/** The picture of the profile has this hash in its address when the person has no picture. */
private const val DEFAULT_AVATAR = "2a96cbd8b46e442fc41c2b86b821562f"

/** Colours of the slide texts when a full screen cover sits behind them. */
private fun onImageScheme(b: ColorScheme): ColorScheme = b.copy(
    primary = lerp(b.primary, Color.White, 0.55f),
    onPrimary = Color.Black,
    onPrimaryContainer = Color.White,
    primaryContainer = Color(0x61000000),
    secondaryContainer = Color(0x52000000),
    onSecondaryContainer = Color.White,
    tertiaryContainer = Color(0x52000000),
    onTertiaryContainer = Color.White,
    surfaceContainerHighest = Color(0x40FFFFFF),
    surfaceContainerLow = Color(0x59000000),
    surfaceContainer = Color(0x59000000),
    surfaceContainerHigh = Color(0x66000000),
    onSurface = Color.White,
    onSurfaceVariant = Color.White.copy(alpha = 0.78f),
    outlineVariant = Color.White.copy(alpha = 0.3f),
)

/**
 * Gives a slide the colours of what is really behind it: text for a picture when it is shown on its
 * cover ([onImage]), the plain theme otherwise. Parts that read MaterialTheme (charts, packs, chips)
 * then always contrast with their background, on screen and in the shared picture alike.
 */
@Composable
internal fun YrSlideScheme(base: ColorScheme, onImage: Boolean, content: @Composable () -> Unit) {
    val sc = if (onImage) onImageScheme(base) else base
    val poster = remember(base, onImage) { if (onImage) yrImagePalette(base) else null }
    MaterialTheme(colorScheme = sc, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides sc.onSurface,
            LocalYrPoster provides poster,
        ) { content() }
    }
}

/**
 * A slide over its picture, in the colours of that picture: the dark scheme of its main colour (as the
 * posters with "Colours from the artwork"), so stickers, pills and charts match what is behind them.
 */
@Composable
internal fun YrImageScheme(base: ColorScheme, req: PvReq?, content: @Composable () -> Unit) {
    val harmony by AppContainer.instance.settings.collectAsState(Prefs.colorHarmony)
    val seed by produceState<Color?>(null, req) {
        value = if (req == null) null else try {
            com.sanobld.laststats.ui.theme.ArtworkColor.seedOf(yrResolveUrl(req.type, req.name, req.artist))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    val sc = remember(base, seed, harmony) {
        val sd = seed
        if (sd == null) base else com.sanobld.laststats.ui.theme.buildAppScheme(sd, true, harmony, fromImage = true)
    }
    YrSlideScheme(sc, true, content)
}

/** Story style recap of a whole year: totals, tops, months, hours, streaks, discoveries, friends and a card to share. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearRecapPage(nav: NavController) {
    // Colours of the story: the year's own colour on the "ready?" screen, then (option in the ⋮ menu)
    // the colour of the cover on screen, like the posters with "Colours from the artwork"
    var seed by remember { mutableStateOf<Color?>(null) }
    val app = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val harmony by settings.collectAsState(Prefs.colorHarmony)
    val oled by settings.collectAsState(Prefs.oledMode)
    // Theme and font are read here, so a change in the style sheet reaches the whole story at once
    val themeMode by settings.collectAsState(Prefs.theme)
    val fontKey by settings.collectAsState(Prefs.appFont)
    val customFamily by com.sanobld.laststats.data.local.CustomFontStore.family.collectFlowAsState()
    val expressiveFonts = com.sanobld.laststats.ui.theme.rememberExpressiveFonts()
    val typography = remember(fontKey, customFamily, expressiveFonts) {
        com.sanobld.laststats.ui.theme.appTypography(
            com.sanobld.laststats.ui.theme.FontCatalog.familyFor(fontKey, customFamily),
            if (fontKey == com.sanobld.laststats.ui.theme.FontCatalog.DEFAULT_KEY) expressiveFonts else null,
        )
    }
    val dark = com.sanobld.laststats.ui.theme.isDarkFor(themeMode, androidx.compose.foundation.isSystemInDarkTheme())
    val target = remember(seed, dark, harmony, oled, app, themeMode) {
        val sd = seed
        if (sd == null) app else {
            // A year colour is built the same way on every device, whatever colour style is set
            // and with Material's calm tonal tones, not the stronger ones of a cover
            val year = isYearColour(sd)
            val style = if (year) "" else harmony
            val sc = com.sanobld.laststats.ui.theme.buildAppScheme(sd, dark, style, fromImage = !year)
            if (dark && oled) com.sanobld.laststats.ui.theme.applyOled(sc, style) else sc
        }
    }
    var from by remember { mutableStateOf(app) }
    var shown by remember { mutableStateOf(app) }
    val k = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(target) {
        from = shown
        k.snapTo(0f)
        k.animateTo(1f, androidx.compose.animation.core.tween(700)) {
            shown = com.sanobld.laststats.ui.theme.lerpScheme(from, target, value)
        }
        shown = target
    }
    MaterialTheme(colorScheme = shown, typography = typography, shapes = MaterialTheme.shapes) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides shown.onSurface) {
            YearRecapBody(nav) { seed = it }
        }
    }
}

/** A colour of its own for each year, and one for "All years". */
private fun yearSeed(year: Int): Color = Color(yearArgb(year))

private fun isYearColour(c: Color): Boolean = (2002..2013).any { yearSeed(it) == c } || yearSeed(YEAR_ALL) == c

/**
 * The plays of a year for the recap, imported files included. A year that is not on the device yet is
 * downloaded first; when that fails, the imported plays are still shown.
 */
private suspend fun yrYearPlays(year: Int, service: LastFmService, onProgress: (Float?) -> Unit): List<Scrobble> {
    var error: Exception? = null
    var downloaded: List<Scrobble> = emptyList()
    // The saved history is used at once, even when a few scrobbles lack their details:
    // downloading the whole year again could take minutes (ListenBrainz) and looked frozen.
    if (ScrobblesStore.getRecords(year).isNullOrEmpty()) {
        try {
            downloaded = ScrobblesRepository.loadYear(year, service, onProgress = { l, t -> onProgress(if (t > 0) (l.toFloat() / t).coerceIn(0f, 1f) else null) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e
        }
    }
    val plays = ScrobblesRepository.recordsWithImports(year).ifEmpty { downloaded }
    if (plays.isEmpty()) error?.let { throw it }
    return plays
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YearRecapBody(nav: NavController, onSeed: (Color?) -> Unit) {
    val base = MaterialTheme.colorScheme
    val container = AppContainer.instance
    val settings = container.settings
    val scope = rememberCoroutineScope()
    val me by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val service = remember(me, apiKey, secret, sessionKey) { LastFmService(apiKey, me, secret, sessionKey) }

    val tz = remember { TimeZone.currentSystemDefault() }
    // Finished years, plus the current year from December 1st (as Spotify Wrapped).
    val lastYear = remember {
        val n = Clock.System.now().toLocalDateTime(tz)
        if (n.monthNumber == 12) n.year else n.year - 1
    }
    // From the first year with plays, which an import can put before the account
    val years = remember {
        val first = ScrobblesRepository.firstYear().coerceAtMost(lastYear)
        (lastYear downTo first).toList()
    }
    var year by remember { mutableStateOf(lastYear) }
    // The year is chosen first; nothing is downloaded before that
    var chosen by remember { mutableStateOf(false) }
    // 0 = the history of the year, 1 = the friends, 2 = pictures and songs (what the loading screen says)
    var stage by remember { mutableStateOf(0) }
    var skipFriends by remember { mutableStateOf(false) }
    var askSkip by remember { mutableStateOf(false) }
    var yearRecords by remember { mutableStateOf<List<Scrobble>>(emptyList()) }
    val blendState = remember(year, service) { YrBlendState() }
    var data by remember { mutableStateOf<YearRecapData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var fetched by remember { mutableStateOf(false) }
    var fetchProg by remember { mutableStateOf(0f) }
    var failed by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var friends by remember { mutableStateOf<YearFriends?>(null) }
    var twinTrack by remember { mutableStateOf<RankedEntry?>(null) }
    var genres by remember { mutableStateOf<YrGenres?>(null) }
    var reload by remember { mutableStateOf(0) }
    // Years fully prepared during this visit: going back to one of them is instant
    // Turning the "merge spellings" setting on or off rebuilds the recap with the new grouping
    val mergeRev by LibraryMerge.changes.collectFlowAsState()
    val loadedYears = remember(service, mergeRev) { HashMap<Int, Pair<YearRecapData, YearFriends?>>() }
    val loadedGenres = remember(service, mergeRev) { HashMap<Int, YrGenres?>() }
    var yearsOpen by remember { mutableStateOf(false) }
    var styleOpen by remember { mutableStateOf(false) }
    // The share cards of the last slide, in a sheet
    var cardsOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    // A finger is on the slide: the story waits (Metrolist)
    var held by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<ShareJob?>(null) }
    // The story waits on the "ready?" screen until the person taps "Let's go"
    var started by remember { mutableStateOf(false) }
    // Highest slide reached, so a slide seen once does not play its animations again
    var visited by remember { mutableStateOf(0) }

    // Metrolist's Wrapped look by default: poster colours and patterns, no picture behind (the ⋮ menu brings it back)
    var bgMode by remember { mutableStateOf(YrBg.from(settings.get(Prefs.yearBg), YrBg.None)) }
    // What goes behind each share card is chosen per card (summary, profile, top artists...)
    var sumBg by remember { mutableStateOf(parseSumBg(settings.get(Prefs.yearSumBg))) }

    var pageCount by remember { mutableStateOf(1) }
    val pagerState = rememberPagerState { max(pageCount, 1) }
    val preview = remember { YrPreview() }
    val styleBackup = remember { YrStyleBackup().also { it.recoverLeftover() } }

    DisposableEffect(Unit) {
        onDispose {
            preview.release()
            styleBackup.restore()
        }
    }
    // Leaving the app stops the music of the recap; coming back plays it again
    val appVisible by com.sanobld.laststats.core.AppVisibility.visible.collectFlowAsState()
    LaunchedEffect(appVisible) { preview.appVisible(appVisible) }
    LaunchedEffect(Unit) {
        while (true) {
            preview.poll()
            // Often enough for smooth fades (in at the start, out and back in when the song loops)
            delay(60)
        }
    }

    // Load the year, then the friends part
    LaunchedEffect(year, service, reload, chosen, mergeRev) {
        if (!chosen) return@LaunchedEffect
        stage = 0
        skipFriends = false
        askSkip = false
        preview.stop()
        started = false
        visited = 0
        data = null
        friends = null
        twinTrack = null
        genres = null
        loading = true
        fetched = false
        fetchProg = 0f
        failed = false
        progress = null
        // Not awaited: while loading the pager is not on screen, and scrolling a pager that was never
        // laid out waits forever (the recap stayed on "Your recap is coming").
        if (pagerState.currentPage != 0) launch { pagerState.scrollToPage(0) }
        loadedYears[year]?.let { (savedData, savedFriends) ->
            friends = savedFriends
            twinTrack = savedFriends?.linkTrack
            genres = loadedGenres[year]
            data = savedData
            fetched = true
            loading = false
            return@LaunchedEffect
        }
        try {
            val records = if (year == YEAR_ALL) {
                val first = ScrobblesRepository.firstYear()
                val last = Clock.System.now().toLocalDateTime(tz).year
                val all = ArrayList<Scrobble>()
                var error: Exception? = null
                for (y in first..last) {
                    try {
                        all.addAll(yrYearPlays(y, service) {})
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e
                    }
                    progress = (y - first + 1f) / (last - first + 1)
                }
                if (all.isEmpty()) error?.let { throw it }
                all
            } else {
                yrYearPlays(year, service) { progress = it }
            }
            yearRecords = records
            val reg = ScrobblesRepository.firstYear()
            var prior: MutableList<List<Scrobble>>? = if (year == YEAR_ALL) null else ArrayList()
            for (y in reg until year) {
                val rs = if (ScrobblesStore.isYearCached(y)) ScrobblesStore.getRecords(y) else null
                if (rs == null) {
                    prior = null
                    break
                }
                prior?.add(rs)
            }
            // The same artist list as the rankings page (it splits "A & B" credits the same way),
            // so both show the same top. Already remembered after the first time; nothing on failure.
            val known = if (LibraryMerge.active) {
                com.sanobld.laststats.data.repository.LibraryRepository.ensureKnown(service, me)
            } else {
                LibraryMerge.knownSync(me)
            }
            val nowMs = Clock.System.now().toEpochMilliseconds()
            // The year before, to compare with: only when it is wholly on the device
            val before = if (year != YEAR_ALL && ScrobblesStore.isYearCached(year - 1)) ScrobblesRepository.recordsWithImports(year - 1) else emptyList()
            val result = withContext(Dispatchers.Default) {
                RecapEngine.computeYear(records, year, reg, known, prior, nowMs, tz)
                    .copy(prevTotal = before.size, prevArtists = before.mapTo(HashSet()) { it.artist.lowercase() }.size)
            }
            // Everything is gathered first, then published in one go: no slide fills up while it is watched
            var fr: YearFriends? = null
            var gen: YrGenres? = null
            if (result.total > 0) {
                // Genres of the year (tags of the top artists, kept on the device): loaded beside the friends
                val genresJob = async {
                    try {
                        yrLoadGenres(result, service, year)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                }
                stage = 1
                // The friends part can be skipped from the loading screen: what is ready so far is kept
                var partial: YearFriends? = null
                val friendsJob = async {
                    val store = container.friendsLibrary
                    // Saved libraries are read from disk first, or the links would be computed on an empty map
                    store.init()
                    progress = null
                    var f = YearFriendsLoader.load(
                        service, year, result.topArtistNames, store.libraries.value, nowMs, tz,
                        mineTracks = result.tracksAll,
                    )
                    partial = f
                    // Friends whose library was never downloaded have no link: download them all, then link again
                    f?.let { base ->
                        store.syncMissing(YearFriendsLoader.wanted(base), service, onProgress = { n, t -> progress = n.toFloat() / t })
                        f = YearFriendsLoader.relink(base, result.topArtistNames, result.tracksAll, store.libraries.value)
                        partial = f
                    }
                    progress = null
                    yrPrefetchStats(service, result)
                    f
                }
                while (friendsJob.isActive && !skipFriends) delay(100)
                fr = if (friendsJob.isCompleted && !friendsJob.isCancelled) {
                    friendsJob.await()
                } else {
                    friendsJob.cancel()
                    partial
                }
                progress = null
                // Never holds the story: tags not back after a few seconds are left out this time
                gen = kotlinx.coroutines.withTimeoutOrNull(12_000) { genresJob.await() }
                genresJob.cancel()
            }
            stage = 2
            friends = fr
            genres = gen
            // The music of the "what links you" slide is a song that really links both of you
            // (not the twin's own number one, which says nothing about you)
            twinTrack = fr?.linkTrack
            data = result
            loading = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            loading = false
            failed = true
        }
    }

    // Profile picture of the person, for the share card
    val photoUrl by produceState("", service) {
        value = try {
            val u = service.getUserInfo()?.image?.best ?: ""
            if (u.isEmpty() || u.contains(DEFAULT_AVATAR)) "" else u
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
    }
    val photoState = rememberNetImage(photoUrl, 720)
    val photo: ImageBitmap? = (photoState as? NetImageState.Ready)?.bitmap
    val photoDark by produceState(false, photo) {
        val bmp = photo
        value = if (bmp == null) false else withContext(Dispatchers.Default) { isDark(bmp) }
    }

    val d = data
    val ready = d != null && d.total > 0
    val yrHaptics by settings.collectAsState(Prefs.yearHaptics)
    val pulse = rememberYrPulse(!LocalReducedMotion.current, preview, yrHaptics)

    // "2019–2026" for the recap over all years
    val span = if (year != YEAR_ALL) null else remember(yearRecords, chosen) {
        val from = yearRecords.minOfOrNull { it.ts }?.let { Instant.fromEpochSeconds(it).toLocalDateTime(tz).year } ?: years.last()
        val to = yearRecords.maxOfOrNull { it.ts }?.let { Instant.fromEpochSeconds(it).toLocalDateTime(tz).year }
            ?: Clock.System.now().toLocalDateTime(tz).year
        if (from < to) "$from–$to" else "$to"
    }

    CompositionLocalProvider(LocalYrSpan provides span) {
    BoxWithConstraints(Modifier.fillMaxSize().background(base.surface)) {
        val cardW = min(maxWidth.value - 56f, 320f).coerceIn(180f, 320f).dp

        val summary: @Composable () -> Unit = {
            if (d != null) {
                YrMetroSummary(d, year, "${yrFmt(yrHours(d.total))} h", sharing = job != null) { cardsOpen = true }
            }
        }
        val candidates = remember(friends) {
            val f = friends
            if (f == null) {
                emptyList()
            } else {
                (f.board.sortedByDescending { it.total }.map { it.name to it.image } + f.images.entries.map { it.key to it.value })
                    .filter { it.first.isNotEmpty() }.distinctBy { it.first.lowercase() }
            }
        }
        val blendSlide: @Composable () -> Unit = {
            YrBlendSlide(base, blendState, year, friends?.myImage?.ifEmpty { null } ?: photoUrl, candidates, service) { yearRecords }
        }
        val slides = if (ready && d != null) buildYearSlides(d, year, friends, twinTrack, summary, blendSlide.takeIf { year != YEAR_ALL }, blendReady = { blendState.result != null }, genres = genres) else emptyList()
        val count = slides.size
        SideEffect { if (pageCount != count) pageCount = count }
        val page = pagerState.currentPage.coerceIn(0, max(count - 1, 0))
        val last = ready && page >= count - 1
        val cur = slides.getOrNull(page)
        // One background mode for every slide: changing it once keeps it for the whole story
        val mode = bgMode
        val bgReq = if (ready && !last && mode != YrBg.None) cur?.bg else null
        val bgFull = bgReq != null && mode == YrBg.Full
        val bgBand = bgReq != null && mode == YrBg.Band
        val onImg = bgFull || bgBand
        // Metrolist Wrapped posters: each slide has its own palette, alternating light and dark
        val posterOn = ready && started
        val moving = yrMotion()
        // Colours of the bar fade from one slide to the next instead of jumping
        val topFg by androidx.compose.animation.animateColorAsState(
            if (onImg) Color.White else if (posterOn) yrPalette(base, page).ink else base.onSurface, tween(450), label = "topFg",
        )
        val shapeInk by androidx.compose.animation.animateColorAsState(
            if (bgFull && started) Color.White else if (posterOn) yrPalette(base, page).ink else base.primary, tween(450), label = "shapeInk",
        )
        val slidesNow = rememberUpdatedState(slides)

        // Real loading before the story: every picture and every song is downloaded first
        // (songs go to temporary files deleted when the story closes), so nothing loads during it
        LaunchedEffect(ready, year) {
            val dd = data
            if (!ready || fetched || dd == null) return@LaunchedEffect
            stage = 2
            val sl = slidesNow.value
            val songs = sl.mapNotNull { it.preview }.distinct()
            val pics = (
                sl.mapNotNull { it.bg } +
                    dd.artists.take(15).map { PvReq.of("artists", it) } +
                    dd.tracks.take(15).map { PvReq.of("tracks", it) } +
                    dd.albums.take(15).map { PvReq.of("albums", it) } +
                    // Covers of the "what links you" and friend tree slides
                    friends?.shared.orEmpty().take(2).map { PvReq("artists", it, "") } +
                    friends?.tree.orEmpty().mapNotNull {
                        when {
                            it.track.isNotEmpty() -> PvReq("tracks", it.track, it.artist)
                            it.artist.isNotEmpty() -> PvReq("artists", it.artist, "")
                            else -> null
                        }
                    }
                ).distinct()
            val avatars = friends?.let { f -> (f.images.values + f.board.map { it.image } + f.myImage).filter { it.isNotEmpty() }.distinct() }.orEmpty()
            val total = (songs.size + pics.size).coerceAtLeast(1)
            var done = 0
            kotlinx.coroutines.withTimeoutOrNull(90_000) {
                kotlinx.coroutines.coroutineScope {
                    val imgs = launch {
                        pics.chunked(6).forEach { group ->
                            group.map { q -> async { yrPrefetchImage(q) } }.forEach { it.await() }
                            done += group.size
                            fetchProg = done.toFloat() / total
                        }
                    }
                    launch { avatars.chunked(6).forEach { group -> group.map { async { yrPrefetchUrl(it) } }.forEach { it.await() } } }
                    preview.prefetch(songs) {
                        done++
                        fetchProg = done.toFloat() / total
                    }
                    imgs.join()
                }
            }
            fetchProg = 1f
            fetched = true
            loadedYears[year] = dd to friends
            loadedGenres[year] = genres
        }
        LaunchedEffect(page) { if (page > visited) visited = page }
        val coverColours by settings.collectAsState(Prefs.yearCoverColours)
        val ownColour by settings.collectAsState(Prefs.yearOwnColour)
        val colourReq = cur?.bg
        LaunchedEffect(started, ready, year, chosen, colourReq, coverColours, ownColour) {
            when {
                // A colour chosen in the style sheet wins over the year colour; the picker keeps the app's
                !chosen || (ownColour && !coverColours) -> onSeed(null)
                !coverColours || !started || !ready -> onSeed(yearSeed(year))
                colourReq != null -> {
                    val url = yrResolveUrl(colourReq.type, colourReq.name, colourReq.artist)
                    com.sanobld.laststats.ui.theme.ArtworkColor.seedOf(url)?.let { onSeed(it) }
                }
            }
        }
        LaunchedEffect(page, ready, started) {
            if (!ready || !started) {
                preview.stop()
                return@LaunchedEffect
            }
            preview.playFor(slidesNow.value.getOrNull(page)?.preview)
        }
        LaunchedEffect(page, ready) {
            if (ready && slidesNow.value.size > 1 && page == slidesNow.value.size - 1) showM3Confetti()
        }

        fun go(to: Int) {
            val target = to.coerceIn(0, max(count - 1, 0))
            scope.launch {
                if (moving) pagerState.animateScrollToPage(target, animationSpec = YrSwipeSpring) else pagerState.scrollToPage(target)
            }
        }

        // The story moves on by itself, as Metrolist's: the segment of the slide fills up, then the next slide comes.
        // It waits while a finger is down, a question is being asked, or anything is open over it.
        val auto by settings.collectAsState(Prefs.yearAutoPlay)
        val timer = remember { androidx.compose.animation.core.Animatable(0f) }
        var timerFor by remember { mutableStateOf(-1 to 0) }
        // Counts the ranks touched on a slide: each one gives its full time back
        var touched by remember { mutableStateOf(0) }
        val runs = auto && moving && posterOn && !last && cur?.interactive != true && appVisible && !held && !menuOpen &&
            !styleOpen && !cardsOpen && job == null && !YrAskMemory.asking.containsKey(page)
        LaunchedEffect(page, runs, pagerState.isScrollInProgress, touched) {
            val visit = page to touched
            if (timerFor != visit) {
                timerFor = visit
                timer.snapTo(0f)
            }
            if (!runs || pagerState.isScrollInProgress) return@LaunchedEffect
            timer.animateTo(1f, tween(((1f - timer.value) * YR_SLIDE_MS).toInt(), easing = androidx.compose.animation.core.LinearEasing))
            go(page + 1)
        }

        // Background: soft tonal gradient before the story, then the poster palettes of Metrolist's Wrapped
        // (colour blends with the swipe, glow pools drift slowly) + Material shapes floating along the edges
        if (posterOn) {
            val palettes = remember(base, count) { List(max(count, 1)) { yrPalette(base, it) } }
            // Without animations the slide changes at once: only the colour behind it still fades
            val ground = remember { androidx.compose.animation.core.Animatable(page.toFloat()) }
            LaunchedEffect(moving) {
                if (moving) return@LaunchedEffect
                androidx.compose.runtime.snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }.collectLatest { at ->
                    // A finger moves it little by little; a tap jumps a whole slide
                    if (kotlin.math.abs(at - ground.value) < 0.5f) ground.snapTo(at) else ground.animateTo(at, tween(450))
                }
            }
            YrPosterBackdrop(
                palettes = palettes,
                position = { if (moving) pagerState.currentPage + pagerState.currentPageOffsetFraction else ground.value },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to base.primaryContainer.copy(alpha = 0.75f), 0.55f to base.surface, 1f to base.surface,
                    ),
                ),
            )
        }

        Crossfade(
            targetState = if (started) bgReq?.let { it to bgBand } else null,
            animationSpec = tween(450),
            modifier = Modifier.fillMaxSize(),
            label = "yrBackdrop",
        ) { t ->
            if (t != null) YrBackdrop(t.first, t.second)
        }
        // Floating shapes, also over a full screen picture where they become see-through
        CompositionLocalProvider(LocalYrPulse provides pulse) {
            YrShapeField(
                layout = if (ready && started) page else -1,
                colors = if ((bgFull && started) || posterOn) {
                    val ink = shapeInk
                    listOf(ink.copy(alpha = 0.10f), ink.copy(alpha = 0.07f), ink.copy(alpha = 0.12f), ink.copy(alpha = 0.06f))
                } else {
                    listOf(
                        base.primary.copy(alpha = 0.14f), base.tertiary.copy(alpha = 0.12f),
                        base.secondary.copy(alpha = 0.12f), base.primaryContainer.copy(alpha = 0.5f),
                    )
                },
                calm = !ready || !started,
            )
        }

        CompositionLocalProvider(LocalYrPulse provides pulse, LocalYrHaptics provides yrHaptics, LocalYrService provides service) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                // Story segments
                if (ready && started) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 4.dp, end = 14.dp)) {
                        // Metrolist's chapter rail: the segment of the slide fills with its time
                        for (i in 0 until count) {
                            Box(
                                Modifier.weight(1f).height(24.dp)
                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { go(i) }
                                    .drawBehind {
                                        val h = 5.dp.toPx()
                                        val gap = 2.dp.toPx()
                                        val w = size.width - gap * 2
                                        val top = (size.height - h) / 2f
                                        val r = androidx.compose.ui.geometry.CornerRadius(h / 2f)
                                        drawRoundRect(topFg.copy(alpha = 0.28f), Offset(gap, top), Size(w, h), r)
                                        val fill = when {
                                            i < page -> 1f
                                            i > page -> 0f
                                            auto && moving && !last && cur?.interactive != true -> timer.value
                                            else -> 1f
                                        }
                                        val x = if (layoutDirection == LayoutDirection.Rtl) gap + w * (1f - fill) else gap
                                        if (fill > 0f) drawRoundRect(topFg, Offset(x, top), Size(w * fill, h), r)
                                    },
                            )
                        }
                    }
                }
                // Close, share and options in one group on the left (as every page), the song on the right
                Box(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 16.dp)) {
                    val onStory = ready && started
                    val actions = buildList {
                        add("close")
                        if (onStory && !last && cur?.shareable?.invoke() != false) add("share")
                        if (onStory && !last) add("more")
                    }
                    Row(
                        Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val colors = if (posterOn) {
                            androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(containerColor = topFg.copy(alpha = 0.16f), contentColor = topFg)
                        } else {
                            androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors()
                        }
                        actions.forEachIndexed { i, action ->
                            val shape = com.sanobld.laststats.ui.components.m3GroupShape(i, actions.size)
                            when (action) {
                                "close" -> YrBarButton(Icons.Rounded.Close, tx("svc_back"), shape, colors) { nav.pop() }
                                "share" -> YrBarButton(Icons.Rounded.IosShare, L.commonShare, shape, colors) { if (job == null) job = ShareJob.Slide(page) }
                                else -> Box {
                                    YrBarButton(Icons.Rounded.MoreVert, tx("yr_more"), shape, colors) { menuOpen = true }
                                    DropdownMenu(menuOpen, { menuOpen = false }, shape = RoundedCornerShape(20.dp)) {
                                        // Vibrations of the story (beats, cards) on or off
                                        DropdownMenuItem(
                                            text = { Text(tx("yr_vibrations")) },
                                            leadingIcon = { Icon(Icons.Rounded.Vibration, null) },
                                            trailingIcon = {
                                                androidx.compose.material3.Switch(
                                                    checked = yrHaptics,
                                                    onCheckedChange = { settings.put(Prefs.yearHaptics, it) },
                                                    modifier = Modifier.height(24.dp),
                                                )
                                            },
                                            onClick = { settings.put(Prefs.yearHaptics, !yrHaptics) },
                                        )
                                        val coverOn by settings.collectAsState(Prefs.yearCoverColours)
                                        DropdownMenuItem(
                                            text = { Text(tx("yr_cover_colours")) },
                                            leadingIcon = { Icon(Icons.Rounded.Palette, null) },
                                            trailingIcon = {
                                                androidx.compose.material3.Switch(
                                                    checked = coverOn,
                                                    onCheckedChange = { settings.put(Prefs.yearCoverColours, it); settings.put(Prefs.yearOwnColour, false) },
                                                    modifier = Modifier.height(24.dp),
                                                )
                                            },
                                            onClick = { settings.put(Prefs.yearCoverColours, !coverOn); settings.put(Prefs.yearOwnColour, false) },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(tx("yr_auto")) },
                                            leadingIcon = { Icon(Icons.Rounded.Slideshow, null) },
                                            trailingIcon = {
                                                androidx.compose.material3.Switch(
                                                    checked = auto,
                                                    onCheckedChange = { settings.put(Prefs.yearAutoPlay, it) },
                                                    modifier = Modifier.height(24.dp),
                                                )
                                            },
                                            onClick = { settings.put(Prefs.yearAutoPlay, !auto) },
                                        )
                                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                        for (m in YrBg.entries) {
                                            DropdownMenuItem(
                                                text = { Text(tx("yr_bg_${m.key}")) },
                                                leadingIcon = {
                                                    Icon(
                                                        when (m) {
                                                            YrBg.Full -> Icons.Rounded.Fullscreen
                                                            YrBg.Band -> Icons.Rounded.CropLandscape
                                                            YrBg.None -> Icons.Rounded.HideImage
                                                        },
                                                        null,
                                                    )
                                                },
                                                trailingIcon = { if (m == mode) Icon(Icons.Rounded.Check, null, tint = base.primary) },
                                                onClick = {
                                                    menuOpen = false
                                                    bgMode = m
                                                    settings.put(Prefs.yearBg, m.key)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (onStory && preview.title.isNotEmpty()) {
                        Box(Modifier.align(Alignment.CenterEnd)) {
                            YrDisc(preview.cover, preview.playing, preview.progress, topFg, base) { preview.toggle() }
                        }
                    }
                }

                // Loading, then the content, with a soft crossfade between them
                val phase = when {
                    !chosen -> -1
                    loading -> 0
                    ready && !fetched -> 1
                    else -> 2
                }
                androidx.compose.animation.Crossfade(phase, Modifier.weight(1f).fillMaxWidth(), animationSpec = tween(450), label = "yrPhase") { ph ->
                Box(Modifier.fillMaxSize()) {
                    when {
                        ph == -1 -> YrYearPicker(base, years) { y ->
                            year = y
                            chosen = true
                        }
                        // The history of the year itself cannot be skipped (there is nothing to show without it)
                        ph == 0 -> YrLoading(
                            base, progress,
                            if (stage == 1) tx("yr_stage_friends") else tx("yr_prep"),
                            onSkip = if (stage == 1) ({ askSkip = true }) else null,
                        )
                        ph == 1 -> YrLoading(base, fetchProg, tx("yr_prefetch"), onSkip = { askSkip = true })
                        failed || !ready -> Column(
                            Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(if (failed) Icons.Rounded.CloudOff else Icons.Rounded.MusicOff, null, Modifier.size(48.dp), tint = yrSoft(base))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                if (failed) tx("yr_error") else ytx("yr_empty", mapOf("year" to "$year")),
                                textAlign = TextAlign.Center, color = yrSoft(base), fontSize = 15.sp,
                            )
                            Spacer(Modifier.height(16.dp))
                            Box {
                                M3Chip(if (year == YEAR_ALL) tx("yr_all") else "$year", false, { yearsOpen = true }, icon = Icons.Rounded.ExpandMore)
                                YearMenu(yearsOpen, years, year, { yearsOpen = false }) {
                                    yearsOpen = false
                                    if (it != year) year = it
                                }
                            }
                            if (failed) {
                                Spacer(Modifier.height(12.dp))
                                FilledTonalButton(onClick = { reload++ }) { Text(tx("yr_retry")) }
                            }
                        }
                        !started -> YrGateScreen(
                            base, year,
                            yearChip = {
                                Box {
                                    M3Chip(if (year == YEAR_ALL) tx("yr_all") else "$year", false, { yearsOpen = true }, icon = Icons.Rounded.ExpandMore)
                                    YearMenu(yearsOpen, years, year, { yearsOpen = false }) {
                                        yearsOpen = false
                                        if (it != year) year = it
                                    }
                                }
                            },
                            onGo = { started = true },
                        )
                        else -> {
                            val nav2 = remember(pagerState, count) {
                                YrNav(current = { pagerState.currentPage }, next = { from -> if (pagerState.currentPage == from) go(from + 1) })
                            }
                            CompositionLocalProvider(LocalYrNav provides nav2) {
                                val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                                val focus = remember { FocusRequester() }
                                LaunchedEffect(Unit) { focus.requestFocus() }
                                var wheelAt by remember { mutableStateOf(0L) }
                                Box(
                                    Modifier.fillMaxSize()
                                        // Computer: arrow keys and mouse wheel turn the slides
                                        .onKeyEvent { e ->
                                            val step = when (e.key) {
                                                Key.DirectionRight -> if (rtl) -1 else 1
                                                Key.DirectionLeft -> if (rtl) 1 else -1
                                                else -> 0
                                            }
                                            if (step == 0 || e.type != KeyEventType.KeyDown) false else { go(page + step); true }
                                        }
                                        .focusRequester(focus).focusable()
                                        .pointerInput(count) {
                                            awaitPointerEventScope {
                                                while (true) {
                                                    val e = awaitPointerEvent()
                                                    val c = e.changes.firstOrNull() ?: continue
                                                    if (e.type != PointerEventType.Scroll || c.isConsumed) continue
                                                    val dy = c.scrollDelta.y
                                                    // One slide per turn of the wheel, however many events it sends
                                                    if (kotlin.math.abs(dy) < 0.5f || c.uptimeMillis - wheelAt < 450) continue
                                                    wheelAt = c.uptimeMillis
                                                    go(pagerState.currentPage + if (dy > 0) 1 else -1)
                                                }
                                            }
                                        }
                                        .pointerInput(count, rtl) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                held = true
                                                try {
                                                    val movingAtDown = pagerState.isScrollInProgress
                                                    // A press on a button or on the artwork is not a page turn
                                                    val taken = down.isConsumed
                                                    val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                                                    if (taken || movingAtDown || pagerState.isScrollInProgress) return@awaitEachGesture
                                                    // A long press only holds the story
                                                    if (up.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) return@awaitEachGesture
                                                    val at = pagerState.currentPage
                                                    if (slidesNow.value.getOrNull(at)?.interactive == true) return@awaitEachGesture
                                                    // Like a story: the first third goes back, the rest goes on
                                                    val back = if (rtl) down.position.x > size.width * 2 / 3f else down.position.x < size.width / 3f
                                                    if (back) go(at - 1) else if (!YrAskMemory.answer(at)) go(at + 1)
                                                } finally {
                                                    held = false
                                                }
                                            }
                                        },
                                ) {
                                    HorizontalPager(
                                        pagerState, Modifier.fillMaxSize(),
                                        // A short swipe is enough to change slide (like a story): 15 % of the
                                        // screen or a quick flick, instead of half the screen
                                        flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                                            state = pagerState,
                                            snapPositionalThreshold = 0.15f,
                                            snapAnimationSpec = if (moving) YrSwipeSpring else androidx.compose.animation.core.snap(),
                                        ),
                                    ) { i ->
                                        // A slide plays its entrance as soon as its edge comes in, not while prepared off screen
                                        val reached by remember(i) {
                                            androidx.compose.runtime.derivedStateOf {
                                                i <= visited || kotlin.math.abs(pagerState.currentPage + pagerState.currentPageOffsetFraction - i) < 1f
                                            }
                                        }
                                        val sheet = remember { YrPage() }
                                        BoxWithConstraints(Modifier.fillMaxSize().onPlaced { sheet.coords = it }) {
                                            if (reached) {
                                                val playHere: (PvReq?) -> Unit = { req ->
                                                    if (pagerState.currentPage == i) {
                                                        touched++
                                                        scope.launch { preview.playFor(req) }
                                                    }
                                                }
                                                val sd = slides.getOrNull(i)
                                                // The last slide never shows a picture behind it (see bgReq)
                                                val onImg = sd?.bg != null && i < count - 1 && bgMode == YrBg.Full
                                                // Metrolist's stage: what is left once the texts have their room, 220 to 440 dp
                                                val stage = (maxHeight - 380.dp).coerceIn(200.dp, 420.dp)
                                                val spin = remember(i) { { i - pagerState.currentPage - pagerState.currentPageOffsetFraction } }
                                                val wide = maxWidth >= 840.dp && maxWidth > maxHeight
                                                CompositionLocalProvider(
                                                    LocalYrIndex provides i, LocalYrPlay provides playHere, LocalYrStage provides stage,
                                                    LocalYrSpin provides spin, LocalYrPage provides sheet, LocalYrWide provides wide,
                                                ) {
                                                    if (onImg) YrImageScheme(base, sd?.bg) { sd?.content?.invoke() }
                                                    else YrPosterScheme(base, i) { sd?.content?.invoke() }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }

        if (cardsOpen && d != null) {
            androidx.compose.material3.ModalBottomSheet(
                onDismissRequest = { cardsOpen = false },
                sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = base.surfaceContainerLow,
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 20.dp)) {
                    SummaryBlock(
                        cardW = cardW, year = year, username = me, d = d, photo = photo, photoDark = photoDark,
                        sumBg = sumBg,
                        onSumBg = { kind, bg ->
                            val next = sumBg + (kind to bg)
                            sumBg = next
                            settings.put(Prefs.yearSumBg, encodeSumBg(next))
                        },
                        sharing = job != null,
                        onShare = { job = ShareJob.Summary(it) },
                        onStyle = { styleOpen = true },
                    )
                }
            }
        }

        if (styleOpen) YearRecapStyleSheet(styleBackup) { styleOpen = false }

        // Skipping the loading: a word of warning first, as some parts may be missing or late
        if (askSkip) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { askSkip = false },
                icon = { Icon(Icons.Rounded.FastForward, null) },
                title = { Text(tx("yr_skip_t")) },
                text = { Text(if (loading) tx("yr_skip_body_friends") else tx("yr_skip_body")) },
                confirmButton = {
                    com.sanobld.laststats.ui.components.M3DialogButtons(
                        dismissLabel = tx("yr_skip_wait"),
                        onDismiss = { askSkip = false },
                        confirmLabel = tx("yr_skip_go"),
                        onConfirm = {
                            askSkip = false
                            if (loading) skipFriends = true else fetched = true
                        },
                    )
                },
            )
        }

        val j = job
        if (j != null && d != null) {
            val idx = if (j is ShareJob.Slide) j.index.coerceIn(0, max(count - 1, 0)) else count - 1
            val kind = (j as? ShareJob.Summary)?.kind ?: "summary"
            val kindBg = effectiveSumBg(sumBg, kind, photo != null)
            val def = slides.getOrNull(idx)
            val cover = if (j is ShareJob.Slide) (if (bgMode != YrBg.None) def?.bg else null) else null
            // The slides download public numbers (world / hidden gem): they need the same service as on screen
            CompositionLocalProvider(LocalYrService provides service) {
            // A shared slide keeps its poster colours (the card ground and header read the ambient scheme)
            val posterCard: @Composable (@Composable () -> Unit) -> Unit =
                if (j is ShareJob.Slide && !(cover != null && bgMode == YrBg.Full)) { inner -> YrPosterScheme(base, idx) { inner() } }
                else { inner -> inner() }
            posterCard {
            YrShareDialog(
                single = j is ShareJob.Slide,
                year = year, username = me, d = d,
                photo = if (j is ShareJob.Summary) photo else null,
                backdrop = kindBg,
                photoDark = photoDark,
                cover = if (j is ShareJob.Summary) yrSumCover(kind, kindBg, d) else cover,
                kind = kind,
                heroCover = j is ShareJob.Slide && cover != null && bgMode == YrBg.Full,
                slideContent = if (j is ShareJob.Slide) def?.content?.let { c ->
                    val onImg = cover != null && bgMode == YrBg.Full
                    @Composable { if (onImg) YrImageScheme(base, cover) { c() } else YrPosterScheme(base, idx) { c() } }
                } else null,
                fileName = "laststats_year_${me}_${if (year == YEAR_ALL) "all" else "$year"}_${if (j is ShareJob.Slide) "${idx + 1}" else kind}.png",
                onDone = { job = null },
            )
            }
            }
        }
    }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YearMenu(open: Boolean, years: List<Int>, selected: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val all = tx("yr_all")
    // Bubble menu with a bounce (Metrolist style); the old chip grid in a dropdown crashed (two scrolls)
    com.sanobld.laststats.ui.components.M3BubbleMenu(
        expanded = open, onDismiss = onDismiss, options = listOf(YEAR_ALL) + years, selected = selected,
        onSelect = onPick, label = { if (it == YEAR_ALL) all else "$it" },
    )
}

/** Metrolist's expressive spatial spring: the swipe lands with a hint of bounce. */
private val YrSwipeSpring = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.8f, stiffness = 380f)

/** Time a slide stays before the next one comes by itself. */
private const val YR_SLIDE_MS = 12_000

/** One button of the bar over the story, in the shape of its place in the group. */
@Composable
private fun YrBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    shape: androidx.compose.ui.graphics.Shape,
    colors: androidx.compose.material3.IconButtonColors,
    onClick: () -> Unit,
) {
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    com.sanobld.laststats.ui.components.M3PressRow(fill = false, expandedRatio = 0.35f, minGrowth = 14.dp) {
        FilledTonalIconButton(
            onClick = { haptic(com.sanobld.laststats.core.M3Haptic.Light); onClick() },
            modifier = Modifier.ownWidth().size(48.dp, 40.dp), shape = shape, colors = colors,
        ) { Icon(icon, label) }
    }
}

/** Cards that can be shared from the last slide, one per page. */
private val SumKinds = listOf("summary", "profile", "artists", "tracks", "albums")

/** Background choice of every share card, read from the saved text. A plain value (older versions) fits all cards. */
private fun parseSumBg(raw: String): Map<String, String> {
    if (raw.isEmpty()) return emptyMap()
    if (!raw.contains('=')) return mapOf("*" to raw)
    val out = HashMap<String, String>()
    for (part in raw.split(';')) {
        val kv = part.split('=', limit = 2)
        if (kv.size == 2 && kv[0].isNotEmpty() && kv[1].isNotEmpty()) out[kv[0]] = kv[1]
    }
    return out
}

private fun encodeSumBg(m: Map<String, String>): String = m.entries.joinToString(";") { "${it.key}=${it.value}" }

/**
 * What is behind the card [kind]: "cover" (the #1 of the card in a band), "full" (the #1 over the whole card),
 * "mosaic" (the year's covers), "gradient" (colours only), "profile" (the photo) or "none".
 * The profile card already shows the photo in its body: it only offers the #1 cover or nothing.
 * Without a photo, "profile" falls back to the cover.
 */
private fun effectiveSumBg(m: Map<String, String>, kind: String, hasPhoto: Boolean): String {
    val v = m[kind] ?: m["*"] ?: if (kind == "profile") "none" else "cover"
    return when {
        v == "profile" && (kind == "profile" || !hasPhoto) -> if (kind == "profile") "none" else "cover"
        else -> v
    }
}

/** The cover in the band of a card of the last slide, for its background choice [bg]. */
private fun yrSumCover(kind: String, bg: String, d: YearRecapData): PvReq? =
    if (bg == "cover" || bg == "full") yrTopOf(if (kind == "profile" || kind == "summary") "artists" else kind, d) else null

/**
 * What the share button of the last slide opens: several 9:16 cards to swipe (summary, profile, top artists, tracks, albums),
 * what to show behind each one, and the share and style buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SummaryBlock(
    cardW: Dp,
    year: Int,
    username: String,
    d: YearRecapData,
    photo: ImageBitmap?,
    photoDark: Boolean,
    sumBg: Map<String, String>,
    onSumBg: (kind: String, bg: String) -> Unit,
    sharing: Boolean,
    onShare: (String) -> Unit,
    onStyle: () -> Unit,
) {
    val base = MaterialTheme.colorScheme
    val kinds = remember(d) {
        SumKinds.filter {
            when (it) {
                "tracks" -> d.tracks.isNotEmpty()
                "albums" -> d.albums.isNotEmpty()
                "artists" -> d.artists.isNotEmpty()
                else -> true
            }
        }
    }
    val pager = androidx.compose.foundation.pager.rememberPagerState { kinds.size }
    val kind = kinds.getOrElse(pager.currentPage) { "summary" }
    val bg = effectiveSumBg(sumBg, kind, photo != null)
    val cardH = cardW * 16f / 9f
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    LaunchedEffect(pager) {
        androidx.compose.runtime.snapshotFlow { pager.currentPage }.collect { haptic(com.sanobld.laststats.core.M3Haptic.Selection) }
    }
    // Carousel: the card in front at full size, its neighbours peek smaller and dimmed.
    // Every card is the real 360 x 640 card scaled into its slot (same drawing as the shared picture).
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    // Height of the card that really fits the page width: no empty band above or below it
    val pageH = if (cardH < (maxWidth - 88.dp) * 16f / 9f) cardH else (maxWidth - 88.dp) * 16f / 9f
    androidx.compose.foundation.pager.HorizontalPager(
        pager, Modifier.fillMaxWidth().height(pageH),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 44.dp),
        pageSpacing = 4.dp,
    ) { i ->
        val k = kinds[i]
        val kBg = effectiveSumBg(sumBg, k, photo != null)
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val off = kotlin.math.abs((pager.currentPage - i) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                val sc = 1f - 0.1f * off
                scaleX = sc
                scaleY = sc
                alpha = 1f - 0.45f * off
            },
            contentAlignment = Alignment.Center,
        ) {
            YrScaledCard {
                YrShareCard(
                    year = year, username = username, data = d, hours = yrHours(d.total),
                    photo = photo, photoDark = photoDark,
                    cover = yrSumCover(k, kBg, d), heroCover = false, slide = null, kind = k, backdrop = kBg,
                )
            }
        }
    }
    }
    // Page dots
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        kinds.forEachIndexed { i, _ ->
            val on = i == pager.currentPage
            val w by androidx.compose.animation.core.animateDpAsState(if (on) 20.dp else 6.dp, label = "dot")
            Box(Modifier.padding(horizontal = 3.dp).size(w, 6.dp).clip(RoundedCornerShape(3.dp)).background(if (on) base.primary else base.primary.copy(alpha = 0.3f)))
        }
    }
    // What goes behind the card on screen: one connected button group, three a row
    val options = buildList {
        add("cover" to tx("yr_bg_top1"))
        add("full" to tx("yr_bg_top1_full"))
        add("mosaic" to tx("yr_bg_mosaic"))
        add("gradient" to tx("yr_bg_gradient"))
        if (photo != null && kind != "profile") add("profile" to tx("yr_bg_photo"))
        add("none" to tx("yr_sum_none"))
    }
    // The buttons share the width of the screen (a large text size never pushes one off screen)
    for ((rowIndex, rowOptions) in options.chunked(3).withIndex()) Row(
        Modifier.padding(top = if (rowIndex == 0) 12.dp else 2.dp).padding(horizontal = 20.dp).fillMaxWidth().widthIn(max = 460.dp)
            .align(Alignment.CenterHorizontally).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val rows = (options.size + 2) / 3
        rowOptions.forEachIndexed { i, (v, label) ->
            val on = v == bg
            val c by androidx.compose.animation.animateColorAsState(if (on) base.primary else base.secondaryContainer, label = "bgOpt")
            val fc by androidx.compose.animation.animateColorAsState(if (on) base.onPrimary else base.onSecondaryContainer, label = "bgOptFg")
            val outer = 24.dp
            val inner by androidx.compose.animation.core.animateDpAsState(if (on) 24.dp else 6.dp, label = "bgOptR")
            // Round outside corners of the whole group only: the first row rounds its top, the last its bottom
            val top = rowIndex == 0
            val bottom = rowIndex == rows - 1
            val first = i == 0
            val last = i == rowOptions.lastIndex
            val shape = RoundedCornerShape(
                topStart = if (first && top) outer else inner, bottomStart = if (first && bottom) outer else inner,
                topEnd = if (last && top) outer else inner, bottomEnd = if (last && bottom) outer else inner,
            )
            Box(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).m3Clickable(onClick = { haptic(com.sanobld.laststats.core.M3Haptic.Selection); onSumBg(kind, v) }, shape = shape).clip(shape).background(c)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = fc, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, lineHeight = 17.sp, textAlign = TextAlign.Center)
            }
        }
    }
    Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) {
    com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 3.dp) {
        Button(onClick = { haptic(com.sanobld.laststats.core.M3Haptic.Medium); onShare(kind) }, enabled = !sharing, modifier = Modifier.ownWidth().height(52.dp), shape = com.sanobld.laststats.ui.components.m3GroupShape(0, 2)) {
            if (sharing) M3Spinner(Modifier.size(18.dp), color = base.onPrimary)
            else Icon(Icons.Rounded.IosShare, null)
            Spacer(Modifier.width(8.dp))
            Text(L.commonShare, fontWeight = FontWeight.Bold)
        }
        FilledTonalIconButton(onClick = onStyle, modifier = Modifier.ownWidth().size(60.dp, 52.dp), shape = com.sanobld.laststats.ui.components.m3GroupShape(1, 2)) { Icon(Icons.Rounded.Palette, tx("yr_style")) }
    }
    }
}

/**
 * Draws the card at 1080 x 1920 pixels off the normal size, waits for the pictures, turns it into a PNG and shares it.
 * The card is shown small on screen while this runs.
 */
@Composable
private fun YrShareDialog(
    single: Boolean,
    year: Int,
    username: String,
    d: YearRecapData,
    photo: ImageBitmap?,
    photoDark: Boolean,
    cover: PvReq?,
    heroCover: Boolean,
    slideContent: (@Composable () -> Unit)?,
    fileName: String,
    kind: String = "summary",
    backdrop: String = "none",
    onDone: () -> Unit,
) {
    val shareWait = remember { com.sanobld.laststats.ui.components.ShareWait() }
    val layer = rememberGraphicsLayer()
    LaunchedEffect(Unit) {
        // Wait for the covers and the downloaded numbers to be drawn.
        shareWait.awaitReady(12_000)
        try {
            // Some data never arrived (loader still on the card): do not share a picture with a loader in it
            if (shareWait.missing > 0) throw IllegalStateException("share card incomplete")
            val bmp = layer.toImageBitmap()
            AppShare.shareBytes(fileName, encodePng(bmp))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            M3Overlay.toast(tx("yr_share_err"))
        }
        onDone()
    }
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, dismissOnBackPress = false)) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val fit = min(constraints.maxWidth / 1080f, constraints.maxHeight / 1920f) * 0.9f
            CompositionLocalProvider(LocalDensity provides Density(3f, 1f), LocalYrInstant provides single) {
                Box(
                    Modifier
                        .graphicsLayer { scaleX = fit; scaleY = fit }
                        .requiredSize(360.dp, 640.dp)
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        },
                ) {
 com.sanobld.laststats.ui.components.ShareContent(shareWait) {
                    YrShareCard(
                        year = year, username = username, data = d, hours = yrHours(d.total),
                        photo = photo, photoDark = photoDark, cover = cover, heroCover = heroCover, slide = slideContent, kind = kind, backdrop = backdrop,
                    )
                }
}
            }
        }
    }
}

/** True when the picture is mostly dark, so the header text on it must be white. */
private fun isDark(bmp: ImageBitmap): Boolean {
    val w = bmp.width
    val h = bmp.height
    if (w <= 0 || h <= 0) return false
    val px = IntArray(w * h)
    bmp.readPixels(px, 0, 0, w, h)
    val step = max(1, min(w, h) / 32)
    var sum = 0.0
    var n = 0
    var y = 0
    while (y < h) {
        var x = 0
        while (x < w) {
            val p = px[y * w + x]
            if ((p ushr 24) >= 200) {
                sum += 0.299 * ((p shr 16) and 255) + 0.587 * ((p shr 8) and 255) + 0.114 * (p and 255)
                n++
            }
            x += step
        }
        y += step
    }
    return n > 0 && sum / n < 140
}

/** Loading screen: the logo in a turning shape, what is happening, and a wavy progress line. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YrLoading(s: ColorScheme, progress: Float?, label: String = tx("yr_prep"), onSkip: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        PulseBlob(130.dp, s.primaryContainer, MaterialShapes.Cookie9) {
            com.sanobld.laststats.ui.components.MonoMark(72.dp, com.sanobld.laststats.ui.components.monoMarkColor(s.primaryContainer))
        }
        Spacer(Modifier.height(28.dp))
        // Same words as the original app: what is being prepared, then the wavy line
        Text(
            label, textAlign = TextAlign.Center, color = s.onSurface,
            fontSize = 20.sp, fontWeight = FontWeight.Black, lineHeight = 24.sp,
        )
        Spacer(Modifier.height(24.dp))
        if (progress == null) {
            LinearWavyProgressIndicator(Modifier.width(200.dp))
        } else {
            val v by animateFloatAsState(progress, tween(400), label = "yrLoad")
            LinearWavyProgressIndicator(progress = { v }, modifier = Modifier.width(200.dp))
            Spacer(Modifier.height(8.dp))
            Text("${(v * 100).toInt()} %", color = yrSoft(s), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        if (onSkip != null) {
            // Shown after a moment: a quick load never offers it
            var show by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(2500)
                show = true
            }
            Spacer(Modifier.height(28.dp))
            androidx.compose.animation.AnimatedVisibility(show, enter = androidx.compose.animation.fadeIn(tween(300))) {
                androidx.compose.material3.OutlinedButton(onClick = onSkip, shape = RoundedCornerShape(24.dp)) {
                    Icon(Icons.Rounded.FastForward, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tx("yr_skip"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** First screen of the recap: which year to relive. Nothing is downloaded before the choice. */
@Composable
private fun YrYearPicker(s: ColorScheme, years: List<Int>, onPick: (Int) -> Unit) {
    // Years brought by imported files have plays to count before the history joins them
    val counts by produceState(years.associateWith { ScrobblesStore.yearSize(it) }, years) {
        val imported = ImportedPlaysStore.years().toSet()
        value = years.associateWith { y ->
            if (y in imported) ScrobblesRepository.recordsWithImports(y).size else ScrobblesStore.yearSize(y)
        }
    }
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    val shapes = yrPulseShapes
    // Each year's own soft Material container, the same on every device
    val dark = s.surface.luminance() < 0.5f
    val tones = remember(years, dark) {
        (years + YEAR_ALL).associateWith {
            val sc = com.sanobld.laststats.ui.theme.buildAppScheme(yearSeed(it), dark, "")
            sc.primaryContainer to sc.onPrimaryContainer
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        YrBlurTitle(
            tx("yr_pick_h"),
            TextStyle(color = s.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp, textAlign = TextAlign.Center),
        )
        Spacer(Modifier.height(8.dp))
        YrReveal(250) { Text(tx("yr_pick_s"), textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(24.dp))
        // All years at once: on top, in the middle
        YrReveal(280, pop = true) {
            val (bg, fg) = tones.getValue(YEAR_ALL)
            Column(
                Modifier.widthIn(min = 200.dp).m3Clickable(onClick = { haptic(com.sanobld.laststats.core.M3Haptic.Light); onPick(YEAR_ALL) })
                    .clip(RoundedCornerShape(28.dp)).background(bg).padding(vertical = 20.dp, horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                    val clip = remember { shapes[1].toShape() }
                    Box(Modifier.fillMaxSize().clip(clip).background(fg.copy(alpha = 0.16f)))
                    Text("∞", color = fg, fontSize = 30.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(8.dp))
                Text(tx("yr_all"), color = fg, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Text(tx("yr_all_s"), color = fg.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(10.dp))
        years.chunked(2).forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { c, y ->
                    val i = r * 2 + c
                    YrReveal(300 + i * 70, pop = true, modifier = Modifier.weight(1f)) {
                        val clip = remember(i) { shapes[i % shapes.size].toShape() }
                        val (bg, fg) = tones.getValue(y)
                        Column(
                            Modifier.fillMaxWidth().m3Clickable(onClick = { haptic(com.sanobld.laststats.core.M3Haptic.Light); onPick(y) }).clip(RoundedCornerShape(28.dp)).background(bg)
                                .padding(vertical = 18.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                                Box(Modifier.fillMaxSize().clip(clip).background(fg.copy(alpha = 0.14f)))
                                Text("'${(y % 100).toString().padStart(2, '0')}", color = fg, fontSize = 18.sp, fontWeight = FontWeight.Black)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("$y", color = fg, fontSize = 24.sp, fontWeight = FontWeight.Black)
                            val n = counts[y]
                            Text(
                                if (n != null && n > 0) tx("yr_pick_n", mapOf("n" to yrFmt(n))) else tx("yr_pick_dl"),
                                color = fg.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** "Your recap is ready": the year and a big "Let's go" button. */
@Composable
private fun YrGateScreen(s: ColorScheme, year: Int, yearChip: @Composable () -> Unit, onGo: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        YrYearTiles(if (year == YEAR_ALL) "∞" else "$year", s)
        Spacer(Modifier.height(36.dp))
        YrBlurTitle(
            ytx("yr_ready", mapOf("year" to "$year")),
            TextStyle(color = s.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp, textAlign = TextAlign.Center),
        )
        Spacer(Modifier.height(10.dp))
        YrReveal(400) {
            Text(tx("yr_ready_s"), textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(20.dp))
        yearChip()
        Spacer(Modifier.height(28.dp))
        YrReveal(700, pop = true) {
            Button(
                onClick = onGo,
                modifier = Modifier.height(64.dp).widthIn(min = 200.dp),
                shape = RoundedCornerShape(32.dp),
            ) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Text(tx("yr_go"), fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}
