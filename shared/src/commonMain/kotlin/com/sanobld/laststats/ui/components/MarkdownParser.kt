package com.sanobld.laststats.ui.components

/** Kinds of styled text inside one line. */
enum class MdInlineType { Plain, Url, Bold, Italic, Code, Underline, Strike, Mark }

/** A piece of one line. [url] is set for links (it can differ from [text]). */
data class MdInline(val type: MdInlineType, val text: String, val url: String? = null)

/** Blocks of a small markdown text. */
sealed interface MdBlock {
    data object Blank : MdBlock
    data class Image(val url: String) : MdBlock
    data class Table(val header: List<String>, val rows: List<List<String>>) : MdBlock
    data class Header(val level: Int, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Numbered(val number: String, val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

/**
 * Minimal markdown reader for short texts (release notes, news).
 * Supports **bold**, *italic*, _italic_, __underline__, ~~strike~~, ==mark==, `code`,
 * links, bare web addresses, headers, quotes, lists, tables and standalone images.
 */
object MarkdownParser {
    /**
     * The start of [text] for a collapsed view: whole lines only (never half a **bold** or a cut link),
     * at least the first line with words, about [maxChars] long. Ends with "…" when something was left out.
     */
    fun preview(text: String, maxChars: Int): String {
        val lines = text.trim().replace("\r\n", "\n").lines()
        val out = ArrayList<String>()
        var size = 0
        for (l in lines) {
            val hasWords = out.any { it.isNotBlank() && !it.trimStart().startsWith("#") }
            if (hasWords && size + l.length > maxChars) break
            out.add(l)
            size += l.length + 1
        }
        // A heading left alone at the end says nothing: dropped
        while (out.isNotEmpty() && (out.last().isBlank() || out.last().trimStart().startsWith("#"))) out.removeAt(out.size - 1)
        val shown = out.joinToString("\n")
        return if (out.size < lines.size) "$shown\n…" else shown
    }

    private val urlRegex = Regex("(https?://[^\\s]+)", RegexOption.IGNORE_CASE)
    private val boldRegex = Regex("\\*\\*(.+?)\\*\\*")
    private val underscoreItalicRegex = Regex("_(.+?)_")
    private val codeRegex = Regex("`([^`]+)`")
    private val underRegex = Regex("__(.+?)__")
    private val strikeRegex = Regex("~~(.+?)~~")
    private val markRegex = Regex("==(.+?)==")
    private val linkRegex = Regex("\\[([^\\]]+)\\]\\((https?://[^)\\s]+)\\)")
    private val imageRegex = Regex("^!\\[[^\\]]*\\]\\((\\S+)\\)$")
    private val separatorRegex = Regex("^\\s*\\|?[\\s:\\-|]+\\|?\\s*$")
    private val headerRegex = Regex("^(#{1,3})\\s+(.*)")
    private val quoteRegex = Regex("^>\\s?(.*)")
    private val numberRegex = Regex("^(\\d+)[.)]\\s+(.*)")
    private val bulletRegex = Regex("^[-*]\\s+(.*)")
    private val trailingUrlJunk = Regex("[)\\].,;!?]+$")

    private class Token(val start: Int, val end: Int, val type: MdInlineType, val text: String, val url: String? = null)

    /** Finds *text* spans: a single star on both sides, never part of a double star. */
    private fun starItalics(line: String): List<Token> {
        val out = ArrayList<Token>()
        var i = 0
        while (i < line.length) {
            val single = line[i] == '*' &&
                (i == 0 || line[i - 1] != '*') &&
                (i + 1 < line.length && line[i + 1] != '*')
            if (!single) {
                i++
                continue
            }
            var j = i + 1
            var found = -1
            while (j < line.length) {
                if (line[j] == '*' && line[j - 1] != '*' && (j + 1 >= line.length || line[j + 1] != '*') && j > i + 1) {
                    found = j
                    break
                }
                j++
            }
            if (found < 0) {
                i++
                continue
            }
            out.add(Token(i, found + 1, MdInlineType.Italic, line.substring(i + 1, found)))
            i = found + 1
        }
        return out
    }

    /** Splits one line into styled pieces. The first match wins when two overlap. */
    fun inline(line: String): List<MdInline> {
        val tokens = ArrayList<Token>()
        for (m in linkRegex.findAll(line)) {
            tokens.add(Token(m.range.first, m.range.last + 1, MdInlineType.Url, m.groupValues[1], m.groupValues[2]))
        }
        for (m in urlRegex.findAll(line)) {
            tokens.add(Token(m.range.first, m.range.last + 1, MdInlineType.Url, m.value))
        }
        for (m in boldRegex.findAll(line)) tokens.add(Token(m.range.first, m.range.last + 1, MdInlineType.Bold, m.groupValues[1]))
        for (m in underRegex.findAll(line)) tokens.add(Token(m.range.first, m.range.last + 1, MdInlineType.Underline, m.groupValues[1]))
        for (m in strikeRegex.findAll(line)) tokens.add(Token(m.range.first, m.range.last + 1, MdInlineType.Strike, m.groupValues[1]))
        for (m in markRegex.findAll(line)) tokens.add(Token(m.range.first, m.range.last + 1, MdInlineType.Mark, m.groupValues[1]))
        for (m in codeRegex.findAll(line)) tokens.add(Token(m.range.first, m.range.last + 1, MdInlineType.Code, m.groupValues[1]))
        tokens.addAll(starItalics(line))
        for (m in underscoreItalicRegex.findAll(line)) tokens.add(Token(m.range.first, m.range.last + 1, MdInlineType.Italic, m.groupValues[1]))

        tokens.sortWith(compareBy<Token> { it.start }.thenByDescending { it.end })
        val kept = ArrayList<Token>()
        var lastEnd = 0
        for (t in tokens) {
            if (t.start < lastEnd) continue
            kept.add(t)
            lastEnd = t.end
        }
        if (kept.isEmpty()) return listOf(MdInline(MdInlineType.Plain, line))

        val out = ArrayList<MdInline>()
        var cursor = 0
        for (t in kept) {
            if (t.start > cursor) out.add(MdInline(MdInlineType.Plain, line.substring(cursor, t.start)))
            out.add(MdInline(t.type, t.text, t.url))
            cursor = t.end
        }
        if (cursor < line.length) out.add(MdInline(MdInlineType.Plain, line.substring(cursor)))
        return out
    }

    /** The address to open for a link: the trailing punctuation is not part of it. */
    fun cleanUrl(raw: String): String = raw.replace(trailingUrlJunk, "")

    private fun isTableRow(line: String): Boolean =
        line.trim().startsWith("|") || (line.contains('|') && line.trim().isNotEmpty())

    private fun isTableSeparator(line: String): Boolean =
        separatorRegex.matches(line) && line.contains('-')

    private fun splitRow(line: String): List<String> {
        var l = line.trim()
        if (l.startsWith("|")) l = l.substring(1)
        if (l.endsWith("|")) l = l.substring(0, l.length - 1)
        return l.split('|').map { it.trim() }
    }

    /** Reads [text] into blocks. */
    fun parse(text: String): List<MdBlock> {
        // The news workflow field is one line: a typed backslash-n means a line break (only when there is no real one).
        val src = if (text.contains('\n')) text else text.replace("\\n", "\n")
        val lines = src.replace("\r\n", "\n").split('\n')
        val blocks = ArrayList<MdBlock>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trimEnd()

            val im = imageRegex.find(line.trim())
            if (im != null) {
                blocks.add(MdBlock.Image(im.groupValues[1]))
                i++
                continue
            }
            if (i + 1 < lines.size && isTableRow(line) && isTableSeparator(lines[i + 1])) {
                val header = splitRow(line)
                var j = i + 2
                val rows = ArrayList<List<String>>()
                while (j < lines.size && isTableRow(lines[j]) && lines[j].trim().isNotEmpty()) {
                    rows.add(splitRow(lines[j]))
                    j++
                }
                blocks.add(MdBlock.Table(header, rows))
                i = j
                continue
            }
            if (line.isEmpty()) {
                blocks.add(MdBlock.Blank)
                i++
                continue
            }
            val h = headerRegex.find(line)
            if (h != null) {
                blocks.add(MdBlock.Header(h.groupValues[1].length, h.groupValues[2]))
                i++
                continue
            }
            val q = quoteRegex.find(line)
            if (q != null) {
                blocks.add(MdBlock.Quote(q.groupValues[1]))
                i++
                continue
            }
            val n = numberRegex.find(line)
            if (n != null) {
                blocks.add(MdBlock.Numbered(n.groupValues[1], n.groupValues[2]))
                i++
                continue
            }
            val b = bulletRegex.find(line)
            if (b != null) {
                blocks.add(MdBlock.Bullet(b.groupValues[1]))
                i++
                continue
            }
            blocks.add(MdBlock.Paragraph(line))
            i++
        }
        return blocks
    }

    private val plainSeparator = Regex("^\\|?[\\s:\\-|]+\\|?$")
    private val plainImage = Regex("^!\\[[^\\]]*\\]\\(\\S+\\)$")
    private val plainHeader = Regex("^#{1,3}\\s+")
    private val plainQuote = Regex("^>\\s?")
    private val plainLink = Regex("\\[([^\\]]+)\\]\\(https?://[^)\\s]+\\)")
    private val plainBullet = Regex("^[-*]\\s+")

    /**
     * Removes the markdown signs so the text can be a short plain preview
     * (news list, system notification): no **, no table bars, no #.
     */
    fun plain(md: String): String {
        val out = ArrayList<String>()
        for (raw in md.replace("\r\n", "\n").split('\n')) {
            val t = raw.trim()
            if (t.isEmpty()) continue
            if (plainSeparator.matches(t) && t.contains('-')) continue
            if (plainImage.matches(t)) continue
            var line = t
                .replaceFirst(plainHeader, "")
                .replaceFirst(plainQuote, "")
                .replace(plainLink) { it.groupValues[1] }
                .replaceFirst(plainBullet, "• ")
            if (line.contains('|')) {
                line = line.split('|').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" · ")
            }
            line = line
                .replace(boldRegex) { it.groupValues[1] }
                .replace(underRegex) { it.groupValues[1] }
                .replace(strikeRegex) { it.groupValues[1] }
                .replace(markRegex) { it.groupValues[1] }
                .replace(codeRegex) { it.groupValues[1] }
            // Star italics: remove the signs of every span found.
            val stars = starItalics(line)
            if (stars.isNotEmpty()) {
                val sb = StringBuilder()
                var cursor = 0
                for (s in stars) {
                    sb.append(line, cursor, s.start)
                    sb.append(s.text)
                    cursor = s.end
                }
                sb.append(line, cursor, line.length)
                line = sb.toString()
            }
            out.add(line)
        }
        return out.joinToString("\n")
    }
}
