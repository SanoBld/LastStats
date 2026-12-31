package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One paragraph of a formatted text. */
internal class RichBlock(val text: AnnotatedString, val heading: Boolean = false, val bullet: Boolean = false)

private val token = Regex("<[^>]*>|[^<]+")
private val href = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
// A phone number: French "03 86 68 47 41" or with a country code "+33 3 86 68 47 41"
private const val PHONE = "(?<![\\w/+-])(?:\\+\\d{1,3}[ .]?(?:\\(0\\)[ .]?)?\\d(?:[ .-]?\\d{2,4}){2,5}|0[1-9](?:[ .-]?\\d{2}){4})(?![\\w-])"
private val address = Regex("$PHONE|(https?://|www\\.)[^\\s<>\"]+[^\\s<>\".,;:!?)\\]]|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")

private fun unescape(s: String): String = s
    .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
    .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

private fun target(raw: String): String = when {
    raw.startsWith("tel:") -> raw
    Regex(PHONE).matches(raw) -> "tel:" + raw.replace("(0)", "").filter { it.isDigit() || it == '+' }
    raw.startsWith("http://") || raw.startsWith("https://") || raw.startsWith("mailto:") -> raw
    raw.startsWith("www.") -> "https://$raw"
    '@' in raw && '/' !in raw -> "mailto:$raw"
    else -> ""
}

/**
 * The simple HTML of event descriptions (paragraphs, titles, bold, italic, lists, links) as paragraphs.
 * Addresses written in plain text become links too. Everything else is dropped.
 */
internal fun richBlocks(html: String, link: SpanStyle, open: (String) -> Unit): List<RichBlock> {
    val blocks = ArrayList<RichBlock>()
    var line = AnnotatedString.Builder()
    var heading = false
    var bullet = false
    var bold = 0
    var italic = 0
    var under = 0
    var url = ""

    fun flush() {
        val text = line.toAnnotatedString()
        if (text.text.any { it.isLetterOrDigit() }) {
            var from = 0
            while (from < text.length && (text[from].isWhitespace() || text[from] == '.')) from++
            var to = text.length
            while (to > from && text[to - 1].isWhitespace()) to--
            blocks.add(RichBlock(text.subSequence(from, to), heading, bullet))
        }
        line = AnnotatedString.Builder()
        heading = false
        bullet = false
    }

    fun add(piece: String) {
        val style = SpanStyle(
            fontWeight = if (bold > 0) FontWeight.Bold else null,
            fontStyle = if (italic > 0) FontStyle.Italic else null,
            textDecoration = if (under > 0) TextDecoration.Underline else null,
        )
        fun plain(t: String) {
            line.pushStyle(style)
            line.append(t)
            line.pop()
        }
        fun linked(t: String, to: String) {
            line.pushLink(LinkAnnotation.Clickable(to, TextLinkStyles(link)) { open(to) })
            plain(t)
            line.pop()
        }
        if (url.isNotEmpty()) {
            linked(piece, url)
            return
        }
        var done = 0
        for (m in address.findAll(piece)) {
            val to = target(m.value)
            if (to.isEmpty()) continue
            plain(piece.substring(done, m.range.first))
            linked(m.value, to)
            done = m.range.last + 1
        }
        plain(piece.substring(done))
    }

    for (match in token.findAll(html)) {
        val t = match.value
        if (!t.startsWith("<")) {
            // Line breaks of the source are kept: many sheets are plain text
            unescape(t).split('\n').forEachIndexed { i, part ->
                if (i > 0) flush()
                if (part.isNotEmpty()) add(part)
            }
            continue
        }
        val closing = t.startsWith("</")
        val name = t.removePrefix("<").removePrefix("/").takeWhile { it.isLetterOrDigit() }.lowercase()
        val step = if (closing) -1 else 1
        when (name) {
            "br", "p", "div", "ul", "ol", "tr" -> flush()
            "li" -> { flush(); bullet = !closing }
            "h1", "h2", "h3", "h4", "h5", "h6" -> { flush(); heading = !closing }
            "b", "strong" -> bold = (bold + step).coerceAtLeast(0)
            "i", "em" -> italic = (italic + step).coerceAtLeast(0)
            "u", "mark" -> under = (under + step).coerceAtLeast(0)
            "a" -> url = if (closing) "" else target(unescape(href.find(t)?.groupValues?.get(1).orEmpty()))
        }
    }
    flush()
    return blocks
}

/** A formatted description, easy to read, with links that open. */
@Composable
fun RichText(html: String, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    val link = SpanStyle(color = s.primary, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold)
    val blocks = remember(html, link) { richBlocks(html, link) { M3Overlay.openUrl(it) } }
    val body = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp, color = s.onSurface)
    SelectionContainer {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (b in blocks) {
                when {
                    b.heading -> Text(b.text, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = s.primary)
                    b.bullet -> Row {
                        Text("•", Modifier.padding(start = 4.dp, end = 10.dp), style = body, color = s.primary, fontWeight = FontWeight.ExtraBold)
                        Text(b.text, style = body)
                    }
                    else -> Text(b.text, style = body)
                }
            }
        }
    }
}
