package com.sanobld.laststats.ui.screens.settings

// settings-search: connections (reached from that page: its texts are found by the settings search)

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.domain.HistoryMerge
import com.sanobld.laststats.domain.PrefetchService
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** What the other service has that the main one is missing, for one year. */
internal class MergeYear(val year: Int, val mainCount: Int, val missing: List<Scrobble>) {
    var picked by mutableStateOf(missing.isNotEmpty())
}

/**
 * The merge analysis runs in the app (not in the page): the page can be left, a notification
 * shows the progress and says when it is done. Coming back to the page shows the result.
 */
internal object MergeJob {
    val years = mutableStateListOf<MergeYear>()
    var step by mutableStateOf(0f)
    var total by mutableStateOf(1)
    var loading by mutableStateOf(false)
    var done by mutableStateOf(false)
    var error by mutableStateOf("")
    private var job: kotlinx.coroutines.Job? = null

    /** Scrobbles added by the last automatic run (null: none ran). */
    var added by mutableStateOf<Int?>(null)

    /**
     * Compares both histories year by year. [autoAdd] adds every missing scrobble at once
     * (welcome tour: no list to pick from). [only] limits the run to these years.
     */
    fun start(autoAdd: Boolean = false, only: Set<Int>? = null) {
        if (loading) return
        val container = AppContainer.instance
        val settings = container.settings
        years.clear()
        step = 0f
        error = ""
        done = false
        added = null
        loading = true
        job = container.appScope.launch {
            val list = ScrobblesStore.getCachedYears().filter { only == null || it in only }
            total = list.size.coerceAtLeast(1)
            try {
                for ((i, y) in list.withIndex()) {
                    com.sanobld.laststats.system.NotificationCenter.showMergeProgress(i, total)
                    val base = ScrobblesStore.getRecords(y).orEmpty()
                    val (from, to) = com.sanobld.laststats.data.repository.ScrobblesRepository.yearRange(y)
                    // The services one after the other, in the chosen order, so a play two of them have counts once
                    val fetched = com.sanobld.laststats.domain.ServiceOrder.combine(
                        HistoryMerge.fetchOthers(settings, from, to), com.sanobld.laststats.domain.ServiceOrder.order(settings),
                    )
                    years.add(MergeYear(y, base.size, HistoryMerge.fill(base, fetched)))
                    step = (i + 1f) / total
                }
            } catch (e: CancellationException) {
                com.sanobld.laststats.system.NotificationCenter.cancelMerge()
                loading = false
                throw e
            } catch (e: Exception) {
                error = e.message ?: tx("merge_error")
            }
            if (autoAdd) {
                try {
                    val all = years.flatMap { it.missing }
                    if (all.isNotEmpty()) ScrobblesStore.addNew(all)
                    // Saved top lists were counted without the other service
                    PrefetchService.clearTopLists()
                    added = all.size
                    years.clear()
                } catch (e: CancellationException) {
                    loading = false
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: tx("merge_error")
                }
                com.sanobld.laststats.system.NotificationCenter.cancelMerge()
                loading = false
                done = true
                return@launch
            }
            loading = false
            done = true
            com.sanobld.laststats.system.NotificationCenter.showMergeDone(years.sumOf { it.missing.size })
        }
    }

    fun reset() {
        job?.cancel()
        job = null
        years.clear()
        loading = false
        done = false
        added = null
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MergePage(nav: NavController) {
    val settings = AppContainer.instance.settings
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val years = MergeJob.years
    val step = MergeJob.step
    val total = MergeJob.total
    val loading = MergeJob.loading || !MergeJob.done
    val error = MergeJob.error
    var saving by remember { mutableStateOf(false) }
    val other = DataSource.others(settings).joinToString(" + ") { it.service.label }
    val main = DataSource.main.label

    // Starts the analysis once (it keeps running if the page is left)
    LaunchedEffect(Unit) { if (!MergeJob.loading && !MergeJob.done) MergeJob.start() }

    SettingsPageFrame(nav, tx("merge_title")) {
        Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tx("merge_intro", mapOf("main" to main, "other" to other)), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            if (loading) {
                // Loads every year of both services before proposing anything
                com.sanobld.laststats.ui.components.M3BusyCard(tx("merge_loading", mapOf("n" to "${years.size}", "t" to "$total")), progress = step)
                // The analysis goes on without the page; a notification says when it is done
                androidx.compose.material3.OutlinedButton(onClick = { nav.pop() }, modifier = Modifier.fillMaxWidth()) {
                    Text(tx("merge_background"))
                }
            } else {
                if (error.isNotEmpty()) Text(error, color = scheme.error)
                val found = years.sumOf { it.missing.size }
                Text(
                    if (found == 0) tx("merge_nothing") else tx("merge_found", mapOf("n" to "$found", "other" to other)),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                )
                // One row per year, grouped like the other settings; tap a row to tick or untick it
                val sorted = years.sortedByDescending { it.year }
                SettingsSection(tx("merge_years")) {
                    for (y in sorted) {
                        row {
                            SettingTile(
                                title = "${y.year}",
                                icon = Icons.Rounded.MergeType,
                                subtitle = tx("merge_year", mapOf("main" to main, "n" to "${y.mainCount}", "m" to "${y.missing.size}", "other" to other)),
                                enabled = y.missing.isNotEmpty(),
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (y.missing.isNotEmpty()) {
                                            Text(
                                                "+${y.missing.size}",
                                                color = scheme.onPrimaryContainer, fontWeight = FontWeight.Black,
                                                modifier = Modifier.clip(RoundedCornerShape(50)).background(scheme.primaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                        Checkbox(checked = y.picked, onCheckedChange = { y.picked = it }, enabled = y.missing.isNotEmpty())
                                    }
                                },
                                onClick = if (y.missing.isEmpty()) null else ({ y.picked = !y.picked }),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        saving = true
                        scope.launch {
                            try {
                                val add = years.filter { it.picked }.flatMap { it.missing }
                                ScrobblesStore.addNew(add)
                                DataSource.setMerge(settings, true)
                                PrefetchService.clearTopLists()
                                MergeJob.reset()
                                M3Overlay.toast(tx("merge_done", mapOf("n" to "${add.size}")))
                                nav.pop()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                M3Overlay.toast(tx("merge_error"))
                            }
                            saving = false
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().height(52.dp).navigationBarsPadding(),
                ) {
                    Icon(Icons.Rounded.MergeType, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tx("merge_confirm"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
