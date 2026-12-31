package com.sanobld.laststats.ui.screens.onboarding

import com.sanobld.laststats.ui.components.ExpressiveSwitch
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CircleNotifications
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.LensBlur
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.MusicVideo
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.CacheOwner
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Settings
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.Friend
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.FriendsRepository
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.domain.PrefetchService
import com.sanobld.laststats.system.BackgroundTasks
import com.sanobld.laststats.system.SystemHost
import com.sanobld.laststats.ui.components.BrandIcon
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.components.M3LoadingIndicator
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.navigation.AppTab
import com.sanobld.laststats.ui.navigation.PlatformBackHandler
import com.sanobld.laststats.ui.theme.AccentSwatches
import com.sanobld.laststats.ui.theme.ImageShape
import com.sanobld.laststats.ui.theme.ImageShapeCount
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.toShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val PAGES = 7

/**
 * First download that runs behind the tour: the main data (30 %) and the scrobble history (70 %).
 * It lives in the app scope, so it keeps going when the tour is closed. One run per account.
 */
private object OnboardingSync {
    private val _done = MutableStateFlow(false)
    val done: StateFlow<Boolean> = _done

    private var job: Job? = null
    private var owner: String = ""

    fun start(username: String, apiKey: String) {
        val container = AppContainer.instance
        if (owner == username && (job?.isActive == true || _done.value)) return
        owner = username
        _done.value = false
        job?.cancel()
        job = container.appScope.launch {
            try {
                CacheOwner.ensure(container.settings, container.cacheOwnerName())
                container.storageReady.first { it }
                val service = LastFmService(apiKey = apiKey, username = username)
                PrefetchService.prefetchAllWithProgress(service, force = true)
                if (ScrobblesRepository.isFirstLoad) {
                    ScrobblesRepository.loadAll(service)
                } else {
                    ScrobblesRepository.syncNew(service)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The home screen retries the download by itself.
            }
            _done.value = true
            runBackfill()
            runSpotify()
        }
    }

    // ── Spotify export picked during the tour ─────────────────────────────────

    /** Where the Spotify import of the tour stands. [count] is the plays read, then the plays added. */
    enum class SpotifyStep { None, Waiting, Importing, Done, Later }

    val spotifyStep = MutableStateFlow(SpotifyStep.None)
    val spotifyCount = MutableStateFlow(0)
    private var pendingSpotify: com.sanobld.laststats.domain.SpotifyPlays? = null

    /** Keeps the plays of a picked export. They are added once the download (and the merge) are over. */
    fun queueSpotify(plays: com.sanobld.laststats.domain.SpotifyPlays) {
        pendingSpotify = plays
        spotifyCount.value = plays.plays.size
        spotifyStep.value = SpotifyStep.Waiting
        if (_done.value) runSpotify()
    }

    /**
     * Priority: the main service first, then the other one (merge), then Spotify. Spotify only fills the
     * plays missing from both, so it waits for the merge to finish before comparing.
     */
    private fun runSpotify() {
        val plays = pendingSpotify ?: return
        AppContainer.instance.appScope.launch {
            while (com.sanobld.laststats.ui.screens.settings.MergeJob.loading) delay(500)
            if (pendingSpotify !== plays) return@launch
            pendingSpotify = null
            spotifyStep.value = SpotifyStep.Importing
            try {
                val plan = com.sanobld.laststats.data.repository.SpotifyImport.plan(plays)
                // Plays of a year the download missed wait for it, and join the history with the next sync
                val done = com.sanobld.laststats.data.repository.SpotifyImport.apply(plan, plan.years.map { it.year }.toSet())
                spotifyCount.value = done.added + done.waiting
                spotifyStep.value = SpotifyStep.Done
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                spotifyStep.value = SpotifyStep.Later
            }
        }
    }

    /** Years saved before the merge was switched on: they still lack the other service. */
    private var backfillYears: Set<Int>? = null

    private fun runBackfill() {
        val years = backfillYears ?: return
        backfillYears = null
        if (years.isEmpty() || !DataSource.mergeActive(AppContainer.instance.settings)) return
        com.sanobld.laststats.ui.screens.settings.MergeJob.start(autoAdd = true, only = years)
    }

    /**
     * The merge was just switched on. Years downloaded from now on are merged by the download
     * itself; the ones already saved get the missing scrobbles once the download ends (at once
     * when it is over). Nothing to wait for or to pick.
     */
    fun mergeTurnedOn() {
        backfillYears = (backfillYears.orEmpty() + ScrobblesStore.getCachedYears()).toSet()
        if (_done.value) runBackfill()
    }

    fun mergeTurnedOff() {
        backfillYears = null
        com.sanobld.laststats.ui.screens.settings.MergeJob.reset()
    }
}

/**
 * Welcome tour shown once after the first sign-in, seven steps: the other service and the merge
 * (done by itself, nothing to wait for), style, home screen, library and sync, notifications,
 * favourite profiles, then a ready page. Every choice is saved at once.
 * Skip and Finish only close the tour. The first download runs behind it with its progress shown on top.
 */
@Composable
fun OnboardingFlow() {
    val container = AppContainer.instance
    val settings = container.settings
    val scheme = MaterialTheme.colorScheme
    val reduced = LocalReducedMotion.current
    var page by remember { mutableStateOf(0) }

    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val syncDone by OnboardingSync.done.collectFlowAsState()
    val prefetch by PrefetchService.progress.collectFlowAsState()
    val scrobbles by ScrobblesRepository.progress.collectFlowAsState()

    LaunchedEffect(username, apiKey) {
        if (username.isNotEmpty() && apiKey.isNotEmpty()) OnboardingSync.start(username, apiKey)
    }

    // The bar never goes back while the two downloads take turns.
    var shown by remember { mutableStateOf(0f) }
    val raw = (prefetch.fraction * 0.3 + (if (scrobbles.finished) 1.0 else scrobbles.fraction).coerceIn(0.0, 1.0) * 0.7)
        .toFloat().coerceIn(0f, 1f)
    if (syncDone) shown = 1f else if (raw > shown) shown = raw

    // Finishing plays a short welcome (the logo), then the app opens
    var welcoming by remember { mutableStateOf(false) }

    fun close() {
        container.setOnboardingPending(false)
        try {
            BackgroundTasks.scheduleAll()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The tasks are scheduled again at the next start.
        }
    }

    fun finish() {
        if (reduced) close() else welcoming = true
    }

    PlatformBackHandler(enabled = page > 0 && !welcoming) { page -= 1 }

    if (welcoming) {
        WelcomeSplash(onDone = { close() })
        return
    }

    Box(
        Modifier.fillMaxSize().background(scheme.surface).windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.fillMaxSize().widthIn(max = 600.dp)) {
            M3LinearProgress(
                value = (page + 1).toFloat() / PAGES,
                minHeight = 6.dp,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // What the download is doing, in words: it goes on behind the tour
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(scheme.surfaceContainerHigh)
                        .padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (syncDone) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                    } else {
                        M3LoadingIndicator(size = 22.dp)
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(
                        if (syncDone) tx("onb_dl_done") else tx("onb_dl", mapOf("p" to "${(shown * 100).toInt()}")),
                        color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    "${page + 1}/$PAGES",
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                if (page < PAGES - 1) {
                    M3LabelButton(label = L.onboardSkip, onClick = { finish() }, kind = M3ButtonKind.Text, height = 40.dp)
                }
            }

            AnimatedContent(
                targetState = page,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    if (reduced) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 8 * dir } + fadeIn(tween(260, delayMillis = 60))) togetherWith
                            (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 8 * dir } + fadeOut(tween(140)))
                    }
                },
                label = "onboardingPage",
            ) { index ->
                when (index) {
                    0 -> ServicesStep(syncDone)
                    1 -> StyleStep()
                    2 -> HomeStep()
                    3 -> DataStep()
                    4 -> NotificationsStep()
                    5 -> FavoritesStep()
                    else -> ReadyStep(syncDone, shown)
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (page > 0) {
                    M3LabelButton(
                        label = L.onboardBack,
                        onClick = { page -= 1 },
                        kind = M3ButtonKind.Tonal,
                        icon = Icons.Rounded.ArrowBack,
                    )
                }
                Spacer(Modifier.weight(1f))
                M3LabelButton(
                    label = if (page == PAGES - 1) tx("onb_open") else L.onboardNext,
                    onClick = { if (page == PAGES - 1) finish() else page += 1 },
                    icon = if (page == PAGES - 1) Icons.Rounded.Check else Icons.Rounded.ArrowForward,
                )
            }
        }
    }
}

// ── Shared pieces ────────────────────────────────────────────────────────────

/** Fade and slide-up entrance. */
@Composable
private fun OnbReveal(delayMs: Int = 0, content: @Composable () -> Unit) {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            delay(delayMs.toLong())
            progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 18.dp.toPx()
        },
    ) {
        content()
    }
}

/** Scaffold of one step: a header card, then the content. */
@Composable
private fun Step(icon: ImageVector, title: String, subtitle: String, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
    ) {
        OnbReveal {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.primaryContainer)
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3CookieBadge(color = scheme.primary, size = 56.dp) {
                    Icon(icon, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.size(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = scheme.onPrimaryContainer,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        OnbReveal(delayMs = 90) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
    )
}

/** Switch tile used by every step. */
@Composable
private fun OnbSwitch(
    title: String,
    value: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    sub: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    Row(
        modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (value) scheme.secondaryContainer.copy(alpha = 0.55f) else scheme.surfaceContainerLow)
            .toggleable(
                value = value,
                role = Role.Switch,
                onValueChange = {
                    haptic(M3Haptic.Selection)
                    onChange(it)
                },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = scheme.primary)
            Spacer(Modifier.size(16.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            if (!sub.isNullOrEmpty()) {
                Text(sub, fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.size(12.dp))
        ExpressiveSwitch(checked = value, onCheckedChange = null)
    }
}

/** Selectable tile (start-up tab, music platform). */
@Composable
private fun OnbChoice(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    leading: @Composable (Color) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val tint = if (selected) scheme.onPrimary else scheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
            .m3Clickable(onClick = {
                haptic(M3Haptic.Selection)
                onClick()
            })
            .clip(RoundedCornerShape(if (selected) 28.dp else 20.dp))
            .background(if (selected) scheme.primary else scheme.surfaceContainerLow)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading(tint)
        Spacer(Modifier.size(16.dp))
        Text(
            title,
            modifier = Modifier.weight(1f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
        )
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary)
    }
}

/** Equal-width segmented control. */
@Composable
private fun Segmented(options: List<Triple<String, ImageVector, String>>, selected: String, onSelect: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(1.dp, scheme.outline, RoundedCornerShape(50)),
    ) {
        for ((value, icon, label) in options) {
            val on = value == selected
            Row(
                Modifier
                    .weight(1f)
                    .m3Clickable(onClick = {
                        haptic(M3Haptic.Selection)
                        onSelect(value)
                    })
                    .background(if (on) scheme.secondaryContainer else Color.Transparent)
                    .padding(vertical = 12.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (on) Icons.Rounded.Check else icon,
                    contentDescription = null,
                    tint = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (on) scheme.onSecondaryContainer else scheme.onSurface,
                )
            }
        }
    }
}

// ── Step 1: both services and the merge ─────────────────────────────────────

@Composable
private fun ServicesStep(historyReady: Boolean) {
    val settings = AppContainer.instance.settings
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val mainUser by settings.collectAsState(Prefs.username)
    val mergeOn by settings.collectAsState(Prefs.merge)
    val lfmUser by settings.collectAsState(Prefs.mergeLfmUser)
    val lbToken by settings.collectAsState(Prefs.lbToken)
    val sonoToken by settings.collectAsState(Prefs.sonoToken)
    val tealDid by settings.collectAsState(Prefs.tealDid)
    val others = remember(mainUser, lfmUser, lbToken, sonoToken, tealDid) { DataSource.others(settings) }
    val both = others.isNotEmpty()
    val other = others.joinToString(" + ") { it.service.label }
    val free = Service.entries.filter { s -> s != DataSource.main && others.none { it.service == s } }
    var picked by remember { mutableStateOf<Service?>(null) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val job = com.sanobld.laststats.ui.screens.settings.MergeJob

    fun setMerge(on: Boolean) {
        DataSource.setMerge(settings, on)
        if (on) OnboardingSync.mergeTurnedOn() else OnboardingSync.mergeTurnedOff()
    }

    fun connect() {
        val service = picked ?: return
        if (busy || input.isBlank()) return
        focus.clearFocus()
        busy = true
        error = null
        scope.launch {
            try {
                error = com.sanobld.laststats.ui.screens.settings.connectOtherService(settings, service, input)
                if (error == null) {
                    input = ""
                    picked = null
                    // Connecting another service is asking for one history without holes.
                    setMerge(true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: tx("merge_error")
            } finally {
                busy = false
            }
        }
    }

    Step(
        Icons.Rounded.MergeType,
        if (both) tx("onb_multi_t") else tx("multi_prompt_t"),
        if (both) tx("onb_multi_s") else tx("onb_multi_add_s"),
    ) {
        // The connected accounts, the main one first
        for ((service, user) in listOf(DataSource.main to mainUser) + others.map { it.service to it.user }) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerLow).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandIcon(asset = service.icon, fallback = Icons.Rounded.GraphicEq, size = 24.dp, color = scheme.primary)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(service.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(user, fontSize = 12.sp, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.CheckCircle, null, tint = scheme.primary, modifier = Modifier.size(18.dp))
            }
        }
        // Each other service can still be added
        if (free.isNotEmpty()) {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (service in free) {
                    com.sanobld.laststats.ui.components.M3Chip(
                        label = service.label,
                        selected = picked == service,
                        onSelected = {
                            picked = if (picked == service) null else service
                            input = ""
                            error = null
                        },
                        icon = Icons.Rounded.Link,
                    )
                }
            }
        }
        val service = picked?.takeIf { it in free }
        if (service != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                com.sanobld.laststats.ui.screens.settings.connectHelp(service),
                color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
            com.sanobld.laststats.ui.screens.settings.connectPage(service)?.let { page ->
                M3LabelButton(
                    label = tx("merge_lb_get"),
                    onClick = {
                        try {
                            uri.openUri(page)
                        } catch (_: Exception) {
                        }
                    },
                    kind = M3ButtonKind.Text,
                    icon = Icons.Rounded.OpenInNew,
                    height = 40.dp,
                )
            }
            Spacer(Modifier.height(8.dp))
            val token = com.sanobld.laststats.ui.screens.settings.connectPage(service) != null
            OutlinedTextField(
                value = input,
                onValueChange = { input = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                label = { Text(com.sanobld.laststats.ui.screens.settings.connectLabel(service)) },
                isError = error != null,
                supportingText = error?.let { e -> { Text(e) } },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { connect() }),
                trailingIcon = if (token) {
                    {
                        androidx.compose.material3.IconButton(onClick = {
                            val t = try {
                                clipboard.getText()?.text.orEmpty()
                            } catch (_: Exception) {
                                ""
                            }
                            if (t.isNotBlank()) {
                                input = com.sanobld.laststats.data.remote.LbAuth.clean(t)
                                error = null
                            }
                        }) { Icon(Icons.Rounded.ContentPaste, tx("lbl_paste")) }
                    }
                } else {
                    null
                },
            )
            Spacer(Modifier.height(8.dp))
            M3LabelButton(
                label = tx("merge_connect"),
                enabled = input.isNotBlank(),
                loading = busy,
                onClick = { connect() },
                icon = Icons.Rounded.Link,
                expand = true,
            )
        }
        if (!both) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Info, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text(tx("onb_svc_opt"), fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
        } else {
            Spacer(Modifier.height(14.dp))
            OnbSwitch(tx("lfm_merge_t"), mergeOn, { setMerge(it) }, icon = Icons.Rounded.MergeType, sub = tx("lfm_merge_s"))
            if (mergeOn) {
                Spacer(Modifier.height(10.dp))
                val added = job.added
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(scheme.secondaryContainer.copy(alpha = 0.5f)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (job.loading) {
                        M3Spinner(Modifier.size(18.dp))
                    } else {
                        Icon(
                            if (added != null || !historyReady) Icons.Rounded.CheckCircle else Icons.Outlined.Info,
                            null, tint = scheme.primary, modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.size(10.dp))
                    Text(
                        when {
                            job.loading -> tx("onb_merge_scan", mapOf("n" to "${job.years.size}", "t" to "${job.total}"))
                            added != null && added > 0 -> tx("onb_merge_added", mapOf("n" to "$added", "other" to other))
                            added != null -> tx("merge_nothing")
                            else -> tx("onb_merge_live")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                }
            }
        }
        // Spotify comes last on purpose: it only fills what the services above do not have
        Spacer(Modifier.height(18.dp))
        SpotifyOnbCard()
    }
}

/** Optional: add the history of a Spotify data export. Picked now, added after the download and the merge. */
@Composable
private fun SpotifyOnbCard() {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val step by OnboardingSync.spotifyStep.collectFlowAsState()
    val count by OnboardingSync.spotifyCount.collectFlowAsState()
    var reading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerLow).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LibraryMusic, null, tint = scheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(tx("onb_sp_t"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                Text(tx("onb_sp_opt"), fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
        }
        Text(tx("onb_sp_s"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        when (step) {
            OnboardingSync.SpotifyStep.None -> {
                error?.let { Text(it, color = scheme.error, style = MaterialTheme.typography.bodySmall) }
                M3LabelButton(
                    label = tx("spi_pick"),
                    loading = reading,
                    expand = true,
                    icon = Icons.Rounded.Link,
                    onClick = {
                        if (!reading) {
                        reading = true
                        error = null
                        scope.launch {
                            try {
                                // Any type: pickers name .csv and .xlsx files in many ways
                                val f = com.sanobld.laststats.system.SystemHost.files.pickFile(listOf("*/*"))
                                if (f != null) {
                                    when (val r = com.sanobld.laststats.data.repository.SpotifyImport.read(f.name, f.bytes)) {
                                        is com.sanobld.laststats.data.repository.ImportRead.Ok -> OnboardingSync.queueSpotify(r.plays)
                                        com.sanobld.laststats.data.repository.ImportRead.NotSpotify -> error = tx("imp_bad")
                                    }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                error = tx("spi_error")
                            } finally {
                                reading = false
                            }
                        }
                        }
                    },
                )
            }
            else -> Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(scheme.secondaryContainer.copy(alpha = 0.5f)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step == OnboardingSync.SpotifyStep.Waiting || step == OnboardingSync.SpotifyStep.Importing) {
                    M3Spinner(Modifier.size(18.dp))
                } else {
                    Icon(
                        if (step == OnboardingSync.SpotifyStep.Done) Icons.Rounded.CheckCircle else Icons.Outlined.Info,
                        null, tint = scheme.primary, modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.size(10.dp))
                Text(
                    when (step) {
                        OnboardingSync.SpotifyStep.Waiting -> tx("onb_sp_waiting", mapOf("n" to com.sanobld.laststats.core.fmtCompact(count)))
                        OnboardingSync.SpotifyStep.Importing -> tx("spi_reading")
                        OnboardingSync.SpotifyStep.Done -> tx("spi_done", mapOf("n" to com.sanobld.laststats.core.fmtCompact(count)))
                        else -> tx("onb_sp_later")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                )
            }
        }
    }
}

// ── Step 2: style (theme, colours, picture shapes, animations) ──────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleStep() {
    val settings = AppContainer.instance.settings
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val theme by settings.collectAsState(Prefs.theme)
    val accent by settings.collectAsState(Prefs.accent)
    val oled by settings.collectAsState(Prefs.oledMode)
    val dynamic by settings.collectAsState(Prefs.useDynamicColor)
    val nowPlayingColor by settings.collectAsState(Prefs.useNowPlayingColor)
    val shape by settings.collectAsState(Prefs.imageShape)
    val living by settings.collectAsState(Prefs.livingArtwork)
    val motion by settings.collectAsState(Prefs.motionArtwork)
    val dynamicOn = PlatformCaps.dynamicColor && dynamic
    val isMix = shape == "mix"

    Step(Icons.Rounded.Palette, tx("onb_style_t"), tx("onb_style_s")) {
        Label(L.settingsTheme)
        Segmented(
            listOf(
                Triple("system", Icons.Rounded.BrightnessAuto, L.settingsThemeAuto),
                Triple("light", Icons.Rounded.LightMode, L.settingsThemeLight),
                Triple("dark", Icons.Rounded.DarkMode, L.settingsThemeDark),
            ),
            selected = theme,
        ) { settings.put(Prefs.theme, it) }
        if (theme != "light") {
            Spacer(Modifier.height(10.dp))
            OnbSwitch(L.onboardOledTitle, oled, { settings.put(Prefs.oledMode, it) }, icon = Icons.Rounded.Contrast, sub = L.onboardOledSub)
        }

        Spacer(Modifier.height(20.dp))
        Label(L.settingsAccentColor)
        if (PlatformCaps.dynamicColor) {
            OnbSwitch(
                title = L.settingsDynamicColor,
                sub = if (PlatformCaps.name == "desktop") tx("my_desktop_s") else L.onboardDynamicColorSub,
                value = dynamic,
                onChange = { settings.put(Prefs.useDynamicColor, it) },
                icon = Icons.Rounded.AutoAwesome,
            )
        }
        if (!dynamicOn) {
            FlowRow(
                Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for ((key, color) in AccentSwatches) {
                    val selected = accent == key
                    Box(
                        Modifier
                            .size(40.dp)
                            .m3Clickable(onClick = {
                                haptic(M3Haptic.Selection)
                                settings.putAll {
                                    Prefs.accent.write(it, key)
                                    Prefs.useDynamicColor.write(it, false)
                                }
                            })
                            .clip(CircleShape)
                            .background(color)
                            .border(if (selected) 3.dp else 0.dp, scheme.onSurface, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        OnbSwitch(
            title = L.onboardArtworkColorTitle,
            sub = L.onboardArtworkColorSub,
            icon = Icons.Rounded.Image,
            value = nowPlayingColor,
            onChange = { on ->
                settings.putAll {
                    Prefs.useNowPlayingColor.write(it, on)
                    if (on) Prefs.useDynamicColor.write(it, false)
                }
            },
        )

        Spacer(Modifier.height(20.dp))
        Label(tx("shape_title"))
        // Mixed shapes first, then each Material shape: the preview is the choice itself
        FlowRow(
            Modifier.padding(start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .size(if (isMix) 56.dp else 48.dp)
                    .m3Clickable(onClick = {
                        haptic(M3Haptic.Selection)
                        settings.put(Prefs.imageShape, "mix")
                    })
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isMix) scheme.primary else scheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.AutoAwesomeMosaic, tx("shape_mix"),
                    tint = if (isMix) scheme.onPrimary else scheme.onSecondaryContainer,
                )
            }
            for (i in 0 until ImageShapeCount) {
                val selected = shape == "shape:$i"
                Box(
                    Modifier
                        .size(if (selected) 56.dp else 48.dp)
                        .m3Clickable(onClick = {
                            haptic(M3Haptic.Selection)
                            settings.put(Prefs.imageShape, "shape:$i")
                        })
                        .clip(ImageShape(i))
                        .background(if (selected) scheme.primary else scheme.secondaryContainer),
                )
            }
        }
        if (isMix) {
            Text(
                tx("shape_covers"),
                fontSize = 12.sp, color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, top = 8.dp),
            )
        }

        Spacer(Modifier.height(20.dp))
        Label(tx("onb_anim"))
        OnbSwitch(tx("set_living_t"), living, { settings.put(Prefs.livingArtwork, it) }, icon = Icons.Rounded.ViewInAr, sub = tx("set_living_s"))
        OnbSwitch(tx("set_motion_t"), motion, { settings.put(Prefs.motionArtwork, it) }, icon = Icons.Rounded.MovieFilter, sub = tx("set_motion_s"))
    }
}

// ── Step 3: home screen, start tab and links ────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeStep() {
    val settings = AppContainer.instance.settings
    val nowPlaying by settings.collectAsState(Prefs.showNowPlaying)
    val pulse by settings.collectAsState(Prefs.showPulse)
    val colorful by settings.collectAsState(Prefs.dashColorful)
    val stats by settings.collectAsState(Prefs.showStats)
    val recent by settings.collectAsState(Prefs.showRecent)
    val discover by settings.collectAsState(Prefs.showDiscover)
    val friends by settings.collectAsState(Prefs.showFriends)
    val chart by settings.collectAsState(Prefs.dashboardChart)
    val startup by settings.collectAsState(Prefs.startupTab)
    val stored by settings.collectAsState(Prefs.musicPlatform)
    val platform = if (stored.isEmpty()) "all" else stored

    Step(Icons.Rounded.DashboardCustomize, tx("onb_home_t"), tx("onb_home_s")) {
        OnbSwitch(tx("dash_pulse_setting"), pulse, { settings.put(Prefs.showPulse, it) }, icon = Icons.Rounded.MonitorHeart)
        OnbSwitch(tx("dash_nowplay"), nowPlaying, { settings.put(Prefs.showNowPlaying, it) }, icon = Icons.Rounded.PlayCircleOutline)
        OnbSwitch(tx("dash_stats"), stats, { settings.put(Prefs.showStats, it) }, icon = Icons.Rounded.BarChart)
        OnbSwitch(tx("dash_recent"), recent, { settings.put(Prefs.showRecent, it) }, icon = Icons.Rounded.History)
        OnbSwitch(tx("dash_discover"), discover, { settings.put(Prefs.showDiscover, it) }, icon = Icons.Rounded.Explore)
        // Not offered when no connected service has friends
        if (DataSource.friendsAvailable(settings)) {
            OnbSwitch(tx("dash_friends"), friends, { settings.put(Prefs.showFriends, it) }, icon = Icons.Rounded.People)
        }
        OnbSwitch(tx("dash_colorful_t"), colorful, { settings.put(Prefs.dashColorful, it) }, icon = Icons.Rounded.Palette, sub = tx("dash_colorful_s"))
        Spacer(Modifier.height(18.dp))
        Label(tx("dash_chart"))
        Segmented(
            listOf(
                Triple("calendar", Icons.Rounded.CalendarMonth, tx("dash_calendar")),
                Triple("monthly", Icons.Rounded.BarChart, tx("dash_monthly")),
            ),
            selected = chart,
        ) { settings.put(Prefs.dashboardChart, it) }

        Spacer(Modifier.height(20.dp))
        Label(L.onboardStartupTitle)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (index in 0..AppTab.HISTORY_INDEX) {
                val tab = AppTab.entries[index]
                M3Chip(tab.label, selected = startup == index, onSelected = { settings.put(Prefs.startupTab, index) }, icon = tab.filled)
            }
        }

        Spacer(Modifier.height(20.dp))
        Label(L.onboardPlatformTitle)
        // Several can be picked, as in the settings
        val picked = platform.split(',').filter { it.isNotEmpty() }.toSet()
        fun toggle(key: String) {
            val next = picked.toMutableSet()
            if (key == "all") {
                next.clear()
                next.add("all")
            } else {
                next.remove("all")
                if (!next.remove(key)) next.add(key)
                if (next.isEmpty()) next.add("all")
            }
            settings.put(Prefs.musicPlatform, next.joinToString(","))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            M3Chip(L.settingsShowAllPlatformLinks, selected = "all" in picked, onSelected = { toggle("all") }, icon = Icons.Rounded.DoneAll)
            M3Chip(L.platformLastfm, selected = "lastfm" in picked, onSelected = { toggle("lastfm") })
            M3Chip("ListenBrainz", selected = "listenbrainz" in picked, onSelected = { toggle("listenbrainz") })
            M3Chip("Sonosphere", selected = "sonosphere" in picked, onSelected = { toggle("sonosphere") })
            M3Chip(L.platformSpotify, selected = "spotify" in picked, onSelected = { toggle("spotify") })
            M3Chip(L.platformYtMusic, selected = "ytmusic" in picked, onSelected = { toggle("ytmusic") })
        }
    }
}

// ── Step 4: library and sync ────────────────────────────────────────────────

private val syncFrequencies = listOf(1, 3, 6, 12, 24)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataStep() {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val merge by settings.collectAsState(Prefs.mergeVersions)
    val split by settings.collectAsState(Prefs.splitCollabs)
    val sync by settings.collectAsState(Prefs.scrobbleSyncEnabled)
    val freq by settings.collectAsState(Prefs.scrobbleSyncFreqHours)
    val eco by settings.collectAsState(Prefs.ecoModeAuto)

    fun plan() {
        try {
            BackgroundTasks.scheduleAll()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Planned again at the next start.
        }
    }

    Step(Icons.Rounded.Sync, tx("onb_data_t"), tx("onb_data_s")) {
        Label(tx("lib_step_t"))
        OnbSwitch(tx("lib_merge_t"), merge, { v -> scope.launch { LibraryMerge.setMerge(v) } }, icon = Icons.Rounded.MergeType, sub = tx("lib_merge_s"))
        OnbSwitch(tx("lib_split_t"), split, { v -> scope.launch { LibraryMerge.setSplit(v) } }, icon = Icons.Rounded.CallSplit, sub = tx("lib_split_s"))

        Spacer(Modifier.height(20.dp))
        Label(tx("onb_sync_t"))
        OnbSwitch(
            tx("onb_autosync_t"), sync,
            {
                settings.put(Prefs.scrobbleSyncEnabled, it)
                plan()
            },
            icon = Icons.Rounded.Sync, sub = tx("onb_autosync_s"),
        )
        Column(Modifier.fillMaxWidth().animateContentSize()) {
            if (sync) {
                FlowRow(
                    Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (h in syncFrequencies) {
                        M3Chip(
                            label = if (h == 1) tx("onb_every_1h") else tx("onb_every_h", mapOf("h" to "$h")),
                            selected = freq == h,
                            onSelected = {
                                settings.put(Prefs.scrobbleSyncFreqHours, h)
                                plan()
                            },
                        )
                    }
                }
            }
        }
        OnbSwitch(
            tx("ui_turn_on_below_a_batter"), eco,
            { settings.put(Prefs.ecoModeAuto, it) },
            icon = Icons.Rounded.BatteryAlert, sub = tx("ui_switches_on_by_itself_"),
        )
    }
}

// ── Step 5: notifications and updates ───────────────────────────────────────

@Composable
private fun NotificationsStep() {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val news by settings.collectAsState(Prefs.notifNewsEnabled)
    val badge by settings.collectAsState(Prefs.showNewsBadge)
    val haptic by settings.collectAsState(Prefs.hapticFeedback)
    val daily by settings.collectAsState(Prefs.notifDailyEnabled)
    val weekly by settings.collectAsState(Prefs.notifWeeklyEnabled)
    val milestones by settings.collectAsState(Prefs.notifMilestoneEnabled)
    val grand by settings.collectAsState(Prefs.notifGrandEnabled)
    val achievements by settings.collectAsState(Prefs.achievementsEnabled)
    val auto by settings.collectAsState(Prefs.autoUpdateCheck)
    val beta by settings.collectAsState(Prefs.betaChannel)

    val host = SystemHost.notifications
    var allowed by remember { mutableStateOf(!host.supported || host.hasPermission()) }
    var askPermission by remember { mutableStateOf(false) }

    fun plan() {
        scope.launch {
            try {
                BackgroundTasks.scheduleAll()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Planned again at the next start.
            }
        }
    }

    fun allow() {
        scope.launch {
            try {
                host.requestPermission()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            allowed = !host.supported || host.hasPermission()
            plan()
        }
    }

    // Saves the choice; turning on a notification without the permission asks for it first.
    fun set(pref: com.sanobld.laststats.data.local.BoolPref, on: Boolean) {
        settings.put(pref, on)
        allowed = !host.supported || host.hasPermission()
        if (on && !allowed) askPermission = true else plan()
    }

    Step(Icons.Outlined.Notifications, L.onboardNotifTitle, L.onboardNotifSub) {
        if (!allowed) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.tertiaryContainer).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Notifications, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(12.dp))
                Text(
                    tx("onb_notif_off"), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                M3LabelButton(label = tx("onb_notif_allow"), onClick = { allow() }, kind = M3ButtonKind.Tonal, height = 40.dp)
            }
        }
        Label(L.onboardRecaps)
        OnbSwitch(L.onboardDailyRecapTitle, daily, { set(Prefs.notifDailyEnabled, it) }, icon = Icons.Rounded.Today, sub = L.onboardDailyRecapSub)
        OnbSwitch(L.onboardWeeklyRecapTitle, weekly, { set(Prefs.notifWeeklyEnabled, it) }, icon = Icons.Rounded.DateRange, sub = L.onboardWeeklyRecapSub)
        Spacer(Modifier.height(18.dp))
        Label(L.onboardMilestonesSection)
        OnbSwitch(L.onboardMilestonesTitle, milestones, { set(Prefs.notifMilestoneEnabled, it) }, icon = Icons.Rounded.Flag, sub = L.onboardMilestonesSub)
        OnbSwitch(L.onboardGrandMilestonesTitle, grand, { set(Prefs.notifGrandEnabled, it) }, icon = Icons.Rounded.EmojiEvents, sub = L.onboardGrandMilestonesSub)
        OnbSwitch(tx("set_achv_t"), achievements, { set(Prefs.achievementsEnabled, it) }, icon = Icons.Rounded.EmojiEvents, sub = tx("set_achv_s"))
        Spacer(Modifier.height(18.dp))
        Label(tx("onb_news_upd"))
        OnbSwitch(L.onboardNewsTitle, news, { set(Prefs.notifNewsEnabled, it) }, icon = Icons.Rounded.Campaign, sub = L.onboardNewsSub)
        OnbSwitch(L.onboardNewsBadgeTitle, badge, { set(Prefs.showNewsBadge, it) }, icon = Icons.Rounded.CircleNotifications, sub = L.onboardNewsBadgeSub)
        OnbSwitch(L.settingsAutoUpdate, auto, { set(Prefs.autoUpdateCheck, it) }, icon = Icons.Rounded.SystemUpdate)
        OnbSwitch(L.onboardBetaTitle, beta, { settings.put(Prefs.betaChannel, it) }, icon = Icons.Outlined.Science, sub = L.onboardBetaSub)
        if (PlatformCaps.name != "desktop") {
            Spacer(Modifier.height(18.dp))
            OnbSwitch(L.onboardHapticTitle, haptic, { settings.put(Prefs.hapticFeedback, it) }, icon = Icons.Rounded.Vibration, sub = L.onboardHapticSub)
        }
    }

    if (askPermission) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askPermission = false },
            icon = { Icon(Icons.Outlined.Notifications, null) },
            title = { Text(tx("onb_notif_ask_t")) },
            text = { Text(tx("onb_notif_ask_s")) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = tx("merge_later"),
                    onDismiss = { askPermission = false },
                    confirmLabel = tx("onb_notif_allow"),
                    onConfirm = {
                        askPermission = false
                        allow()
                    },
                )
            },
        )
    }
}

// ── Step 7: ready ───────────────────────────────────────────────────────────

/** Last page: the download state and three tips for the first days. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReadyStep(syncDone: Boolean, progress: Float) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OnbReveal {
            M3CookieBadge(color = scheme.primary, size = 120.dp, lobes = 9) {
                Icon(Icons.Rounded.Check, null, tint = scheme.onPrimary, modifier = Modifier.size(56.dp))
            }
        }
        Spacer(Modifier.height(22.dp))
        OnbReveal(delayMs = 60) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    tx("onb_ready_t"),
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (syncDone) tx("onb_ready_done_s") else tx("onb_ready_s"),
                    style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        OnbReveal(delayMs = 120) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainer).padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (syncDone) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                        null, tint = scheme.primary, modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        if (syncDone) tx("onb_dl_done") else tx("onb_dl", mapOf("p" to "${(progress * 100).toInt()}")),
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge,
                    )
                }
                if (!syncDone) {
                    Spacer(Modifier.height(12.dp))
                    // Material 3 Expressive wavy line: it ripples while the history comes in
                    val p by androidx.compose.animation.core.animateFloatAsState(progress, label = "readyProgress")
                    androidx.compose.material3.LinearWavyProgressIndicator(
                        progress = { p },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // Telling someone about the app: the picture carries the address of the website
        var inviting by remember { mutableStateOf(false) }
        if (inviting) com.sanobld.laststats.ui.components.InviteShareDialog { inviting = false }
        OnbReveal(delayMs = 150) {
            com.sanobld.laststats.ui.components.M3LabelButton(
                label = tx("inv_share_t"),
                onClick = { inviting = true },
                icon = Icons.Rounded.IosShare,
                expand = true,
                kind = com.sanobld.laststats.ui.components.M3ButtonKind.Tonal,
            )
        }
        Spacer(Modifier.height(12.dp))
        OnbReveal(delayMs = 180) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((icon, text) in listOf(
                    Icons.Rounded.Refresh to tx("onb_tip1"),
                    Icons.Rounded.TouchApp to tx("onb_tip2"),
                    Icons.Rounded.Settings to tx("onb_tip3"),
                )) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(scheme.surfaceContainerLow).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        M3CookieBadge(color = scheme.secondaryContainer, size = 36.dp) {
                            Icon(icon, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.size(12.dp))
                        Text(text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

// ── Step 6: favorite profiles ───────────────────────────────────────────────

private sealed interface FriendsState {
    data object Loading : FriendsState
    data class Ready(val list: List<Friend>) : FriendsState
}

/** Friends of one account, read once; an empty list when they cannot be read. */
@Composable
private fun rememberFriends(service: LastFmService?): FriendsState {
    var state by remember(service?.username) { mutableStateOf<FriendsState>(FriendsState.Loading) }
    LaunchedEffect(service?.username) {
        if (service == null) {
            state = FriendsState.Ready(emptyList())
            return@LaunchedEffect
        }
        state = try {
            FriendsState.Ready(
                service.getFriends(limit = 50, withRecentTrack = false)
                    .filter { !it.name.equals(service.username, ignoreCase = true) },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            FriendsState.Ready(emptyList())
        }
    }
    return state
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavoritesStep() {
    val settings = AppContainer.instance.settings
    val scheme = MaterialTheme.colorScheme
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val favs by settings.collectAsState(Prefs.favProfiles)

    // The main account and, when connected, the second one: their friends are listed apart
    val main = remember(username, apiKey) { LastFmService(apiKey = apiKey, username = username) }
    val other = remember(username) { FriendsRepository.otherService() }
    val mainName = DataSource.main.label
    val otherName = FriendsRepository.otherLabel()
    val otherIcon = DataSource.others(settings).firstOrNull { it.service.friends }?.service?.icon.orEmpty()
    val mainFriends = rememberFriends(main)
    val otherFriends = rememberFriends(other)

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Friend>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(400)
        results = try {
            main.searchUsers(q, limit = 10)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        searching = false
    }

    fun toggle(name: String) = FriendsRepository.setProfileFavorite(name, !favs.contains(name))

    @Composable
    fun FriendSection(title: String, asset: String, state: FriendsState, service: LastFmService?) {
        Row(Modifier.padding(start = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(asset = asset, fallback = Icons.Rounded.BarChart, size = 18.dp, color = scheme.primary)
            Spacer(Modifier.size(8.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
        when (state) {
            FriendsState.Loading -> M3Spinner(Modifier.padding(vertical = 8.dp).size(18.dp))
            is FriendsState.Ready -> if (state.list.isEmpty()) {
                Text(L.onboardFavNoFriends, color = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
            } else {
                for (f in state.list) UserTile(f, favs.contains(f.name), service) { toggle(f.name) }
            }
        }
    }

    Step(Icons.Rounded.Favorite, L.onboardFavTitle, L.onboardFavSub) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            placeholder = {
                Text(if (DataSource.main.userSearch) L.onboardFavSearchHint else tx("teal_search_hint"))
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (searching) {
                { M3Spinner(Modifier.size(18.dp)) }
            } else {
                null
            },
        )
        if (query.trim().isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            if (!searching && results.isEmpty()) {
                Text(L.onboardFavNoResults, color = scheme.onSurfaceVariant)
            } else {
                for (f in results) UserTile(f, favs.contains(f.name), main) { toggle(f.name) }
            }
        }

        Spacer(Modifier.height(20.dp))
        if (DataSource.main.friends) {
            FriendSection(tx("onb_fav_friends_of", mapOf("s" to mainName)), DataSource.main.icon, mainFriends, main)
        } else {
            Text(tx("svc_no_friends", mapOf("s" to mainName)), color = scheme.onSurfaceVariant)
        }
        if (other != null) {
            Spacer(Modifier.height(18.dp))
            FriendSection(tx("onb_fav_friends_of", mapOf("s" to otherName)), otherIcon, otherFriends, other)
        }

        Spacer(Modifier.height(20.dp))
        if (favs.isNotEmpty()) {
            Label(L.onboardFavSelected)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (name in favs) {
                    Row(
                        Modifier
                            .m3Clickable(onClick = { toggle(name) })
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(16.dp))
                            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.primary)
                        Spacer(Modifier.size(8.dp))
                        Text(name, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.size(6.dp))
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            Text(L.onboardFavEmpty, color = scheme.onSurfaceVariant)
        }
    }
}

/** Last.fm's grey default avatar: treated as no picture. */
private const val DEFAULT_AVATAR = "2a96cbd8b46e442fc41c2b86b821562f"

/**
 * Round picture of a user. Friends lists often come without one: the profile is then read for
 * its picture; with none at all (ListenBrainz has no avatars) the first letter is shown.
 */
@Composable
private fun UserAvatar(user: Friend, service: LastFmService?, size: androidx.compose.ui.unit.Dp) {
    val scheme = MaterialTheme.colorScheme
    val given = user.image.best.takeIf { it.isNotEmpty() && !it.contains(DEFAULT_AVATAR) }
    var url by remember(user.name) { mutableStateOf(given) }
    LaunchedEffect(user.name) {
        if (url != null || service == null) return@LaunchedEffect
        url = try {
            service.getUserInfo(user.name)?.image?.best?.takeIf { it.isNotEmpty() && !it.contains(DEFAULT_AVATAR) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    val u = url
    if (u != null) {
        M3NetImage(url = u, size = size, shapeIndex = 1) // circle
    } else {
        Box(
            Modifier.size(size).clip(CircleShape).background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                user.name.take(1).uppercase(),
                fontWeight = FontWeight.ExtraBold, color = scheme.onSecondaryContainer,
                fontSize = (size.value * 0.45f).sp,
            )
        }
    }
}

@Composable
private fun UserTile(user: Friend, selected: Boolean, service: LastFmService?, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    if (user.name.isEmpty()) return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .m3Clickable(onClick = {
                haptic(M3Haptic.Selection)
                onToggle()
            })
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) scheme.primaryContainer else scheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(user, service, 40.dp)
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                user.name,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (user.realName.isNotEmpty()) {
                Text(
                    user.realName,
                    fontSize = 12.sp,
                    color = if (selected) scheme.onPrimaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            if (selected) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = null,
            tint = if (selected) scheme.primary else scheme.onSurfaceVariant,
        )
    }
}

/**
 * End of the tour, about 2.6 s. A Material shape grows and morphs (soft burst to cookie) behind the real
 * logo, which lands with a bounce and a firm vibration; two rings ripple out, four small Material shapes
 * settle around it, then "Welcome to LastStats" rises word by word with the name of the account under it.
 * To leave, the shape swells to fill the screen and everything melts into the app.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeSplash(onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    val settings = AppContainer.instance.settings
    val who = remember { settings.get(Prefs.displayName).trim().ifEmpty { settings.get(Prefs.username) } }
    val logoKey = com.sanobld.laststats.ui.components.logoKeyFor(scheme.primary)
    // Read before the show starts, so the logo never blinks in
    val logo = com.sanobld.laststats.ui.components.rememberLogo(logoKey)

    val grow = remember { Animatable(0f) } // backdrop shape size
    val morph = remember { Animatable(0f) } // soft burst -> cookie
    val mark = remember { Animatable(0f) } // logo
    val ring = remember { Animatable(0f) } // ripples
    val orbit = remember { Animatable(0f) } // small shapes
    val words = remember { Animatable(0f) } // title, word after word
    val sub = remember { Animatable(0f) } // name under the title
    val leave = remember { Animatable(0f) } // exit
    val spin = com.sanobld.laststats.ui.theme.rememberLoop(9000)

    val title = tx("onb_welcome")
    val parts = remember(title) { title.split(' ').filter { it.isNotEmpty() } }

    val logoNow = androidx.compose.runtime.rememberUpdatedState(logo)
    LaunchedEffect(Unit) {
        // Waits a little for the logo picture, never for ever
        var waited = 0
        while (logoNow.value == null && waited < 900) {
            delay(30)
            waited += 30
        }
        launch { grow.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 180f)) }
        launch { morph.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        delay(260)
        launch { mark.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.42f, stiffness = 320f)) }
        delay(120)
        haptic(com.sanobld.laststats.core.M3Haptic.Medium)
        launch { ring.animateTo(1f, tween(1100, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
        launch { orbit.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 90f)) }
        delay(240)
        launch { words.animateTo(1f, tween(260 + 120 * parts.size, easing = FastOutSlowInEasing)) }
        delay(160L + 90L * parts.size)
        launch { sub.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        delay(900)
        haptic(com.sanobld.laststats.core.M3Haptic.Light)
        leave.animateTo(1f, tween(520, easing = androidx.compose.animation.core.FastOutLinearInEasing))
        onDone()
    }

    val burst = remember { androidx.graphics.shapes.Morph(com.sanobld.laststats.ui.theme.MaterialShapes.SoftBurst, com.sanobld.laststats.ui.theme.MaterialShapes.Cookie12) }
    val smallShapes = remember {
        listOf(
            com.sanobld.laststats.ui.theme.MaterialShapes.Clover4.toShape(),
            com.sanobld.laststats.ui.theme.MaterialShapes.Sunny.toShape(),
            com.sanobld.laststats.ui.theme.MaterialShapes.Pentagon.toShape(),
            com.sanobld.laststats.ui.theme.MaterialShapes.Flower.toShape(),
        )
    }
    val smallColors = listOf(scheme.tertiary, scheme.secondary, scheme.primary, scheme.tertiaryContainer)

    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxSize().background(scheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        val diag = kotlin.math.sqrt(maxWidth.value * maxWidth.value + maxHeight.value * maxHeight.value)
        val base = 200.dp
        val exit = leave.value
        // Filling the screen on exit: the shape grows past the corners
        val fill = 1f + exit * (diag / base.value * 1.25f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                // Backdrop shape: on exit it swells past the corners of the screen, in the page colour
                Box(
                    Modifier.size(base)
                        .graphicsLayer {
                            val g = grow.value * fill
                            scaleX = g
                            scaleY = g
                            rotationZ = spin.value * 360f * 0.35f
                        }
                        .clip(com.sanobld.laststats.ui.theme.MorphShape(burst, morph.value.coerceIn(0f, 1f)))
                        .background(androidx.compose.ui.graphics.lerp(scheme.primaryContainer, scheme.surface, ((exit - 0.45f) / 0.55f).coerceIn(0f, 1f))),
                )
                // Ripples
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val r = ring.value
                    if (r > 0f && r < 1f) {
                        for (k in 0 until 2) {
                            val t = (r - k * 0.22f).coerceIn(0f, 1f)
                            if (t <= 0f) continue
                            drawCircle(
                                scheme.primary.copy(alpha = (1f - t) * 0.45f * (1f - exit)),
                                radius = size.minDimension / 2f * (0.42f + 0.58f * t),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = (6f - 4f * t) * density),
                            )
                        }
                    }
                }
                // Small shapes settling around the logo
                for (i in 0 until 4) {
                    val o = orbit.value
                    val ang = (-60f + i * 90f + (1f - o) * 140f + spin.value * 360f * 0.15f) * (kotlin.math.PI.toFloat() / 180f)
                    val dist = 112f + (1f - o) * 140f
                    Box(
                        Modifier.size(if (i % 2 == 0) 22.dp else 16.dp)
                            .graphicsLayer {
                                translationX = kotlin.math.cos(ang) * dist * density
                                translationY = kotlin.math.sin(ang) * dist * density
                                alpha = o.coerceIn(0f, 1f) * (1f - exit)
                                rotationZ = spin.value * 360f * (if (i % 2 == 0) 1f else -1f)
                                scaleX = o
                                scaleY = o
                            }
                            .clip(smallShapes[i])
                            .background(smallColors[i]),
                    )
                }
                // The real logo: lands with a bounce
                Box(
                    Modifier.graphicsLayer {
                        val m = mark.value
                        scaleX = m * (1f - 0.3f * exit)
                        scaleY = m * (1f - 0.3f * exit)
                        alpha = (m * 1.4f).coerceIn(0f, 1f) * (1f - exit)
                        rotationZ = (1f - m) * -30f
                    },
                ) { com.sanobld.laststats.ui.components.AppMark(132.dp, key = logoKey) }
            }
            Spacer(Modifier.height(8.dp))
            // Title: each word rises on its own
            FlowRow(horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 28.dp)) {
                parts.forEachIndexed { i, w ->
                    val start = i.toFloat() / (parts.size + 1)
                    val t = ((words.value - start) / (1f - start).coerceAtLeast(0.01f) * 1.6f).coerceIn(0f, 1f)
                    val last = i == parts.lastIndex
                    Text(
                        w + if (last) "" else " ",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = if (last) FontWeight.Black else FontWeight.ExtraBold,
                        color = if (last) scheme.primary else scheme.onSurface,
                        modifier = Modifier.graphicsLayer {
                            alpha = t * (1f - exit)
                            translationY = (1f - t) * 22.dp.toPx() - exit * 12.dp.toPx()
                        },
                    )
                }
            }
            if (who.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.graphicsLayer {
                        alpha = sub.value * (1f - exit)
                        translationY = (1f - sub.value) * 10.dp.toPx()
                        scaleX = 0.9f + 0.1f * sub.value
                        scaleY = 0.9f + 0.1f * sub.value
                    }.clip(CircleShape).background(scheme.secondaryContainer).padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text("@$who", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.onSecondaryContainer)
                }
            }
            // Keeps the logo block near the middle of the screen
            Spacer(Modifier.height(48.dp))
        }
    }
}
