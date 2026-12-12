package com.sanobld.laststats.core

/**
 * Small QR code maker (byte mode, error level M), works on every platform.
 * Based on the public algorithm of Project Nayuki's "QR Code generator" (MIT).
 * [encode] gives a square of modules: true = dark.
 */
object QrEncoder {
    private val ECC = intArrayOf(-1, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26, 26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28)
    private val BLOCKS = intArrayOf(-1, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17, 17, 18, 20, 21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49)
    private const val ECL_BITS = 0 // level M

    fun encode(text: String): Array<BooleanArray>? {
        val data = text.encodeToByteArray()
        var ver = 1
        while (true) {
            if (ver > 40) return null
            val cap = dataCodewords(ver) * 8
            val countBits = if (ver <= 9) 8 else 16
            if (4 + countBits + data.size * 8 <= cap) break
            ver++
        }
        // Bits: mode, length, bytes, terminator, padding
        val bits = ArrayList<Boolean>()
        fun put(v: Int, n: Int) { for (i in n - 1 downTo 0) bits.add((v ushr i) and 1 != 0) }
        put(4, 4)
        put(data.size, if (ver <= 9) 8 else 16)
        for (b in data) put(b.toInt() and 0xFF, 8)
        val cap = dataCodewords(ver) * 8
        put(0, minOf(4, cap - bits.size))
        put(0, (8 - bits.size % 8) % 8)
        var pad = 0xEC
        while (bits.size < cap) { put(pad, 8); pad = pad xor 0xEC xor 0x11 }
        val words = IntArray(bits.size / 8) { i -> var v = 0; for (j in 0 until 8) v = (v shl 1) or (if (bits[i * 8 + j]) 1 else 0); v }
        val all = addEcc(words, ver)
        return draw(ver, all)
    }

    private fun rawModules(ver: Int): Int {
        var r = (16 * ver + 128) * ver + 64
        if (ver >= 2) {
            val n = ver / 7 + 2
            r -= (25 * n - 10) * n - 55
            if (ver >= 7) r -= 36
        }
        return r
    }

    private fun dataCodewords(ver: Int) = rawModules(ver) / 8 - ECC[ver] * BLOCKS[ver]

    private fun addEcc(data: IntArray, ver: Int): IntArray {
        val nb = BLOCKS[ver]
        val el = ECC[ver]
        val raw = rawModules(ver) / 8
        val short = nb - raw % nb
        val shortLen = raw / nb
        val gen = rsDivisor(el)
        val blocks = ArrayList<IntArray>()
        var k = 0
        for (i in 0 until nb) {
            val len = shortLen - el + (if (i < short) 0 else 1)
            val dat = data.copyOfRange(k, k + len)
            k += len
            val ecc = rsRemainder(dat, gen)
            val blk = IntArray(shortLen + 1)
            var p = 0
            for (d in dat) blk[p++] = d
            if (i < short) p++ // gap so all blocks line up
            for (e in ecc) blk[p++] = e
            blocks.add(blk)
        }
        val out = ArrayList<Int>()
        for (i in 0 until shortLen + 1) {
            for (j in 0 until nb) {
                if (i != shortLen - el || j >= short) out.add(blocks[j][i])
            }
        }
        return out.toIntArray()
    }

    private fun mul(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun rsDivisor(deg: Int): IntArray {
        val r = IntArray(deg)
        r[deg - 1] = 1
        var root = 1
        for (i in 0 until deg) {
            for (j in 0 until deg) {
                r[j] = mul(r[j], root)
                if (j + 1 < deg) r[j] = r[j] xor r[j + 1]
            }
            root = mul(root, 0x02)
        }
        return r
    }

    private fun rsRemainder(data: IntArray, div: IntArray): IntArray {
        val r = IntArray(div.size)
        for (b in data) {
            val f = b xor r[0]
            for (i in 0 until r.size - 1) r[i] = r[i + 1]
            r[r.size - 1] = 0
            for (i in r.indices) r[i] = r[i] xor mul(div[i], f)
        }
        return r
    }

    private fun draw(ver: Int, words: IntArray): Array<BooleanArray> {
        val n = ver * 4 + 17
        val m = Array(n) { BooleanArray(n) }
        val fn = Array(n) { BooleanArray(n) }
        fun set(x: Int, y: Int, d: Boolean) { m[y][x] = d; fn[y][x] = true }
        // Timing
        for (i in 0 until n) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0) }
        // Finders
        fun finder(cx: Int, cy: Int) {
            for (dy in -4..4) for (dx in -4..4) {
                val d = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                val x = cx + dx; val y = cy + dy
                if (x in 0 until n && y in 0 until n) set(x, y, d != 2 && d != 4)
            }
        }
        finder(3, 3); finder(n - 4, 3); finder(3, n - 4)
        // Alignment
        val pos = alignPos(ver)
        for (i in pos.indices) for (j in pos.indices) {
            if ((i == 0 && j == 0) || (i == 0 && j == pos.size - 1) || (i == pos.size - 1 && j == 0)) continue
            for (dy in -2..2) for (dx in -2..2) set(pos[i] + dx, pos[j] + dy, maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1)
        }
        drawFormat(m, fn, n, 0)
        drawVersion(ver, n, ::set)
        // Data in zigzag
        var i = 0
        var right = n - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until n) for (j in 0 until 2) {
                val x = right - j
                val up = ((right + 1) and 2) == 0
                val y = if (up) n - 1 - vert else vert
                if (!fn[y][x] && i < words.size * 8) {
                    m[y][x] = ((words[i ushr 3] ushr (7 - (i and 7))) and 1) != 0
                    i++
                }
            }
            right -= 2
        }
        // Best mask
        var best = 0
        var bestPen = Int.MAX_VALUE
        for (mask in 0 until 8) {
            applyMask(m, fn, n, mask)
            drawFormat(m, fn, n, mask)
            val p = penalty(m, n)
            if (p < bestPen) { bestPen = p; best = mask }
            applyMask(m, fn, n, mask)
        }
        applyMask(m, fn, n, best)
        drawFormat(m, fn, n, best)
        return m
    }

    private fun alignPos(ver: Int): IntArray {
        if (ver == 1) return IntArray(0)
        val num = ver / 7 + 2
        val size = ver * 4 + 17
        val step = if (ver == 32) 26 else (size - 13 + num * 2 - 3) / (num * 2 - 2) * 2
        val r = IntArray(num)
        r[0] = 6
        var p = ver * 4 + 10
        for (i in num - 1 downTo 1) { r[i] = p; p -= step }
        return r
    }

    private fun drawFormat(m: Array<BooleanArray>, fn: Array<BooleanArray>, n: Int, mask: Int) {
        val data = (ECL_BITS shl 3) or mask
        var rem = data
        for (i in 0 until 10) rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        val bits = ((data shl 10) or rem) xor 0x5412
        fun b(i: Int) = ((bits ushr i) and 1) != 0
        fun set(x: Int, y: Int, d: Boolean) { m[y][x] = d; fn[y][x] = true }
        for (i in 0..5) set(8, i, b(i))
        set(8, 7, b(6)); set(8, 8, b(7)); set(7, 8, b(8))
        for (i in 9 until 15) set(14 - i, 8, b(i))
        for (i in 0 until 8) set(n - 1 - i, 8, b(i))
        for (i in 8 until 15) set(8, n - 15 + i, b(i))
        set(8, n - 8, true)
    }

    private fun drawVersion(ver: Int, n: Int, set: (Int, Int, Boolean) -> Unit) {
        if (ver < 7) return
        var rem = ver
        for (i in 0 until 12) rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        val bits = (ver shl 12) or rem
        for (i in 0 until 18) {
            val d = ((bits ushr i) and 1) != 0
            val a = n - 11 + i % 3
            val c = i / 3
            set(a, c, d); set(c, a, d)
        }
    }

    private fun applyMask(m: Array<BooleanArray>, fn: Array<BooleanArray>, n: Int, mask: Int) {
        for (y in 0 until n) for (x in 0 until n) {
            if (fn[y][x]) continue
            val inv = when (mask) {
                0 -> (x + y) % 2 == 0
                1 -> y % 2 == 0
                2 -> x % 3 == 0
                3 -> (x + y) % 3 == 0
                4 -> (x / 3 + y / 2) % 2 == 0
                5 -> x * y % 2 + x * y % 3 == 0
                6 -> (x * y % 2 + x * y % 3) % 2 == 0
                else -> ((x + y) % 2 + x * y % 3) % 2 == 0
            }
            if (inv) m[y][x] = !m[y][x]
        }
    }

    // Simple penalty: runs, 2x2 blocks and dark balance (enough to pick a good mask)
    private fun penalty(m: Array<BooleanArray>, n: Int): Int {
        var p = 0
        for (k in 0 until 2) for (a in 0 until n) {
            var run = 1
            for (b in 1 until n) {
                val c = if (k == 0) m[a][b] else m[b][a]
                val prev = if (k == 0) m[a][b - 1] else m[b - 1][a]
                if (c == prev) { run++; if (run == 5) p += 3 else if (run > 5) p++ } else run = 1
            }
        }
        for (y in 0 until n - 1) for (x in 0 until n - 1) {
            val c = m[y][x]
            if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) p += 3
        }
        var dark = 0
        for (r in m) for (c in r) if (c) dark++
        val total = n * n
        p += ((kotlin.math.abs(dark * 20 - total * 10) + total - 1) / total - 1).coerceAtLeast(0) * 10
        return p
    }
}
