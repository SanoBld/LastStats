package com.sanobld.laststats.ui.screens.settings

// settings-search: appearance (reached from that page: its texts are found by the settings search)

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import com.sanobld.laststats.data.local.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.decodeImageBitmap
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.system.SystemHost
import com.sanobld.laststats.system.WidgetInfo
import com.sanobld.laststats.system.WidgetService
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.SkeletonBlock
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Every home screen widget of the app, each drawn as it looks right now (your numbers and colours),
 * with a button that asks the launcher to add it. Widgets already on the home screen say so.
 */
@Composable
fun WidgetGalleryPage(nav: NavController) {
    val host = SystemHost.widgets
    val scope = rememberCoroutineScope()
    var round by remember { mutableIntStateOf(0) }
    val items by produceState(emptyList<WidgetInfo>(), round) { value = withContext(IoDispatcher) { host.gallery() } }
    var refreshing by remember { mutableStateOf(false) }

    // Fresh numbers first, so the previews are real
    LaunchedEffect(Unit) {
        refreshing = true
        try {
            WidgetService.updateAll(force = false)
        } finally {
            refreshing = false
            round++
        }
    }

    SettingsPageFrame(
        nav, tx("wg_title"),
        actionCount = 1,
        actions = {
            com.sanobld.laststats.ui.components.M3BarAction(
                Icons.Rounded.Refresh, tx("wg_refresh"), busy = refreshing,
                onClick = {
                    if (!refreshing) {
                        scope.launch {
                            refreshing = true
                            try {
                                WidgetService.updateAll(force = true)
                            } finally {
                                refreshing = false
                                round++
                            }
                        }
                    }
                },
            )
        },
    ) {
        SettingsNote(Icons.Rounded.Info, if (host.canPin) tx("wg_note") else tx("wg_note_manual"))
        // The look of the widgets, right here: every preview below is redrawn at once
        val settings = com.sanobld.laststats.AppContainer.instance.settings
        val widgetBg by settings.collectAsState(com.sanobld.laststats.data.local.Prefs.widgetBg)
        val widgetTint by settings.collectAsState(com.sanobld.laststats.data.local.Prefs.widgetTint)
        val restyle: () -> Unit = {
            scope.launch {
                WidgetService.updateAll(themeOnly = true)
                round++
            }
        }
        SettingChoiceRow(
            icon = Icons.Rounded.Wallpaper,
            title = tx("ui_widget_bg"),
            description = tx("ui_widget_bg_d"),
            options = listOf(
                ChoiceOption("poster", tx("ui_widget_bg_poster")),
                ChoiceOption("plain", tx("ui_widget_bg_plain")),
                ChoiceOption("none", tx("ui_widget_bg_none")),
            ),
            value = widgetBg,
            onChanged = { v ->
                settings.put(com.sanobld.laststats.data.local.Prefs.widgetBg, v)
                restyle()
            },
        )
        SettingSwitchRow(
            Icons.Rounded.Palette, tx("ui_colored_widgets"), widgetTint,
            { v ->
                settings.put(com.sanobld.laststats.data.local.Prefs.widgetTint, v)
                restyle()
            },
            subtitle = tx("ui_applies_the_accent_col"),
        )
        if (items.isEmpty()) {
            repeat(3) { SkeletonBlock(Modifier.fillMaxWidth(), height = 180.dp) }
        }
        for (w in items) {
            WidgetCard(w, round, canPin = host.canPin) {
                if (!host.pin(w.name)) {
                    com.sanobld.laststats.ui.components.M3Overlay.toast(tx("wg_pin_fail"))
                }
            }
        }
    }
}

@Composable
private fun WidgetCard(w: WidgetInfo, round: Int, canPin: Boolean, onAdd: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val img by produceState<ImageBitmap?>(null, w.name, round) {
        value = withContext(IoDispatcher) {
            SystemHost.widgets.preview(w.name, w.wDp, w.hDp)?.let { decodeImageBitmap(it) }
        } ?: value
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(s.surfaceContainer).padding(16.dp),
    ) {
        // The widget on a little "home screen" backdrop
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(s.surfaceContainerHighest, s.secondaryContainer.copy(alpha = 0.6f))))
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = img
            val ratio = w.wDp.toFloat() / w.hDp.toFloat()
            if (bmp != null) {
                Image(
                    bmp, contentDescription = w.title,
                    modifier = Modifier.widthIn(max = (w.wDp * 1.15f).dp).fillMaxWidth().aspectRatio(ratio),
                    contentScale = ContentScale.Fit,
                )
            } else {
                SkeletonBlock(Modifier.widthIn(max = (w.wDp * 1.15f).dp).fillMaxWidth(), height = (140f / ratio.coerceAtLeast(0.6f)).coerceIn(80f, 200f).dp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(2.dp))
                Text(w.description, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                if (w.installed > 0) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.clip(CircleShape).background(s.primaryContainer).padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(14.dp), tint = s.onPrimaryContainer)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            tx("wg_on_home", mapOf("n" to "${w.installed}")),
                            style = MaterialTheme.typography.labelMedium, color = s.onPrimaryContainer, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (canPin) {
                Spacer(Modifier.width(12.dp))
                M3LabelButton(
                    label = tx("wg_add"), onClick = onAdd, icon = Icons.Rounded.Add,
                    kind = if (w.installed > 0) M3ButtonKind.Tonal else M3ButtonKind.Filled, height = 44.dp,
                )
            }
        }
    }
}
