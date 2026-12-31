package com.sanobld.laststats.ui.screens.dashboard

import com.sanobld.laststats.ui.navigation.ScrollTopOnReselect
import com.sanobld.laststats.ui.components.singleLineMarquee
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import com.sanobld.laststats.core.launchSafely
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.ui.navigation.currentNav
import com.sanobld.laststats.ui.navigation.AchievementsLauncher
import com.sanobld.laststats.ui.navigation.AppTab
import com.sanobld.laststats.ui.navigation.openSettings
import com.sanobld.laststats.ui.navigation.ProfileLauncher
import com.sanobld.laststats.ui.screens.qr.openQrScanner
import com.sanobld.laststats.ui.screens.recap.openRecapStory
import com.sanobld.laststats.ui.screens.recap.openYearRecap
import com.sanobld.laststats.ui.screens.settings.ConnectionsPage
import com.sanobld.laststats.ui.screens.settings.SettingsLogic
import com.sanobld.laststats.data.local.StorageManager
import androidx.compose.material.icons.rounded.Celebration
import kotlinx.coroutines.launch
import com.sanobld.laststats.ui.screens.home.HomeUpdate
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtTrackDateLocal
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.FriendEntry
import com.sanobld.laststats.domain.AchievementsEngine
import com.sanobld.laststats.domain.GreetingEngine
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.CarouselCaption
import com.sanobld.laststats.ui.components.CarouselCover
import com.sanobld.laststats.ui.components.M3BrowseCarousel
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3PressCard
import com.sanobld.laststats.ui.components.M3Refresh
import com.sanobld.laststats.ui.components.showTrackMenu
import com.sanobld.laststats.ui.theme.softBlur
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.ui.components.SkeletonLayout
import com.sanobld.laststats.ui.components.SkeletonList
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Home tab: header, stat cards, now playing, recent plays, friends and period highlights. */
@Composable
fun DashboardPage() {
    val container = AppContainer.instance
    val settings = container.settings
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val scope = rememberCoroutineScope()
    val vm = remember(username, apiKey, secret, sessionKey) {
        DashboardViewModel(LastFmService(apiKey, username, secret, sessionKey), username, scope)
    }
    // "Colour from the music": the theme takes the main colour of the cover that is playing
    val useMusicColour by settings.collectAsState(Prefs.useNowPlayingColor)
    val npState by vm.state.collectFlowAsState()
    val np = npState.nowPlaying
    LaunchedEffect(useMusicColour, np?.name, np?.artist) {
        if (!useMusicColour) {
            container.state.setAccentOverride(null)
            return@LaunchedEffect
        }
        if (np == null) {
            if (!settings.get(Prefs.keepLastArtworkColor)) {
                val fb = settings.get(Prefs.nowPlayingFallbackColor)
                container.state.setAccentOverride(if (fb.isNotEmpty()) com.sanobld.laststats.ui.theme.accentFromString(fb) else null)
            }
            return@LaunchedEffect
        }
        val url = try {
            com.sanobld.laststats.data.remote.ImageService.resolveTrack(np.name, np.artist, np.image.real.ifEmpty { null })
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            np.image.real
        }
        val c = com.sanobld.laststats.ui.theme.ArtworkColor.seedOf(url)
        if (c != null) {
            container.state.setAccentOverride(c)
            settings.put(Prefs.lastArtworkColor, com.sanobld.laststats.ui.theme.colorToHex(c))
        }
    }
    DisposableEffect(vm) {
        vm.start()
        onDispose { vm.stop() }
    }
    val state by vm.state.collectFlowAsState()

    AnimatedContent(
        targetState = when {
            state.loading -> 0
            state.error != null -> 1
            else -> 2
        },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "dash",
    ) { phase ->
        when (phase) {
            0 -> SkeletonList(layout = SkeletonLayout.Charts, header = true)
            1 -> DashboardError(message = state.error.orEmpty(), onRetry = { vm.refresh() })
            else -> DashboardContent(state, vm.service, onRefresh = { vm.refresh().join() }, onNewsSeen = vm::markNewsSeen)
        }
    }
}

@Composable
private fun DashboardError(message: String, onRetry: () -> Unit) {
    val nav = currentNav()
    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            M3EmptyState(icon = Icons.Rounded.ErrorOutline, message = message)
            Spacer(Modifier.height(8.dp))
            M3LabelButton(label = L.commonRetry, onClick = onRetry)
        }
        // Always a way out: a service problem (key, account, server) can be fixed from the settings
        androidx.compose.material3.FilledTonalIconButton(
            onClick = { nav.openSettings() },
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 16.dp),
            shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
        ) {
            androidx.compose.material3.Icon(Icons.Rounded.Settings, contentDescription = L.navSettings)
        }
    }
}

@Composable
private fun DashboardContent(state: DashboardState, service: LastFmService, onRefresh: suspend () -> Unit, onNewsSeen: (Collection<String>) -> Unit) {
    val nav = currentNav()
    val update by HomeUpdate.info.collectFlowAsState()
    val showBadge by AppContainer.instance.settings.collectAsState(Prefs.showNewsBadge)
    val container = AppContainer.instance
    val settings = container.settings
    val scheme = MaterialTheme.colorScheme
    val showNow by settings.collectAsState(Prefs.showNowPlaying)
    val showStats by settings.collectAsState(Prefs.showStats)
    val showPulse by settings.collectAsState(Prefs.showPulse)
    val colorful by settings.collectAsState(Prefs.dashColorful)
    val showRecent by settings.collectAsState(Prefs.showRecent)
    val showFriends by settings.collectAsState(Prefs.showFriends)
    val cards by settings.collectAsState(Prefs.statCards)
    val showFavorites by settings.collectAsState(Prefs.showFavoritesStat)
    val nickname by settings.collectAsState(Prefs.displayName)
    val achievements by settings.collectAsState(Prefs.achievementsEnabled)
    val showDiscover by settings.collectAsState(Prefs.showDiscover)
    val infinite by settings.collectAsState(Prefs.infiniteScroll)
    val smart by settings.collectAsState(Prefs.discoverSmart)
    val solo by settings.collectAsState(Prefs.discoverSolo)
    val savedSources by settings.collectAsState(Prefs.discoverSources)
    val discoverSources = remember(savedSources) { loadDiscoverSources() }
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val favoritesEnabled = DataSource.main.loves && (DataSource.lb || sessionKey.isNotEmpty())
    val savedOrder by settings.collectAsState(Prefs.sectionOrder)
    val order = remember(savedOrder) { SettingsLogic.migrateSectionOrder(savedOrder) }
    var showMenu by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }
    val menuScope = rememberCoroutineScope()
    val headerUrl = rememberHeaderImageUrl(state, service)
    LaunchedEffect(state.nowPlaying?.name, state.nowPlaying?.artist) { com.sanobld.laststats.system.WidgetService.pushNowPlaying(state.nowPlaying) }
    val ids = cards.ifEmpty { DefaultStatCards }
    val statCards = remember(state, ids, favoritesEnabled, showFavorites) { buildStatCards(ids, state, favoritesEnabled, showFavorites) }
    val user = state.user
    val name = user?.name.orEmpty()
    val bigName = nickname.ifEmpty { name }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(listState)
    // Back at the very top (scrolled by hand, by a tap on the tab or after a refresh): the status bar band goes away
    val statusAtTop = com.sanobld.laststats.ui.components.LocalStatusBarAtTop.current
    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 8 }
            .collect { if (it) statusAtTop() }
    }
    M3Refresh(onRefresh = { onRefresh() }) {
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current)) {
            item(key = "header") {
                val openNews = {
                    nav.push("news") { n ->
                        NewsPage(
                            items = state.news,
                            update = update,
                            seen = AppContainer.instance.settings.collectAsState(Prefs.newsSeen).value.toSet(),
                            onSeen = { ids -> onNewsSeen(ids) },
                            onBack = { n.pop() },
                            onOpen = { d -> n.push("notification_detail") { n2 -> NotificationDetailPage(d, onBack = { n2.pop() }, onOpenRecap = { period -> com.sanobld.laststats.ui.screens.recap.openRecapStory(n2, period) }) } },
                        )
                    }
                }
                Header(
                    state, bigName, realName = if (nickname.isEmpty()) user?.realName.orEmpty() else "", showLevel = achievements,
                    bell = (state.unreadNews > 0 || update != null) && showBadge, unread = state.unreadNews + (if (update != null) 1 else 0), onBell = openNews,
                    headerUrl = headerUrl, onAvatar = { showMenu = true }, onYearRecap = { openYearRecap(nav) },
                    onCloud = { nav.push("settings_backup") { com.sanobld.laststats.ui.screens.settings.BackupPage(it) } },
                    scrolled = { if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset else Int.MAX_VALUE },
                )
            }
            if (state.offline) {
                item(key = "offline") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(20.dp)).background(scheme.errorContainer).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CloudOff, null, tint = scheme.onErrorContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(tx("dash_offline_cache"), color = scheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (showPulse) {
                item(key = "pulse") {
                    Box(Modifier.animateItem().padding(top = 8.dp)) {
                        com.sanobld.laststats.ui.theme.M3Reveal(once = "dash:pulse", delayMs = 80) {
                            DashPulseSection(state.total, onOpen = { period -> openRecapStory(nav, if (period == "7d") 1 else 2) })
                        }
                    }
                }
            }
            if (showNow && state.nowPlaying != null) {
                item(key = "now") {
                    // Comes in softly and pushes the page down smoothly (no jump), leaves the same way
                    Column(Modifier.animateItem(fadeInSpec = androidx.compose.animation.core.tween(380), fadeOutSpec = androidx.compose.animation.core.tween(240))) {
                            SectionTitle(tx("dash_nowplay"))
                            NowPlayingCard(state.nowPlaying)
                    }
                }
            }
            for (id in order) {
                when (id) {
                    "stats" -> {
                if (showStats) {
                    item(key = "stats") {
                        Box(Modifier.animateItem()) { com.sanobld.laststats.ui.theme.M3Reveal(once = "dash:stats", delayMs = 120 + 30 * order.indexOf("stats").coerceAtLeast(0)) {
                        Column {
                        SectionTitle(tx("dash_stats"))
                        if (statCards.isEmpty()) {
                            M3EmptyState(Icons.Rounded.Equalizer, L.dashStats)
                        } else {
                            StatGrid(statCards, colorful)
                        }
                        }
                        }
                    }
                }
                }
                    }
                    "recent" -> {
                if (showRecent) {
                    item(key = "recent_title") { Box(Modifier.animateItem()) { com.sanobld.laststats.ui.theme.M3Reveal(once = "dash:recent", delayMs = 120 + 30 * order.indexOf("recent").coerceAtLeast(0)) { SectionTitle(tx("dash_recent")) } } }
                    if (state.recent.isEmpty()) {
                        item(key = "recent_empty") { M3EmptyState(Icons.Rounded.Equalizer, tx("dash_recent")) }
                    } else {
                        val shown = state.recent.take(10)
                        itemsIndexed(shown, key = { i, it -> "r_${i}_" + it.name + it.artist + it.playedAt }) { i, t ->
                            Box(Modifier.animateItem()) { com.sanobld.laststats.ui.theme.M3Reveal(once = "dash:recent:$i", delayMs = 120 + 30 * order.indexOf("recent").coerceAtLeast(0) + 40 + i * 35) {
                            RecentRow(
                                t.name, t.artist, t.image.real, t.nowPlaying, fmtTrackDateLocal(t.playedAt, t.playedAtText),
                                group = if (!colorful) null else i to shown.size,
                            ) {
                                com.sanobld.laststats.ui.navigation.DetailLauncher.open("tracks", t.name, t.artist)
                            }
                            }
                        }
                    }
                        }
                }
                    }
                    "discover" -> {
                if (showDiscover) {
                    item(key = "discover") {
                        Box(Modifier.animateItem()) { com.sanobld.laststats.ui.theme.M3Reveal(once = "dash:discover", delayMs = 120 + 30 * order.indexOf("discover").coerceAtLeast(0)) {
                        Column {
                        Spacer(Modifier.height(20.dp))
                        DiscoverSection(
                            service = service, topArtist = state.topArtist?.name.orEmpty(), country = user?.country.orEmpty(),
                            sources = discoverSources, infiniteScroll = infinite, smartOrder = smart, soloSources = solo,
                            onOpen = { type, name, artist -> com.sanobld.laststats.ui.navigation.DetailLauncher.open(type, name, artist) },
                        )
                        }
                        }
                    }
                }
                }
                    }
                    "friends" -> {
                // No friends yet: no empty section saying so (most new accounts follow nobody)
                if (showFriends && state.friends.isNotEmpty()) {
                    item(key = "friends") {
                        Box(Modifier.animateItem()) { com.sanobld.laststats.ui.theme.M3Reveal(once = "dash:friends", delayMs = 120 + 30 * order.indexOf("friends").coerceAtLeast(0)) {
                        Column {
                        SectionTitle(if (DataSource.lb) L.dashFriendsActivity else L.dashFriends)
                        if (state.friends.isEmpty()) {
                            Text(L.dashNoFriends, Modifier.padding(horizontal = 20.dp), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            FriendsRow(state.friends)
                        }
                        }
                        }
                    }
                }
                }
                    }
                    "chart" -> item(key = "chart") { Box(Modifier.animateItem()) { com.sanobld.laststats.ui.theme.M3Reveal(once = "dash:chart", delayMs = 120 + 30 * order.indexOf("chart").coerceAtLeast(0)) { DashChartSection(service) } } }
                }
            }
        }
    }
    val uname = settings.get(Prefs.username)
    if (showMenu) {
        ProfileMenu(
            state, uname, state.unreadNews + (if (update != null) 1 else 0),
            onDismiss = { showMenu = false },
            onPick = { id ->
                showMenu = false
                when (id) {
                    "news" -> {
                        nav.push("news") { n ->
                            NewsPage(
                                items = state.news,
                                update = update,
                                seen = AppContainer.instance.settings.collectAsState(Prefs.newsSeen).value.toSet(),
                            onSeen = { ids -> onNewsSeen(ids) },
                                onBack = { n.pop() },
                                onOpen = { d -> n.push("notification_detail") { n2 -> NotificationDetailPage(d, onBack = { n2.pop() }, onOpenRecap = { period -> openRecapStory(n2, period) }) } },
                            )
                        }
                    }
                    "recap" -> openRecapStory(nav, 1)
                    "year_recap" -> openYearRecap(nav)
                    "achievements" -> AchievementsLauncher.open()
                    "qrscan" -> nav.openQrScanner { ProfileLauncher.open(it) }
                    "connections" -> nav.push("connections") { n -> ConnectionsPage(n, uname) }
                    "refresh" -> menuScope.launch { onRefresh() }
                    "reset" -> showReset = true
                    "share_profile" -> {
                        val u = state.user
                        val avatar = u?.image?.real.orEmpty()
                        nav.push("profileViewer:$uname") {
                            com.sanobld.laststats.ui.theme.ArtworkThemed(avatar) {
                                com.sanobld.laststats.ui.screens.profile.ProfileViewerPage(uname, u?.displayName ?: uname, avatar, u?.playCount ?: 0L, it)
                            }
                        }
                    }
                    "devices" -> nav.push("settings_devices") { com.sanobld.laststats.ui.screens.settings.DevicesPage(it) }
                    "settings" -> nav.openSettings()
                    "my_profile", "profile" -> ProfileLauncher.open(uname)
                }
            },
        )
    }
    if (showReset) {
        ResetCacheDialog(
            onConfirm = {
                showReset = false
                menuScope.launchSafely {
                    StorageManager.clearAllCaches()
                    onRefresh()
                }
            },
            onDismiss = { showReset = false },
        )
    }
}

@Composable
private fun Header(state: DashboardState, bigName: String, realName: String, showLevel: Boolean, bell: Boolean, unread: Int, onBell: () -> Unit, headerUrl: String, onAvatar: () -> Unit, onYearRecap: () -> Unit, onCloud: () -> Unit, scrolled: () -> Int = { 0 }) {
    val scheme = MaterialTheme.colorScheme
    val user = state.user
    val registered = user?.registeredAt ?: 0L
    // One sentence per launch of the app: it does not change while moving around
    val greeting = remember(user != null, bigName) { LaunchGreeting.of(state, bigName) }
    val topInset = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // The picture melts into the page below it (a soft fade instead of a hard edge).
    // With "no animation" chosen in the settings every effect is off: the old straight edge comes back.
    val melt = !com.sanobld.laststats.ui.theme.LocalNoAnimations.current
    val fadeH = if (melt) 56.dp else 0.dp
    // The first section rides up over the fade: no empty band between the name and what comes next
    val overlap = if (melt) 46.dp else 0.dp
    // With the fade, the picture is taller so the name and the bell sit low, just above the fade
    val headH = 176.dp + topInset + (if (melt) 36.dp else 0.dp)
    // Scrolling away: the picture stays behind (it moves at half speed) and dissolves, softly blurred,
    // into the page. Off with "no animation"; a plain fade with reduced motion.
    val reduced = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    val blurOn = com.sanobld.laststats.ui.theme.LocalBlurEnabled.current
    Box(
        Modifier.fillMaxWidth()
            .layout { m, c ->
                // The first section starts over the end of the fade, so the fade is not empty space
                val pl = m.measure(c)
                layout(pl.width, (pl.height - overlap.roundToPx()).coerceAtLeast(0)) { pl.place(0, 0) }
            }
            .height(headH + fadeH),
    ) {
        Box(
            Modifier.fillMaxSize()
                .then(
                    if (!melt) Modifier else Modifier.graphicsLayer {
                        val off = scrolled().coerceAtLeast(0).toFloat()
                        val p = (off / size.height).coerceIn(0f, 1f)
                        if (!reduced) {
                            translationY = off * 0.5f
                            if (blurOn && p > 0.01f) softBlur(18.dp.toPx() * p)
                        }
                        alpha = 1f - 0.9f * p
                    },
                )
                .then(
                    if (!melt) Modifier else Modifier
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val solid = ((size.height - fadeH.toPx()) / size.height).coerceIn(0f, 1f)
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Black,
                                    solid to Color.Black,
                                    (solid + (1f - solid) * 0.55f) to Color.Black.copy(alpha = 0.35f),
                                    1f to Color.Transparent,
                                ),
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                            )
                        },
                ),
        ) {
            HeaderBackground(headerUrl, state.nowPlaying)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        (if (melt) 0.72f else 1f) to Color.Black.copy(alpha = 0.72f),
                        1f to Color.Black.copy(alpha = 0.72f),
                    ),
                ),
            )
        }
        Box(
            Modifier.fillMaxWidth().height(headH).then(
                if (!melt) Modifier else Modifier.graphicsLayer {
                    val off = scrolled().coerceAtLeast(0).toFloat()
                    val p = (off / size.height).coerceIn(0f, 1f)
                    alpha = (1f - 1.8f * p).coerceIn(0f, 1f)
                },
            ),
        ) {
        if (yearRecapSeason()) {
            // Bubble that pops in with a bounce (Metrolist style) from January 1st, midnight
            val pop = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(350)
                pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 380f))
            }
            val wiggle = com.sanobld.laststats.ui.theme.rememberLoop(2400)
            Row(
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)
                    .graphicsLayer {
                        val k = pop.value
                        scaleX = k
                        scaleY = k
                        alpha = k.coerceIn(0f, 1f)
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                        rotationZ = kotlin.math.sin(wiggle.value * 2f * kotlin.math.PI.toFloat()) * 2.5f
                    }
                    .shadow(6.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(scheme.primary).m3Clickable(onClick = onYearRecap, shape = RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Celebration, null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                val y = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).year - 1
                Text(tx("yr_bubble", mapOf("year" to "$y")), color = scheme.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        if (bell) {
            // Bell with a real M3 badge sitting on its corner
            Box(
                Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 12.dp).size(44.dp).m3Clickable(onClick = onBell, shape = CircleShape).clip(CircleShape)
                    .background(scheme.primaryContainer.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.BadgedBox(
                    badge = {
                        androidx.compose.material3.Badge(containerColor = scheme.primary, contentColor = scheme.onPrimary) {
                            Text(if (unread > 9) "9+" else unread.toString())
                        }
                    },
                ) {
                    Icon(Icons.Rounded.Notifications, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                }
            }
        }
        CloudBadge(Modifier.align(Alignment.TopStart).padding(top = topInset + 12.dp, start = 12.dp), onCloud)
        // Room on the right for the bell, so a long greeting never runs under it
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 16.dp, end = if (bell) 68.dp else 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val avatar = user?.image?.real.orEmpty()
            // The profile picture in the same Material You shape as every other picture
            Box(Modifier.m3Clickable(onAvatar, shape = CircleShape)) {
                // Always the Material cookie (index 0) in "mix" mode; a single shape picked in the settings still wins
                M3NetImage(
                    url = avatar, size = 64.dp, seed = bigName, shapeIndex = 0,
                    fallback = {
                        Box(Modifier.fillMaxSize().background(scheme.primary.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    },
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                GreetingText(tx(greeting.key, greeting.args))
                if (realName.isNotEmpty()) Text(realName, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                if (showLevel) {
                    val level = AchievementsEngine.accountLevel(state.total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                    Text(tx("ui_lvl", mapOf("level" to level.toString())), color = Color.White, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).background(scheme.primary.copy(alpha = 0.85f)).padding(horizontal = 10.dp, vertical = 3.dp))
                }
            }
        }
        }
    }
}

/** The sentence of this launch. Chosen once the profile is there, then kept until the app is closed. */
private object LaunchGreeting {
    private val seed = (Clock.System.now().epochSeconds % 10_000).toInt()
    private val now by lazy { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()) }
    private var kept: Pair<String, GreetingEngine.Greeting>? = null

    fun of(state: DashboardState, name: String): GreetingEngine.Greeting {
        kept?.let { (who, greeting) -> if (who == name) return greeting }
        val registered = state.user?.registeredAt ?: 0L
        val greeting = GreetingEngine.choose(
            name = name, now = now, registeredUnix = registered,
            registeredAt = if (registered > 0) Instant.fromEpochSeconds(registered).toLocalDateTime(TimeZone.currentSystemDefault()).date else null,
            total = state.total, avgPerDay = state.avgPerDay,
            // No sentence about the song playing: it would be wrong as soon as the song changes
            nowPlaying = false,
            friends = state.friends.map { GreetingEngine.FriendCount(it.shownName, it.playCount) },
            countryCode = "", seed = seed, weekArtist = state.week.artist?.name.orEmpty(),
        )
        if (state.user != null) kept = name to greeting
        return greeting
    }
}

/** The whole sentence, never cut: the letters get smaller until it fits. */
@Composable
private fun GreetingText(text: String) {
    val large = MaterialTheme.typography.titleLarge
    var scale by remember(text) { mutableStateOf(1f) }
    Text(
        text, color = Color.White, fontWeight = FontWeight.Bold,
        style = large.copy(fontSize = large.fontSize * scale, lineHeight = large.lineHeight * scale),
        maxLines = if (scale > 0.6f) 3 else 6,
        onTextLayout = { if (it.hasVisualOverflow && scale > 0.6f) scale -= 0.08f },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

/**
 * The song playing, as in the original app: the cover fills most of the card and melts into the colour
 * of the theme (or of the music) on the right, where the title, the artist and the album are written.
 * A small visualizer moves while it plays (still with reduced motion).
 */
@Composable
private fun NowPlayingCard(t: com.sanobld.laststats.data.model.Track) {
    val scheme = MaterialTheme.colorScheme
    val bg = scheme.primaryContainer
    val fg = scheme.onPrimaryContainer
    val shape = RoundedCornerShape(28.dp)
    M3PressCard(
        Modifier.padding(horizontal = 16.dp), color = bg, padding = 0.dp,
        onLongClick = { showTrackMenu(name = t.name, artist = t.artist) },
        onClick = { com.sanobld.laststats.ui.navigation.DetailLauncher.open("tracks", t.name, t.artist) },
    ) {
        // A new song crossfades in place, the card keeps its size
        androidx.compose.animation.Crossfade(t.name + "|" + t.artist, animationSpec = androidx.compose.animation.core.tween(450), label = "now") { _ ->
            Box(Modifier.fillMaxWidth().height(136.dp).clip(shape)) {
                // Last.fm often sends no cover for the song playing: look it up like everywhere else
                val art by com.sanobld.laststats.ui.components.rememberResolvedImage("tracks", t.name, t.artist, t.image.real)
                val img = com.sanobld.laststats.ui.components.rememberNetImage(art, 640)
                Box(Modifier.fillMaxWidth(0.78f).fillMaxSize()) {
                    if (img is com.sanobld.laststats.ui.components.NetImageState.Ready) {
                        androidx.compose.foundation.Image(
                            img.bitmap, null, Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(scheme.primary.copy(alpha = 0.5f), bg))))
                    }
                }
                // The cover melts into the card colour towards the right
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(
                            0f to Color.Transparent,
                            0.30f to bg.copy(alpha = 0.10f),
                            0.55f to bg.copy(alpha = 0.78f),
                            0.76f to bg,
                            1f to bg,
                        ),
                    ),
                )
                Column(
                    Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.58f).padding(end = 18.dp, top = 14.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tx("dash_nowplay"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                            color = fg.copy(alpha = 0.75f), maxLines = 1,
                        )
                        Spacer(Modifier.width(8.dp))
                        NowVisualizer(scheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        t.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = fg,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        lineHeight = 24.sp,
                    )
                    Text(
                        t.artist, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                        color = fg.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (t.album.isNotEmpty()) {
                        Text(
                            t.album, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.7f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Four rounded bars bouncing like an equalizer, each at its own pace. Still with reduced motion. */
@Composable
private fun NowVisualizer(color: Color) {
    val loop = com.sanobld.laststats.ui.theme.rememberLoop(2400)
    val still = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    androidx.compose.foundation.Canvas(Modifier.size(18.dp, 14.dp)) {
        val n = 4
        val gap = size.width * 0.12f
        val w = (size.width - gap * (n - 1)) / n
        val speeds = floatArrayOf(3f, 5f, 4f, 6f)
        val phases = floatArrayOf(0f, 1.7f, 3.1f, 4.4f)
        for (i in 0 until n) {
            val v = if (still) 0.35f + 0.15f * i % 0.6f
            else 0.25f + 0.75f * (0.5f + 0.5f * kotlin.math.sin(loop.value * 2f * kotlin.math.PI.toFloat() * speeds[i] + phases[i]))
            val h = size.height * v
            drawRoundRect(
                color, androidx.compose.ui.geometry.Offset(i * (w + gap), size.height - h),
                androidx.compose.ui.geometry.Size(w, h), androidx.compose.ui.geometry.CornerRadius(w / 2f, w / 2f),
            )
        }
    }
}

@Composable
private fun StatGrid(cards: List<StatCardData>, colorful: Boolean) {
    val nav = com.sanobld.laststats.ui.navigation.currentNav()
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cards.chunked(2).forEachIndexed { ri, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // A card left alone on the last line takes the whole width, no empty hole beside it
                row.forEachIndexed { ci, c ->
                    if (colorful) DashStatCardColorful(c, ri * 2 + ci, Modifier.weight(1f), onClick = openTarget(c.target, nav))
                    else DashStatCard(c, Modifier.weight(1f), onClick = openTarget(c.target, nav))
                }
            }
        }
    }
}

@Composable
private fun RecentRow(
    name: String, artist: String, image: String, playing: Boolean, date: String,
    /** Place in the list and its size: the rows then form one rounded block in the theme colours. */
    group: Pair<Int, Int>? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val big = 24.dp
    val small = 6.dp
    val shape = if (group == null) RoundedCornerShape(20.dp) else {
        val (i, n) = group
        RoundedCornerShape(
            topStart = if (i == 0) big else small, topEnd = if (i == 0) big else small,
            bottomStart = if (i == n - 1) big else small, bottomEnd = if (i == n - 1) big else small,
        )
    }
    Row(
        Modifier.fillMaxWidth()
            .then(
                if (group == null) Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                else Modifier.padding(horizontal = 16.dp, vertical = 1.dp).m3Clickable(onClick = onClick, onLongClick = { showTrackMenu(name = name, artist = artist) }, shape = shape).clip(shape)
                    .background(if (playing) scheme.primaryContainer else scheme.surfaceContainer),
            )
            .padding(horizontal = if (group == null) 8.dp else 12.dp, vertical = if (group == null) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Same resolver as the history page: ListenBrainz and plain Last.fm rows often come without a cover.
        val art by com.sanobld.laststats.ui.components.rememberResolvedImage("tracks", name, artist, image)
        M3NetImage(url = art, size = 48.dp, seed = name + artist, label = name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name, if (playing) Modifier.singleLineMarquee() else Modifier,
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = if (playing) TextOverflow.Clip else TextOverflow.Ellipsis,
            )
            Text(artist, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (playing) com.sanobld.laststats.ui.components.NowPlayingBars(scheme.primary, description = L.commonNowPlayingBadge)
        else if (date.isNotEmpty()) Text(date, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun FriendsRow(friends: List<FriendEntry>) {
    val scheme = MaterialTheme.colorScheme
    // Same Material 3 multi-browse carousel as the Discover rows: big avatar, smaller ones peeking.
    M3BrowseCarousel(friends, 150.dp, Modifier.padding(top = 4.dp)) { f, _ ->
        val listening = f.isOnline
        val track = if (listening) f.nowPlayingTrack.ifEmpty { tx("friend_listening") } else f.lastTrack.ifEmpty { tx("friend_offline") }
        val artist = if (listening) f.nowPlayingArtist else f.lastArtist
        Column(Modifier.m3Clickable(onClick = { com.sanobld.laststats.ui.navigation.ProfileLauncher.open(f.username) })) {
            CarouselCover(
                url = f.avatarUrl,
                fallback = {
                    Box(Modifier.fillMaxSize().background(scheme.primary.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                        Text(
                            f.shownName.take(1).uppercase().ifEmpty { "?" },
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = scheme.primary,
                        )
                    }
                },
                overlay = {
                    if (listening) {
                        // Listening now: a live pill on the picture, and the name highlighted below
                        Row(
                            Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(12.dp))
                                .background(scheme.primary).padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            com.sanobld.laststats.ui.components.NowPlayingBars(scheme.onPrimary, size = 13.dp)
                            Spacer(Modifier.width(5.dp))
                            Text(tx("friend_listening"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = scheme.onPrimary, maxLines = 1)
                        }
                    }
                },
            )
            CarouselCaption {
                Column(
                    if (listening) Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(scheme.primaryContainer).padding(horizontal = 8.dp, vertical = 6.dp)
                    else Modifier,
                ) {
                    val main = if (listening) scheme.onPrimaryContainer else scheme.onSurface
                    val soft = if (listening) scheme.onPrimaryContainer.copy(alpha = 0.75f) else scheme.onSurfaceVariant
                    Text(f.shownName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = main, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        track, style = MaterialTheme.typography.bodySmall,
                        color = if (listening) main else soft, fontWeight = if (listening) FontWeight.SemiBold else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (artist.isNotEmpty()) {
                        Text(artist, style = MaterialTheme.typography.labelSmall, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    // ListenBrainz gives no play count for friends: nothing rather than "0 plays".
                    if (f.playCount > 0) {
                        Text(fmtCompact(f.playCount) + " " + L.commonPlays, style = MaterialTheme.typography.labelSmall, color = if (listening) soft else scheme.primary)
                    }
                }
            }
        }
    }
}

/** The tap action of a stat card: the detail page of the item, or the favourites page. */
private fun openTarget(target: StatTarget?, nav: com.sanobld.laststats.ui.navigation.NavController): (() -> Unit)? = when (target) {
    null -> null
    is StatTarget.Artist -> ({ com.sanobld.laststats.ui.navigation.DetailLauncher.open("artists", target.name, "") })
    is StatTarget.Album -> ({ com.sanobld.laststats.ui.navigation.DetailLauncher.open("albums", target.name, target.artist) })
    is StatTarget.Track -> ({ com.sanobld.laststats.ui.navigation.DetailLauncher.open("tracks", target.name, target.artist) })
    StatTarget.Favorites -> ({ nav.push("favorites") { com.sanobld.laststats.ui.screens.favorites.FavoritesPage(it) } })
}


/** Shows only while the cloud sync runs, or when it failed: nothing to see when all is well. */
@Composable
private fun CloudBadge(modifier: Modifier, onClick: () -> Unit) {
    val status by com.sanobld.laststats.system.sync.CloudSync.status.collectAsState()
    val failed = status.error != null
    if (!status.running && !failed) return
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.size(40.dp).m3Clickable(onClick = onClick, shape = CircleShape).clip(CircleShape)
            .background((if (failed) scheme.errorContainer else scheme.primaryContainer).copy(alpha = 0.9f)),
        contentAlignment = Alignment.Center,
    ) {
        if (status.running) com.sanobld.laststats.ui.components.M3LoadingIndicator(size = 24.dp, color = scheme.onPrimaryContainer)
        else Icon(Icons.Rounded.CloudOff, com.sanobld.laststats.ui.screens.settings.syncStatusText(status), tint = scheme.onErrorContainer, modifier = Modifier.size(20.dp))
    }
}
