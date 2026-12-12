package com.sanobld.laststats.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Commit
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.int
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.ApiHttp
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3Refresh
import com.sanobld.laststats.ui.components.M3SegmentTile
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.MarkdownLite
import com.sanobld.laststats.ui.components.PageScaffold
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

private const val OWNER = "SanoBld"
private const val REPO = "LastStats"
private const val API = "https://api.github.com/repos/$OWNER/$REPO"

/** State of one remote block. */
private sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data object Failed : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
}

private class RepoStats(val version: String, val downloads: Long, val stars: String, val license: String)

private class FeedRow(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val url: String,
    val good: Boolean = false,
    val bad: Boolean = false,
)

private suspend fun getJson(url: String): JsonElement {
    val res = ApiHttp.get(
        url,
        headers = mapOf("Accept" to "application/vnd.github+json", "User-Agent" to "LastStats-App"),
        timeoutMs = 12_000,
    )
    if (res.status != 200) error("HTTP ${res.status}")
    return parseJson(res.text) ?: error("Bad JSON")
}

/** "5", "3", "2" with a unit text, or a date after a month. Empty when the date is unknown. */
internal fun agoText(iso: String, nowMs: Long = nowMillis()): String {
    val t = try {
        Instant.parse(iso)
    } catch (_: Throwable) {
        return ""
    }
    val diffMin = ((nowMs - t.toEpochMilliseconds()) / 60_000).coerceAtLeast(0)
    val diffHours = diffMin / 60
    val diffDays = diffHours / 24
    return when {
        diffMin < 60 -> tx("ago_min", mapOf("n" to diffMin.coerceIn(1, 59).toString()))
        diffHours < 24 -> tx("ago_h", mapOf("n" to diffHours.toString()))
        diffDays < 30 -> tx("ago_d", mapOf("n" to diffDays.toString()))
        else -> {
            val d = t.toLocalDateTime(TimeZone.currentSystemDefault()).date
            "${d.year}-${d.monthNumber.toString().padStart(2, '0')}-${d.dayOfMonth.toString().padStart(2, '0')}"
        }
    }
}

/** Removes HTML tags and images, which the small markdown view cannot draw. */
internal fun cleanReadme(raw: String): String =
    raw.replace(Regex("<[^>]*>"), "").replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")

/** README of the project, release numbers, last commits and last CI runs. Pulls from GitHub. */
@Composable
fun ReadmePage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    var reload by remember { mutableStateOf(0) }
    var readme by remember { mutableStateOf<Load<String>>(Load.Loading) }
    var stats by remember { mutableStateOf<Load<RepoStats>>(Load.Loading) }
    var commits by remember { mutableStateOf<Load<List<FeedRow>>>(Load.Loading) }
    var runs by remember { mutableStateOf<Load<List<FeedRow>>>(Load.Loading) }

    LaunchedEffect(reload) {
        readme = Load.Loading
        stats = Load.Loading
        commits = Load.Loading
        runs = Load.Loading
        coroutineScope {
            val jobs = listOf(
                async {
                    readme = try {
                        val res = ApiHttp.get("https://raw.githubusercontent.com/$OWNER/$REPO/main/README.md", timeoutMs = 12_000)
                        if (res.status == 200 && res.text.isNotBlank()) Load.Ready(cleanReadme(res.text)) else Load.Failed
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        Load.Failed
                    }
                },
                async {
                    stats = try {
                        val info = try { getJson(API).asObject() } catch (e: CancellationException) { throw e } catch (_: Throwable) { null }
                        val rel = try { getJson("$API/releases?per_page=100").asArray() } catch (e: CancellationException) { throw e } catch (_: Throwable) { null }
                        val releases = rel?.mapNotNull { it.asObject() } ?: emptyList()
                        val latest = releases.firstOrNull { !it["draft"].bool() }
                        if (info == null && latest == null) {
                            Load.Failed
                        } else {
                            var downloads = 0L
                            for (r in releases) for (a in r["assets"].asArray()?.mapNotNull { it.asObject() } ?: emptyList()) {
                                downloads += a["download_count"].int().toLong()
                            }
                            Load.Ready(
                                RepoStats(
                                    version = latest?.get("tag_name").text().ifEmpty { "—" },
                                    downloads = downloads,
                                    stars = info?.get("stargazers_count")?.text()?.ifEmpty { null } ?: "—",
                                    license = (info?.get("license") as? JsonObject)?.get("spdx_id").text().ifEmpty { "—" },
                                ),
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        Load.Failed
                    }
                },
                async {
                    commits = try {
                        val list = getJson("$API/commits?per_page=6").asArray()?.mapNotNull { it.asObject() } ?: emptyList()
                        val rows = list.map { c ->
                            val commit = c["commit"] as? JsonObject
                            val author = commit?.get("author") as? JsonObject
                            FeedRow(
                                icon = Icons.Rounded.Commit,
                                title = commit?.get("message").text().substringBefore('\n'),
                                subtitle = author?.get("name").text() + " · " + agoText(author?.get("date").text()),
                                url = c["html_url"].text(),
                            )
                        }
                        if (rows.isEmpty()) Load.Failed else Load.Ready(rows)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        Load.Failed
                    }
                },
                async {
                    runs = try {
                        val list = getJson("$API/actions/runs?per_page=5").asObject()?.get("workflow_runs").asArray()
                            ?.mapNotNull { it.asObject() } ?: emptyList()
                        val rows = list.map { r ->
                            val ok = r["conclusion"].text()
                            val st = r["status"].text()
                            FeedRow(
                                icon = when {
                                    ok == "success" -> Icons.Rounded.CheckCircle
                                    ok == "failure" -> Icons.Rounded.Cancel
                                    st == "in_progress" || st == "queued" -> Icons.Rounded.HourglassTop
                                    else -> Icons.Rounded.RemoveCircleOutline
                                },
                                title = r["name"].text().ifEmpty { r["display_title"].text() },
                                subtitle = r["head_branch"].text() + " · " + agoText(r["updated_at"].text()),
                                url = r["html_url"].text(),
                                good = ok == "success",
                                bad = ok == "failure",
                            )
                        }
                        if (rows.isEmpty()) Load.Failed else Load.Ready(rows)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Throwable) {
                        Load.Failed
                    }
                },
            )
            jobs.forEach { it.await() }
        }
    }

    PageScaffold(title = "README", onBack = { nav.pop() }) { pad ->
        M3Refresh(onRefresh = { reload++ }, modifier = Modifier.padding(pad)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 32.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(tx("readme_sub"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                StatsCard(stats)
                Block("README") {
                    when (val r = readme) {
                        Load.Loading -> Loading()
                        Load.Failed -> Failed { reload++ }
                        is Load.Ready -> MarkdownLite(
                            text = r.value,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            linkColor = scheme.primary,
                        )
                    }
                }
                FeedBlock(tx("readme_commits"), commits) { reload++ }
                FeedBlock(tx("readme_workflows"), runs) { reload++ }
                M3LabelButton(
                    label = tx("readme_github"),
                    onClick = { M3Overlay.openUrl("https://github.com/$OWNER/$REPO") },
                    kind = M3ButtonKind.Tonal,
                    icon = Icons.Rounded.OpenInNew,
                    expand = true,
                )
            }
        }
    }
}

@Composable
private fun StatsCard(state: Load<RepoStats>) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.primaryContainer)
            .padding(20.dp),
    ) {
        when (state) {
            Load.Loading -> Box(Modifier.fillMaxWidth().height(72.dp)) { Loading() }
            Load.Failed -> Failed(null)
            is Load.Ready -> {
                val s = state.value
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Stat(Icons.Rounded.NewReleases, tx("readme_version"), s.version, Modifier.weight(1f))
                    Stat(Icons.Rounded.Download, tx("readme_downloads"), s.downloads.toString(), Modifier.weight(1f))
                    Stat(Icons.Rounded.Star, tx("readme_stars"), s.stars, Modifier.weight(1f))
                    Stat(Icons.Rounded.Balance, tx("readme_license"), s.license, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Stat(icon: ImageVector, label: String, value: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        M3CookieBadge(color = scheme.primary, size = 44.dp) {
            Icon(icon, null, tint = scheme.onPrimary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = scheme.onPrimaryContainer,
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onPrimaryContainer.copy(alpha = 0.75f))
    }
}

@Composable
private fun BlockTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.4.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun Block(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        BlockTitle(title)
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(18.dp),
        ) { content() }
    }
}

@Composable
private fun FeedBlock(title: String, state: Load<List<FeedRow>>, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        BlockTitle(title)
        when (state) {
            Load.Loading -> Box(
                Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(28.dp)).background(scheme.surfaceContainerLow),
            ) { Loading() }
            Load.Failed -> Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(scheme.surfaceContainerLow).padding(18.dp),
            ) { Failed(onRetry) }
            is Load.Ready -> state.value.forEachIndexed { i, row ->
                M3SegmentTile(index = i, count = state.value.size) { FeedLine(row) }
            }
        }
    }
}

@Composable
private fun FeedLine(row: FeedRow) {
    val scheme = MaterialTheme.colorScheme
    val color = if (row.bad) scheme.error else if (row.good) scheme.primary else scheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .m3Clickable(onClick = { if (row.url.isNotEmpty()) M3Overlay.openUrl(row.url) }, enabled = row.url.isNotEmpty(), shape = RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(row.icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(row.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(row.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.OpenInNew, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        M3Spinner(Modifier.size(32.dp))
    }
}

@Composable
private fun Failed(onRetry: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CloudOff, null, tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(tx("readme_failed"), color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (onRetry != null) TextButton(onClick = onRetry) { Text(tx("readme_retry")) }
    }
}
