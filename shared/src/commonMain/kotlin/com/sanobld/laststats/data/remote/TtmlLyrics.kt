/*
 * Adapted from Metrolist's BetterLyricsProvider.kt (https://github.com/MetrolistGroup/Metrolist)
 * Metrolist Project (C) 2026 - Licensed under GPL-3.0
 */

package com.sanobld.laststats.data.remote

private const val MAX_TTML_CHARS = 1024 * 1024

/** Reads a TTML document: one [LyricLine] per paragraph, with the time of each word or syllable. */
fun parseTtml(ttml: String): List<LyricLine> {
    if (ttml.length > MAX_TTML_CHARS) return emptyList()
    val root = parseXml(ttml)
    val offset = root.descendants("audio").firstOrNull()?.getAttribute("lyricOffset")?.toDoubleOrNull() ?: 0.0
    val body = root.descendants("body").firstOrNull() ?: return emptyList()

    val out = ArrayList<LyricLine>()
    var lastEnd: Double? = null
    for (p in body.descendants("p").sortedBy { parseTime(it.getAttribute("begin")) }) {
        val words = ArrayList<LyricWord>()
        collectWords(p, offset, words)
        val begin = p.getAttribute("begin").ifEmpty { null }?.let { parseTime(it) + offset }
            ?: words.firstOrNull()?.start ?: continue
        val text = if (words.isEmpty()) p.textContent.trim() else words.joinToString("") { it.text }.trimEnd()
        if (text.isEmpty()) continue
        lastEnd?.let { if (begin - it >= LONG_GAP_SEC) out.add(LyricLine(it.coerceAtLeast(0.0), "")) }
        out.add(LyricLine(begin.coerceAtLeast(0.0), text, words))
        lastEnd = p.getAttribute("end").ifEmpty { null }?.let { parseTime(it) + offset }
    }
    // The introduction of the song is a silence too
    if (out.isNotEmpty() && out.minOf { it.time } >= LONG_GAP_SEC) out.add(LyricLine(0.0, ""))
    return out.sortedBy { it.time }
}

private fun XmlElement.descendants(name: String): List<XmlElement> =
    children.flatMap { if (it.localName == name) listOf(it) else it.descendants(name) }

private fun XmlElement.role(): String = getAttribute("ttm:role").ifEmpty { getAttribute("role") }

/** Spans with no space between them are syllables of one word. Backing vocals follow the line. */
private fun collectWords(parent: XmlElement, offset: Double, out: MutableList<LyricWord>) {
    for (span in parent.children) {
        if (span.localName != "span") continue
        val role = span.role()
        if (role == "x-translation" || role == "x-roman") continue
        if (role == "x-bg") {
            // The space before the backing vocals
            out.lastOrNull()?.let { if (!it.text.endsWith(' ')) out[out.lastIndex] = it.copy(text = it.text + " ") }
            collectWords(span, offset, out)
            continue
        }
        val begin = span.getAttribute("begin")
        val end = span.getAttribute("end")
        if (begin.isEmpty() || end.isEmpty()) continue
        val raw = span.textContent
        if (raw.isEmpty()) continue
        val after = (span.nextSibling as? XmlText)?.value.orEmpty()
        // A line break alone is only the indentation of the file
        val indentation = after.isBlank() && (after.startsWith('\n') || after.startsWith('\r'))
        val spaced = raw.last().isWhitespace() || (!indentation && after.firstOrNull()?.isWhitespace() == true)
        out.add(LyricWord(raw.trimEnd() + if (spaced) " " else "", parseTime(begin) + offset, parseTime(end) + offset))
    }
}

/** "1:02.5", "01:02:03.4", "12.3s", "450ms" or plain seconds. */
private fun parseTime(time: String): Double {
    val t = time.trim()
    if (t.endsWith("ms")) return (t.dropLast(2).toDoubleOrNull() ?: 0.0) / 1000.0
    return t.removeSuffix("s").split(':').fold(0.0) { sum, part -> sum * 60 + (part.toDoubleOrNull() ?: 0.0) }
}
