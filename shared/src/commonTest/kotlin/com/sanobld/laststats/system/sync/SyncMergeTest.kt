package com.sanobld.laststats.system.sync

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A device in memory, synced the way CloudSync does it. */
private class Device {
    val values = LinkedHashMap<String, JsonElement>()
    private val stamps = mutableMapOf<String, SyncStamp>()
    private var joined = false

    operator fun set(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = JsonPrimitive(value)
    }

    operator fun get(key: String): String? = (values[key] as? JsonPrimitive)?.content

    fun sync(cloud: MutableMap<String, SyncEntry>, now: Long) {
        SyncMerge.stamp(values, stamps, joined, now)
        val r = SyncMerge.merge(values, stamps, cloud.toMap())
        for ((k, v) in r.apply) if (v is JsonNull) values.remove(k) else values[k] = v
        cloud.clear()
        cloud.putAll(r.cloud)
        joined = true
    }
}

class SyncMergeTest {
    private val cloud = mutableMapOf<String, SyncEntry>()

    @Test
    fun aNewDeviceTakesTheCloud() {
        val a = Device().apply { this["theme"] = "dark" }
        val b = Device().apply { this["theme"] = "light"; this["only_b"] = "1" }
        a.sync(cloud, 100)
        b.sync(cloud, 200)
        a.sync(cloud, 300)
        assertEquals("dark", b["theme"])
        assertEquals("1", a["only_b"])
    }

    @Test
    fun theLatestChangeWinsAndOtherKeysAreKept() {
        val a = Device().apply { this["theme"] = "dark"; this["accent"] = "red" }
        val b = Device()
        a.sync(cloud, 100)
        b.sync(cloud, 110)
        a["accent"] = "blue"
        b["theme"] = "light"
        a.sync(cloud, 200)
        b.sync(cloud, 210)
        a.sync(cloud, 220)
        for (d in listOf(a, b)) {
            assertEquals("light", d["theme"])
            assertEquals("blue", d["accent"])
        }
    }

    @Test
    fun aDeletionTravelsAndDoesNotComeBack() {
        val a = Device().apply { this["fav"] = "x" }
        val b = Device()
        a.sync(cloud, 100)
        b.sync(cloud, 110)
        a["fav"] = null
        a.sync(cloud, 200)
        b.sync(cloud, 210)
        a.sync(cloud, 220)
        b.sync(cloud, 230)
        assertEquals(null, a["fav"])
        assertEquals(null, b["fav"])
    }

    @Test
    fun aLateClockStillWinsOverWhatItReplaces() {
        val a = Device().apply { this["theme"] = "dark" }
        val b = Device()
        a.sync(cloud, 100)
        b.sync(cloud, 110)
        a["theme"] = "amoled"
        a.sync(cloud, 1_000_000)
        b.sync(cloud, 120)
        b["theme"] = "light"
        b.sync(cloud, 130) // its clock is far behind A's
        a.sync(cloud, 1_000_100)
        assertEquals("light", a["theme"])
    }

    @Test
    fun aPasswordProtectsTheFile() {
        val data = "secret token".encodeToByteArray()
        val file = SyncCrypto.encrypt(data, "pw")
        assertTrue(SyncCrypto.isEncrypted(file))
        assertEquals("secret token", SyncCrypto.decrypt(file, "pw")?.decodeToString())
        assertEquals(null, SyncCrypto.decrypt(file, "other"))
    }

    @Test
    fun webDavListingKeepsFilesOnly() {
        val xml = """<d:multistatus xmlns:d="DAV:"><d:response><d:href>/LastStats/</d:href><d:propstat><d:prop>
            <d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
            <d:response><d:href>/LastStats/theme.json</d:href><d:propstat><d:prop><d:getetag>"abc"</d:getetag>
            <d:resourcetype/></d:prop></d:propstat></d:response></d:multistatus>"""
        assertEquals(mapOf("theme.json" to "abc"), WebDavStore.parsePropfind(xml))
    }
}
