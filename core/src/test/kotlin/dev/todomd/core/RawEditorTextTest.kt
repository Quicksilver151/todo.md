package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RawEditorTextTest {
    @Test
    fun unchangedRoundTripIsExact() {
        val sources = listOf(
            "# T\n\n- [ ] a\n\nText\n",
            "\uFEFF# T\r\n- [ ] a\r\nno final",
            "a\nb",
            "",
            "\n\n",
        )
        for (text in sources) {
            val src = SourceFile.fromText(text)
            val display = RawEditorText.displayText(src)
            val back = RawEditorText.apply(src, display)
            assertEquals(text, back.render())
        }
    }

    @Test
    fun editsPreserveBomCrlfAndFinalNewline() {
        val original = "\uFEFF# Title\r\n\r\n- [ ] one\r\n- [ ] two\r\n"
        val src = SourceFile.fromText(original)
        val display = RawEditorText.displayText(src)
        val edited = display.replace("- [ ] one", "- [ ] one edited") + "\n- [ ] three"
        val out = RawEditorText.apply(src, edited)
        assertEquals(true, out.bom)
        assertEquals("\uFEFF# Title\r\n\r\n- [ ] one edited\r\n- [ ] two\r\n- [ ] three\r\n", out.render())
    }

    @Test
    fun preservesNoTrailingNewline() {
        val src = SourceFile.fromText("a\r\nb")
        val out = RawEditorText.apply(src, "a\nB")
        assertEquals("a\r\nB", out.render())
    }
}
