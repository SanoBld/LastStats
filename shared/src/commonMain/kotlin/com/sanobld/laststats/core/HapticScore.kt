package com.sanobld.laststats.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Turns the real sound of a preview into vibrations: the decoded audio is split in three bands
// (bass, middle, treble), the attacks of each band are found, and every style picks what it follows.

/** What a hit sounds like: it decides how the motor plays it. */
enum class HitKind { Bass, Body, Sharp }

/** One vibration: when (seconds from the start of the preview), how strong (0..1) and what kind. */
class HapticHit(val time: Double, val strength: Float, val kind: HitKind)

/** How the phone follows a song. [id] is what the setting stores. */
enum class HapticStyle(val id: String) {
    Auto("auto"),
    Rhythm("rhythm"),
    Bass("bass"),
    Full("full"),
    Wave("wave");

    companion object {
        fun of(id: String): HapticStyle = entries.firstOrNull { it.id == id } ?: Auto
    }
}

/** All the vibrations of one preview, ready to be played. */
class HapticScore(
    val rhythm: List<HapticHit>,
    val bass: List<HapticHit>,
    val full: List<HapticHit>,
    /** Strength (0..1) of the continuous style, one value every [WAVE_STEP] seconds. */
    val wave: FloatArray,
    /** What [HapticStyle.Auto] means for this song. */
    val auto: HapticStyle,
) {
    fun resolve(style: HapticStyle): HapticStyle = if (style == HapticStyle.Auto) auto else style

    fun hits(style: HapticStyle): List<HapticHit> = when (resolve(style)) {
        HapticStyle.Bass -> bass
        HapticStyle.Full, HapticStyle.Wave -> full
        else -> rhythm
    }

    companion object {
        const val WAVE_STEP = 0.02

        /** Only the beats, for a preview whose audio could not be decoded. */
        fun beatsOnly(beats: List<HapticHit>): HapticScore =
            HapticScore(beats, beats, beats, FloatArray(0), HapticStyle.Rhythm)
    }
}

/** Hops of analysis per second. */
private const val HOPS = 100

private class Biquad(private val b0: Double, private val b1: Double, private val b2: Double, private val a1: Double, private val a2: Double) {
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    fun run(x: Double): Double {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2 = x1
        x1 = x
        y2 = y1
        y1 = y
        return y
    }

    companion object {
        fun pass(rate: Int, hz: Double, high: Boolean): Biquad {
            val w = 2 * PI * min(hz, rate * 0.45) / rate
            val alpha = sin(w) / sqrt(2.0)
            val c = cos(w)
            val a0 = 1 + alpha
            val edge = if (high) (1 + c) / 2 else (1 - c) / 2
            return Biquad(edge / a0, (if (high) -(1 + c) else (1 - c)) / a0, edge / a0, -2 * c / a0, (1 - alpha) / a0)
        }
    }
}

/** Level of the loud parts of a preview under which the song is a quiet one (a lone piano, a voice). */
private const val QUIET = 0.2f

/** RMS of the loud parts of the whole sound (0..1 of full scale). */
private fun loudness(pcm: MonoPcm): Float {
    val hop = (pcm.rate / HOPS).coerceAtLeast(1)
    val rms = FloatArray(pcm.samples.size / hop) { k ->
        var sum = 0.0
        for (i in k * hop until (k + 1) * hop) {
            val v = pcm.samples[i] / 32768.0
            sum += v * v
        }
        sqrt(sum / hop).toFloat()
    }
    return percentile(rms, 0.95)
}

/** A quiet song gets fewer and softer vibrations: nothing in it calls for a knock. */
private fun calmer(hits: List<HapticHit>, softness: Float): List<HapticHit> =
    if (softness >= 1f) hits else spaced(hits, 0.45).map { HapticHit(it.time, it.strength * softness, it.kind) }

/** Loudness of one band per hop, scaled so that its loud parts are around 1. */
private fun bandLevels(pcm: MonoPcm, filters: List<Biquad>): FloatArray {
    val hop = (pcm.rate / HOPS).coerceAtLeast(1)
    val n = pcm.samples.size / hop
    val out = FloatArray(n)
    var i = 0
    for (k in 0 until n) {
        var sum = 0.0
        repeat(hop) {
            var v = pcm.samples[i++] / 32768.0
            for (f in filters) v = f.run(v)
            sum += v * v
        }
        out[k] = sqrt(sum / hop).toFloat()
    }
    // A band that holds almost nothing must stay quiet, not be blown up to full strength
    val top = maxOf(percentile(out, 0.95), 0.012f)
    for (k in 0 until n) out[k] /= top
    return out
}

private fun percentile(v: FloatArray, p: Double): Float {
    if (v.isEmpty()) return 0f
    val s = v.copyOf()
    s.sort()
    return s[floor((s.size - 1) * p).toInt()]
}

/** Attacks of a band: sudden rises that stand out from what surrounds them, at least [gap] seconds apart. */
private fun attacks(level: FloatArray, kind: HitKind, gap: Double): List<HapticHit> {
    val n = level.size
    val log = FloatArray(n) { ln(1f + 20f * level[it]) }
    val rise = FloatArray(n) { k -> if (k < 2) 0f else maxOf(0f, log[k] - maxOf(log[k - 1], log[k - 2])) }
    val top = maxOf(percentile(rise, 0.98), 0.3f)
    val found = ArrayList<HapticHit>()
    for (k in 2 until n) {
        val d = rise[k]
        if (d < 0.18f) continue
        var isPeak = true
        for (j in maxOf(0, k - 3)..min(n - 1, k + 3)) if (rise[j] > d) isPeak = false
        if (!isPeak) continue
        var sum = 0f
        val from = maxOf(0, k - 30)
        val to = min(n - 1, k + 30)
        for (j in from..to) sum += rise[j]
        if (d < 2.2f * sum / (to - from + 1) + 0.08f) continue
        var after = 0f
        for (j in k..min(n - 1, k + 5)) after = maxOf(after, level[j])
        if (after < 0.3f) continue
        val strength = (0.65f * min(1f, after) + 0.35f * min(1f, d / top)).coerceIn(0f, 1f)
        found.add(HapticHit(k.toDouble() / HOPS, strength, kind))
    }
    return spaced(found, gap)
}

/** Keeps the strongest hit of those closer than [gap] seconds. */
private fun spaced(hits: List<HapticHit>, gap: Double, weight: (HapticHit) -> Float = { it.strength }): List<HapticHit> {
    val kept = ArrayList<HapticHit>()
    for (h in hits.sortedByDescending(weight)) if (kept.none { abs(it.time - h.time) < gap }) kept.add(h)
    return kept.sortedBy { it.time }
}

private fun nearest(hits: List<HapticHit>, t: Double, within: Double): HapticHit? =
    hits.filter { abs(it.time - t) <= within }.maxByOrNull { it.strength }

/**
 * The vibrations of [pcm]. [bpm] (0 = unknown) and [phase] (time of one beat, seconds) give the beat grid
 * of the rhythm style: each beat is moved onto the real attack that is next to it.
 */
fun buildHapticScore(pcm: MonoPcm, bpm: Double, phase: Double): HapticScore {
    val r = pcm.rate
    // 1 for a normal song, down to 0.45 for a very quiet one
    val softness = (loudness(pcm) / QUIET).coerceIn(0.45f, 1f)
    val low = bandLevels(pcm, listOf(Biquad.pass(r, 150.0, false), Biquad.pass(r, 150.0, false)))
    val mid = bandLevels(pcm, listOf(Biquad.pass(r, 200.0, true), Biquad.pass(r, 2500.0, false)))
    val high = bandLevels(pcm, listOf(Biquad.pass(r, 4000.0, true), Biquad.pass(r, 4000.0, true)))
    val all = bandLevels(pcm, emptyList())
    val n = all.size

    val bass = attacks(low, HitKind.Bass, 0.12)
    val body = attacks(mid, HitKind.Body, 0.12)
    val sharp = attacks(high, HitKind.Sharp, 0.12).filter { it.strength > 0.55f }
    val full = spaced(bass + body + sharp, 0.11) {
        it.strength * when (it.kind) {
            HitKind.Bass -> 1.3f
            HitKind.Body -> 1f
            HitKind.Sharp -> 0.75f
        }
    }

    var onBass = 0
    var beats = 0
    val rhythm = if (bpm > 0) {
        val step = 60.0 / bpm
        var t = phase - floor(phase / step) * step
        val out = ArrayList<HapticHit>()
        while (t < n.toDouble() / HOPS) {
            val kick = nearest(bass, t, 0.07)
            val hit = kick ?: nearest(full, t, 0.07)
            val here = all[min(n - 1, (t * HOPS).toInt())]
            beats++
            if (kick != null) onBass++
            if (hit != null) {
                out.add(HapticHit(hit.time, maxOf(0.45f, hit.strength), hit.kind))
            } else if (here > 0.3f) {
                out.add(HapticHit(t, 0.35f, HitKind.Body))
            }
            t += step
        }
        out
    } else {
        // No clear tempo: the strongest attacks only, never more than about two a second
        spaced(full.filter { it.strength > 0.6f }, 0.45)
    }

    val wave = FloatArray(n / 2) { i ->
        val k = i * 2
        val a = 0.75f * maxOf(low[k], low[k + 1]) + 0.25f * maxOf(all[k], all[k + 1])
        if (a < 0.35f) 0f else min(1f, (a - 0.35f) / 0.65f).pow(1.6f) * softness
    }

    // Auto: the kick when it is what carries the song, else the tempo, else everything that stands out
    val seconds = n.toDouble() / HOPS
    val kickShare = if (beats > 0) onBass.toDouble() / beats else 0.0
    val auto = when {
        // A quiet song has no beat to tap: its own notes, gently
        softness < 1f -> HapticStyle.Full
        bass.size >= seconds * 0.8 && kickShare >= 0.5 -> HapticStyle.Bass
        bpm > 0 -> HapticStyle.Rhythm
        else -> HapticStyle.Full
    }
    return HapticScore(calmer(rhythm, softness), calmer(bass, softness), calmer(full, softness), wave, auto)
}
