package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineParserTest {
    private fun text(raw: String) = InlineParser.parse(raw).text

    @Test
    fun plainTextPassesThrough() {
        val p = InlineParser.parse("just some text, 100%")
        assertEquals("just some text, 100%", p.text)
        assertTrue(p.spans.isEmpty())
    }

    @Test
    fun boldDoubleAsteriskAndUnderscore() {
        val a = InlineParser.parse("**bold**")
        assertEquals("bold", a.text)
        assertEquals(listOf(InlineSpan(0, 4, setOf(InlineStyle.BOLD))), a.spans)

        val b = InlineParser.parse("say __hello__ now")
        assertEquals("say hello now", b.text)
        assertEquals(setOf(InlineStyle.BOLD), b.stylesAt(4))
        assertEquals(setOf(InlineStyle.BOLD), b.stylesAt(8))
        assertTrue(b.stylesAt(0).isEmpty())
    }

    @Test
    fun singleAsteriskAndUnderscoreAreItalic() {
        val a = InlineParser.parse("*italic*")
        assertEquals("italic", a.text)
        assertEquals(listOf(InlineSpan(0, 6, setOf(InlineStyle.ITALIC))), a.spans)

        val b = InlineParser.parse("an _italic_ word")
        assertEquals("an italic word", b.text)
        assertEquals(setOf(InlineStyle.ITALIC), b.stylesAt(4))
        assertTrue(b.stylesAt(0).isEmpty())
    }

    @Test
    fun strikethrough() {
        val p = InlineParser.parse("~~gone~~")
        assertEquals("gone", p.text)
        assertEquals(listOf(InlineSpan(0, 4, setOf(InlineStyle.STRIKETHROUGH))), p.spans)

        val literal = InlineParser.parse("~single~ and ~~unclosed")
        assertEquals("~single~ and ~~unclosed", literal.text)
        assertTrue(literal.spans.isEmpty())
    }

    @Test
    fun codeSpansProtectMarkup() {
        val p = InlineParser.parse("run `**not bold** _x_` ok")
        assertEquals("run **not bold** _x_ ok", p.text)
        assertEquals(setOf(InlineStyle.CODE), p.stylesAt(5))
        assertEquals(setOf(InlineStyle.CODE), p.stylesAt(19))
        assertTrue(p.stylesAt(0).isEmpty())
        // Double-backtick code span containing a single backtick.
        val q = InlineParser.parse("``a`b``")
        assertEquals("a`b", q.text)
        assertEquals(setOf(InlineStyle.CODE), q.stylesAt(1))
    }

    @Test
    fun linksKeepLabelAndCaptureUrl() {
        val p = InlineParser.parse("see [the docs](https://example.com/x) now")
        assertEquals("see the docs now", p.text)
        assertEquals("https://example.com/x", p.urlAt(4))
        assertTrue(InlineStyle.LINK in p.stylesAt(4))
        assertEquals(setOf(InlineStyle.LINK), p.stylesAt(11))
        assertNull(p.urlAt(0))
        assertTrue(p.stylesAt(0).isEmpty())
    }

    @Test
    fun formattingInsideLinkLabel() {
        val p = InlineParser.parse("[**bold** link](u)")
        assertEquals("bold link", p.text)
        assertEquals(setOf(InlineStyle.LINK, InlineStyle.BOLD), p.stylesAt(0))
        assertEquals(setOf(InlineStyle.LINK), p.stylesAt(6))
        assertEquals("u", p.urlAt(6))
    }

    @Test
    fun nestedBoldAndItalic() {
        val p = InlineParser.parse("**bold _and italic_ done**")
        assertEquals("bold and italic done", p.text)
        assertEquals(setOf(InlineStyle.BOLD), p.stylesAt(0))
        assertEquals(setOf(InlineStyle.BOLD, InlineStyle.ITALIC), p.stylesAt(8))
        assertEquals(setOf(InlineStyle.BOLD), p.stylesAt(17))
    }

    @Test
    fun boldContainingItalicWithAsterisks() {
        val p = InlineParser.parse("**a *b* c**")
        assertEquals("a b c", p.text)
        assertEquals(setOf(InlineStyle.BOLD), p.stylesAt(0))
        assertEquals(setOf(InlineStyle.BOLD, InlineStyle.ITALIC), p.stylesAt(2))
        assertEquals(setOf(InlineStyle.BOLD), p.stylesAt(4))
    }

    @Test
    fun backslashEscapesPunctuation() {
        val p = InlineParser.parse("\\*not italic\\* and \\[no link\\](x)")
        assertEquals("*not italic* and [no link](x)", p.text)
        assertTrue(p.spans.isEmpty())
        // Backslash before a non-punctuation character stays literal.
        val q = InlineParser.parse("a\\b")
        assertEquals("a\\b", q.text)
        // Escaped backslash.
        assertEquals("\\", text("\\\\"))
        // Escaped delimiter inside emphasis does not close it.
        val r = InlineParser.parse("*a\\*b*")
        assertEquals("a*b", r.text)
        assertEquals(setOf(InlineStyle.ITALIC), r.stylesAt(0))
        assertEquals(setOf(InlineStyle.ITALIC), r.stylesAt(2))
    }

    @Test
    fun unmatchedMarkersStayLiteral() {
        assertEquals("**bold", text("**bold"))
        assertEquals("*italic", text("*italic"))
        assertEquals("__bold", text("__bold"))
        assertEquals("~~strike", text("~~strike"))
        assertEquals("`code", text("`code"))
        assertEquals("[label](url", text("[label](url"))
        assertEquals("[label]", text("[label]"))
        assertEquals("[label](unclosed", text("[label](unclosed"))
        assertEquals("**", text("**"))
        assertEquals("*", text("*"))
    }

    @Test
    fun underscoresInsideWordsAreLiteral() {
        val p = InlineParser.parse("foo_bar_baz and _real_")
        assertEquals("foo_bar_baz and real", p.text)
        assertTrue(p.stylesAt(3).isEmpty())
        assertEquals(setOf(InlineStyle.ITALIC), p.stylesAt(17))
    }

    @Test
    fun spacesBlockEmphasisDelimiters() {
        val p = InlineParser.parse("a * b * c and ** x **")
        assertEquals("a * b * c and ** x **", p.text)
        assertTrue(p.spans.isEmpty())
    }

    @Test
    fun parseOverSourceRange() {
        val line = "prefix **bold** suffix"
        val range = TextRange(7, 15)
        assertEquals("**bold**", range.substring(line))
        val p = InlineParser.parse(line, range)
        assertEquals("bold", p.text)
        assertEquals(setOf(InlineStyle.BOLD), p.stylesAt(0))
    }

    @Test
    fun multipleSpansInOneLine() {
        val p = InlineParser.parse("**a** and `b` and [c](u)")
        assertEquals("a and b and c", p.text)
        assertEquals(setOf(InlineStyle.BOLD), p.stylesAt(0))
        assertTrue(p.stylesAt(2).isEmpty())
        assertEquals(setOf(InlineStyle.CODE), p.stylesAt(6))
        assertEquals(setOf(InlineStyle.LINK), p.stylesAt(12))
        assertEquals("u", p.urlAt(12))
    }
}
