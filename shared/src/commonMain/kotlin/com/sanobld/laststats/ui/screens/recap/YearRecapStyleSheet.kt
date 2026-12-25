package com.sanobld.laststats.ui.screens.recap

import com.sanobld.laststats.ui.components.SegmentedToggle
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.data.local.CustomFontStore
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.theme.FontCatalog
import com.sanobld.laststats.ui.theme.ImageShapeCount
import com.sanobld.laststats.ui.theme.resolveImageShape

/**
 * Remembers the look of the app before the person changes it for the share image,
 * so [restore] can put it back when the recap is closed.
 */
internal class YrStyleBackup {
    private var saved = false

    /** True while the look differs from the saved one, so the sheet can offer "Reset". */
    var dirty by androidx.compose.runtime.mutableStateOf(false)
        private set
    private var accent = ""
    private var dynamic = false
    private var nowPlaying = false
    private var artwork = false
    private var dayNight = false
    private var theme = ""
    private var font = ""
    private var harmony = ""
    private var shape = ""
    private var coverColours = false
    private var ownColour = false

    /** Saves the current look the first time it is called. */
    fun save() {
        if (saved) return
        val s = AppContainer.instance.settings
        accent = s.get(Prefs.accent)
        dynamic = s.get(Prefs.useDynamicColor)
        nowPlaying = s.get(Prefs.useNowPlayingColor)
        artwork = s.get(Prefs.artworkColorTheme)
        dayNight = s.get(Prefs.useDayNightAccent)
        theme = s.get(Prefs.theme)
        font = s.get(Prefs.appFont)
        harmony = s.get(Prefs.colorHarmony)
        shape = s.get(Prefs.imageShape)
        coverColours = s.get(Prefs.yearCoverColours)
        ownColour = s.get(Prefs.yearOwnColour)
        saved = true
        dirty = true
        // Kept on disk: if the app is closed before [restore], the next recap puts the look back
        s.put(
            Prefs.yearStyleBackup,
            listOf(
                accent, flag(dynamic), flag(nowPlaying), flag(artwork), flag(dayNight),
                theme, font, harmony, shape, flag(coverColours), flag(ownColour),
            ).joinToString(SEP),
        )
    }

    /** Puts back a look left behind by a recap that was closed without [restore] (the app was killed). */
    fun recoverLeftover() {
        val s = AppContainer.instance.settings
        val raw = s.get(Prefs.yearStyleBackup)
        if (raw.isEmpty()) return
        val p = raw.split(SEP)
        if (p.size == 11) {
            accent = p[0]; dynamic = p[1] == "1"; nowPlaying = p[2] == "1"; artwork = p[3] == "1"
            dayNight = p[4] == "1"; theme = p[5]; font = p[6]; harmony = p[7]; shape = p[8]
            coverColours = p[9] == "1"; ownColour = p[10] == "1"
            saved = true
            restore()
        } else {
            s.put(Prefs.yearStyleBackup, "")
        }
    }

    private fun flag(b: Boolean) = if (b) "1" else "0"

    fun restore() {
        if (!saved) return
        saved = false
        dirty = false
        val s = AppContainer.instance.settings
        s.put(Prefs.yearStyleBackup, "")
        s.put(Prefs.accent, accent)
        s.put(Prefs.useDynamicColor, dynamic)
        s.put(Prefs.useNowPlayingColor, nowPlaying)
        s.put(Prefs.artworkColorTheme, artwork)
        s.put(Prefs.useDayNightAccent, dayNight)
        s.put(Prefs.theme, theme)
        s.put(Prefs.appFont, font)
        s.put(Prefs.colorHarmony, harmony)
        s.put(Prefs.imageShape, shape)
        s.put(Prefs.yearCoverColours, coverColours)
        s.put(Prefs.yearOwnColour, ownColour)
    }
}

private const val SEP = "\u001F"

private val Swatches = listOf(
    "#7C3AED", "#6366F1", "#1D4ED8", "#0EA5E9", "#14B8A6", "#16A34A", "#EAB308", "#F97316", "#E11D48", "#EC4899",
)
private val Harmonies = listOf("mono", "tinted", "vivid", "soft", "classic", "expressive", "content")
private val ThemeModes = listOf("system", "light", "dark")

/** Look of the share image: a live preview, then colour, style, theme, shape and font. Changes are undone when the recap closes. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun YearRecapStyleSheet(backup: YrStyleBackup, onDismiss: () -> Unit) {
    val sc = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val accent by settings.collectAsState(Prefs.accent)
    val harmony by settings.collectAsState(Prefs.colorHarmony)
    val theme by settings.collectAsState(Prefs.theme)
    val shape by settings.collectAsState(Prefs.imageShape)
    val font by settings.collectAsState(Prefs.appFont)
    val coverColours by settings.collectAsState(Prefs.yearCoverColours)
    val ownColour by settings.collectAsState(Prefs.yearOwnColour)
    val customFamily by CustomFontStore.family.collectFlowAsState()

    // Half open and without a dark veil: the card stays visible above the sheet
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        scrimColor = Color.Transparent,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tx("yr_style"), Modifier.weight(1f), color = sc.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Black)
                if (backup.dirty) {
                    M3Chip(tx("yr_style_reset"), false, { backup.restore() }, icon = Icons.Rounded.Restore, compact = true)
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(onClick = onDismiss) { Text(tx("yr_style_done"), fontWeight = FontWeight.Bold) }
            }

            // Live preview: follows the colour, shape, theme and font chosen below
            Row(
                Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(sc.surfaceContainerHigh).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(60.dp).clip(resolveImageShape(shape, 0)).background(sc.primary),
                    contentAlignment = Alignment.Center,
                ) { Text("Aa", color = sc.onPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Aa Bb Cc 123", color = sc.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth(0.7f).height(8.dp).clip(CircleShape).background(sc.primary))
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth(0.45f).height(8.dp).clip(CircleShape).background(sc.primary.copy(alpha = 0.35f)))
                }
            }

            StyleTitle(tx("yr_accent_t"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                // Each year has its own colour by default; the covers or a picked colour can replace it
                M3Chip(
                    tx("yr_year_colour"), !coverColours && !ownColour,
                    {
                        backup.save()
                        settings.put(Prefs.yearCoverColours, false)
                        settings.put(Prefs.yearOwnColour, false)
                    },
                    icon = Icons.Rounded.CalendarMonth,
                )
                M3Chip(
                    tx("yr_cover_colours"), coverColours,
                    {
                        backup.save()
                        settings.put(Prefs.yearCoverColours, true)
                        settings.put(Prefs.yearOwnColour, false)
                    },
                    icon = Icons.Rounded.AutoAwesome,
                )
                for (hex in Swatches) {
                    val c = Color(0xFF000000L.toInt() or hex.substring(1).toLong(16).toInt())
                    val on = !coverColours && ownColour && accent.equals(hex, true)
                    Box(
                        Modifier.size(40.dp).m3Clickable(onClick = {
                                backup.save()
                                settings.put(Prefs.useDynamicColor, false)
                                settings.put(Prefs.useNowPlayingColor, false)
                                settings.put(Prefs.artworkColorTheme, false)
                                settings.put(Prefs.useDayNightAccent, false)
                                settings.put(Prefs.yearCoverColours, false)
                                settings.put(Prefs.yearOwnColour, true)
                                settings.put(Prefs.accent, hex)
                            }).clip(CircleShape).background(c)
                            .border(BorderStroke(3.dp, if (on) sc.onSurface else Color.Transparent), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = Color.White) }
                }
            }

            StyleTitle(tx("ap_harmony_title"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in Harmonies) {
                    M3Chip(tx("ap_harmony_$k"), harmony == k, { backup.save(); settings.put(Prefs.colorHarmony, k) })
                }
            }

            StyleTitle(L.settingsTheme)
            SegmentedToggle(
                selectedIndex = ThemeModes.indexOf(theme).coerceAtLeast(0),
                labels = listOf(L.settingsThemeAuto, L.settingsThemeLight, L.settingsThemeDark),
                modifier = Modifier.fillMaxWidth(),
                icons = listOf(Icons.Rounded.BrightnessAuto, Icons.Rounded.LightMode, Icons.Rounded.DarkMode),
                onSelected = { i -> backup.save(); settings.put(Prefs.theme, ThemeModes[i]) },
            )

            StyleTitle(tx("shape_title"))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val modes = listOf("mix") + (0 until ImageShapeCount).map { "shape:$it" }
                for ((n, m) in modes.withIndex()) {
                    val on = shape == m
                    Box(
                        Modifier.size(48.dp).m3Clickable(onClick = { backup.save(); settings.put(Prefs.imageShape, m) }).clip(if (m == "mix") CircleShape else resolveImageShape(m, 0))
                            .background(if (on) sc.primary else sc.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (m == "mix") Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(22.dp), tint = if (on) sc.onPrimary else sc.onSecondaryContainer)
                        else if (on) Icon(Icons.Rounded.Check, null, Modifier.size(22.dp), tint = sc.onPrimary)
                    }
                }
            }

            StyleTitle(tx("txt_font"))
            // Each font is shown in its own letters
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (o in FontCatalog.options) {
                    val on = font == o.key
                    Box(
                        Modifier.m3Clickable(onClick = { backup.save(); settings.put(Prefs.appFont, o.key) }).clip(RoundedCornerShape(16.dp))
                            .background(if (on) sc.primaryContainer else sc.surfaceContainerHighest)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            if (o.key.isEmpty()) tx("txt_font_def") else o.label,
                            fontFamily = FontCatalog.familyFor(o.key, customFamily),
                            color = if (on) sc.onPrimaryContainer else sc.onSurface,
                            fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleTitle(t: String) {
    Text(
        t, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp),
    )
}
