package dev.todomd.core

import org.junit.Assert.assertTrue
import org.junit.Test

class RawMarkdownHighlighterTest {
    private fun kinds(text: String) = RawMarkdownHighlighter.highlight(text).map { it.kind }

    @Test
    fun colorsHeadingsTasksQuotesAndRules() {
        val text = "# Heading\n- [x] done\n> note\n---\n<!-- comment -->\n"
        val spans = RawMarkdownHighlighter.highlight(text)
        val kinds = spans.map { it.kind }
        assertTrue(RawHighlightKind.HEADING in kinds)
        assertTrue(RawHighlightKind.LIST_MARKER in kinds)
        assertTrue(RawHighlightKind.TASK_CHECKBOX in kinds)
        assertTrue(RawHighlightKind.QUOTE in kinds)
        assertTrue(RawHighlightKind.RULE in kinds)
        assertTrue(RawHighlightKind.COMMENT in kinds)
        val heading = spans.first { it.kind == RawHighlightKind.HEADING }
        assertTrue(heading.level == 1)
        val checkbox = spans.first { it.kind == RawHighlightKind.TASK_CHECKBOX }
        assertTrue(checkbox.stateChar == 'x')
    }

    @Test
    fun highlightsFencesAndCodeSyntax() {
        val text = "```kotlin\nfun main() {\n  val x = 1\n  // hi\n}\n```\n"
        val spans = RawMarkdownHighlighter.highlight(text)
        val kinds = spans.map { it.kind }
        assertTrue(kinds.count { it == RawHighlightKind.CODE_FENCE } == 2)
        assertTrue(RawHighlightKind.CODE_BLOCK in kinds)
        assertTrue(RawHighlightKind.CODE_KEYWORD in kinds)
        assertTrue(RawHighlightKind.CODE_NUMBER in kinds)
        assertTrue(RawHighlightKind.CODE_COMMENT in kinds)
    }

    @Test
    fun highlightsInlineConstructsAndTablePipes() {
        val text = "Some **bold**, *italic*, ~~gone~~, `code`, [link](https://example.com)\n| a | b |\n"
        val kinds = kinds(text)
        assertTrue(RawHighlightKind.BOLD in kinds)
        assertTrue(RawHighlightKind.ITALIC in kinds)
        assertTrue(RawHighlightKind.STRIKE in kinds)
        assertTrue(RawHighlightKind.INLINE_CODE in kinds)
        assertTrue(RawHighlightKind.LINK in kinds)
        assertTrue(kinds.count { it == RawHighlightKind.TABLE_PIPE } == 3)
    }
}
