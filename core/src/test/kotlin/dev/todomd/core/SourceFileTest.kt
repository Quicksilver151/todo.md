package dev.todomd.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SourceFileTest {
    private fun roundTrip(text: String) {
        val file = SourceFile.fromText(text)
        assertEquals(text, file.render())
        assertArrayEquals(text.toByteArray(Charsets.UTF_8), file.toBytes())
    }

    @Test
    fun roundTripsEveryLineEndingStyle() {
        roundTrip("")
        roundTrip("\n")
        roundTrip("\r\n")
        roundTrip("a")
        roundTrip("a\n")
        roundTrip("a\r\n")
        roundTrip("a\nb")
        roundTrip("a\r\nb")
        roundTrip("a\nb\r\nc\nd")
        roundTrip("a\n\n\n")
        roundTrip("a\r\n\r\nb\r\n")
    }

    @Test
    fun treatsLoneCarriageReturnAsLineText() {
        roundTrip("a\rb\n")
        roundTrip("a\r")
        roundTrip("a\r\r\n")
        val file = SourceFile.fromText("a\rb\nc\r")
        assertEquals(2, file.lines.size)
        assertEquals("a\rb", file.lines[0].text)
        assertEquals("\n", file.lines[0].eol)
        assertEquals("c\r", file.lines[1].text)
        assertEquals("", file.lines[1].eol)
    }

    @Test
    fun splitsLinesLosslessly() {
        val file = SourceFile.fromText("one\r\ntwo\nthree")
        assertEquals(
            listOf(
                RawLine("one", "\r\n"),
                RawLine("two", "\n"),
                RawLine("three", ""),
            ),
            file.lines,
        )
        val trailingBlank = SourceFile.fromText("one\n\n")
        assertEquals(listOf(RawLine("one", "\n"), RawLine("", "\n")), trailingBlank.lines)
    }

    @Test
    fun preservesBom() {
        val text = "\uFEFF# Title\n- [ ] task\n"
        val file = SourceFile.fromText(text)
        assertTrue(file.bom)
        assertEquals(text, file.render())
        assertArrayEquals(text.toByteArray(Charsets.UTF_8), file.toBytes())
        // A second BOM is content, not another marker.
        roundTrip("\uFEFF\uFEFFbody\n")
        // BOM alone.
        roundTrip("\uFEFF")
    }

    @Test
    fun preservesUnicodeAndEmoji() {
        val text = "héllo 🌍\n- [ ] 日本語 ✅\n\tindented\r\n"
        roundTrip(text)
        assertArrayEquals(text.toByteArray(Charsets.UTF_8), SourceFile.fromBytes(text.toByteArray(Charsets.UTF_8)).toBytes())
    }

    @Test
    fun decodesBytesAndRetainsBom() {
        val text = "\uFEFFa\r\nb\n"
        val file = SourceFile.fromBytes(text.toByteArray(Charsets.UTF_8))
        assertTrue(file.bom)
        assertEquals(text, file.render())
    }

    @Test
    fun rejectsInvalidUtf8InsteadOfReplacing() {
        val malformed = byteArrayOf(0x61, 0xC3.toByte(), 0x28, 0x0A)
        try {
            SourceFile.fromBytes(malformed)
            fail("expected InvalidUtf8Exception")
        } catch (e: InvalidUtf8Exception) {
            assertTrue(e.message!!.contains("UTF-8"))
        }
        val truncated = byteArrayOf(0xE2.toByte(), 0x82.toByte())
        try {
            SourceFile.fromBytes(truncated)
            fail("expected InvalidUtf8Exception")
        } catch (_: InvalidUtf8Exception) {
        }
    }

    @Test
    fun dominantEolPicksMostFrequentTerminator() {
        assertEquals("\n", SourceFile.EMPTY.dominantEol)
        assertEquals("\n", SourceFile.fromText("a").dominantEol)
        assertEquals("\n", SourceFile.fromText("a\r\nb\n").dominantEol) // tie -> LF
        assertEquals("\r\n", SourceFile.fromText("a\r\nb\r\nc\n").dominantEol)
        assertEquals("\n", SourceFile.fromText("a\nb\nc\r\n").dominantEol)
    }

    @Test
    fun textRangeHelpers() {
        val range = TextRange(2, 5)
        assertEquals(3, range.length)
        assertFalse(range.isEmpty)
        assertEquals("cde", range.substring("abcdefg"))
        assertTrue(TextRange.EMPTY.isEmpty)
    }
}
