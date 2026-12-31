package com.sanobld.laststats.domain

import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.model.Scrobble

/**
 * Which source wins when two of them hold the same play: Last.fm ("lfm"), ListenBrainz ("lb") and the
 * imported files (Spotify "sp", Deezer "dz"…, see [ImportSource]). The first source keeps all its plays, each next one only fills the holes
 * (see [HistoryMerge.fill]). The default is the main service, the other one, then the imports.
 * The website's backup page has the same setting (site/js/backup.js, state.order).
 */
object ServiceOrder {
    const val LFM = "lfm"
    const val LB = "lb"
    const val SP = "sp"

    /** Ids of the listening services (see [Service]). */
    val services: List<String> = Service.entries.map { it.id }

    /** The imported platforms, in their default place after the services. */
    val imports: List<String> = ImportSource.entries.map { it.id }

    fun mainId(): String = DataSource.main.id

    /** The other services, in their default place. */
    fun otherIds(): List<String> = services.filter { it != mainId() }

    /** Every source in the saved order (unknown or missing ones completed in the default order). */
    fun order(settings: SettingsStore): List<String> = parse(settings.get(Prefs.priority))

    internal fun parse(saved: String): List<String> {
        val out = saved.split(',').map { it.trim() }.filter { it in services || it in imports }.distinct().toMutableList()
        for (id in listOf(mainId()) + otherIds() + imports) {
            if (id in out) continue
            if (id != Service.SONO.id && id != Service.TEAL.id) {
                out.add(id)
                continue
            }
            // An order saved before these services existed: they go with the other services, not after the
            // imported files. The main service goes first.
            out.add(if (id == mainId()) 0 else (out.indexOfLast { it in services } + 1), id)
        }
        return out
    }

    fun save(settings: SettingsStore, order: List<String>) {
        settings.put(Prefs.priority, parse(order.joinToString(",")).joinToString(","))
    }

    /** True when the saved order is the default one (main, others, imports). */
    fun isDefault(order: List<String>): Boolean = order == listOf(mainId()) + otherIds() + imports

    /**
     * True when going from [previous] to [next] puts the main service before a source that came before it.
     * The history then lacks the main service's own copy of the plays that source had too: the main service
     * has to be downloaded again. Any other change only needs the other sources.
     */
    fun needsMainAgain(previous: List<String>, next: List<String>): Boolean {
        val main = mainId()
        val pm = previous.indexOf(main)
        val nm = next.indexOf(main)
        return previous.take(pm.coerceAtLeast(0)).any { next.indexOf(it) > nm }
    }

    /** True when one of the imported [sources] comes before the main service: its copy of a play is kept. */
    fun importBeforeMain(settings: SettingsStore, sources: Collection<String>): Boolean {
        val o = order(settings)
        return sources.any { o.indexOf(it) < o.indexOf(mainId()) }
    }

    /** Joins the plays of each source in [order]: the first keeps everything, the next ones fill the holes. Sorted by time. */
    fun combine(sources: Map<String, List<Scrobble>>, order: List<String>): List<Scrobble> {
        var acc: List<Scrobble>? = null
        for (id in order) {
            val list = sources[id] ?: continue
            if (list.isEmpty()) continue
            acc = if (acc == null) list.sortedBy { it.ts } else HistoryMerge.combine(acc, list)
        }
        return acc ?: emptyList()
    }

    /**
     * New plays of several sources added to a history that already holds [base] (the plays around the same
     * time). Each source in [order] adds only what the history and the sources before it do not have.
     * Returns the plays to add.
     */
    fun addOn(base: List<Scrobble>, sources: Map<String, List<Scrobble>>, order: List<String>): List<Scrobble> {
        val acc = ArrayList(base)
        val added = ArrayList<Scrobble>()
        for (id in order) {
            val list = sources[id] ?: continue
            if (list.isEmpty()) continue
            val add = HistoryMerge.fill(acc, list)
            acc.addAll(add)
            added.addAll(add)
        }
        return added
    }

    /**
     * The plays of the main service alone, out of a saved year ([local], where the other sources were joined
     * in): the plays equal to one of [other] or [imported] are taken out. A play that two sources wrote exactly
     * alike is the same either way, so nothing of the main service is lost.
     */
    fun mainOnly(local: List<Scrobble>, other: List<Scrobble>, imported: List<Scrobble>): List<Scrobble> {
        if (other.isEmpty() && imported.isEmpty()) return local
        val counts = HashMap<Scrobble, Int>()
        for (s in other) counts[s] = (counts[s] ?: 0) + 1
        for (s in imported) counts[s] = (counts[s] ?: 0) + 1
        val out = ArrayList<Scrobble>(local.size)
        for (s in local) {
            val n = counts[s] ?: 0
            if (n > 0) counts[s] = n - 1 else out.add(s)
        }
        return out
    }
}
