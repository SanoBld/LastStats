package com.sanobld.laststats.ui.screens.recap

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Music-reactive motion, ported from the original app (m3_music_pulse.dart).
// The 30 s previews are MP3 files. Every MP3 granule (576 samples, about 13 ms) stores a
// "global_gain" that follows the loudness closely. Reading it gives the loudness curve of the
// whole preview without decoding the audio: level, onsets, tempo (BPM) and where the beats fall.

/** Loudness curve and tempo of one preview. */
internal class PulseTrack(
    val level: FloatArray,
    val onset: FloatArray,
    /** Granules per second. */
    val rate: Double,
    /** 0 = no clear tempo. */
    val bpm: Double,
    /** Time (s) of one beat. */
    val phase: Double,
    /** Tempo given by the catalogue (Deezer), 0 when unknown: shown to the person as is. */
    val catalogBpm: Double = 0.0,
) {
    /** Vibrations made from the decoded sound (see [withHaptics]), null when they are not wanted. */
    var haptics: com.sanobld.laststats.core.HapticScore? by mutableStateOf(null)
        private set

    /**
     * Adds the vibrations of this preview, from the real sound of its MP3 [bytes] (only the beats when it
     * cannot be decoded). Call it last, off the main thread: they use the final tempo.
     */
    fun withHaptics(bytes: ByteArray): PulseTrack {
        // Decoding the sound costs a moment of CPU: not when nobody will feel it
        if (!com.sanobld.laststats.ui.components.musicHapticsWanted()) return this
        val pcm = com.sanobld.laststats.core.decodePreview(bytes)
        haptics = if (pcm != null) {
            com.sanobld.laststats.core.buildHapticScore(pcm, bpm, phase)
        } else {
            com.sanobld.laststats.core.HapticScore(beatHits())
        }
        return this
    }

    private fun beatHits(): List<com.sanobld.laststats.core.HapticHit> {
        if (bpm <= 0) return emptyList()
        val step = 60 / bpm
        val first = kotlin.math.floor(-phase / step).toInt() + 1
        val last = kotlin.math.floor((level.size / rate - phase) / step).toInt()
        return (first..last).mapNotNull { i ->
            val st = beatStrength(this, i)
            if (st < 0.35f) null
            else com.sanobld.laststats.core.HapticHit(phase + i * step, st, com.sanobld.laststats.core.HitKind.Body)
        }
    }

    /** The tempo to show: the catalogue's when known, else the one read from the preview (0 = none). */
    val shownBpm: Int get() = (if (catalogBpm > 0) catalogBpm else bpm).roundToInt()

    /**
     * The same curve with the tempo of the catalogue ([catalog] BPM, from Deezer), which is exact where the
     * estimate from the preview can be a little off. It is halved or doubled to the speed the preview
     * suggests (Deezer sometimes counts half or double time), then the beats are placed again on the onsets,
     * so the vibrations fall on the real beats.
     */
    fun withCatalogTempo(catalog: Double): PulseTrack {
        if (catalog <= 0 || onset.isEmpty()) return this
        val candidates = listOf(catalog / 2, catalog, catalog * 2).filter { it in 60.0..200.0 }
        if (candidates.isEmpty()) return this
        val target = if (bpm > 0) bpm else 120.0
        val b = candidates.minBy { kotlin.math.abs(kotlin.math.ln(it / target)) }
        return PulseTrack(level, onset, rate, b, beatPhase(onset, rate, b), catalog)
    }
}

/** Time (s) of the beat that lines up best with the onsets, for a tempo of [bpm]. */
private fun beatPhase(od: FloatArray, rate: Double, bpm: Double): Double {
    val n = od.size
    val lag = rate * 60 / bpm
    var bp = 0.0
    var bs = -1.0
    var p = 0.0
    while (p < lag) {
        var s = 0.0
        var x = p
        while (x < n) {
            s += od[x.roundToInt().coerceIn(0, n - 1)]
            x += lag
        }
        if (s > bs) {
            bs = s
            bp = p
        }
        p += 1.0
    }
    return bp / rate
}

private val BR1 = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
private val BR2 = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160)

/** Loudness curve of an MP3 (Layer III) file, or null when it is not one or is too short. */
internal fun analyzeMp3Pulse(b: ByteArray): PulseTrack? {
    fun u(k: Int) = b[k].toInt() and 0xFF
    var i = 0
    // ID3v2 tag at the start: skip it
    if (b.size > 10 && u(0) == 0x49 && u(1) == 0x44 && u(2) == 0x33) {
        i = 10 + ((u(6) and 0x7f) shl 21 or ((u(7) and 0x7f) shl 14) or ((u(8) and 0x7f) shl 7) or (u(9) and 0x7f))
        if (u(5) and 0x10 != 0) i += 10
    }
    val gains = ArrayList<Double>()
    var sampleRate = 0
    while (i + 40 < b.size) {
        if (u(i) != 0xFF || (u(i + 1) and 0xE0) != 0xE0) { i++; continue }
        val ver = (u(i + 1) shr 3) and 3
        val layer = (u(i + 1) shr 1) and 3
        val prot = u(i + 1) and 1
        val bri = u(i + 2) shr 4
        val sri = (u(i + 2) shr 2) and 3
        val pad = (u(i + 2) shr 1) and 1
        val mode = u(i + 3) shr 6
        if (layer != 1 || ver == 1 || bri == 0 || bri == 15 || sri == 3) { i++; continue }
        val m1 = ver == 3
        val sr = when (ver) {
            3 -> intArrayOf(44100, 48000, 32000)
            2 -> intArrayOf(22050, 24000, 16000)
            else -> intArrayOf(11025, 12000, 8000)
        }[sri]
        val br = (if (m1) BR1 else BR2)[bri] * 1000
        val len = (if (m1) 144 else 72) * br / sr + pad
        if (len < 24) { i++; continue }
        // A real frame is followed by another one: rejects false syncs in the data
        val nx = i + len
        if (nx + 1 < b.size && (u(nx) != 0xFF || (u(nx + 1) and 0xE0) != 0xE0)) { i++; continue }
        if (nx > b.size) break
        sampleRate = sr
        val nch = if (mode == 3) 1 else 2
        var bit = (i + 4 + (if (prot == 0) 2 else 0)) * 8
        fun rd(n: Int): Int {
            var v = 0
            for (k in 0 until n) {
                val byte = bit shr 3
                if (byte >= b.size) return v
                v = (v shl 1) or ((u(byte) shr (7 - (bit and 7))) and 1)
                bit++
            }
            return v
        }
        val granules: Int
        val rest: Int
        if (m1) {
            rd(9); rd(if (nch == 1) 5 else 3); rd(4 * nch)
            granules = 2; rest = 59 - 29
        } else {
            rd(8); rd(if (nch == 1) 1 else 2)
            granules = 1; rest = 63 - 29
        }
        for (g in 0 until granules) {
            var s = 0
            for (c in 0 until nch) {
                rd(12); rd(9)
                s += rd(8)
                rd(rest)
            }
            gains.add(s.toDouble() / nch)
        }
        i = nx
    }
    val n = gains.size
    if (n < 200 || sampleRate == 0) return null
    val rate = sampleRate / 576.0

    // Level: robust min / max
    val sorted = gains.sorted()
    val lo = sorted[floor(n * 0.08).toInt()]
    val hi = sorted[floor(n * 0.97).toInt()]
    val span = max(4.0, hi - lo)
    val level = FloatArray(n)
    for (k in 0 until n) {
        val a = gains[max(0, k - 1)]
        val c = gains[min(n - 1, k + 1)]
        level[k] = (((a + 2 * gains[k] + c) / 4 - lo) / span).coerceIn(0.0, 1.0).toFloat()
    }

    // Onsets: how far the loudness jumps above the last ~80 ms
    val od = DoubleArray(n)
    for (k in 1 until n) {
        val from = max(0, k - 6)
        var m = 0.0
        for (j in from until k) m += gains[j]
        od[k] = max(0.0, gains[k] - m / (k - from))
    }
    val ods = od.sorted()
    val odHi = max(1e-6, ods[floor(n * 0.97).toInt()])
    val onset = FloatArray(n) { (od[it] / odHi).coerceIn(0.0, 1.0).toFloat() }

    // Tempo: autocorrelation of the centred onsets, 70..180 BPM
    val mu = od.average()
    val oc = DoubleArray(n) { od[it] - mu }
    var bestBpm = 0.0
    var best = -1e18
    var sum = 0.0
    var cnt = 0
    var bpm = 70.0
    while (bpm <= 180.0) {
        val lag = rate * 60 / bpm
        val l0 = floor(lag).toInt()
        val fr = lag - l0
        var s = 0.0
        var k = 0
        while (k + l0 + 1 < n) {
            s += oc[k] * (oc[k + l0] * (1 - fr) + oc[k + l0 + 1] * fr)
            k++
        }
        sum += s
        cnt++
        if (s > best) {
            best = s
            bestBpm = bpm
        }
        bpm += 0.5
    }
    val mean = sum / cnt
    if (best <= 0 || best < kotlin.math.abs(mean) * 1.6) bestBpm = 0.0
    if (bestBpm > 0 && bestBpm < 80) bestBpm *= 2

    val phase = if (bestBpm > 0) beatPhase(FloatArray(n) { od[it].toFloat() }, rate, bestBpm) else 0.0
    return PulseTrack(level, onset, rate, bestBpm, phase)
}

/** Beat (0..1, a kick on every beat that fades) and level at [posSec] of [t]. */
internal fun pulseAt(t: PulseTrack, posSec: Double): Pair<Float, Float> {
    val x = posSec * t.rate
    val k = floor(x).toInt().coerceIn(0, t.level.size - 1)
    val k2 = min(t.level.size - 1, k + 1)
    val f = (x - floor(x)).coerceIn(0.0, 1.0)
    val lvl = (t.level[k] * (1 - f) + t.level[k2] * f).toFloat()
    val beat = if (t.bpm > 0) {
        val bl = 60 / t.bpm
        val rel = posSec - t.phase
        val since = ((rel % bl) + bl) % bl
        // Strong beats kick harder: onset strength around the beat
        val at = ((posSec - since) * t.rate).roundToInt()
        var st = 0f
        for (j in at - 3..at + 3) if (j >= 0 && j < t.onset.size && t.onset[j] > st) st = t.onset[j]
        (exp(-since / 0.12) * (0.45 + 0.55 * st)).toFloat()
    } else {
        t.onset[k]
    }
    return beat to lvl
}

/** Index of the beat at [posSec] (to fire one vibration per beat), -1 without a tempo. */
internal fun beatIndexAt(t: PulseTrack, posSec: Double): Int {
    if (t.bpm <= 0) return -1
    val bl = 60 / t.bpm
    return floor((posSec - t.phase) / bl).toInt()
}

/** Onset strength of the beat [index] (0..1): only clear beats make the phone vibrate. */
internal fun beatStrength(t: PulseTrack, index: Int): Float {
    val bl = 60 / t.bpm
    val at = ((t.phase + index * bl) * t.rate).roundToInt()
    var st = 0f
    for (j in at - 3..at + 3) if (j >= 0 && j < t.onset.size && t.onset[j] > st) st = t.onset[j]
    return st
}
