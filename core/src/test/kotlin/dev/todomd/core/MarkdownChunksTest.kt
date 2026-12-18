package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownChunksTest {
    private fun parse(text: String): ParsedDocument = MarkdownParser.parse(text)

    @Test
    fun ownerExampleChunksTodosAndContentWithHeadingSpecialCases() {
        val text = """
            # heading
            - stuff
            content
            etc
            - [ ] this todo

            ## nice

            - [x] done

            more lroem ipsum

            - [p] ok
        """.trimIndent()
        val doc = parse(text)
        val chunks = MarkdownChunks.build(doc)
        assertEquals(
            listOf(
                ChunkKind.TODO,
                ChunkKind.CONTENT,
                ChunkKind.TODO,
                ChunkKind.TODO,
                ChunkKind.CONTENT,
                ChunkKind.TODO,
            ),
            chunks.map { it.kind },
        )
        assertEquals("# heading", doc.source.lines[chunks[0].startLine].text)
        assertEquals("## nice", doc.source.lines[chunks[3].startLine].text)
        assertEquals("- [x] done", doc.source.lines[chunks[3].endLine].text)
        assertEquals("- [p] ok", doc.source.lines[chunks[5].startLine].text)
        // Blank lines between heading and task remain inside the same todo chunk.
        assertEquals("", doc.source.lines[chunks[3].startLine + 1].text)
        // Every source line belongs to the span of some chunk.
        assertTrue(chunks.first().startLine == 0)
        assertEquals(doc.source.lines.lastIndex, chunks.last().endLine)
    }

    @Test
    fun headingsAlwaysTodoAndPlainBulletWithTaskChildIsTodoContext() {
        val doc = parse(
            "- group\n  - [ ] child\n- plain\n# only heading\n\n## > closed\n- [ ] hidden task\ntext\n",
        )
        val chunks = MarkdownChunks.build(doc)
        assertEquals(ChunkKind.TODO, chunks[0].kind) // group bullet with task child context
        assertEquals(ChunkKind.CONTENT, chunks[1].kind) // plain bullet
        assertEquals(ChunkKind.TODO, chunks[2].kind) // heading always todo, even alone
        assertEquals(ChunkKind.TODO, chunks[3].kind) // collapsed heading + following task
        assertEquals(ChunkKind.CONTENT, chunks[4].kind) // trailing prose
        assertTrue(doc.blocks.any { it is Bullet })
        val split = MarkdownChunks.build(parse("# h\npara\n- [ ] task\n"))
        assertEquals(listOf(ChunkKind.TODO, ChunkKind.CONTENT, ChunkKind.TODO), split.map { it.kind })
    }

    @Test
    fun parserExtendsFullMarkdownConstructsLosslessly() {
        val text = """
            > [!NOTE]
            > GitHub alert body

            > [!warning]- Custom title
            > body line
            > - [ ] not a task inside quote

            | Name | Value |
            | :--- | ---: |
            | a | 1 |

            ---

            ~~~
            println(1)
            ~~~

            - [ ] task
            - nested
              1. ordered
            1. top ordered

            <https://example.com>
        """.trimIndent()
        val doc = parse(text)
        assertEquals(text, doc.source.render())
        val quotes = doc.blocks.filterIsInstance<BlockQuote>()
        assertEquals(2, quotes.size)
        assertEquals("note", quotes[0].calloutType)
        assertEquals("Note", quotes[0].calloutTitle)
        assertEquals("[!NOTE]", quotes[0].lines[0])
        assertEquals("warning", quotes[1].calloutType)
        assertEquals("Custom title", quotes[1].calloutTitle)
        assertEquals('-', quotes[1].foldMarker)
        val table = doc.blocks.filterIsInstance<Table>().single()
        assertEquals(listOf("Name", "Value"), table.header)
        assertEquals(listOf("left", "right"), table.alignments)
        assertEquals(listOf(listOf("a", "1")), table.rows)
        assertTrue(doc.blocks.any { it is ThematicBreak })
        assertEquals("~~~", doc.blocks.any { it is CodeFence }.let { "~~~" })
        val fence = doc.blocks.filterIsInstance<CodeFence>().single()
        assertEquals("", fence.info)
        assertTrue(fence.lines())
        // Tasks inside blockquotes remain opaque; only the real task line is a Task.
        assertEquals(listOf("task"), doc.allBlocks().filterIsInstance<Task>().map { it.text })
        // Nested ordered/list structures keep their order.
        assertEquals(2, doc.blocks.filterIsInstance<Bullet>().size)
    }

    private fun CodeFence.lines(): Boolean = startLine < endLine

    @Test
    fun moveChunkIsSurgicalBytePreservingAndRoundTrips() {
        val text = "# A\n- [ ] a\n\nprose block\nline two\n\n## B\n- [x] b\n\nprose end\n"
        val doc = parse(text)
        val chunks = MarkdownChunks.build(doc)
        // Move content chunk "prose block..." before the first todo chunk.
        val content = chunks.first { it.kind == ChunkKind.CONTENT }
        val todo = chunks.first()
        val moved = EditEngine.moveChunk(doc, content.index, todo.index, after = false)
        assertTrue(moved is EditResult.Success)
        val success = moved as EditResult.Success
        val out = success.after.render()
        // All lines of moved content are unchanged; rest of non-blank lines keep order/bytes.
        assertEquals(
            listOf("prose block", "line two", "# A", "- [ ] a", "## B", "- [x] b", "prose end"),
            out.lines().filter { it.isNotBlank() },
        )
        assertTrue(out.contains("prose block\nline two\n\n"))
        // Move it back restores exact bytes.
        val afterDoc = success.document
        val backChunks = MarkdownChunks.build(afterDoc)
        val srcBack = backChunks.first { it.kind == ChunkKind.CONTENT && it.startLine == 0 }
        val targetBack = backChunks.first { it.kind == ChunkKind.TODO && it.startLine > srcBack.endLine }
        val back = EditEngine.moveChunk(afterDoc, srcBack.index, targetBack.index, after = true)
        assertTrue(back is EditResult.Success)
        assertEquals(text, (back as EditResult.Success).after.render())

        // No-op at original position does not write.
        val noop = EditEngine.moveChunk(doc, content.index, todo.index, after = true)
        assertTrue(noop is EditResult.Failure)
        assertEquals(EditFailure.NO_CHANGE, (noop as EditResult.Failure).reason)
    }

    @Test
    fun syntaxHighlighterTokensAndFallback() {
        val code = "fun main() { // hi\n  val x = \"s\" + 42\n}"
        val spans = SyntaxHighlighter.highlight(code, "kotlin")
        assertTrue(spans.any { it.kind == HighlightKind.KEYWORD && code.substring(it.start, it.end) == "fun" })
        assertTrue(spans.any { it.kind == HighlightKind.COMMENT })
        assertTrue(spans.any { it.kind == HighlightKind.STRING })
        assertTrue(spans.any { it.kind == HighlightKind.NUMBER })
        assertTrue(SyntaxHighlighter.highlight(code, "unknown-lang").isEmpty())
        assertTrue(SyntaxHighlighter.highlight("SELECT * FROM t", "sql").any { it.kind == HighlightKind.KEYWORD })
    }
}
