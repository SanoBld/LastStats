package com.sanobld.laststats.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.data.local.Prefs
import androidx.compose.runtime.collectAsState as collectFlowAsState
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.ui.screens.onboarding.OnboardingFlow
import com.sanobld.laststats.ui.screens.setup.SetupScreen
import com.sanobld.laststats.ui.theme.M3Transitions
import com.sanobld.laststats.ui.theme.M3Origin
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.blockPointerInput
import com.sanobld.laststats.ui.theme.LocalPageActive
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.sanobld.laststats.ui.theme.softBlur

/**
 * Root of the screens.
 *
 * Signed out (no username or no key): the sign-in flow.
 * Signed in: the tabs with a stack of pages above them.
 *
 * The person is signed in as soon as a username and a key are saved.
 * Logout removes them, so this switches back to sign-in by itself.
 */
@Composable
fun AppNavigation() {
    val settings = AppContainer.instance.settings
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val signedIn = username.isNotEmpty() && apiKey.isNotEmpty()
    val onboarding by AppContainer.instance.onboardingPending.collectFlowAsState()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        if (signedIn && onboarding) {
            OnboardingFlow()
        } else if (signedIn) {
            // A new account starts again on the saved start tab.
            key(username) { MainHost() }
        } else {
            SignedOutHost()
        }
    }
}

@Composable
private fun MainHost() {
    val settings = AppContainer.instance.settings
    val nav = remember {
        NavController(startTab = settings.get(Prefs.startupTab).coerceIn(0, AppTab.HISTORY_INDEX))
    }

    CompositionLocalProvider(LocalNavController provides nav) {
        com.sanobld.laststats.ui.screens.home.HomeEffects(nav)
        com.sanobld.laststats.ui.screens.detail.InstallDetailOpener(nav)
        com.sanobld.laststats.ui.screens.achievements.InstallAchievementsOpener(nav)
        com.sanobld.laststats.ui.screens.profile.InstallProfileOpener(nav)
        com.sanobld.laststats.ui.screens.compare.InstallTasteCompareOpener(nav)
        com.sanobld.laststats.ui.screens.folders.FolderSheetHost(nav)
        // After a login with one service: "also connect the other one?"
        com.sanobld.laststats.ui.screens.settings.OtherServicePromptHost(nav)
        // Same friend name on both services: "same person?"
        com.sanobld.laststats.ui.screens.profile.FriendLinkPromptHost()
        // Back on another tab returns to the start tab; only from there does it leave the app.
        // Declared before the pages, so their own back handling still comes first.
        val home = settings.get(Prefs.startupTab).coerceIn(0, AppTab.HISTORY_INDEX)
        PlatformBackHandler(enabled = !nav.canPop && nav.selectedTab != home) { nav.selectTab(home) }
        // One movable instance: the open pages keep their state when the window changes layout.
        val pages = remember(nav) { movableContentOf { PageStack(nav) } }
        Box(Modifier.fillMaxSize()) {
            // Under an opaque page the tabs are neither drawn nor animated (saves GPU and battery).
            val covered = nav.coverIndex >= 0
            AdaptiveScaffold(
                selectedIndex = nav.selectedTab,
                onSelect = { nav.selectTab(it) },
                onEscape = { nav.pop() },
                onWideChange = { nav.wideLayout = it },
                contentModifier = Modifier.tabsMotion(nav, LocalReducedMotion.current).drawWithContent { if (!covered) drawContent() },
                pageOpen = nav.canPop,
                overlay = pages,
            ) { index ->
                CompositionLocalProvider(LocalPageActive provides !covered) {
                    TabContent(AppTab.entries[index])
                }
            }
        }
    }

    PlatformPredictiveBackHandler(
        enabled = nav.canPop,
        onProgress = { p, left -> nav.backProgress(p, left) },
        onCancel = { nav.backCancelled() },
        onBack = { nav.pop() },
    )
}

/**
 * Pages pushed above the tabs, with the motion of the original app:
 *  - rise (detail pages): grows from the tapped item, corners flatten, sharpens from a blur;
 *  - other pages: grow from where they were opened with a springy overshoot (Metrolist).
 * The page below drifts (slide) or shrinks a little (rise) and dims. A popped page plays its
 * exit and only then leaves the stack. Reduced motion: a plain fade.
 */
@Composable
private fun PageStack(nav: NavController) {
    val reduced = LocalReducedMotion.current
    val none = com.sanobld.laststats.ui.theme.LocalNoAnimations.current
    val blurOn = com.sanobld.laststats.ui.theme.LocalBlurEnabled.current && !reduced
    val density = androidx.compose.ui.platform.LocalDensity.current
    val cover = nav.coverIndex
    val stack = nav.stack
    for ((index, entry) in stack.withIndex()) {
        key(entry.id) {
            val hidden = index < cover
            // Where a rise grows from: the tap that opened it, fixed for the life of the page.
            val fromItem = remember { M3Origin.fresh() }
            val origin = remember { if (fromItem) M3Origin.transformOrigin() else TransformOrigin.Center }
            val startScale = if (fromItem) 0.84f else 0.93f
            val above = stack.getOrNull(index + 1)
            LaunchedEffect(entry.closing) {
                val linear = androidx.compose.animation.core.LinearEasing
                if (!entry.closing) {
                    val ms = if (none) 1 else if (reduced) 200 else if (entry.rise) 480 else 450
                    entry.raw.animateTo(1f, androidx.compose.animation.core.tween((ms * (1f - entry.raw.value)).toInt().coerceAtLeast(1), easing = linear))
                    entry.settled = true
                } else {
                    entry.settled = false
                    val ms = if (none) 1 else if (reduced) 150 else if (entry.rise) 380 else 350
                    entry.raw.animateTo(0f, androidx.compose.animation.core.tween((ms * entry.raw.value).toInt().coerceAtLeast(1), easing = linear))
                    nav.remove(entry.id)
                }
            }
            // An abandoned back gesture: the page springs back into place
            LaunchedEffect(entry.backDragging) {
                if (entry.backDragging || entry.closing || entry.back <= 0f) return@LaunchedEffect
                androidx.compose.animation.core.animate(entry.back, 0f, animationSpec = androidx.compose.animation.core.spring(stiffness = 600f)) { v, _ ->
                    if (!entry.closing) entry.back = v
                }
            }
            Box(
                Modifier.fillMaxSize()
                    .backPeek(entry, density.density)
                    .pageMotion(entry, above, reduced, blurOn, origin, startScale, density.density)
                    .drawWithContent { if (!hidden) drawContent() },
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    CompositionLocalProvider(
                        LocalPageActive provides (!hidden && !entry.closing),
                        com.sanobld.laststats.ui.theme.LocalPageSettled provides entry.settled,
                    ) {
                        entry.route.content(nav)
                    }
                }
                // A closing page no longer takes taps (no double action while it leaves).
                if (entry.closing) Box(Modifier.fillMaxSize().blockPointerInput())
            }
        }
    }
}

/**
 * Transform of one page: [entry] coming in or going out, pushed back by [above] while that one
 * covers it. All values are read in the draw phase, so animating never recomposes the page.
 */
private fun Modifier.pageMotion(
    entry: NavController.Entry,
    above: NavController.Entry?,
    reduced: Boolean,
    blurOn: Boolean,
    origin: TransformOrigin,
    startScale: Float,
    density: Float,
): Modifier = this
    .graphicsLayer {
        val raw = entry.raw.value.coerceIn(0f, 1f)
        if (reduced) {
            alpha = raw
            return@graphicsLayer
        }
        val t = entry.eased()
        val u = above?.coverOf() ?: 0f
        // Material shared axis: the page that leaves fades out first, the new one fades in after,
        // so the two pages never show on top of each other (the rise keeps its container transform).
        alpha = if (entry.rise) {
            com.sanobld.laststats.ui.theme.interval(raw, 0f, 0.4f)
        } else {
            com.sanobld.laststats.ui.theme.interval(raw, 0.12f, 0.55f)
        }
        if (above != null && !above.rise && !above.peeking) {
            alpha *= 1f - com.sanobld.laststats.ui.theme.interval(above.raw.value.coerceIn(0f, 1f), 0f, 0.35f)
        }
        if (entry.rise) {
            val sc = (startScale + (1f - startScale) * t) * (1f - 0.06f * u)
            scaleX = sc
            scaleY = sc
            transformOrigin = origin
            translationY = 0.08f * size.height * (1f - t)
            val r = maxOf(40f * (1f - t), 28f * u) * density
            if (r > 0.5f) {
                shape = androidx.compose.foundation.shape.RoundedCornerShape(r)
                clip = true
            }
        } else {
            // Metrolist's expressive navigation: the page grows from where it was opened (or the
            // centre) with a light springy overshoot, and shrinks back there when it closes.
            val k = if (entry.closing) t else ExpressiveOvershoot.transform(raw)
            val from = if (startScale < 0.9f) 0.8f else 0.9f
            val sc = (from + (1f - from) * k) * (1f - 0.04f * u)
            scaleX = sc
            scaleY = sc
            transformOrigin = origin
            val r = 28f * (1f - t).coerceIn(0f, 1f) * density
            if (r > 0.5f) {
                shape = androidx.compose.foundation.shape.RoundedCornerShape(r)
                clip = true
            }
        }
        // No blur on the rise: a full screen blur that changes at each frame made detail pages stutter
        if (blurOn && !entry.rise) softBlur(6f * density * (1f - t))
    }
    .drawWithContent {
        drawContent()
        val u = above?.coverOf() ?: 0f
        if (!reduced && u > 0.001f) {
            drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = (if (entry.rise) 0.26f else 0.16f) * u))
        }
    }

/** How much [this] page pushes back and dims the one below: less and less as a back gesture pulls it. */
private fun NavController.Entry.coverOf(): Float = eased() * (1f - back.coerceIn(0f, 1f))

/**
 * Android's predictive back, as Material 3 draws it: the page pulled by the gesture shrinks to 90 %, drifts
 * toward the edge the swipe started from and rounds its corners, showing the page below. Read in the draw
 * phase only, so following the finger never recomposes the page.
 */
private fun Modifier.backPeek(entry: NavController.Entry, density: Float): Modifier = this.graphicsLayer {
    val b = entry.back.coerceIn(0f, 1f)
    if (b <= 0f) return@graphicsLayer
    val sc = 1f - 0.1f * b
    scaleX = sc
    scaleY = sc
    translationX = (if (entry.backFromLeft) 1f else -1f) * b * (size.width / 20f - 8f * density).coerceAtLeast(0f)
    shape = androidx.compose.foundation.shape.RoundedCornerShape(28f * density * (b * 4f).coerceAtMost(1f))
    clip = true
}

/** Springy curve of Material 3 Expressive (a small overshoot, then it settles). */
private val ExpressiveOvershoot = androidx.compose.animation.core.CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f)

/** The tabs under the first page: they drift to the left and dim while it opens (slide style). */
private fun Modifier.tabsMotion(nav: NavController, reduced: Boolean): Modifier = this
    .graphicsLayer {
        if (reduced) return@graphicsLayer
        val first = nav.stack.firstOrNull() ?: return@graphicsLayer
        // Metrolist style: the tabs shrink back a little instead of sliding away
        val sc = 1f - 0.04f * first.coverOf()
        scaleX = sc
        scaleY = sc
        // Shared axis: the tabs fade out while a sliding page comes in (no overlap).
        if (!first.rise && !first.peeking) alpha = 1f - com.sanobld.laststats.ui.theme.interval(first.raw.value.coerceIn(0f, 1f), 0f, 0.35f)
    }
    .drawWithContent {
        drawContent()
        val first = nav.stack.firstOrNull()
        if (!reduced && first != null) {
            val u = first.coverOf()
            if (u > 0.001f) drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.16f * u))
        }
    }

/** What each tab shows. Every tab screen is plugged in here as it is written. */
@Composable
internal fun TabContent(tab: AppTab) {
    when (tab) {
        AppTab.Dashboard -> com.sanobld.laststats.ui.screens.dashboard.DashboardPage()
        AppTab.Charts -> com.sanobld.laststats.ui.screens.charts.ChartsPage()
        AppTab.Rankings -> ReadableWidth { com.sanobld.laststats.ui.screens.rankings.RankingsPage() }
        AppTab.Search -> ReadableWidth { com.sanobld.laststats.ui.screens.search.SearchPage() }
        AppTab.History -> ReadableWidth { com.sanobld.laststats.ui.screens.history.HistoryPage() }
        AppTab.Settings -> com.sanobld.laststats.ui.screens.settings.SettingsPage()
    }
}

/** Keeps list tabs at a readable width on tablets and computers (centred), full width on phones. */
@Composable
private fun ReadableWidth(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize(),
        contentAlignment = androidx.compose.ui.Alignment.TopCenter,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxHeight().widthIn(max = 960.dp).fillMaxWidth(),
        ) { content() }
    }
}

/** Shown by a tab whose screen is not written yet. It shows the real tab name and icon. */
@Composable
private fun TabPending(tab: AppTab) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.filled,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Sign-in flow. The project news open above it as pages, the same ones as on the home
 * screen, so they can be read before signing in.
 */
@Composable
private fun SignedOutHost() {
    val settings = AppContainer.instance.settings
    val nav = remember { NavController() }
    var news by remember { androidx.compose.runtime.mutableStateOf<List<com.sanobld.laststats.data.model.NewsItem>>(emptyList()) }
    val seen by settings.collectAsState(Prefs.newsSeen)
    LaunchedEffect(Unit) { news = com.sanobld.laststats.data.remote.NewsService.fetch() }

    fun openNews() {
        nav.push("news") { n ->
            com.sanobld.laststats.ui.screens.dashboard.NewsPage(
                items = news,
                update = null,
                seen = settings.collectAsState(Prefs.newsSeen).value.toSet(),
                onSeen = { ids -> settings.put(Prefs.newsSeen, (settings.get(Prefs.newsSeen) + ids).distinct()) },
                onBack = { n.pop() },
                onOpen = { d ->
                    n.push("notification_detail") { n2 ->
                        com.sanobld.laststats.ui.screens.dashboard.NotificationDetailPage(d, onBack = { n2.pop() })
                    }
                },
            )
        }
    }

    CompositionLocalProvider(LocalNavController provides nav) {
        Box(Modifier.fillMaxSize()) {
            SetupScreen(
                home = com.sanobld.laststats.ui.screens.setup.SetupHome(
                    news = news,
                    unread = news.count { it.id !in seen },
                    onOpenNews = { openNews() },
                ),
            )
            PageStack(nav)
        }
    }
    PlatformPredictiveBackHandler(
        enabled = nav.canPop,
        onProgress = { p, left -> nav.backProgress(p, left) },
        onCancel = { nav.backCancelled() },
        onBack = { nav.pop() },
    )
}

/**
 * Opens the settings. With the side rail they are a tab; on a phone the bottom bar has
 * no settings tab, so they open as a page above the tabs, with a back button.
 */
fun NavController.openSettings() {
    if (wideLayout) {
        selectTab(AppTab.Settings)
    } else {
        push("settings") { n -> com.sanobld.laststats.ui.screens.settings.SettingsPage(onBack = { n.pop() }) }
    }
}
