package com.sanobld.laststats.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.CallToAction
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.LensBlur
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicVideo
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberPlatformHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.MotionPrefs
import com.sanobld.laststats.data.remote.SpotifyCanvasService
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.theme.ImageShapeCount
import com.sanobld.laststats.ui.theme.resolveImageShape
import kotlinx.coroutines.launch

private fun sourceLabel(k: String): String = when (k) {
    "apple" -> "Apple Music"
    "spotify" -> "Spotify"
    else -> "YouTube Music"
}

/** Living covers, video covers, achievements, library clean-up and image shapes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceCoverSections() {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    val living by settings.collectAsState(Prefs.livingArtwork)
    val motionOn by settings.collectAsState(Prefs.motionArtwork)
    val achievements by settings.collectAsState(Prefs.achievementsEnabled)
    val quality by settings.collectAsState(Prefs.motionQuality)
    val tracks by settings.collectAsState(Prefs.motionTracks)
    val albums by settings.collectAsState(Prefs.motionAlbums)
    val artists by settings.collectAsState(Prefs.motionArtists)
    val ytDash by settings.collectAsState(Prefs.motionYtDash)
    val merge by settings.collectAsState(Prefs.mergeVersions)
    val split by settings.collectAsState(Prefs.splitCollabs)
    val shape by settings.collectAsState(Prefs.imageShape)
    // The order has no flow of its own: read it again after each save.
    val orderSaved by settings.collectAsState(Prefs.motionOrder)
    val order = remember(orderSaved) { MotionPrefs.readOrder() }
    val spotifyOn = remember { SpotifyCanvasService.isConnected() }
    var sheet by remember { mutableStateOf(false) }

    fun saveOrder(l: List<String>) = MotionPrefs.saveOrder(l)

    val defaultOrderKey = MotionPrefs.defaultOrder.joinToString(",")
    val allTypes = tracks && albums && artists
    val mode = when {
        allTypes && order.joinToString(",") == defaultOrderKey && quality == "auto" -> "best"
        allTypes && order.joinToString(",") == "apple" && quality == "360" -> "saver"
        allTypes && order.joinToString(",") == defaultOrderKey && quality == "1080" -> "max"
        else -> "custom"
    }

    fun preset(m: String) {
        val (o, q) = when (m) {
            "saver" -> listOf("apple") to "360"
            "max" -> MotionPrefs.defaultOrder to "1080"
            else -> MotionPrefs.defaultOrder to "auto"
        }
        saveOrder(o)
        settings.put(Prefs.motionQuality, q)
        settings.put(Prefs.motionTracks, true)
        settings.put(Prefs.motionAlbums, true)
        settings.put(Prefs.motionArtists, true)
    }

    // Albums need Apple or Spotify, artists need Apple. Tracks work with any source.
    fun grey(key: String): Boolean = when (key) {
        "albums" -> "apple" !in order && "spotify" !in order
        "artists" -> "apple" !in order
        else -> false
    }

    SettingsSection(tx("ap_cov_section")) {
        row {
            SettingSwitchRow(
                Icons.Rounded.BlurOn, tx("set_living_t"), living,
                { settings.put(Prefs.livingArtwork, it) },
                subtitle = tx("set_living_s"),
            )
        }
        row {
            SettingSwitchRow(
                Icons.Rounded.MovieFilter, tx("set_motion_t"), motionOn,
                { settings.put(Prefs.motionArtwork, it) },
                subtitle = tx("set_motion_s"),
            )
        }
        row {
            AnimatedVisibility(
                visible = motionOn,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.6f))
                        .animateContentSize(),
                ) {
                    ChipBlock(L.mvModeT, Icons.Rounded.Tune) {
                        for ((key, label) in listOf("best" to L.mvModeBest, "saver" to L.mvModeSaver, "max" to L.mvModeMax, "custom" to L.mvModeCustom)) {
                            // "Custom" only lights up when the settings match no preset.
                            M3Chip(label, mode == key, if (key == "custom") null else ({ _ -> preset(key) }))
                        }
                    }
                    SettingActionRow(
                        icon = Icons.Rounded.VideoLibrary,
                        title = L.mvSource,
                        subtitle = order.joinToString(" → ") { sourceLabel(it) },
                        onClick = { sheet = true },
                    )
                    SettingSwitchRow(
                        Icons.Rounded.DashboardCustomize, tx("mv_ytdash_t"), ytDash,
                        { settings.put(Prefs.motionYtDash, it) },
                        subtitle = tx("mv_ytdash_s"),
                    )
                    ChipBlock(L.mvQualityT, Icons.Rounded.HighQuality) {
                        for ((key, label) in listOf("auto" to L.mvQAuto, "360" to L.mvQLow, "480" to "480p", "720" to "720p", "1080" to "1080p")) {
                            M3Chip(label, quality == key, { _ -> settings.put(Prefs.motionQuality, key) })
                        }
                    }
                    ChipBlock(L.mvTypesT, Icons.Rounded.Checklist) {
                        val types = listOf(
                            Triple("tracks", Icons.Rounded.MusicNote, L.mvTracks) to tracks,
                            Triple("albums", Icons.Rounded.Album, L.mvAlbums) to albums,
                            Triple("artists", Icons.Rounded.Person, L.mvArtists) to artists,
                        )
                        for ((meta, on) in types) {
                            val (key, icon, label) = meta
                            val g = grey(key)
                            Box(Modifier.alpha(if (g) 0.4f else 1f)) {
                                M3Chip(
                                    label, on,
                                    if (g) null else ({ v ->
                                        when (key) {
                                            "tracks" -> settings.put(Prefs.motionTracks, v)
                                            "albums" -> settings.put(Prefs.motionAlbums, v)
                                            else -> settings.put(Prefs.motionArtists, v)
                                        }
                                    }),
                                    icon = icon,
                                )
                            }
                        }
                    }
                }
            }
        }
        row {
            SettingSwitchRow(
                Icons.Rounded.EmojiEvents, tx("set_achv_t"), achievements,
                { settings.put(Prefs.achievementsEnabled, it) },
                subtitle = tx("set_achv_s"),
            )
        }
    }

    SettingsSection(tx("lib_section")) {
        row {
            SettingSwitchRow(
                Icons.Rounded.MergeType, tx("lib_merge_t"), merge,
                { v -> scope.launch { LibraryMerge.setMerge(v) } },
                subtitle = tx("lib_merge_s"),
            )
        }
        row {
            SettingSwitchRow(
                Icons.Rounded.CallSplit, tx("lib_split_t"), split,
                { v -> scope.launch { LibraryMerge.setSplit(v) } },
                subtitle = tx("lib_split_s"),
            )
        }
    }

    SettingsSection(tx("shape_title")) {
        row {
            // Off means one single shape, picked below. Square and circle are part of the list.
            SettingSwitchRow(
                Icons.Rounded.AutoAwesome, tx("shape_mix"), shape == "mix",
                { v -> settings.put(Prefs.imageShape, if (v) "mix" else "shape:0") },
                subtitle = tx("shape_covers"),
            )
        }
        if (shape != "mix") {
            row {
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 14.dp)) {
                    Text(tx("shape_pick_one"), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (i in 0 until ImageShapeCount) {
                            val on = shape == "shape:$i"
                            val size by animateDpAsState(if (on) 56.dp else 48.dp, label = "shapeSize")
                            Box(
                                Modifier
                                    .size(size)
                                    .m3Clickable(onClick = { settings.put(Prefs.imageShape, "shape:$i") })
                                    .clip(resolveImageShape("shape:$i", i))
                                    .background(if (on) scheme.primary else scheme.secondaryContainer),
                            )
                        }
                    }
                }
            }
        }
    }

    if (sheet) {
        PickSortSheet(
            title = L.mvSource,
            items = listOf(
                PickItem("apple", "Apple Music", icon = Icons.Rounded.MusicNote, asset = "assets/icons/applemusic.svg"),
                PickItem("spotify", "Spotify", icon = Icons.Rounded.GraphicEq, asset = "assets/icons/spotify.svg"),
                PickItem("youtube", "YouTube Music", icon = Icons.Rounded.MusicVideo, asset = "assets/icons/ytmusic.svg"),
            ),
            selected = order,
            onSave = { res ->
                sheet = false
                if (res.selected.isNotEmpty()) {
                    saveOrder(res.selected)
                    // Spotify chosen but not logged in: say where to log in.
                    if ("spotify" in res.selected && !spotifyOn) M3Overlay.toast(tx("sp_need"))
                }
            },
            onDismiss = { sheet = false },
        )
    }
}

/** Navigation bar, layout on large screens, vibration and motion blur. */
@Composable
internal fun AppearanceInterfaceSections() {
    val settings = AppContainer.instance.settings
    val buzz = rememberPlatformHaptics()

    val labels by settings.collectAsState(Prefs.navLabels)
    val floating by settings.collectAsState(Prefs.navFloating)
    val savedStyle by settings.collectAsState(Prefs.navStyle)
    val style = com.sanobld.laststats.ui.navigation.NavStyle.resolve(savedStyle, floating)
    val layout by settings.collectAsState(Prefs.navLayout)
    val haptic by settings.collectAsState(Prefs.hapticFeedback)
    val previewHaptic by settings.collectAsState(Prefs.previewHaptics)
    val yearHaptic by settings.collectAsState(Prefs.yearHaptics)
    val blur by settings.collectAsState(Prefs.motionBlur)
    val musicStyle by settings.collectAsState(Prefs.musicHapticStyle)
    val musicPower by settings.collectAsState(Prefs.musicHapticPower)
    val canWave = com.sanobld.laststats.core.rememberMusicMotor().canWave

    SettingsSection(L.apNavBarSection) {
        row {
            SettingSwitchRow(
                Icons.Rounded.Label, L.apShowTabLabels, labels,
                { settings.put(Prefs.navLabels, it) },
                subtitle = L.apShowTabLabelsSub,
            )
        }
        row { NavStylePicker(style) { v -> buzz(M3Haptic.Selection); settings.put(Prefs.navStyle, v) } }
    }

    SettingsSection(L.pcModeLayout) {
        row {
            SettingChoiceRow(
                icon = Icons.Rounded.DesktopWindows,
                title = L.pcModeNavLayout,
                description = when (layout) {
                    "on" -> L.pcModeHintOn
                    "off" -> L.pcModeHintOff
                    else -> L.pcModeHintAuto
                },
                options = listOf(
                    ChoiceOption("auto", L.pcModeAuto),
                    ChoiceOption("on", L.pcModeSideRail),
                    ChoiceOption("off", L.pcModeBottomBar),
                ),
                value = layout,
                onChanged = { settings.put(Prefs.navLayout, it) },
            )
        }
    }

    SettingsSection(L.apInteractionsSection) {
        row {
            SettingSwitchRow(
                Icons.Rounded.Vibration, L.onboardHapticTitle, haptic,
                { v ->
                    settings.put(Prefs.hapticFeedback, v)
                    // Confirm that it works. The platform buzz ignores the setting, which is not saved yet.
                    if (v) buzz(M3Haptic.Medium)
                },
                subtitle = L.apHapticFeedbackSub,
            )
        }
        // Vibrations that follow the music: each one can be turned off on its own
        row {
            SettingSwitchRow(
                Icons.Rounded.GraphicEq, tx("set_pv_haptic_t"), previewHaptic && haptic,
                if (haptic) ({ v -> settings.put(Prefs.previewHaptics, v) }) else null,
                subtitle = tx("set_pv_haptic_s"),
            )
        }
        row {
            SettingSwitchRow(
                Icons.Rounded.AutoAwesome, tx("set_yr_haptic_t"), yearHaptic && haptic,
                if (haptic) ({ v -> settings.put(Prefs.yearHaptics, v) }) else null,
                subtitle = tx("set_yr_haptic_s"),
            )
        }
        if (haptic && (previewHaptic || yearHaptic)) {
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.Tune,
                    title = tx("hs_style_t"),
                    description = tx("hs_style_s"),
                    options = com.sanobld.laststats.core.HapticStyle.entries
                        .filter { it != com.sanobld.laststats.core.HapticStyle.Wave || canWave }
                        .map { ChoiceOption(it.id, tx("hs_${it.id}")) },
                    value = musicStyle,
                    onChanged = { settings.put(Prefs.musicHapticStyle, it) },
                )
            }
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.Speed,
                    title = tx("hs_power_t"),
                    options = listOf("soft", "normal", "strong").map { ChoiceOption(it, tx("hs_$it")) },
                    value = musicPower,
                    onChanged = { settings.put(Prefs.musicHapticPower, it) },
                )
            }
        }
        row {
            SettingSwitchRow(
                Icons.Rounded.LensBlur, tx("set_mblur_t"), blur,
                { settings.put(Prefs.motionBlur, it) },
                subtitle = tx("set_mblur_s"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipBlock(title: String, icon: ImageVector, chips: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chips()
        }
    }
}

/** Tab bar style: one small drawing per style, in a row that scrolls sideways. */
@Composable
private fun NavStylePicker(value: String, onPick: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CallToAction, null, tint = s.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(tx("ap_nav_style"), style = MaterialTheme.typography.bodyLarge, color = s.onSurface)
                Text(tx("ap_nav_style_sub"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (id in com.sanobld.laststats.ui.navigation.NavStyle.all) {
                val on = id == value
                Column(
                    Modifier.width(96.dp).clip(RoundedCornerShape(18.dp)).m3Clickable(onClick = { onPick(id) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    com.sanobld.laststats.ui.navigation.NavStylePreview(id, on, Modifier.fillMaxWidth().height(112.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tx("ap_nav_style_$id"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        color = if (on) s.primary else s.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
