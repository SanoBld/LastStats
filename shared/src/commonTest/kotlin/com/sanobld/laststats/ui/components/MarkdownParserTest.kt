package com.sanobld.laststats.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkdownParserTest {
    @Test
    fun plainLineStaysOnePiece() {
        assertEquals(listOf(MdInline(MdInlineType.Plain, "hello")), MarkdownParser.inline("hello"))
    }

    @Test
    fun boldInTheMiddle() {
        val parts = MarkdownParser.inline("a **b** c")
        assertEquals(
            listOf(
                MdInline(MdInlineType.Plain, "a "),
                MdInline(MdInlineType.Bold, "b"),
                MdInline(MdInlineType.Plain, " c"),
            ),
            parts,
        )
    }

    @Test
    fun starItalicIsNotPartOfBold() {
        val italic = MarkdownParser.inline("a *b* c")
        assertEquals(MdInlineType.Italic, italic[1].type)
        assertEquals("b", italic[1].text)
        val bold = MarkdownParser.inline("**a**")
        assertEquals(1, bold.size)
        assertEquals(MdInlineType.Bold, bold[0].type)
    }

    @Test
    fun doubleUnderscoreIsUnderlineNotItalic() {
        val parts = MarkdownParser.inline("__x__")
        assertEquals(listOf(MdInline(MdInlineType.Underline, "x")), parts)
    }

    @Test
    fun strikeMarkAndCode() {
        assertEquals(MdInlineType.Strike, MarkdownParser.inline("~~a~~")[0].type)
        assertEquals(MdInlineType.Mark, MarkdownParser.inline("==a==")[0].type)
        val code = MarkdownParser.inline("run `ls -la` now")
        assertEquals(MdInline(MdInlineType.Code, "ls -la"), code[1])
    }

    @Test
    fun markdownLinkKeepsTextAndAddress() {
        val parts = MarkdownParser.inline("[site](https://a.b/c)")
        assertEquals(1, parts.size)
        assertEquals(MdInlineType.Url, parts[0].type)
        assertEquals("site", parts[0].text)
        assertEquals("https://a.b/c", parts[0].url)
    }

    @Test
    fun bareAddressIsALinkAndCleanUrlDropsPunctuation() {
        val parts = MarkdownParser.inline("see https://x.y/z.")
        assertEquals(MdInlineType.Url, parts[1].type)
        assertEquals("https://x.y/z", MarkdownParser.cleanUrl(parts[1].text))
        assertEquals("https://x.y/z", MarkdownParser.cleanUrl("https://x.y/z)."))
    }

    @Test
    fun parseReadsEveryBlockKind() {
        val blocks = MarkdownParser.parse("# T\n\n> q\n1. one\n- b\ntext")
        assertEquals(
            listOf(
                MdBlock.Header(1, "T"),
                MdBlock.Blank,
                MdBlock.Quote("q"),
                MdBlock.Numbered("1", "one"),
                MdBlock.Bullet("b"),
                MdBlock.Paragraph("text"),
            ),
            blocks,
        )
    }

    @Test
    fun parseReadsImageAndTable() {
        val image = MarkdownParser.parse("![alt](https://x/y.png)")
        assertEquals(listOf<MdBlock>(MdBlock.Image("https://x/y.png")), image)
        val table = MarkdownParser.parse("| A | B |\n|---|---|\n| 1 | 2 |")
        assertEquals(listOf<MdBlock>(MdBlock.Table(listOf("A", "B"), listOf(listOf("1", "2")))), table)
    }

    @Test
    fun typedBackslashNIsALineBreakOnlyWithoutRealBreak() {
        val one = MarkdownParser.parse("a\\nb")
        assertEquals(listOf<MdBlock>(MdBlock.Paragraph("a"), MdBlock.Paragraph("b")), one)
        val real = MarkdownParser.parse("a\\nb\nc")
        assertEquals(2, real.size)
        assertTrue(real[0] is MdBlock.Paragraph)
    }

    @Test
    fun plainRemovesTheSigns() {
        val md = "**Bold** and `code`\n| a | b |\n|---|---|\n| 1 | 2 |\n- item\n[site](https://a.b)"
        assertEquals("Bold and code\na · b\n1 · 2\n• item\nsite", MarkdownParser.plain(md))
    }

    @Test
    fun plainRemovesStarItalicSigns() {
        assertEquals("a b c", MarkdownParser.plain("a *b* c"))
    }

    @Test
    fun previewKeepsWholeLines() {
        val notes = "### New\n- **Tabs in Charts:** habits, tops, genres\n- **Genres in the Wrapped:** a radar of the year\n\n### Fixes\n- A long line that does not fit"
        val p = MarkdownParser.preview(notes, 110)
        assertEquals("### New\n- **Tabs in Charts:** habits, tops, genres\n- **Genres in the Wrapped:** a radar of the year\n…", p)
        // No bold cut in half
        assertEquals(0, p.split("**").size % 2 - 1)
    }

    @Test
    fun previewOfShortNotesIsTheNotes() {
        assertEquals("- one\n- two", MarkdownParser.preview("- one\n- two\n", 300))
    }

    @Test
    fun previewKeepsAtLeastOneLine() {
        val long = "x".repeat(500)
        assertEquals("$long\n…", MarkdownParser.preview("$long\n- more", 100))
    }
}
