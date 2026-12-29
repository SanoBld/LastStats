package com.sanobld.laststats.system.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/** One synced value in the cloud: [t] when it was changed, [v] its value (JsonNull: deleted). */
@Serializable
data class SyncEntry(val t: Long = 0, val v: JsonElement = JsonNull)

/** What a device remembers of a value: its text ([h], null when deleted) and when it changed. */
@Serializable
data class SyncStamp(val h: String? = null, val t: Long = 0)

/**
 * The rules that keep devices from fighting: every value has the time it was changed, and the newest wins.
 * Lists and folders are cut into one value per item, so two devices adding items both keep them.
 * Merging twice, or in any order, gives the same result.
 */
object SyncMerge {
    /**
     * Notes what changed on this device since the last pass. [joined] is false for the first pass: the values
     * found then are older than anything in the cloud, so the cloud wins.
     */
    fun stamp(current: Map<String, JsonElement>, stamps: MutableMap<String, SyncStamp>, joined: Boolean, now: Long) {
        for ((k, v) in current) {
            val h = v.toString()
            val old = stamps[k]
            if (old == null) stamps[k] = SyncStamp(h, if (joined) now else 0L)
            // Later than the value it replaces, even when the clock of this device is late
            else if (old.h != h) stamps[k] = SyncStamp(h, maxOf(now, old.t + 1))
        }
        for ((k, old) in stamps.toMap()) {
            if (old.h != null && k !in current) stamps[k] = SyncStamp(null, maxOf(now, old.t + 1))
        }
    }

    class Result(
        /** What the cloud must now hold. */
        val cloud: Map<String, SyncEntry>,
        /** Values to change on this device (JsonNull: remove). */
        val apply: Map<String, JsonElement>,
    )

    fun merge(current: Map<String, JsonElement>, stamps: MutableMap<String, SyncStamp>, remote: Map<String, SyncEntry>): Result {
        val cloud = LinkedHashMap<String, SyncEntry>(remote)
        val apply = LinkedHashMap<String, JsonElement>()
        for (k in stamps.keys + remote.keys) {
            val mine = stamps[k]
            val theirs = remote[k]
            if (mine != null && (theirs == null || mine.t > theirs.t)) {
                cloud[k] = SyncEntry(mine.t, current[k] ?: JsonNull)
            } else if (theirs != null) {
                val value = theirs.v
                val h = if (value is JsonNull) null else value.toString()
                if (h != current[k]?.toString()) apply[k] = value
                stamps[k] = SyncStamp(h, theirs.t)
            }
        }
        return Result(cloud, apply)
    }
}
