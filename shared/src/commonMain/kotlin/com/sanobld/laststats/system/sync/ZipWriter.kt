package com.sanobld.laststats.system.sync

/** A plain zip archive (no compression), readable by any tool. */
object ZipWriter {
    private val table = IntArray(256) { n ->
        var c = n
        repeat(8) { c = if (c and 1 != 0) 0xEDB88320.toInt() xor (c ushr 1) else c ushr 1 }
        c
    }

    fun crc32(data: ByteArray): Int {
        var c = -1
        for (b in data) c = table[(c xor b.toInt()) and 0xFF] xor (c ushr 8)
        return c.inv()
    }

    fun zip(entries: List<Pair<String, ByteArray>>): ByteArray {
        val names = entries.map { it.first.encodeToByteArray() }
        val size = entries.indices.sumOf { 30 + 46 + names[it].size * 2 + entries[it].second.size } + 22
        val out = ByteArray(size)
        var p = 0
        fun u16(v: Int) { out[p++] = v.toByte(); out[p++] = (v ushr 8).toByte() }
        fun u32(v: Int) { u16(v and 0xFFFF); u16(v ushr 16) }
        fun put(b: ByteArray) { b.copyInto(out, p); p += b.size }
        val offsets = IntArray(entries.size)
        val crcs = IntArray(entries.size)
        entries.forEachIndexed { i, (_, data) ->
            offsets[i] = p
            crcs[i] = crc32(data)
            // Flag 0x800: names are UTF-8. Date 0x21: 1980-01-01.
            u32(0x04034b50); u16(20); u16(0x800); u16(0); u16(0); u16(0x21)
            u32(crcs[i]); u32(data.size); u32(data.size); u16(names[i].size); u16(0)
            put(names[i]); put(data)
        }
        val start = p
        entries.forEachIndexed { i, (_, data) ->
            u32(0x02014b50); u16(20); u16(20); u16(0x800); u16(0); u16(0); u16(0x21)
            u32(crcs[i]); u32(data.size); u32(data.size); u16(names[i].size); u16(0); u16(0); u16(0); u16(0)
            u32(0); u32(offsets[i]); put(names[i])
        }
        val length = p - start
        u32(0x06054b50); u16(0); u16(0); u16(entries.size); u16(entries.size); u32(length); u32(start); u16(0)
        return out
    }
}
