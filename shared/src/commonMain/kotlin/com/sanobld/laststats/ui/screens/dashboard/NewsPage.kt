package com.sanobld.laststats.ui.screens.dashboard

import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.NewsItem
import com.sanobld.laststats.data.model.UpdateInfo
import com.sanobld.laststats.data.remote.TranslationService
import com.sanobld.laststats.ui.components.M3AppBar
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3DateRangePickerDialog
import com.sanobld.laststats.ui.components.M3SearchField
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.MarkdownParser
import com.sanobld.laststats.ui.components.m3SegmentCorners
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.ui.theme.M3Reveal
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.core.rememberHaptics
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

/** Detail map for one news item, as the detail page reads it. */
fun NewsItem.toDetail(): Map<String, String> = mapOf(
    "type" to "news", "newsType" to type, "title" to title, "body" to body,
    "url" to url, "date" to date, "emoji" to emoji, "id" to id,
)

/** Detail map for the update found at start-up. */
fun UpdateInfo.toDetail(): Map<String, String> = mapOf(
    "type" to "update", "title" to L.dashUpdateTitle(version, isBeta), "body" to notes,
    "url" to (if (hasDownload) downloadUrl.orEmpty() else releaseUrl),
)

/** Translations already made, per language and item, so reopening the page is instant. */
private val translationCache = mutableMapOf<String, Pair<String, String>>()

/** Icon and colour of a news type, from the app accent (no fixed colours). */
@Composable
private fun typeStyle(type: String): Pair<ImageVector, Color> {
    val s = MaterialTheme.colorScheme
    return when (type) {
        "feature" -> Icons.Rounded.AutoAwesome to s.primary
        "fix" -> Icons.Rounded.Build to s.tertiary
        "update" -> Icons.Rounded.SystemUpdate to s.secondary
        "alert" -> Icons.Rounded.Warning to lerp(s.secondary, s.tertiary, 0.5f)
        else -> Icons.Rounded.Info to lerp(s.primary, s.tertiary, 0.5f)
    }
}

private fun typeLabel(t: String): String = when (t) {
    "feature" -> L.newsTypeFeatures
    "fix" -> L.newsTypeFixes
    "update" -> L.newsTypeUpdates
    "alert" -> L.newsTypeAlerts
    else -> L.newsTypeInfo
}

/** Items store dates as "D/M" or "D/M/YYYY"; the current year when it is missing. */
private fun parseNewsDate(raw: String): LocalDate? {
    val parts = raw.split('/')
    if (parts.size < 2) return null
    val d = parts[0].trim().toIntOrNull() ?: return null
    val m = parts[1].trim().toIntOrNull() ?: return null
    val y = parts.getOrNull(2)?.trim()?.toIntOrNull() ?: Clock.System.todayIn(TimeZone.currentSystemDefault()).year
    return runCatching { LocalDate(y, m, d) }.getOrNull()
}

/**
 * News list, as in the original app: count, search, type and date filters, auto translation
 * (long press on the button is not needed: it follows the app language), unread items framed.
 * [seen] is what is already read; [onSeen] saves newly read ids.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewsPage(
    items: List<NewsItem>,
    update: UpdateInfo?,
    seen: Set<String>,
    onBack: () -> Unit,
    onOpen: (Map<String, String>) -> Unit,
    onSeen: (List<String>) -> Unit = {},
) {
    // The list may arrive empty (offline start): the page then loads it itself and offers a retry.
    var loaded by remember { mutableStateOf(items) }
    var attempt by remember { mutableStateOf(0) }
    var loadFailed by remember { mutableStateOf(false) }
    var loadingNews by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        if (loaded.isNotEmpty()) return@LaunchedEffect
        loadingNews = true
        loadFailed = false
        val fresh = com.sanobld.laststats.data.remote.NewsService.fetchOrNull()
        if (fresh == null) loadFailed = true else loaded = fresh
        loadingNews = false
    }
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val lang = remember { AppContainer.instance.settings.get(Prefs.locale) }
    var read by remember { mutableStateOf(seen) }
    var type by remember { mutableStateOf<String?>(null) }
    var range by remember { mutableStateOf<Pair<LocalDate, LocalDate>?>(null) }
    var picking by remember { mutableStateOf(false) }
    var rawQuery by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var translate by remember { mutableStateOf(true) }
    var translating by remember { mutableStateOf(false) }
    val translated = remember { mutableStateMapOf<String, Pair<String, String>>() }

    // Debounced search, so the small spinner has something real to show for.
    LaunchedEffect(rawQuery) {
        searching = true
        delay(250)
        query = rawQuery.trim().lowercase()
        searching = false
    }

    LaunchedEffect(translate) {
        if (!translate) return@LaunchedEffect
        val pending = loaded.filter { "$lang|${it.id}" !in translationCache }
        if (pending.isNotEmpty()) {
            translating = true
            coroutineScope {
                pending.map { n ->
                    async {
                        val t = TranslationService.translate(n.title, lang)
                        val b = TranslationService.translate(n.body, lang)
                        translationCache["$lang|${n.id}"] = t.ifEmpty { n.title } to b.ifEmpty { n.body }
                    }
                }.awaitAll()
            }
            translating = false
        }
        for (n in loaded) translationCache["$lang|${n.id}"]?.let { translated[n.id] = it }
    }

    // Release notes of the update are in English: translated like the news
    var updateNotes by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(translate, update?.version, lang) {
        val u = update
        if (!translate || u == null || u.notes.isBlank()) { updateNotes = null; return@LaunchedEffect }
        val k = "$lang|update|${u.version}"
        updateNotes = translationCache[k]?.second ?: TranslationService.translate(u.notes, lang).ifEmpty { u.notes }
            .also { translationCache[k] = "" to it }
    }

    fun shown(n: NewsItem): NewsItem {
        if (!translate) return n
        val t = translated[n.id] ?: return n
        return n.copy(title = t.first, body = t.second)
    }

    val all = loaded.map { shown(it) }
    val types = remember(loaded) { loaded.map { it.type.ifEmpty { "info" } }.toSet().sorted() }
    val filtered = all.filter { n ->
        if (type != null && n.type.ifEmpty { "info" } != type) return@filter false
        val r = range
        if (r != null) {
            val d = parseNewsDate(n.date) ?: return@filter false
            if (d < r.first || d > r.second) return@filter false
        }
        if (query.isNotEmpty() && !n.title.lowercase().contains(query) && !n.body.lowercase().contains(query)) return@filter false
        true
    }
    val anyUnread = loaded.any { it.id !in read }

    fun markOne(id: String) {
        if (id.isEmpty() || id in read) return
        read = read + id
        onSeen(listOf(id))
    }

    Surface(Modifier.fillMaxSize(), color = scheme.surface) {
        Column(Modifier.fillMaxSize()) {
            M3AppBar(title = L.newsWhatsNew, onBack = onBack, actions = {
                // "Read all": a small labelled button, shown while something is unread
                androidx.compose.animation.AnimatedVisibility(anyUnread) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = {
                            haptic(M3Haptic.Light)
                            val ids = loaded.map { it.id }.filter { it.isNotEmpty() }
                            read = read + ids
                            onSeen(ids)
                            com.sanobld.laststats.system.NotificationCenter.markAllRead(ids)
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Icon(Icons.Rounded.DoneAll, null, Modifier.size(18.dp))
                        androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
                        Text(tx("news_read_all"), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
                    }
                }
                if (translating) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { M3Spinner(Modifier.size(24.dp)) }
                } else {
                    IconButton(
                        onClick = { translate = !translate },
                        colors = if (translate) {
                            IconButtonDefaults.iconButtonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary)
                        } else {
                            IconButtonDefaults.iconButtonColors()
                        },
                    ) { Icon(Icons.Rounded.Translate, if (translate) L.detailShowOriginal else L.detailTranslate) }
                }
                if (type != null || range != null) {
                    FilledTonalIconButton(onClick = { type = null; range = null }) {
                        Icon(Icons.Rounded.FilterAltOff, L.newsAll)
                    }
                }
            })
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) {
                Text(L.newsItemsCount(filtered.size), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Box(contentAlignment = Alignment.CenterEnd) {
                    M3SearchField(hint = L.newsSearchHint, onChanged = { rawQuery = it }, padding = PaddingValues(0.dp))
                    if (searching && rawQuery.isNotEmpty()) {
                        Box(Modifier.padding(end = 52.dp)) { M3Spinner(Modifier.size(18.dp)) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    M3Chip(L.newsAll, selected = type == null, onSelected = { type = null })
                    for (t in types) {
                        M3Chip(typeLabel(t), selected = type == t, onSelected = { type = if (type == t) null else t })
                    }
                    val r = range
                    M3Chip(
                        if (r == null) L.newsCustomDate
                        else "${r.first.dayOfMonth}/${r.first.monthNumber} → ${r.second.dayOfMonth}/${r.second.monthNumber}",
                        selected = r != null,
                        onSelected = { picking = true },
                        icon = Icons.Rounded.DateRange,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty() && update == null) {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when {
                        loadingNews -> com.sanobld.laststats.ui.components.M3Loader()
                        loadFailed -> {
                            Icon(Icons.Rounded.CloudOff, null, Modifier.size(48.dp), tint = scheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                tx("news_load_failed"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp),
                            )
                            Spacer(Modifier.height(16.dp))
                            androidx.compose.material3.FilledTonalButton(onClick = { attempt++ }) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tx("news_retry"))
                            }
                            Spacer(Modifier.height(28.dp))
                            com.sanobld.laststats.ui.components.ErrorMiniGame(Modifier.padding(horizontal = 20.dp))
                        }
                        else -> {
                            Icon(Icons.Rounded.NotificationsOff, null, Modifier.size(40.dp), tint = scheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Text(L.newsNoNewsYet, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                val rows = buildList {
                    if (update != null && type == null && range == null && query.isEmpty()) {
                        add(Triple("update", update.toDetail().let { d -> updateNotes?.let { d + ("body" to it) } ?: d }, true))
                    }
                    for (n in filtered) add(Triple(n.id, n.toDetail(), n.id !in read))
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(rows, key = { i, r -> "${r.first}#$i" }) { i, (id, detail, unread) ->
                        M3Reveal(delayMs = (i * 25).coerceAtMost(250)) {
                            NewsTile(i, rows.size, detail, unread) {
                                markOne(id.takeIf { it != "update" }.orEmpty())
                                onOpen(detail)
                            }
                        }
                    }
                }
            }
        }
    }

    if (picking) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        M3DateRangePickerDialog(
            first = today.minus(3, DateTimeUnit.YEAR),
            last = today,
            initial = range,
            onDismiss = { picking = false },
            onPick = { a, b ->
                range = if (a <= b) a to b else b to a
                picking = false
            },
        )
    }
}

/** One news row: grouped tile, cookie badge, title and date, two lines of text, type pill, chevron. */
@Composable
private fun NewsTile(index: Int, count: Int, detail: Map<String, String>, unread: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptic = rememberHaptics()
    val type = (detail["newsType"] ?: detail["type"]).orEmpty().ifEmpty { "info" }
    val (icon, color) = typeStyle(type)
    val c = m3SegmentCorners(index, count)
    val shape = RoundedCornerShape(c.topStart, c.topEnd, c.bottomEnd, c.bottomStart)
    val emoji = detail["emoji"].orEmpty()
    val body = detail["body"].orEmpty()
    val date = detail["date"].orEmpty()
    Row(
        Modifier.fillMaxWidth()
            .m3Clickable({ haptic(M3Haptic.Light); onClick() }, shape = shape, bounceScale = 0.98f)
            .background(scheme.secondaryContainer.copy(alpha = 0.45f), shape)
            .then(if (unread) Modifier.border(2.dp, scheme.primary, shape) else Modifier)
            .padding(16.dp),
    ) {
        M3CookieBadge(color = color.copy(alpha = 0.16f), size = 44.dp) {
            if (emoji.isNotEmpty()) Text(emoji, fontSize = 20.sp)
            else Icon(icon, null, Modifier.size(22.dp), tint = color)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(
                    detail["title"].orEmpty(), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                )
                if (date.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(date, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
            }
            if (body.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    remember(body) { MarkdownParser.plain(body) }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.background(color.copy(alpha = 0.16f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        typeLabel(type).uppercase(), color = color, style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
                    )
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
            }
        }
    }
}
