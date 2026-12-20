package com.sanobld.laststats.ui.screens.settings

// settings-search: connections (reached from that page: its texts are found by the settings search)

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.data.repository.SpotifyImport
import com.sanobld.laststats.domain.PrefetchService
import com.sanobld.laststats.domain.ServiceOrder
import com.sanobld.laststats.system.NotificationCenter
import com.sanobld.laststats.ui.components.BrandIcon
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Display name of a source of [ServiceOrder]. */
internal fun sourceName(id: String): String = when (id) {
    ServiceOrder.LFM -> "Last.fm"
    ServiceOrder.LB -> "ListenBrainz"
    else -> "Spotify"
}

/**
 * Joins the saved history again in the new order. Runs in the app, not in the page: the page can be left,
 * a notification shows the progress and says when it is done.
 */
internal object OrderJob {
    var running by mutableStateOf(false)
    var step by mutableStateOf(0f)
    var error by mutableStateOf("")
    /** Years changed by the last run (null: none finished). */
    var changed by mutableStateOf<Int?>(null)

    fun start(previous: List<String>) {
        if (running) return
        val container = AppContainer.instance
        running = true
        error = ""
        changed = null
        step = 0f
        container.appScope.launch {
            try {
                val s = container.settings
                val user = s.get(com.sanobld.laststats.data.local.Prefs.username)
                val key = s.get(com.sanobld.laststats.data.local.Prefs.apiKey)
                val service = if (user.isNotEmpty() && key.isNotEmpty()) com.sanobld.laststats.data.remote.LastFmService(apiKey = key, username = user) else null
                val n = ScrobblesRepository.applyOrder(previous, service) { done, total ->
                    step = if (total > 0) done.toFloat() / total else 1f
                    NotificationCenter.showOrderProgress(done, total)
                }
                // Saved top lists were counted with the old order
                PrefetchService.clearTopLists()
                changed = n
                NotificationCenter.showOrderDone(ok = true)
            } catch (e: CancellationException) {
                NotificationCenter.cancelOrder()
                throw e
            } catch (_: Exception) {
                error = tx("prio_error")
                NotificationCenter.showOrderDone(ok = false)
            } finally {
                running = false
            }
        }
    }
}

/**
 * Which source wins when Last.fm, ListenBrainz and a Spotify export hold the same play. Only the sources in use
 * are listed. Changing the order joins the saved history again: the main service is already on the device and
 * the Spotify plays are kept apart, so only the other service is downloaded again, in the background.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PriorityPage(nav: NavController) {
    val settings = AppContainer.instance.settings
    val scheme = MaterialTheme.colorScheme
    val merged = DataSource.mergeActive(settings)
    var hasSpotify by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { hasSpotify = SpotifyImport.importedCount() > 0 }

    // The sources in use, in the saved order
    fun inUse(id: String) = id == ServiceOrder.mainId() || (id == ServiceOrder.otherId() && merged) || (id == ServiceOrder.SP && hasSpotify)
    var saved by remember { mutableStateOf(ServiceOrder.order(settings)) }
    val order = remember { mutableStateListOf<String>() }
    LaunchedEffect(hasSpotify) {
        order.clear()
        order.addAll(saved.filter { inUse(it) })
    }
    var ask by remember { mutableStateOf(false) }
    val savedInUse = saved.filter { inUse(it) }
    val dirty = order.isNotEmpty() && order.toList() != savedInUse

    SettingsPageFrame(nav, tx("prio_title")) {
        Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tx("prio_intro"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            if (order.size < 2) {
                Text(tx("prio_single"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            SettingsSection(tx("prio_list")) {
                for ((i, id) in order.withIndex()) {
                    row {
                        SettingTile(
                            title = sourceName(id),
                            subtitle = if (i == 0) tx("prio_first") else tx("prio_fills"),
                            leading = {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(if (i == 0) scheme.primaryContainer else scheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    when (id) {
                                        ServiceOrder.LFM -> BrandIcon("assets/icons/lastfm.svg", Icons.Rounded.BarChart, size = 22.dp, color = scheme.onPrimaryContainer)
                                        ServiceOrder.LB -> BrandIcon("assets/icons/listenbrainz.svg", Icons.Rounded.Favorite, size = 22.dp, color = scheme.onPrimaryContainer)
                                        else -> BrandIcon("spotify", Icons.Rounded.GraphicEq, size = 22.dp, color = scheme.onPrimaryContainer)
                                    }
                                }
                            },
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${i + 1}", fontWeight = FontWeight.Black, color = scheme.onPrimaryContainer,
                                        modifier = Modifier.clip(RoundedCornerShape(50)).background(scheme.primaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                    com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 0.dp) {
                                    IconButton(onClick = { order.add(i - 1, order.removeAt(i)) }, enabled = i > 0 && !OrderJob.running, modifier = Modifier.ownWidth()) {
                                        Icon(Icons.Rounded.ArrowUpward, tx("prio_up"))
                                    }
                                    IconButton(onClick = { order.add(i + 1, order.removeAt(i)) }, enabled = i < order.lastIndex && !OrderJob.running, modifier = Modifier.ownWidth()) {
                                        Icon(Icons.Rounded.ArrowDownward, tx("prio_down"))
                                    }
                                    }
                                }
                            },
                        )
                    }
                }
            }
            if (OrderJob.running) {
                Text(tx("prio_running"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                LinearWavyProgressIndicator(progress = { OrderJob.step }, modifier = Modifier.fillMaxWidth())
                androidx.compose.material3.OutlinedButton(onClick = { nav.pop() }, modifier = Modifier.fillMaxWidth()) {
                    Text(tx("merge_background"))
                }
            } else {
                if (OrderJob.error.isNotEmpty()) Text(OrderJob.error, color = scheme.error)
                OrderJob.changed?.let { Text(tx("prio_done"), color = scheme.primary, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { ask = true },
                    enabled = dirty,
                    modifier = Modifier.fillMaxWidth().height(52.dp).navigationBarsPadding(),
                ) {
                    Icon(Icons.Rounded.SwapVert, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tx("prio_apply"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (ask) {
        // What will happen, before anything changes: the reload is partial but can take a while
        val other = sourceName(ServiceOrder.otherId())
        val main = sourceName(ServiceOrder.mainId())
        AlertDialog(
            onDismissRequest = { ask = false },
            icon = { Icon(Icons.Rounded.SwapVert, null) },
            title = { Text(tx("prio_warn_t")) },
            text = {
                val next = order.toList() + saved.filter { it !in order }
                Text(
                    when {
                        // The main service goes back before a source that beat it: its plays come down again
                        ServiceOrder.needsMainAgain(saved, next) -> tx("prio_warn_full", mapOf("main" to main))
                        merged -> tx("prio_warn_merge", mapOf("main" to main, "other" to other))
                        else -> tx("prio_warn_local", mapOf("main" to main))
                    },
                )
            },
            confirmButton = {
                TextButton({
                    ask = false
                    // Sources not in use keep their place after the ones in use
                    val full = order.toList() + saved.filter { it !in order }
                    val previous = saved
                    ServiceOrder.save(settings, full)
                    saved = ServiceOrder.order(settings)
                    OrderJob.start(previous)
                }) { Text(tx("prio_apply")) }
            },
            dismissButton = { TextButton({ ask = false }) { Text(com.sanobld.laststats.core.L.commonCancel) } },
        )
    }
}
