package com.renderinguser.todomd

import dev.todomd.core.Heading
import dev.todomd.core.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentRowsTest {
    private fun rows(text: String): List<DocumentRow> = DocumentRows.build(MarkdownParser.parse(text))

    @Test
    fun flattensHeadingsTasksBulletsProseAndCodeInOrder() {
        val doc = """
            # Title
            intro line

            - [ ] parent
              - [x] child
                continuation
              - [?] second
            - bullet item
            1. ordered

            ```kotlin
            val x = 1
            ## not a heading
            - [ ] not a task
            ```
        """.trimIndent()
        val out = rows(doc)
        assertEquals(
            listOf(
                HeadingRow::class.java, ProseRow::class.java,
                TaskRow::class.java, TaskRow::class.java, ContinuationRow::class.java,
                TaskRow::class.java, BulletRow::class.java, BulletRow::class.java,
                CodeRow::class.java,
            ),
            out.map { it.javaClass },
        )
        val heading = out[0] as HeadingRow
        assertEquals("Title", heading.heading.title)
        assertEquals(0, heading.depth)
        assertEquals(0, heading.blockId)

        val prose = out[1] as ProseRow
        assertEquals(listOf("intro line"), prose.prose.lines)

        val parent = out[2] as TaskRow
        assertEquals("parent", parent.task.text)
        assertEquals(0, parent.depth)
        val child = out[3] as TaskRow
        assertEquals("child", child.task.text)
        assertEquals(1, child.depth)
        val continuation = out[4] as ContinuationRow
        assertEquals("    continuation", continuation.text)
        assertEquals(2, continuation.depth)
        assertEquals(child.blockId, continuation.ownerId)
        val second = out[5] as TaskRow
        assertEquals("second", second.task.text)
        assertEquals(1, second.depth)
        val bullet = out[6] as BulletRow
        assertEquals("bullet item", bullet.bullet.text)
        val ordered = out[7] as BulletRow
        assertEquals("ordered", ordered.bullet.text)
        assertEquals("1.", ordered.bullet.listMarker.raw)

        val code = out[8] as CodeRow
        assertEquals(listOf("val x = 1", "## not a heading", "- [ ] not a task"), code.lines)
    }

    @Test
    fun continuationsComeAfterOwnerBeforeChildren() {
        // A continuation at indent 4 under the child; assert ordering by line index.
        val out = rows("- [ ] parent\n  - [ ] child\n    cont\n  - [x] sibling\n")
        assertEquals(
            listOf(
                TaskRow::class.java, TaskRow::class.java, ContinuationRow::class.java,
                TaskRow::class.java,
            ),
            out.map { it.javaClass },
        )
        val cont = out[2] as ContinuationRow
        assertEquals((out[1] as TaskRow).blockId, cont.ownerId)
        assertEquals("    cont", cont.text)
        assertEquals(2, cont.depth)
        assertEquals("sibling", (out[3] as TaskRow).task.text)
    }

    @Test
    fun collapsedSectionsAreSkippedIncludingNestedHeadingsAndTasks() {
        val doc = "# A\n- [ ] a\n## B\n- [ ] b\n### C\n- [ ] c\n# D\n- [ ] d\n"
        val all = rows(doc)
        assertEquals(8, all.size)

        val collapsedB = rows(doc.replace("## B", "## > B"))
        // A heading + task a, B heading, D heading + task d (C and B's task hidden).
        assertEquals(
            listOf("A", "a", "B", "D", "d"),
            collapsedB.mapNotNull { row ->
                when (row) {
                    is HeadingRow -> row.heading.title
                    is TaskRow -> row.task.text
                    else -> null
                }
            },
        )
        assertEquals(3, collapsedB.count { it is HeadingRow }) // A, B, D
        assertEquals(2, collapsedB.count { it is TaskRow }) // a, d

        val collapsedA = rows(doc.replace("# A", "# > A"))
        assertEquals(
            listOf("A", "D", "d"),
            collapsedA.mapNotNull {
                when (it) {
                    is HeadingRow -> it.heading.title
                    is TaskRow -> it.task.text
                    else -> null
                }
            },
        )
    }

    @Test
    fun commentsAreHiddenAndUnclosedFencesShowToEof() {
        val doc = """
            keep
            <!--
            - [ ] hidden task
            # hidden heading
            -->
            - [ ] shown
            ```
            unclosed code
            - [ ] still code
        """.trimIndent()
        val out = rows(doc)
        assertEquals(
            listOf(ProseRow::class.java, TaskRow::class.java, CodeRow::class.java),
            out.map { it.javaClass },
        )
        assertEquals("shown", (out[1] as TaskRow).task.text)
        assertEquals(listOf("unclosed code", "- [ ] still code"), (out[2] as CodeRow).lines)
    }

    @Test
    fun emptyDocumentAndEmptyBlocksYieldNoRows() {
        assertTrue(rows("").isEmpty())
        assertTrue(rows("# > Hidden\n- [ ] a").let { it.size == 1 && it[0] is HeadingRow })
        // Empty fence has no content lines, so it produces no CodeRow.
        assertEquals(listOf(ProseRow::class.java), rows("text\n```\n```").map { it.javaClass })
    }

    @Test
    fun visualDepthIsCappedAtTen() {
        assertEquals(0, visualDepth(0))
        assertEquals(10, visualDepth(10))
        assertEquals(10, visualDepth(50))
        val deep = buildString {
            repeat(14) { depth ->
                append("  ".repeat(depth)).append("- [ ] item").append(depth).append('\n')
            }
        }
        val out = rows(deep)
        assertTrue(out.filterIsInstance<TaskRow>().isNotEmpty())
        val cont = rows("- [ ] p\n" + "  ".repeat(12) + "very deep continuation\n")
        val continuation = cont.filterIsInstance<ContinuationRow>().single()
        assertEquals(1, continuation.depth) // owner depth 0 + 1
        assertTrue(visualDepth(12) == 10)
    }

    @Test
    fun forcedCollapsedHeadingLevelHidesNestedContentButKeepsSameLevelHeadings() {
        val doc = MarkdownParser.parse(
            "# A\n- [ ] a\n## A1\n- [ ] a1\n## A2\n- [ ] a2\n# B\n- [ ] b\n## B1\n- [ ] b1\n",
        )
        // Force-collapse all H2 headings: H1s and H2s stay visible; their content and nested
        // H3+ headings are hidden until the next heading of the same/higher level.
        val rows = DocumentRows.build(doc, forceCollapsedHeadingLevel = 2)
        assertEquals(
            listOf("A", "A1", "A2", "B", "B1"),
            rows.filterIsInstance<HeadingRow>().map { it.heading.title },
        )
        // Content directly under an H1 before its first H2 stays visible; content under every
        // forced-collapsed H2 is hidden until the next same/higher-level heading.
        assertEquals(listOf("a", "b"), rows.filterIsInstance<TaskRow>().map { it.task.text })
        // Force-collapse H1s: only H1 headings remain visible.
        val h1Rows = DocumentRows.build(doc, forceCollapsedHeadingLevel = 1)
        assertEquals(listOf("A", "B"), h1Rows.filterIsInstance<HeadingRow>().map { it.heading.title })
        assertTrue(h1Rows.none { it is TaskRow || it is HeadingRow && it.heading.level > 1 })
    }

    @Test
    fun forceCollapsedHeadingIdHidesOnlyDraggedSubtreeKeepingNormalItems() {
        val doc = MarkdownParser.parse(
            "# H1\n- [ ] h1 item\n## A\n- [ ] a item\n### A1\n- [ ] a1 item\n## B\n- [ ] b item\n# H2\n- [ ] h2 item\n",
        )
        fun headingId(title: String) = doc.blocks.filterIsInstance<Heading>().first { it.title == title }.id
        fun summarize(out: List<DocumentRow>): List<String> = out.mapNotNull {
            when (it) {
                is HeadingRow -> "H:" + it.heading.title
                is TaskRow -> "T:" + it.task.text
                else -> null
            }
        }
        // Dragging A collapses only A's own section (A item, A1 and A1 item); every other
        // heading and item stays visible in place (no headings-only compaction).
        val draggedA = DocumentRows.build(doc, forceCollapsedHeadingId = headingId("A"))
        assertEquals(
            listOf("H:H1", "T:h1 item", "H:A", "H:B", "T:b item", "H:H2", "T:h2 item"),
            summarize(draggedA),
        )
        // Dragging H1 collapses its whole cascading section (items and child headings) until H2.
        val draggedH1 = DocumentRows.build(doc, forceCollapsedHeadingId = headingId("H1"))
        assertEquals(listOf("H:H1", "H:H2", "T:h2 item"), summarize(draggedH1))
        // Dragging B hides B's own content item, leaving all other rows visible in place.
        val draggedB = DocumentRows.build(doc, forceCollapsedHeadingId = headingId("B"))
        assertEquals(
            listOf("H:H1", "T:h1 item", "H:A", "T:a item", "H:A1", "T:a1 item", "H:B", "H:H2", "T:h2 item"),
            summarize(draggedB),
        )
    }
}
