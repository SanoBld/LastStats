package com.sanobld.laststats.ui.screens.settings

// settings-search: updates (reached from that page: its texts are found by the settings search)

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.UpdateChannel
import com.sanobld.laststats.data.model.UpdateInfo
import com.sanobld.laststats.data.remote.UpdateService
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3SearchField
import com.sanobld.laststats.ui.components.MarkdownLite
import com.sanobld.laststats.ui.components.PageScaffold
import com.sanobld.laststats.ui.components.SkeletonList
import com.sanobld.laststats.ui.components.UpdateSheets
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException

/** Every release of the project, with search, filters and a download button. */
@Composable
fun UpdateHistoryPage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    var releases by remember { mutableStateOf<List<UpdateInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    val expanded = remember { mutableStateListOf<String>() }

    LaunchedEffect(Unit) {
        val beta = AppContainer.instance.settings.get(Prefs.betaChannel)
        val list = try {
            UpdateService.fetchReleaseHistory(if (beta) UpdateChannel.Beta else UpdateChannel.Stable)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            emptyList()
        }
        releases = list
        loading = false
        if (list.isNotEmpty()) expanded.add(list.first().version)
    }

    val shown = releases.filter { SettingsLogic.releaseVisible(filter, it.isBeta, it.version, it.notes, query) }

    PageScaffold(title = tx("ui_version_history"), onBack = { nav.pop() }) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when {
                loading -> SkeletonList()
                releases.isEmpty() -> Text(
                    tx("ui_could_not_load_release"),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                else -> Column(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Smartphone, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            val v = UpdateService.displayVersion
                            Text(
                                if (v == null) tx("ui_installed_dev_build_un") else tx("ui_installed", mapOf("displayVer" to v)),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        M3SearchField(
                            hint = tx("ui_search_a_version_or_ch"),
                            onChanged = { query = it },
                            padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            M3Chip(tx("ui_all"), filter == "all", { filter = "all" })
                            M3Chip(tx("ui_official"), filter == "official", { filter = "official" })
                            M3Chip("Beta", filter == "beta", { filter = "beta" })
                        }
                    }
                    if (shown.isEmpty()) {
                        Box(Modifier.fillMaxSize()) {
                            Text(
                                tx("ui_no_release_matches_you"),
                                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(shown.distinctBy { it.version }, key = { it.version }) { r ->
                                val isLatest = shown.firstOrNull() === r && query.isEmpty() && filter == "all"
                                ReleaseCard(
                                    r = r,
                                    isLatest = isLatest,
                                    isCurrent = UpdateService.isInstalledRelease(r.version),
                                    open = r.version in expanded,
                                    onToggle = { if (r.version in expanded) expanded.remove(r.version) else expanded.add(r.version) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCard(r: UpdateInfo, isLatest: Boolean, isCurrent: Boolean, open: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "turn")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isLatest) scheme.tertiaryContainer.copy(alpha = 0.5f) else scheme.surface)
            .border(
                if (isLatest) 1.5.dp else 1.dp,
                if (isLatest) scheme.tertiary.copy(alpha = 0.5f) else scheme.outlineVariant.copy(alpha = 0.4f),
                shape,
            )
            .animateContentSize(),
    ) {
        Row(
            Modifier.fillMaxWidth().m3Clickable(onClick = onToggle, shape = shape).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("v${r.version}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    if (isLatest) Tag(tx("ui_latest"), scheme.tertiary)
                    if (r.isBeta) Tag("BETA", scheme.secondary)
                    if (isCurrent) Tag(tx("ui_installed_2"), scheme.primary)
                }
                val at = r.publishedAt
                if (at != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(fmtReleaseDate(at), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            Icon(Icons.Rounded.ExpandMore, null, tint = scheme.onSurfaceVariant, modifier = Modifier.rotate(turn))
        }
        if (open) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                if (r.notes.isNotEmpty()) {
                    MarkdownLite(
                        text = r.notes,
                        style = MaterialTheme.typography.bodySmall.copy(color = scheme.onSurface.copy(alpha = 0.85f)),
                        linkColor = scheme.primary,
                    )
                } else {
                    Text(tx("ui_no_description"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
                SettingActionGroup(
                    buildList {
                        add(
                            ActionGroupItem(
                                label = if (r.hasDownload) tx("ui_download") else tx("ui_view_release"),
                                icon = downloadIcon(r.downloadKind),
                                primary = true,
                                onClick = { UpdateSheets.downloadToFolder(r) },
                            ),
                        )
                        if (r.hasDownload) {
                            add(ActionGroupItem(label = tx("ui_details"), onClick = { M3Overlay.openUrl(r.releaseUrl) }))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun Tag(label: String, color: Color) {
    Text(
        label,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = color,
        modifier = Modifier
            .padding(end = 6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}
