package com.sanobld.laststats.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.ui.components.observePress
import com.sanobld.laststats.ui.components.settingsRowContainerColor
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.PlatformCaps
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.supportedLocaleFor
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.UpdateChannel
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.UpdateService
import com.sanobld.laststats.system.WidgetService
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3PressCard
import com.sanobld.laststats.ui.components.M3SearchField
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.navigation.currentNav
import com.sanobld.laststats.ui.screens.home.HomeUpdate
import com.sanobld.laststats.ui.theme.accentFromString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

/** True on a phone or tablet app. */
val isMobileApp: Boolean get() = PlatformCaps.name == "android" || PlatformCaps.name == "ios"

/** Opens one settings page above the tabs. */
object SettingsPages {
    fun open(nav: NavController, id: String, username: String) {
        when (id) {
            "appearance" -> nav.push("settings_appearance") { AppearancePage(it) }
            "dashboard" -> nav.push("settings_dashboard") { DashboardSettingsPage(it) }
            "startup" -> nav.push("settings_startup") { StartupPage(it) }
            "notifications" -> nav.push("settings_notifications") { NotificationsPage(it) }
            "sync" -> nav.push("settings_sync") { SyncPage(it) }
            "battery" -> nav.push("settings_battery") { BatterySaverPage(it) }
            "language" -> nav.push("settings_language") { LanguagePage(it) }
            "account" -> nav.push("settings_account") { AccountPage(it, username) }
            "cache" -> nav.push("settings_cache") { CachePage(it) }
            "api" -> nav.push("settings_api") { ApiPage(it) }
            "backup" -> nav.push("settings_backup") { BackupPage(it) }
            "updates" -> nav.push("settings_updates") { UpdatesPage(it) }
            "about" -> nav.push("settings_about") { AboutPage(it) }
            "faq" -> nav.push("settings_faq") { FaqPage(it) }
            "connections" -> nav.push("settings_connections") { ConnectionsPage(it, username) }
        }
    }
}

private class QuickToggle(
    val keywords: List<String>,
    val icon: ImageVector,
    val titleKey: String,
    val subKey: String,
    val pref: com.sanobld.laststats.data.local.BoolPref,
    val available: Boolean = true,
)

private class QuickLink(
    val keywords: List<String>,
    val icon: ImageVector,
    val titleKey: String,
    val page: String,
)

private class CardData(
    val id: String,
    val icon: ImageVector,
    val bg: (androidx.compose.material3.ColorScheme) -> Color,
    val fg: (androidx.compose.material3.ColorScheme) -> Color,
    val title: () -> String,
    val subtitle: () -> String,
    val keywords: List<String>,
    val updateBadge: Boolean = false,
)

private fun quickToggles(): List<QuickToggle> = listOf(
    QuickToggle(SettingsKeywords.toggleOled, Icons.Rounded.Contrast, "qs_t1_t", "qs_t1_s", Prefs.oledMode),
    QuickToggle(SettingsKeywords.toggleEco, Icons.Rounded.BatterySaver, "qs_t2_t", "qs_t2_s", Prefs.ecoModeManual, available = isMobileApp),
    QuickToggle(SettingsKeywords.toggleNews, Icons.Rounded.Newspaper, "qs_t3_t", "qs_t3_s", Prefs.notifNewsEnabled),
    QuickToggle(SettingsKeywords.toggleHaptic, Icons.Rounded.Vibration, "qs_t4_t", "qs_t4_s", Prefs.hapticFeedback),
    QuickToggle(SettingsKeywords.toggleAchievements, Icons.Rounded.EmojiEvents, "qs_t5_t", "qs_t5_s", Prefs.achievementsEnabled),
)

private fun quickLinks(): List<QuickLink> = listOf(
    QuickLink(SettingsKeywords.linkAccent, Icons.Rounded.Palette, "qs_l1_t", "appearance"),
    QuickLink(SettingsKeywords.linkTheme, Icons.Rounded.DarkMode, "qs_l2_t", "appearance"),
    QuickLink(SettingsKeywords.linkFont, Icons.Rounded.FontDownload, "qs_l8_t", "appearance"),
    QuickLink(SettingsKeywords.linkLanguage, Icons.Rounded.Language, "qs_l3_t", "language"),
    QuickLink(SettingsKeywords.linkPlatform, Icons.Rounded.GraphicEq, "qs_l4_t", "startup"),
    QuickLink(SettingsKeywords.linkAccount, Icons.Rounded.Person, "qs_l5_t", "account"),
    QuickLink(SettingsKeywords.linkSync, Icons.Rounded.Sync, "qs_l6_t", "sync"),
    QuickLink(SettingsKeywords.linkCache, Icons.Rounded.Storage, "qs_l7_t", "cache"),
)

private fun buildCards(localeCode: String): List<CardData> = buildList {
    add(CardData("appearance", Icons.Rounded.Palette, { it.primaryContainer }, { it.onPrimaryContainer }, { L.settingsAppearance }, { L.settingsCardAppearanceSub }, SettingsKeywords.appearance))
    add(CardData("dashboard", Icons.Rounded.Dashboard, { it.secondaryContainer }, { it.onSecondaryContainer }, { L.settingsDashboardSection }, { L.settingsCardDashboardSub }, SettingsKeywords.dashboard))
    add(CardData("startup", Icons.Rounded.RocketLaunch, { it.tertiaryContainer }, { it.onTertiaryContainer }, { L.settingsStartupPage }, { L.settingsCardStartupSub }, SettingsKeywords.startup))
    add(CardData("notifications", Icons.Rounded.Notifications, { lerp(it.primaryContainer, it.tertiaryContainer, 0.5f) }, { it.onPrimaryContainer }, { L.settingsNotifications }, { L.settingsCardNotificationsSub }, SettingsKeywords.notifications))
    add(CardData("sync", Icons.Rounded.Sync, { it.secondaryContainer }, { it.onSecondaryContainer }, { L.settingsSync }, { L.settingsCardSyncSub }, SettingsKeywords.sync))
    if (isMobileApp) {
        add(CardData("battery", Icons.Rounded.BatterySaver, { it.tertiaryContainer }, { it.onTertiaryContainer }, { tx("ui_battery_saver") }, { tx("ui_save_battery_fewer_eff") }, SettingsKeywords.battery))
    }
    add(CardData("language", Icons.Rounded.Translate, { lerp(it.primaryContainer, it.secondaryContainer, 0.5f) }, { it.onPrimaryContainer }, { L.settingsLanguage }, { supportedLocaleFor(localeCode).nativeName }, SettingsKeywords.language))
    add(CardData("account", Icons.Rounded.Person, { it.primaryContainer }, { it.onPrimaryContainer }, { L.settingsAccount }, { L.settingsCardAccountSub }, SettingsKeywords.account))
    add(CardData("cache", Icons.Rounded.Storage, { lerp(it.primaryContainer, it.tertiaryContainer, 0.5f) }, { it.onPrimaryContainer }, { L.settingsCache }, { L.settingsCardCacheSub }, SettingsKeywords.cache))
    add(CardData("api", Icons.Rounded.Hub, { lerp(it.secondaryContainer, it.primaryContainer, 0.5f) }, { it.onSecondaryContainer }, { L.apiTitle }, { L.apiCardSub }, SettingsKeywords.api))
    add(CardData("backup", Icons.Rounded.Backup, { it.secondaryContainer }, { it.onSecondaryContainer }, { L.settingsBackup }, { L.settingsCardBackupSub }, SettingsKeywords.backup))
    add(CardData("updates", Icons.Rounded.SystemUpdate, { it.tertiaryContainer }, { it.onTertiaryContainer }, { L.settingsUpdates }, { L.settingsCardUpdatesSub }, SettingsKeywords.updates, updateBadge = true))
    add(CardData("faq", Icons.Rounded.HelpOutline, { lerp(it.secondaryContainer, it.tertiaryContainer, 0.5f) }, { it.onSecondaryContainer }, { L.settingsFaq }, { L.settingsCardFaqSub }, SettingsKeywords.faq))
    add(CardData("about", Icons.Rounded.Info, { lerp(it.tertiaryContainer, it.surface, 0.4f) }, { it.onTertiaryContainer }, { L.settingsAbout }, { L.settingsCardAboutSub }, SettingsKeywords.about))
}

/** The settings tab. */
@Composable
fun SettingsPage(onBack: (() -> Unit)? = null) {
    val nav = currentNav()
    val container = AppContainer.instance
    val settings = container.settings
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val scope = rememberCoroutineScope()
    val username by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val localeCode by settings.collectAsState(Prefs.locale)
    val accent by settings.collectAsState(Prefs.accent)
    val theme by settings.collectAsState(Prefs.theme)
    val font by settings.collectAsState(Prefs.appFont)
    val platform by settings.collectAsState(Prefs.musicPlatform)
    val widgetTint by settings.collectAsState(Prefs.widgetTint)
    val autoUpdate by settings.collectAsState(Prefs.autoUpdateCheck)
    val beta by settings.collectAsState(Prefs.betaChannel)
    val updateInfo by HomeUpdate.info.collectFlowAsState()
    var query by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }

    // Profile picture
    LaunchedEffect(username, apiKey) {
        if (apiKey.isEmpty() || username.isEmpty() || DataSource.lb) return@LaunchedEffect
        try {
            val p = LastFmService(apiKey, username, "", "").getUserInfo(username)
            val url = p?.image?.real.orEmpty()
            if (url.isNotEmpty()) avatar = url
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // The initial letter stays.
        }
    }

    // Update check, at most once a day
    LaunchedEffect(autoUpdate) {
        if (!autoUpdate) return@LaunchedEffect
        val last = settings.get(Prefs.lastUpdateCheck)
        val now = Clock.System.now().toEpochMilliseconds()
        if (now - last < 24L * 60 * 60 * 1000) return@LaunchedEffect
        checking = true
        try {
            val info = UpdateService.checkForUpdate(if (beta) UpdateChannel.Beta else UpdateChannel.Stable)
            settings.put(Prefs.lastUpdateCheck, now)
            HomeUpdate.set(info)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // The next visit tries again.
        }
        checking = false
    }

    val cards = remember(localeCode) { buildCards(localeCode) }
    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) cards else cards.filter { c ->
        SettingsLogic.matches(q, listOf(c.title(), c.subtitle()) + c.keywords)
    }
    // Every text of every settings page (index built at compile time), so a new setting is found too
    val deep = remember(q, localeCode) { deepSearch(q) }

    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
        val wide = maxWidth >= 720.dp
        // Phone: one column of connected (segmented) rows, as Tomato's settings. Wide: cards grid.
        val columns = if (!wide) 1 else if (maxWidth >= 1200.dp) 4 else 3
        val gap = if (wide) 16.dp else 12.dp
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp + com.sanobld.laststats.ui.navigation.LocalBottomBarSpace.current),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(if (wide) gap else 2.dp),
        ) {
            item(key = "head", span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    if (onBack != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.sanobld.laststats.ui.components.M3BackButton(onBack)
                            Spacer(Modifier.width(12.dp))
                            Text(L.settingsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = scheme.primary)
                        }
                    } else {
                        Text(L.settingsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = scheme.primary)
                    }
                    Spacer(Modifier.height(16.dp))
                    M3PressCard(color = scheme.primaryContainer, radius = 28.dp, padding = 16.dp, onClick = {
                        haptic(M3Haptic.Light)
                        SettingsPages.open(nav, "account", username)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Picture in its own Material You shape (it was squeezed inside a cookie)
                            if (avatar != null) {
                                M3NetImage(url = avatar.orEmpty(), size = 56.dp, seed = username)
                            } else {
                                M3CookieBadge(color = scheme.primary, size = 56.dp) {
                                    Text(
                                        if (username.isNotEmpty()) username.first().uppercase() else "?",
                                        fontSize = 22.sp, color = scheme.onPrimary, fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(username, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(L.settingsConnectedProfile, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.primary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    M3PressCard(color = scheme.secondaryContainer, radius = 28.dp, padding = 16.dp, onClick = {
                        haptic(M3Haptic.Light)
                        SettingsPages.open(nav, "connections", username)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Link, null, tint = scheme.onSecondaryContainer)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tx("conn_btn_t"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    if (DataSource.lb) tx("conn_btn_s").replace("Last.fm", "ListenBrainz") else tx("conn_btn_s"),
                                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSecondaryContainer)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    M3SearchField(
                        hint = tx("ui_search_settings"),
                        onChanged = { query = it },
                        padding = PaddingValues(0.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    if (q.isNotEmpty()) {
                        QuickResults(
                            q = q,
                            widgetTint = widgetTint,
                            accent = accent,
                            theme = theme,
                            font = font,
                            locale = localeCode,
                            platform = platform,
                            onWidgetTint = { v ->
                                settings.put(Prefs.widgetTint, v)
                                scope.launch { WidgetService.updateAll(themeOnly = true) }
                            },
                            onOpen = { page -> haptic(M3Haptic.Light); SettingsPages.open(nav, page, username) },
                        )
                    }
                    if (deep.isNotEmpty()) {
                        DeepResults(deep, cards) { page -> haptic(M3Haptic.Light); SettingsPages.open(nav, page, username) }
                        Spacer(Modifier.height(12.dp))
                    }
                    val info = updateInfo
                    if (info != null) {
                        UpdateBanner(info.version) { haptic(M3Haptic.Light); SettingsPages.open(nav, "updates", username) }
                        Spacer(Modifier.height(16.dp))
                    }
                    RestartNotice()
                    Spacer(Modifier.height(4.dp))
                }
            }
            if (filtered.isEmpty() && deep.isEmpty()) {
                item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        tx("ui_no_settings_found"),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                itemsIndexed(filtered, key = { _, it -> it.id }) { i, c ->
                    if (wide) {
                        CategoryCard(
                            data = c,
                            compact = false,
                            badge = c.updateBadge && updateInfo != null,
                            onClick = { haptic(M3Haptic.Light); SettingsPages.open(nav, c.id, username) },
                        )
                    } else {
                        CategoryRow(
                            data = c,
                            index = i,
                            count = filtered.size,
                            badge = c.updateBadge && updateInfo != null,
                            onClick = { haptic(M3Haptic.Light); SettingsPages.open(nav, c.id, username) },
                        )
                    }
                }
            }
            item(key = "foot", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        UpdateService.displayVersion?.let { "LastStats $it" } ?: "LastStats (dev)",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    )
                    if (checking) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            M3Spinner(Modifier.size(10.dp), color = scheme.onSurfaceVariant)
                            Spacer(Modifier.width(6.dp))
                            Text(L.settingsCheckingUpdates, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickResults(
    q: String,
    widgetTint: Boolean,
    accent: String,
    theme: String,
    font: String,
    locale: String,
    platform: String,
    onWidgetTint: (Boolean) -> Unit,
    onOpen: (String) -> Unit,
) {
    val settings = AppContainer.instance.settings
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    var shown = 0
    for (t in quickToggles().filter { it.available }) {
        if (!SettingsLogic.matches(q, listOf(tx(t.titleKey), tx(t.subKey)) + t.keywords)) continue
        key(t.titleKey) {
            val value by settings.collectAsState(t.pref)
            QuickToggleTile(t.icon, tx(t.titleKey), tx(t.subKey), value) { v ->
                haptic(M3Haptic.Selection)
                settings.put(t.pref, v)
            }
        }
        shown++
    }
    val tintWords = listOf(tx("ui_colored_widgets"), tx("ui_tint_home_screen_widge")) + SettingsKeywords.widgetTint
    if (SettingsLogic.matches(q, tintWords)) {
        QuickToggleTile(Icons.Rounded.Widgets, tx("ui_colored_widgets"), tx("ui_tint_home_screen_widge"), widgetTint) { v ->
            haptic(M3Haptic.Selection)
            onWidgetTint(v)
        }
        shown++
    }
    if (shown > 0) Spacer(Modifier.height(8.dp))
    var links = 0
    for (l in quickLinks()) {
        if (!SettingsLogic.matches(q, listOf(tx(l.titleKey)) + l.keywords)) continue
        QuickLinkTile(l.icon, tx(l.titleKey), onClick = { onOpen(l.page) }) {
            when (l.titleKey) {
                "qs_l1_t" -> Box(Modifier.size(22.dp).clip(CircleShape).background(accentFromString(accent)).border(1.dp, scheme.outlineVariant, CircleShape))
                "qs_l2_t" -> Text(
                    when (SettingsLogic.themeKey(theme)) {
                        "dark" -> tx("ui_dark")
                        "light" -> tx("ui_light")
                        else -> tx("ui_system")
                    },
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                )
                "qs_l8_t" -> Text(
                    if (font.isEmpty()) tx("txt_font_def") else font,
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                )
                "qs_l3_t" -> Text(locale.uppercase(), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                "qs_l4_t" -> {
                    val n = SettingsLogic.platformCount(platform)
                    val label = when {
                        n == 0 -> tx("ui_all")
                        n > 1 -> n.toString()
                        else -> platform
                    }
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                else -> Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
            }
        }
        links++
    }
    if (links > 0) Spacer(Modifier.height(8.dp))
}

@Composable
private fun QuickLinkTile(icon: ImageVector, title: String, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surfaceContainerHighest)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
    ) {
        SettingTile(title = title, leading = {
            Icon(icon, null, tint = scheme.primary)
        }, trailing = trailing, onClick = onClick)
    }
}

@Composable
private fun QuickToggleTile(icon: ImageVector, title: String, subtitle: String, value: Boolean, onChanged: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surfaceContainerHighest)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
    ) {
        SettingSwitchRow(icon = icon, title = title, subtitle = subtitle, value = value, onChanged = onChanged)
    }
}

/** One settings category as a connected list row (Material 3 Expressive segmented list item). */
@Composable
private fun CategoryRow(data: CardData, index: Int, count: Int, badge: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var pressed by remember { mutableStateOf(false) }
    val shape = com.sanobld.laststats.ui.components.segmentedGroupShape(
        isFirst = index == 0, isLast = index == count - 1, pressed = pressed, outer = 26.dp, inner = 6.dp,
    )
    Row(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(scheme.settingsRowContainerColor(pressed))
            .observePress { pressed = it }
            .m3Clickable(onClick, shape = shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        M3CookieBadge(color = data.bg(scheme), size = 44.dp) {
            Icon(data.icon, null, tint = data.fg(scheme), modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(data.title(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text(
                data.subtitle(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
            )
        }
        if (badge) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(10.dp).clip(CircleShape).background(scheme.tertiary))
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
    }
}

@Composable
private fun CategoryCard(data: CardData, compact: Boolean, badge: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val iconBox = if (compact) 44.dp else 56.dp
    val glyph = if (compact) 24.dp else 28.dp
    val pad = if (compact) 16.dp else 20.dp
    val badgeSize = if (compact) 18.dp else 20.dp
    M3PressCard(
        modifier = Modifier.fillMaxWidth().aspectRatio(if (compact) 1.1f else 1.35f),
        color = scheme.surfaceContainerHigh,
        radius = 28.dp,
        padding = pad,
        onClick = onClick,
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                M3CookieBadge(color = data.bg(scheme), size = iconBox) {
                    Icon(data.icon, null, tint = data.fg(scheme), modifier = Modifier.size(glyph))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    data.title(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    data.subtitle(), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, lineHeight = 16.sp,
                )
            }
            if (badge) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(badgeSize).clip(CircleShape).background(scheme.tertiary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("!", color = scheme.onTertiary, fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForwardIos, null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.align(Alignment.BottomEnd).size(if (compact) 14.dp else 17.dp),
            )
        }
    }
}

@Composable
private fun UpdateBanner(version: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    M3PressCard(color = scheme.tertiaryContainer, radius = 16.dp, padding = 12.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdate, null, tint = scheme.onTertiaryContainer, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(L.settingsUpdateBanner(version), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = scheme.onTertiaryContainer)
                Text(L.settingsTapToDownload, style = MaterialTheme.typography.bodySmall, color = scheme.onTertiaryContainer.copy(alpha = 0.7f))
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onTertiaryContainer)
        }
    }
}

@Composable
private fun RestartNotice() {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceContainerHighest)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.RestartAlt, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Text(L.settingsRestartNotice, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

/** One hit of the full search: the page it is on and the text found there. */
private class DeepHit(val route: String, val text: String)

private fun deepSearch(q: String): List<DeepHit> {
    if (q.length < 2) return emptyList()
    val out = ArrayList<DeepHit>()
    val seen = HashSet<String>()
    for ((route, keys) in settingsSearchIndex) {
        for (k in keys.split(' ')) {
            val raw = com.sanobld.laststats.core.StringTable.getOrNull(k) ?: continue
            val text = SettingsLogic.cleanLabel(raw)
            if (text.length < 3 || !SettingsLogic.matchesText(q, text)) continue
            if (seen.add(route + "|" + text.lowercase())) out.add(DeepHit(route, text))
        }
    }
    // Short texts first: they are titles of settings, long ones are explanations
    return out.sortedBy { it.text.length }.take(20)
}

/** Settings found inside the pages, grouped under the name of their page. */
@Composable
private fun DeepResults(hits: List<DeepHit>, cards: List<CardData>, onOpen: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainer),
    ) {
        for ((route, group) in hits.groupBy { it.route }) {
            val card = cards.firstOrNull { it.id == route }
            val pageName = card?.title?.invoke() ?: if (route == "connections") tx("conn_btn_t") else route
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(card?.icon ?: Icons.Rounded.Link, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(pageName, style = MaterialTheme.typography.labelLarge, color = scheme.primary, fontWeight = FontWeight.Bold)
            }
            for (h in group.take(5)) {
                Row(
                    Modifier.fillMaxWidth().m3Clickable(onClick = { onOpen(route) }).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        h.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}
