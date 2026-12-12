package com.sanobld.laststats.ui.screens.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BuildCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.ui.components.M3AppBar
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.MarkdownLite
import com.sanobld.laststats.ui.components.UpdateSheets

/** Icon and colour of a notification: colours of the theme, so they follow every colour style. */
private fun styleOf(type: String, newsType: String, s: androidx.compose.material3.ColorScheme): Pair<ImageVector, Color> {
    if (type == "news") {
        return when (newsType) {
            "feature" -> Icons.Rounded.AutoAwesome to s.primary
            "fix" -> Icons.Outlined.BuildCircle to s.tertiary
            "update" -> Icons.Rounded.SystemUpdate to s.secondary
            "alert" -> Icons.Rounded.Warning to s.error
            else -> Icons.Outlined.Info to s.primary
        }
    }
    return when (type) {
        "milestone" -> Icons.Rounded.Flag to s.primary
        "grand" -> Icons.Rounded.EmojiEvents to s.tertiary
        "daily" -> Icons.Rounded.Today to s.primary
        "weekly" -> Icons.Rounded.DateRange to s.primary
        "year" -> Icons.Rounded.Visibility to s.primary
        "update" -> Icons.Rounded.SystemUpdate to s.secondary
        else -> Icons.Rounded.Notifications to s.primary
    }
}

/**
 * One notification or news item. [data] keys: type, newsType, title, body, url, date, emoji.
 * [onOpenRecap] is given for daily and weekly recaps (0 = day, 1 = week).
 */
@Composable
fun NotificationDetailPage(
    data: Map<String, String>,
    onBack: () -> Unit,
    onOpenRecap: ((Int) -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val type = data["type"].orEmpty()
    val title = data["title"].orEmpty()
    val body = data["body"].orEmpty()
    val url = data["url"].orEmpty()
    val date = data["date"].orEmpty()
    val emoji = data["emoji"].orEmpty()
    val (icon, color) = styleOf(type, data["newsType"].orEmpty(), scheme)
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val fade by animateFloatAsState(if (shown) 1f else 0f, tween(300), label = "fade")
    val isRecap = type == "daily" || type == "weekly"

    Surface(Modifier.fillMaxSize(), color = scheme.surface) {
        Column(Modifier.fillMaxSize()) {
            M3AppBar(title = L.notifDetailTitle, onBack = onBack)
            Column(
                Modifier.fillMaxSize().alpha(fade).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(84.dp).clip(RoundedCornerShape(28.dp)).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    if (emoji.isNotEmpty()) Text(emoji, fontSize = 38.sp) else Icon(icon, null, tint = color, modifier = Modifier.size(38.dp))
                }
                Text(title, Modifier.padding(top = 24.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                if (date.isNotEmpty()) {
                    Text(date, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                if (body.isNotEmpty()) {
                    Box(
                        Modifier.padding(top = 20.dp).fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerHighest)
                            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(24.dp)).padding(18.dp),
                    ) {
                        MarkdownLite(text = body, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp), linkColor = scheme.primary)
                    }
                }
                if ((isRecap && onOpenRecap != null) || url.isNotEmpty()) {
                    Column(Modifier.padding(top = 24.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isRecap && onOpenRecap != null) {
                            M3LabelButton(label = L.recapSeeFull, onClick = { onOpenRecap(if (type == "daily") 0 else 1) }, icon = Icons.Rounded.EmojiEvents, expand = true)
                        }
                        if (url.isNotEmpty()) {
                            val isUpdate = type == "update"
                            M3LabelButton(
                                label = if (isUpdate) L.settingsDownload else L.notifDetailOpenLink,
                                onClick = { if (isUpdate) UpdateSheets.openUpdateUrl(url) else M3Overlay.openUrl(url) },
                                icon = if (isUpdate) Icons.Rounded.Download else Icons.Rounded.OpenInNew,
                                kind = if (isRecap) M3ButtonKind.Tonal else M3ButtonKind.Filled,
                                expand = true,
                            )
                        }
                    }
                }
                Box(Modifier.height(8.dp))
            }
        }
    }
}
