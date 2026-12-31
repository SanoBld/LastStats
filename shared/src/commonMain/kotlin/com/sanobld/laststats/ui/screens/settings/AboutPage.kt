package com.sanobld.laststats.ui.screens.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.material3.toShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.UpdateService
import com.sanobld.laststats.ui.components.AppLogo
import com.sanobld.laststats.ui.components.BrandIcon
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.navigation.NavController

private const val SITE = "https://sanobld.github.io/LastStats/"

/** One line of a link list. [asset] is a brand logo name, [icon] is its fallback. */
@Composable
private fun LinkRow(
    icon: ImageVector,
    title: String,
    url: String,
    subtitle: String? = null,
    asset: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    SettingTile(
        title = title,
        subtitle = subtitle,
        icon = if (asset == null) icon else null,
        leading = if (asset == null) null else ({
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                BrandIcon(asset, icon, size = 24.dp, color = scheme.primary)
            }
        }),
        trailing = { Icon(Icons.Rounded.OpenInNew, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) },
        onClick = { M3Overlay.openUrl(url) },
    )
}

@Composable
private fun NoteLine(icon: ImageVector, text: String, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    // A plain card like the settings rows (20 dp corners, no outline), not a bordered pill
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = content)
    }
}

/**
 * A group of rows. More than four rows are folded behind a toggle.
 * [footer] is a short plain-text note under the group.
 */
@Composable
private fun FoldSection(label: String, footer: String? = null, items: List<@Composable () -> Unit>) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    if (items.size <= 4) {
        SettingsSection(label, footer = footer) {
            items.forEach { row(it) }
        }
        return
    }
    Column(Modifier.animateContentSize()) {
        SettingsSection(label, footer = footer) {
            row {
                SettingTile(
                    title = if (open) tx("fold_hide") else tx("fold_show", mapOf("n" to items.size.toString())),
                    leading = {
                        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.UnfoldMore, null, tint = scheme.primary)
                        }
                    },
                    onClick = { open = !open },
                )
            }
            if (open) items.forEach { row(it) }
        }
    }
}

/** App info, links, credits and legal notes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutPage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    var inviting by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    if (inviting) com.sanobld.laststats.ui.components.InviteShareDialog { inviting = false }
    SettingsPageFrame(nav, L.settingsAbout) {
        AboutHero(onShare = { inviting = true })

        NoteLine(Icons.Rounded.Info, L.settingsAboutProjectDesc, scheme.secondaryContainer.copy(alpha = 0.45f), scheme.onSecondaryContainer)

        SettingsSection(L.aboutAppInfo) {
            row {
                SettingTile(
                    title = tx("inv_share_t"),
                    subtitle = tx("inv_share_s"),
                    icon = Icons.Rounded.IosShare,
                    trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant) },
                    onClick = { inviting = true },
                )
            }
            row { LinkRow(Icons.Rounded.Web, L.settingsWebVersion, SITE, L.settingsWebVersionSub) }
            row {
                SettingTile(
                    title = tx("about_readme_t"),
                    subtitle = tx("about_readme_s"),
                    icon = Icons.Rounded.MenuBook,
                    trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant) },
                    onClick = { nav.push("settings_readme") { ReadmePage(it) } },
                )
            }
            row { LinkRow(Icons.Rounded.Code, L.settingsSourceCode, "https://github.com/SanoBld/LastStats", L.settingsSourceCodeSub, asset = "github") }
        }

        SettingsSection(L.settingsAboutSupport) {
            row { LinkRow(Icons.Rounded.Forum, L.aboutDiscord, "https://discord.gg/JjqmkQgZBs", L.aboutDiscordSub, asset = "discord") }
        }

        FoldSection(
            tx("ui_favorites"),
            items = listOf(
                { LinkRow(Icons.Rounded.LibraryMusic, "Metrolist", "https://github.com/MetrolistGroup/Metrolist", tx("ui_advanced_youtube_music"), asset = "metrolist") },
                { LinkRow(Icons.Rounded.Flare, "Better Nothing Music Visualizer", "https://github.com/Aleks-Levet/better-nothing-music-visualizer", tx("ui_syncs_the_glyphs_of_no")) },
            ),
        )

        FoldSection(
            tx("ui_sources"),
            items = listOf(
                { LinkRow(Icons.Rounded.MenuBook, "Compose Multiplatform documentation", "https://www.jetbrains.com/help/kotlin-multiplatform-dev/compose-multiplatform-setup.html") },
                { LinkRow(Icons.Rounded.Palette, "Material 3", "https://m3.material.io/") },
                { LinkRow(Icons.Rounded.Album, "Podium", "https://github.com/GHOSTxASR/podium-music-player", tx("about_insp_podium")) },
                { LinkRow(Icons.Rounded.AutoAwesome, "Material 3 skill", "https://github.com/hamen/material-3-skill", tx("about_insp_m3skill")) },
            ),
        )

        SettingsSection(L.aboutOpenSourceLibs) {
            row {
                SettingExpandable(icon = Icons.Rounded.Inventory2, title = L.aboutOpenSourceLibsSub) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (lib in OpenSourceLibs) {
                            AssistChip(
                                onClick = { M3Overlay.openUrl(lib.url) },
                                label = { Text(lib.name) },
                                leadingIcon = { Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(14.dp)) },
                            )
                        }
                    }
                }
            }
        }

        SettingsSection(L.aboutLicenseSection) {
            row {
                Text(
                    L.aboutLicenseText,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            row {
                LinkRow(Icons.Rounded.Gavel, L.aboutLicenseLink, "https://github.com/SanoBld/LastStats/blob/master/LICENSE", "GNU GPL v3")
            }
        }

        SettingsSection(tx("about_legal_t")) {
            row { LinkRow(Icons.Rounded.Policy, tx("about_legal_site_t"), "https://sanobld.github.io/LastStats/legal.html", tx("about_legal_site_s")) }
            row {
                SettingTile(
                    title = tx("about_licenses_t"),
                    subtitle = tx("about_licenses_s"),
                    icon = Icons.Rounded.Article,
                    trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant) },
                    onClick = { nav.push("settings_licenses") { LicensesPage(it) } },
                )
            }
            for (key in listOf("about_legal_editor", "about_legal_privacy", "about_legal_marks")) {
                row {
                    Text(
                        tx(key),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }

        NoteLine(Icons.Rounded.AutoAwesome, L.aboutAiDevNote, scheme.surfaceContainerHigh, scheme.onSurfaceVariant)

        FoldSection(
            L.aboutShortcuts,
            footer = L.aboutShortcutsSub,
            items = listOf(
                { ShortcutRow(L.shortcutSwitchTabs, listOf("Ctrl", "1–5")) },
                { ShortcutRow(L.shortcutSearch, listOf("Ctrl", "F")) },
                { ShortcutRow(L.shortcutClose, listOf("Esc")) },
                { ShortcutRow(L.shortcutRefresh, listOf("F5")) },
            ),
        )

        FoldSection(
            L.aboutPoweredBy,
            items = listOf(
                { LinkRow(Icons.Rounded.MusicNote, "Last.fm API", "https://www.last.fm/api", asset = "lastfm") },
                { LinkRow(Icons.Rounded.SmartDisplay, "YouTube Music", "https://music.youtube.com", asset = "ytmusic") },
                { LinkRow(Icons.Rounded.MusicNote, "iTunes Search API", "https://developer.apple.com/library/archive/documentation/AudioVideo/Conceptual/iTuneSearchAPI", asset = "apple") },
                { LinkRow(Icons.Rounded.GraphicEq, "Deezer API", "https://developers.deezer.com", asset = "deezer") },
                { LinkRow(Icons.Rounded.Storage, "TheAudioDB", "https://www.theaudiodb.com", asset = "audiodb") },
                { LinkRow(Icons.Rounded.Album, "MusicBrainz", "https://musicbrainz.org", asset = "musicbrainz") },
                { LinkRow(Icons.Rounded.Image, "Cover Art Archive", "https://coverartarchive.org") },
                { LinkRow(Icons.Rounded.MenuBook, "Wikipedia / Wikimedia Commons", "https://www.wikipedia.org", asset = "wikipedia") },
                { LinkRow(Icons.Rounded.QueueMusic, "ListenBrainz", "https://listenbrainz.org", asset = "listenbrainz") },
                { LinkRow(Icons.Rounded.Public, "Sonosphere", "https://sonosphere.fm", asset = "sonosphere") },
                { LinkRow(Icons.Rounded.GraphicEq, "teal.fm", "https://teal.fm", asset = "tealfm") },
                { LinkRow(Icons.Rounded.Lyrics, "LRCLIB", "https://lrclib.net", asset = "lrclib") },
                { LinkRow(Icons.Rounded.Lyrics, "lyrics.ovh", "https://lyrics.ovh") },
                { LinkRow(Icons.Rounded.Translate, "Google Translate", "https://translate.google.com", asset = "googletranslate") },
                { LinkRow(Icons.Rounded.Headphones, "Spotify", "https://open.spotify.com", asset = "spotify") },
                { LinkRow(Icons.Rounded.MusicNote, "Apple Music", "https://music.apple.com", asset = "applemusic") },
                { LinkRow(Icons.Rounded.Code, "GitHub", "https://github.com", asset = "github") },
            ),
        )

        NoteLine(Icons.Rounded.HideImage, L.aboutImageDisclaimer, scheme.secondaryContainer.copy(alpha = 0.45f), scheme.onSecondaryContainer)

        Text(
            L.aboutFooter,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The top of About, like Metrolist's: the app mark on a slowly turning Material shape, the name, the version
 * in a pill, and the main links as one connected button group that widens on press.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutHero(onShare: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // No frame at all with reduced animations or battery saver
    val turn = com.sanobld.laststats.ui.theme.rememberLoop(24_000)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(scheme.primaryContainer).padding(top = 28.dp, bottom = 20.dp, start = 20.dp, end = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer { rotationZ = turn.value * 360f }
                    .clip(androidx.compose.material3.MaterialShapes.Cookie12Sided.toShape())
                    .background(scheme.primary.copy(alpha = 0.22f)),
            )
            com.sanobld.laststats.ui.components.AppMark(92.dp)
        }
        Spacer(Modifier.height(14.dp))
        Text("LastStats", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = scheme.onPrimaryContainer)
        Spacer(Modifier.height(8.dp))
        Text(
            UpdateService.displayVersion ?: "dev",
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.onPrimary,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(scheme.primary).padding(horizontal = 14.dp, vertical = 5.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(L.aboutTagline, style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimaryContainer.copy(alpha = 0.85f), textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text("© 2026 Sano Bld · GPL-3.0", style = MaterialTheme.typography.labelSmall, color = scheme.onPrimaryContainer.copy(alpha = 0.65f))
        Spacer(Modifier.height(18.dp))
        val links = listOf(
            Triple(Icons.Rounded.IosShare, tx("about_btn_share"), onShare),
            Triple(Icons.Rounded.Code, "GitHub", { M3Overlay.openUrl("https://github.com/SanoBld/LastStats") }),
            Triple(Icons.Rounded.Forum, "Discord", { M3Overlay.openUrl("https://discord.gg/JjqmkQgZBs") }),
            Triple(Icons.Rounded.Web, tx("about_btn_site"), { M3Overlay.openUrl(SITE) }),
        )
        com.sanobld.laststats.ui.components.M3PressRow(Modifier.fillMaxWidth(), spacing = 3.dp, expandedRatio = 0.2f) {
            links.forEachIndexed { i, (icon, label, go) ->
                androidx.compose.material3.FilledTonalButton(
                    onClick = go,
                    modifier = Modifier.weight(1f).height(64.dp),
                    shape = com.sanobld.laststats.ui.components.m3GroupShape(i, links.size),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(containerColor = scheme.surfaceContainerLowest, contentColor = scheme.primary),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icon, null, Modifier.size(22.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, color = scheme.onSurface)
                    }
                }
            }
        }
    }
}

/** A shortcut: each key is drawn as a small keycap, joined by "+". */
@Composable
private fun ShortcutRow(label: String, keys: List<String>) {
    val scheme = MaterialTheme.colorScheme
    SettingTile(
        title = label,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                keys.forEachIndexed { i, key ->
                    if (i > 0) Text("+", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                    Keycap(key)
                }
            }
        },
    )
}

/** One key of a keyboard: a small tonal block with a darker bottom edge, like a real key. */
@Composable
private fun Keycap(key: String) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .clip(shape)
            .background(scheme.outlineVariant)
            .padding(bottom = 2.dp)
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            key,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
        )
    }
}

/** A library the app is built with. */
data class OpenSourceLib(val name: String, val license: String, val url: String)

/** Every library in the app, with its licence. */
val OpenSourceLibs = listOf(
    OpenSourceLib("Kotlin", "Apache-2.0", "https://kotlinlang.org"),
    OpenSourceLib("Compose Multiplatform", "Apache-2.0", "https://github.com/JetBrains/compose-multiplatform"),
    OpenSourceLib("Jetpack Compose Material 3", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/compose-material3"),
    OpenSourceLib("Material Symbols / Material Icons", "Apache-2.0", "https://github.com/google/material-design-icons"),
    OpenSourceLib("androidx.graphics:graphics-shapes", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/graphics"),
    OpenSourceLib("MaterialKolor", "MIT", "https://github.com/jordond/MaterialKolor"),
    OpenSourceLib("kotlinx.coroutines", "Apache-2.0", "https://github.com/Kotlin/kotlinx.coroutines"),
    OpenSourceLib("kotlinx.serialization", "Apache-2.0", "https://github.com/Kotlin/kotlinx.serialization"),
    OpenSourceLib("kotlinx-datetime", "Apache-2.0", "https://github.com/Kotlin/kotlinx-datetime"),
    OpenSourceLib("Ktor", "Apache-2.0", "https://ktor.io"),
    OpenSourceLib("OkHttp", "Apache-2.0", "https://square.github.io/okhttp/"),
    OpenSourceLib("Okio", "Apache-2.0", "https://square.github.io/okio/"),
    OpenSourceLib("AndroidX Core, AppCompat, Activity, Lifecycle", "Apache-2.0", "https://developer.android.com/jetpack/androidx"),
    OpenSourceLib("AndroidX SplashScreen, DocumentFile, WebKit, Palette", "Apache-2.0", "https://developer.android.com/jetpack/androidx"),
    OpenSourceLib("Room / SQLite", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/room"),
    OpenSourceLib("DataStore", "Apache-2.0", "https://developer.android.com/topic/libraries/architecture/datastore"),
    OpenSourceLib("WorkManager", "Apache-2.0", "https://developer.android.com/jetpack/androidx/releases/work"),
    OpenSourceLib("Media3 ExoPlayer", "Apache-2.0", "https://developer.android.com/media/media3"),
    OpenSourceLib("CameraX", "Apache-2.0", "https://developer.android.com/media/camera/camerax"),
    OpenSourceLib("ML Kit Barcode Scanning", "ML Kit Terms of Service", "https://developers.google.com/ml-kit/terms"),
    OpenSourceLib("ZXing", "Apache-2.0", "https://github.com/zxing/zxing"),
    OpenSourceLib("JLayer", "LGPL-2.1", "https://github.com/soundlibs/jlayer"),
)

/** Fonts shipped with the app. */
val OpenSourceFonts = listOf(
    OpenSourceLib("Google Sans Flex", "SIL OFL 1.1", "https://fonts.google.com/specimen/Google+Sans+Flex"),
    OpenSourceLib("Inter", "SIL OFL 1.1", "https://rsms.me/inter/"),
    OpenSourceLib("Roboto, Roboto Slab", "SIL OFL 1.1 / Apache-2.0", "https://fonts.google.com/specimen/Roboto"),
    OpenSourceLib("Open Sans", "SIL OFL 1.1", "https://fonts.google.com/specimen/Open+Sans"),
    OpenSourceLib("Space Grotesk, Space Mono", "SIL OFL 1.1", "https://fonts.google.com/specimen/Space+Grotesk"),
    OpenSourceLib("Dancing Script", "SIL OFL 1.1", "https://fonts.google.com/specimen/Dancing+Script"),
    OpenSourceLib("Mynerve, Single Day, Spirax", "SIL OFL 1.1", "https://fonts.google.com"),
    OpenSourceLib("Betania Patmos GDL", "SIL OFL 1.1", "https://fonts.google.com/specimen/Betania+Patmos+GDL"),
    OpenSourceLib("Nothing Ndot 55 / 57, NType 82", "© Nothing Technology Ltd.", "https://nothing.tech"),
)

/** Code and design taken from other open-source apps (all under GPL-3.0, like LastStats). */
val OpenSourceCode = listOf(
    OpenSourceLib("Metrolist — menus, profile menu, palettes, transitions, settings, carousel, scrollbar, now playing bars, Wrapped posters and patterns, artist page, artist logos, synced lyrics", "GPL-3.0", "https://github.com/MetrolistGroup/Metrolist"),
    OpenSourceLib("Tomato — floating bar, settings rows", "GPL-3.0", "https://github.com/nsh07/tomato"),
    OpenSourceLib("LastStats (Flutter version)", "GPL-3.0", "https://github.com/SanoBld/LastStats"),
)

/** Services the app reads data from. Their data and pictures belong to them. */
val DataServices = listOf(
    OpenSourceLib("Last.fm", "Last.fm API Terms", "https://www.last.fm/api/tos"),
    OpenSourceLib("ListenBrainz / MusicBrainz", "CC0 / CC BY-NC-SA", "https://metabrainz.org/social-contract"),
    OpenSourceLib("Sonosphere (ListenBrainz-compatible API)", "Apache-2.0", "https://github.com/sonosphere-fm/sonosphere"),
    OpenSourceLib("teal.fm (play record lexicons)", "MIT", "https://github.com/teal-fm/teal"),
    OpenSourceLib("Cover Art Archive", "Pictures © their owners", "https://coverartarchive.org"),
    OpenSourceLib("Deezer (covers, 30 s previews)", "Deezer API Terms", "https://developers.deezer.com/termsofuse"),
    OpenSourceLib("Apple Music / iTunes (covers, animated covers)", "Apple Media Services Terms", "https://www.apple.com/legal/internet-services/itunes/"),
    OpenSourceLib("Spotify (links, Canvas)", "Spotify Developer Terms", "https://developer.spotify.com/terms"),
    OpenSourceLib("YouTube Music (links, animated covers)", "YouTube Terms of Service", "https://www.youtube.com/t/terms"),
    OpenSourceLib("TheAudioDB (artist pictures)", "TheAudioDB API Terms", "https://www.theaudiodb.com"),
    OpenSourceLib("Wikipedia (texts)", "CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/"),
    OpenSourceLib("Wikimedia Commons (pictures)", "Licence of each file", "https://commons.wikimedia.org/wiki/Commons:Licensing"),
    OpenSourceLib("LRCLIB (lyrics)", "LRCLIB Terms", "https://lrclib.net"),
    OpenSourceLib("Shazam (position of the previews, for the synced lyrics)", "Shazam Terms", "https://www.shazam.com/terms"),
    OpenSourceLib("lyrics.ovh (lyrics, fallback)", "Lyrics © their owners", "https://lyricsovh.docs.apiary.io"),
    OpenSourceLib("Google Translate (bio translation)", "Google Terms of Service", "https://policies.google.com/terms"),
    OpenSourceLib("GitHub (updates, news)", "GitHub Terms of Service", "https://docs.github.com/site-policy/github-terms/github-terms-of-service"),
)

/** Licence list of the libraries used by the app. */
@Composable
fun LicensesPage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    SettingsPageFrame(nav, tx("about_licenses_t")) {
        // The app itself
        SettingsSection(tx("lic_app")) {
            row {
                SettingTile(
                    title = "LastStats",
                    subtitle = "GPL-3.0 · © 2026 Sano Bld",
                    icon = Icons.Rounded.Gavel,
                    trailing = { Icon(Icons.Rounded.OpenInNew, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) },
                    onClick = { M3Overlay.openUrl("https://www.gnu.org/licenses/gpl-3.0.html") },
                )
            }
        }
        for ((title, list) in listOf(
            L.aboutOpenSourceLibs to OpenSourceLibs,
            tx("lic_fonts") to OpenSourceFonts,
            tx("lic_code") to OpenSourceCode,
            tx("lic_services") to DataServices,
        )) {
            SettingsSection(title) {
                for (lib in list) {
                    row {
                        SettingTile(
                            title = lib.name,
                            subtitle = lib.license,
                            icon = Icons.Rounded.Gavel,
                            trailing = { Icon(Icons.Rounded.OpenInNew, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) },
                            onClick = { M3Overlay.openUrl(lib.url) },
                        )
                    }
                }
            }
        }
        SettingsNote(Icons.Rounded.Info, tx("lic_note"), tone = 1)
    }
}
