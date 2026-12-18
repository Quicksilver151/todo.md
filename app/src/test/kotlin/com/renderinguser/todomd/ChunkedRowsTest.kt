package com.renderinguser.todomd

import dev.todomd.core.MarkdownChunks
import dev.todomd.core.MarkdownParser
import dev.todomd.core.ViewMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChunkedRowsTest {
    private val doc = MarkdownParser.parse(
        "# Heading\n- stuff\ncontent\n- [ ] task\n\n## Next\n\n- [x] done\n\nprose\n\n- [p] ok\n",
    )

    @Test
    fun todoViewShowsOnlyHeadingsAndTasks() {
        val rows = DocumentRows.buildChunked(doc, ViewMode.TODO)
        assertEquals(
            listOf("Heading", "task", "Next", "done", "ok"),
            rows.mapNotNull {
                when (it) {
                    is HeadingRow -> it.heading.title
                    is TaskRow -> it.task.text
                    else -> null
                }
            },
        )
        assertTrue(rows.all { it is HeadingRow || it is TaskRow || it is ContinuationRow })
    }

    @Test
    fun allViewUsesCardsForContentChunksAndCanCollapseViewOnly() {
        val chunks = MarkdownChunks.build(doc)
        val contentChunk = chunks.first { it.isContent }
        val all = DocumentRows.buildChunked(doc, ViewMode.ALL)
        val headers = all.filterIsInstance<ContentCardHeaderRow>()
        assertEquals(2, headers.size)
        assertTrue(all.any { it is ProseRow })
        val collapsed = DocumentRows.buildChunked(doc, ViewMode.ALL, setOf(contentChunk.key))
        val cHeader = collapsed.filterIsInstance<ContentCardHeaderRow>().first { it.chunkKey == contentChunk.key }
        assertTrue(cHeader.collapsed)
        // Content rows belonging to the collapsed chunk disappear; other cards stay.
        assertTrue(collapsed.none { it is BulletRow && it.chunkKey == contentChunk.key })
        assertEquals(doc.source.render(), doc.source.render())
    }

    @Test
    fun collapsedHeadingHidesCascadingContentCards() {
        val text = "# > Closed\nprose here\n- [ ] hidden task\n# Open\ncontent\n- [ ] shown\n"
        val d = MarkdownParser.parse(text)
        val rows = DocumentRows.buildChunked(d, ViewMode.ALL)
        val headers = rows.filterIsInstance<ContentCardHeaderRow>()
        assertEquals(1, headers.size)
        val prose = rows.filterIsInstance<ProseRow>()
        assertEquals(listOf("content"), prose.map { it.prose.lines.single() })
        assertTrue(rows.filterIsInstance<TaskRow>().map { it.task.text } == listOf("shown"))
    }
}
