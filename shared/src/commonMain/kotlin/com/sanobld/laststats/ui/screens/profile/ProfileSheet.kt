package com.sanobld.laststats.ui.screens.profile

import com.sanobld.laststats.ui.components.singleLineMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtDateDmy
import com.sanobld.laststats.core.nowSeconds
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.AchievementInput
import com.sanobld.laststats.data.model.AchievementProgress
import com.sanobld.laststats.data.model.AchvCategory
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.model.UserProfile
import com.sanobld.laststats.data.model.tierGradient
import com.sanobld.laststats.data.remote.ImageService
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.FriendsRepository
import com.sanobld.laststats.domain.AchievementsEngine
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3Loader
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3ShapedBox
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.navigation.AchievementsLauncher
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.navigation.TasteCompareLauncher
import com.sanobld.laststats.ui.screens.detail.AccentCard
import com.sanobld.laststats.ui.screens.detail.DetailStatChip
import com.sanobld.laststats.ui.screens.detail.FillImage
import com.sanobld.laststats.ui.screens.detail.GradientFallback
import com.sanobld.laststats.ui.screens.detail.ItemTile
import com.sanobld.laststats.ui.screens.detail.SectionHeader
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import androidx.compose.runtime.collectAsState as collectFlowAsState

/** What the profile page shows. [loading] is true until the first answer. */
private class ProfileData(
    val info: UserProfile?,
    val artists: List<Artist>,
    val albums: List<Album>,
    val recent: List<Track>,
    val banner: String,
)

private data class Quad(val info: UserProfile?, val artists: List<Artist>, val albums: List<Album>, val recent: List<Track>)

private suspend fun loadProfile(service: LastFmService, user: String): ProfileData? = try {
    // Only the user info is required. A private history (Last.fm error 17) or one failing list
    // must not hide the whole profile: those parts are just left empty.
    suspend fun <T> part(default: T, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        default
    }
    val (info, artists, albums, recent) = kotlinx.coroutines.coroutineScope {
        val i = async { service.getUserInfo(user) }
        val a = async { part(emptyList()) { service.getTopArtists(Period.Overall, 6, user = user) } }
        val b = async { part(emptyList()) { service.getTopAlbums(Period.Overall, 6, user = user) } }
        val c = async { part(emptyList()) { service.getRecentTracks(limit = 8, user = user).tracks } }
        Quad(i.await(), a.await(), b.await(), c.await())
    }
    val np = recent.firstOrNull()?.takeIf { it.nowPlaying }
    var banner = ""
    try {
        if (np != null) banner = ImageService.resolveTrack(np.name, np.artist, np.image.real.ifEmpty { null })
        if (banner.isEmpty() && artists.isNotEmpty()) banner = ImageService.resolveArtist(artists[0].name, artists[0].image.real.ifEmpty { null })
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // The page works without a banner.
    }
    ProfileData(info, artists, albums, recent, banner)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

private fun timeAgo(uts: Long): String {
    if (uts <= 0) return ""
    val secs = nowSeconds() - uts
    val min = secs / 60
    val hours = min / 60
    val days = hours / 24
    return when {
        min < 60 -> "${min.coerceAtLeast(0)}min"
        hours < 24 -> "${hours}h"
        days < 30 -> "${days}d"
        else -> "${days / 30}mo"
    }
}

private fun categoryName(c: AchvCategory): String = when (c) {
    AchvCategory.Listening -> L.achvCatListening
    AchvCategory.Artists -> L.achvCatArtists
    AchvCategory.Albums -> L.achvCatAlbums
    AchvCategory.Tracks -> L.achvCatTracks
    AchvCategory.Loyalty -> L.achvCatLoyalty
    AchvCategory.Pace -> L.achvCatPace
    AchvCategory.Streak -> L.achvCatStreak
    AchvCategory.Marathon -> L.achvCatMarathon
    AchvCategory.Social -> L.achvCatSocial
    AchvCategory.Comparisons -> L.achvCatComparisons
}

/** Achievements that can be known from user.getInfo alone (no history, no friends, no comparisons). */
private fun profileAchievements(info: UserProfile): List<AchievementProgress> {
    val days = if (info.registeredAt > 0) ((nowSeconds() - info.registeredAt) / 86400).toInt() else 0
    val weekly = if (days > 0) ((info.playCount.toDouble() / days) * 7).toInt() else 0
    return AchievementsEngine.computeAchievements(
        AchievementInput(
            totalScrobbles = info.playCount.toInt(), artistCount = info.artistCount.toInt(),
            albumCount = info.albumCount.toInt(), trackCount = info.trackCount.toInt(),
            yearsRegistered = days / 365, weeklyAvg = weekly,
        ),
    ).filter {
        it.def.category != AchvCategory.Streak && it.def.category != AchvCategory.Marathon &&
            it.def.category != AchvCategory.Social && it.def.category != AchvCategory.Comparisons
    }
}

/** Page of a Last.fm user: banner, numbers, compatibility button, achievements, favourites and last plays. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfilePage(username: String, nav: NavController) {
    val settings = AppContainer.instance.settings
    val me by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val service = remember(me, apiKey, secret, sessionKey) { LastFmService(apiKey, me, secret, sessionKey) }
    var data by remember(username) { mutableStateOf<ProfileData?>(null) }
    var loading by remember(username) { mutableStateOf(true) }
    var starred by remember(username) { mutableStateOf(FriendsRepository.isFavorite(username)) }
    var attempt by remember(username) { mutableStateOf(0) }
    val syncing by AppContainer.instance.friendsLibrary.syncing.collectFlowAsState()
    LaunchedEffect(username, service, attempt) {
        loading = true
        // A friend found only on the second service is read from that service
        data = loadProfile(FriendsRepository.serviceFor(username, service), username)
        loading = false
    }
    LaunchedEffect(username, service) {
        if (!username.equals(me, ignoreCase = true)) {
            try {
                AppContainer.instance.friendsLibrary.syncFriendIfStale(username, service)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The sync is a bonus.
            }
        }
    }
    val s = MaterialTheme.colorScheme
    val info = data?.info
    val banner = data?.banner.orEmpty()

    BoxWithConstraints(Modifier.fillMaxSize().background(s.surface)) {
        val maxW: Dp = maxWidth
        // Exactly the hero of the artist, album and track pages
        val imgH: Dp = if (maxWidth > 700.dp) 320.dp else maxHeight * 0.44f
        val hero = banner.ifEmpty { info?.image?.real.orEmpty() }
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
            if (hero.isNotEmpty()) FillImage(hero, 1600, Modifier.fillMaxSize()) { GradientFallback(Modifier.fillMaxSize()) }
            else GradientFallback(Modifier.fillMaxSize())
        }

        val collapseAtPx = with(androidx.compose.ui.platform.LocalDensity.current) { (imgH + 110.dp).toPx() }
        val collapsed by remember(collapseAtPx) { androidx.compose.runtime.derivedStateOf { scroll.value > collapseAtPx } }
        val barK by androidx.compose.animation.core.animateFloatAsState(
            if (collapsed) 1f else 0f, com.sanobld.laststats.ui.theme.M3Motion.spatialDefault(), label = "profileBar",
        )
        // Loading: one loader in the middle of the screen, then the page fades in
        androidx.compose.animation.AnimatedVisibility(
            visible = loading,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(250)) +
                androidx.compose.animation.scaleOut(targetScale = 0.8f),
            modifier = Modifier.align(Alignment.Center),
        ) { M3Loader() }
        val appear by androidx.compose.animation.core.animateFloatAsState(if (loading) 0f else 1f, androidx.compose.animation.core.tween(450), label = "appear")
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = appear; translationY = (1f - appear) * 24.dp.toPx() }.verticalScroll(scroll)) {
            // Tap the picture: the profile on a 3D card, with its QR code
            val avatar = info?.image?.real.orEmpty()
            Spacer(
                Modifier.fillMaxWidth().height(imgH + 66.dp).then(
                    if (info != null && avatar.isNotEmpty()) {
                        Modifier.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                            nav.push("profileViewer:$username") {
                                com.sanobld.laststats.ui.theme.ArtworkThemed(avatar) {
                                    ProfileViewerPage(username, info.displayName, avatar, info.playCount, it)
                                }
                            }
                        }
                    } else Modifier,
                ),
            )
            if (loading) {
                Spacer(Modifier.height(260.dp))
            } else if (info == null) {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    M3EmptyState(Icons.Rounded.GraphicEq, "$username · ${L.recapNoData}")
                    Spacer(Modifier.height(8.dp))
                    com.sanobld.laststats.ui.components.M3LabelButton(label = L.commonRetry, onClick = { attempt++ })
                }
            } else {
                Header(info, username)
                // Soft blend from the picture into the body, then a solid body (as on the detail pages)
                Box(
                    Modifier.fillMaxWidth().height(30.dp).background(
                        Brush.verticalGradient(0f to s.surface.copy(alpha = 0f), 0.7f to s.surface.copy(alpha = 0.35f), 1f to s.surface),
                    ),
                )
                Column(Modifier.fillMaxWidth().background(s.surface)) {
                Stats(info)
                if (!username.equals(me, ignoreCase = true)) {
                    M3TonalButton(
                        onClick = { TasteCompareLauncher.open(username) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(),
                        color = s.secondaryContainer,
                        radius = M3Corners.all(28.dp),
                        height = 52.dp,
                    ) {
                        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.GraphicEq, null, tint = s.onSecondaryContainer, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tx("ui_compare_music_taste"), color = s.onSecondaryContainer, fontWeight = FontWeight.Bold)
                        }
                    }
                    // Both services connected: say this friend is the same person on the other one
                    if (com.sanobld.laststats.core.DataSource.canMerge(AppContainer.instance.settings)) {
                        var linkOpen by remember { mutableStateOf(false) }
                        M3TonalButton(
                            onClick = { linkOpen = true },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(),
                            color = s.surfaceContainerHigh,
                            radius = M3Corners.all(28.dp),
                            height = 48.dp,
                        ) {
                            val linked = FriendsRepository.links()[username.lowercase()]
                            Text(
                                if (linked != null) "@$linked · " + (if (com.sanobld.laststats.core.DataSource.lb) "Last.fm" else "ListenBrainz")
                                else tx("fl_link_t", mapOf("other" to if (com.sanobld.laststats.core.DataSource.lb) "Last.fm" else "ListenBrainz")),
                                Modifier.align(Alignment.Center), color = s.onSurface, fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (linkOpen) FriendLinkDialog(username) { linkOpen = false }
                    }
                }
                if (syncing.contains(username.lowercase())) {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        M3Spinner(Modifier.size(16.dp), color = s.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(tx("ui_syncing_full_library"), fontSize = 12.sp, color = s.onSurfaceVariant)
                    }
                }
                AchievementsPreview(info, username)
                val d = data
                if (d != null) {
                    val np = d.recent.firstOrNull()?.takeIf { it.nowPlaying }
                    if (np != null) NowPlayingCard(np)
                    if (d.artists.isNotEmpty()) {
                        SectionHeader(L.commonTopArtists)
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            d.artists.forEachIndexed { i, a ->
                                ItemTile(i, a.name, "", if (a.playCount > 0) fmtCompact(a.playCount) else "", a.image.real, null, type = "artists") {
                                    DetailLauncher.open("artists", a.name, "")
                                }
                            }
                        }
                    }
                    if (d.albums.isNotEmpty()) {
                        SectionHeader(L.commonAlbums)
                        // Same list as the other pages (picture, name, artist, plays)
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            val max = d.albums.maxOf { it.playCount }
                            d.albums.forEachIndexed { i, a ->
                                ItemTile(
                                    i, a.name, a.artist, if (a.playCount > 0) fmtCompact(a.playCount) else "", a.image.real,
                                    if (max > 0) a.playCount.toFloat() / max else null, type = "albums", artist = a.artist,
                                ) { DetailLauncher.open("albums", a.name, a.artist) }
                            }
                        }
                    }
                    if (d.recent.isNotEmpty()) {
                        SectionHeader(L.commonRecentTracks)
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            d.recent.forEachIndexed { i, t ->
                                ItemTile(i, t.name, t.artist, if (t.nowPlaying) "▶" else timeAgo(t.playedAt), t.image.real, null, type = "tracks") {
                                    DetailLauncher.open("tracks", t.name, t.artist)
                                }
                            }
                        }
                    }
                }
                            }
}
            Spacer(Modifier.height(48.dp))
        }

        // Material 3 top bar that appears once the picture has scrolled away (same as the detail pages)
        // Back + star take more room than back alone: the title starts after them
        val twoButtons = info != null && !username.equals(me, ignoreCase = true)
        if (barK > 0.01f) {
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
                    info?.displayName ?: username,
                    Modifier.align(Alignment.CenterStart).padding(start = if (twoButtons) 136.dp else 76.dp, end = 16.dp),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = s.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Back and favourite star glued in one Material You group, top left (as in the original app)
        val showStar = info != null && !username.equals(me, ignoreCase = true)
        // Material 3 Expressive button group, as on the other posters: the pressed button widens
        com.sanobld.laststats.ui.components.M3PressRow(
            Modifier.statusBarsPadding().padding(top = 8.dp, start = 16.dp), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp,
        ) {
            M3TonalButton(
                onClick = { nav.pop() }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                radius = if (showStar) M3Corners(24.dp, 8.dp, 8.dp, 24.dp) else M3Corners.all(24.dp),
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, tx("svc_back"), tint = s.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(24.dp))
            }
            if (showStar) {
                val buzz = com.sanobld.laststats.core.rememberHaptics()
                M3TonalButton(
                    onClick = {
                        buzz(com.sanobld.laststats.core.M3Haptic.Heavy)
                        starred = !starred
                        FriendsRepository.setFavorite(username, starred)
                    },
                    width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(), radius = M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = s.secondaryContainer,
                ) {
                    Icon(
                        if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder, null,
                        tint = if (starred) s.primary else s.onSecondaryContainer,
                        modifier = Modifier.align(Alignment.Center).size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(info: UserProfile, username: String) {
    val s = MaterialTheme.colorScheme
    // Same as the artist, album and track pages: type pill, title bubble
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(s.primary).padding(horizontal = 10.dp, vertical = 3.dp)) {
                Text(tx("prof_badge"), color = s.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            }
            if (info.country.isNotEmpty() && info.country != "None") {
                Spacer(Modifier.width(6.dp))
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(s.secondaryContainer).padding(horizontal = 10.dp, vertical = 3.dp)) {
                    Text(info.country, color = s.onSecondaryContainer, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            M3NetImage(info.image.real, 52.dp, seed = username)
            Spacer(Modifier.width(10.dp))
            com.sanobld.laststats.ui.screens.detail.TitleBubble(info.displayName, if (info.realName.isNotEmpty()) "@${info.name}" else "")
        }
        Spacer(Modifier.height(4.dp))
        if (info.registeredAt > 0) {
            Spacer(Modifier.height(6.dp))
            Meta(Icons.Rounded.CalendarMonth, L.memberSince(fmtDateDmy(info.registeredAt * 1000)))
        }
    }
}

@Composable
private fun Meta(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    val s = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = s.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 12.sp, color = s.onSurfaceVariant)
    }
}

@Composable
private fun Stats(info: UserProfile) {
    val s = MaterialTheme.colorScheme
    val days = if (info.registeredAt > 0) ((nowSeconds() - info.registeredAt) / 86400).toInt().coerceAtLeast(0) else 0
    val avg = if (days > 0) (info.playCount.toDouble() / days).toLong() else 0L
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 14.dp, bottomEnd = 32.dp, bottomStart = 14.dp))
            .background(s.primaryContainer.copy(alpha = 0.55f)).padding(vertical = 6.dp),
    ) {
        DetailStatChip(Icons.Rounded.Headphones, fmtCompact(info.playCount), L.dashScrobbles, Modifier.weight(1f), highlight = true)
        DetailStatChip(Icons.Rounded.TrendingUp, "~${fmtCompact(avg)}", L.perDay, Modifier.weight(1f))
        DetailStatChip(Icons.Rounded.CalendarMonth, fmtCompact(days.toLong()), L.activityDays, Modifier.weight(1f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AchievementsPreview(info: UserProfile, username: String) {
    val s = MaterialTheme.colorScheme
    val list = remember(info) { profileAchievements(info) }
    val unlocked = list.filter { it.unlocked }
    AccentCard {
        Row(Modifier.fillMaxWidth().m3Clickable({ AchievementsLauncher.open(username) }), verticalAlignment = Alignment.CenterVertically) {
            Text(
                L.achvTitle, Modifier.weight(1f), fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium, color = s.onPrimaryContainer,
            )
            Text(L.achvUnlocked(unlocked.size, list.size), fontSize = 12.sp, color = s.onPrimaryContainer.copy(alpha = 0.8f))
            Spacer(Modifier.width(4.dp))
            Text(tx("ui_see_more"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = s.primary)
            Icon(Icons.Rounded.ChevronRight, null, tint = s.primary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(10.dp))
        if (unlocked.isEmpty()) {
            Text(tx("ui_no_achievements_unlock"), color = s.onPrimaryContainer.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (a in unlocked.sortedByDescending { it.def.tier.ordinal }.take(6)) {
                    val colors = tierGradient(a.def.tier)
                    Row(
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .background(if (colors != null) Brush.linearGradient(colors) else Brush.linearGradient(listOf(s.primary, s.primary)))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(a.def.icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(categoryName(a.def.category), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingCard(t: Track) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
            .m3Clickable({ DetailLauncher.open("tracks", t.name, t.artist) }, shape = RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp)).background(s.tertiaryContainer)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val art by com.sanobld.laststats.ui.components.rememberResolvedImage("tracks", t.name, t.artist, t.image.real)
        M3NetImage(art, 56.dp, seed = t.name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.sanobld.laststats.ui.components.NowPlayingBars(s.onTertiaryContainer, size = 12.dp)
                Spacer(Modifier.width(4.dp))
                Text(L.commonNowPlayingBadge, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = s.onTertiaryContainer)
            }
            Text(t.name, Modifier.singleLineMarquee(), maxLines = 1, fontWeight = FontWeight.Bold, color = s.onTertiaryContainer)
            Text(t.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = s.onTertiaryContainer.copy(alpha = 0.8f))
        }
    }
}

/** Sets the opener of [com.sanobld.laststats.ui.navigation.ProfileLauncher] so any list can open a profile. */
@Composable
fun InstallProfileOpener(nav: NavController) {
    androidx.compose.runtime.DisposableEffect(nav) {
        com.sanobld.laststats.ui.navigation.ProfileLauncher.opener = { user ->
            nav.push("profile:$user") { ProfilePage(user, it) }
        }
        onDispose { com.sanobld.laststats.ui.navigation.ProfileLauncher.opener = null }
    }
}
