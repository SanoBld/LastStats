package com.sanobld.laststats.data.remote

/** One line of synced lyrics: [text] is sung from second [time]. Blank during an instrumental part. */
data class LyricLine(val time: Double, val text: String, val words: List<LyricWord> = emptyList())

/** A word or a syllable, sung from [start] to [end]. [text] keeps the space that follows it. */
data class LyricWord(val text: String, val start: Double, val end: Double)

private val stamp = Regex("\\[(\\d{1,3}):(\\d{1,2}(?:[.:]\\d{1,3})?)\\]")
private val wordStamp = Regex("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>")
private val offsetTag = Regex("\\[offset:\\s*([+-]?\\d+)\\s*\\]", RegexOption.IGNORE_CASE)

/** A silence at least this long is animated (the value Metrolist uses). */
const val LONG_GAP_SEC = 7.0

/** Reads an LRC file. Lines without a time are left out. */
fun parseLrc(lrc: String): List<LyricLine> {
    // A positive offset shows the lyrics earlier
    val shift = (offsetTag.find(lrc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L) / 1000.0
    val out = ArrayList<LyricLine>()
    for (raw in lrc.lines()) {
        val line = raw.trim()
        // One line can carry several times (a repeated chorus)
        val times = ArrayList<Double>()
        var at = 0
        while (true) {
            val m = stamp.matchAt(line, at) ?: break
            times.add(m.groupValues[1].toInt() * 60 + m.groupValues[2].replace(':', '.').toDouble())
            at = m.range.last + 1
            while (at < line.length && line[at] == ' ') at++
        }
        val text = line.substring(at).replace(wordStamp, "").trim()
        for (t in times) out.add(LyricLine((t - shift).coerceAtLeast(0.0), text))
    }
    return out.sortedBy { it.time }
}

/**
 * The lines heard during a preview that starts at second [start] of the song, timed from the start of
 * the preview. The line already being sung when it starts is kept, with a time of 0 or less.
 */
fun linesInPreview(lines: List<LyricLine>, start: Double, length: Double = 30.0): List<LyricLine> {
    val out = ArrayList<LyricLine>()
    for ((i, l) in lines.withIndex()) {
        val from = l.time - start
        val to = (lines.getOrNull(i + 1)?.time ?: Double.MAX_VALUE) - start
        if (to > 0 && from < length) out.add(LyricLine(from, l.text, l.words.map { it.copy(start = it.start - start, end = it.end - start) }))
    }
    return if (out.any { it.text.isNotEmpty() }) out else emptyList()
}

/** Index of the line sung at second [at], -1 before the first one. */
fun activeLine(lines: List<LyricLine>, at: Double): Int = lines.indexOfLast { it.time <= at }
