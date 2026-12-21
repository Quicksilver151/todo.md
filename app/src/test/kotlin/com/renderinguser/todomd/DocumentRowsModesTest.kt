package com.renderinguser.todomd

import dev.todomd.core.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DocumentRowsModesTest {
    private val doc = MarkdownParser.parse(
        """
        # Title

        Intro prose.

        - [ ] task one
          continuation

        - plain bullet
          - [x] nested task

        | A | B |
        | --- | ---: |
        | one | two |

        ```kotlin
        val x = 1
        ```

        ## Collapsed

        ### Hidden
        - [ ] hidden task
        """.trimIndent().replace("## Collapsed", "## > Collapsed"),
    )

    @Test
    fun todoModeEmitsOnlyHeadingsTasksAndTaskContinuations() {
        val rows = DocumentRows.build(doc, ContentMode.TODO)
        val kinds = rows.map { it.javaClass }
        assertEquals(
            listOf(
                HeadingRow::class.java,
                TaskRow::class.java,
                ContinuationRow::class.java,
                TaskRow::class.java, // nested task under plain bullet stays visible
                HeadingRow::class.java, // collapsed heading itself remains
            ),
            kinds,
        )
        assertEquals("task one", (rows[1] as TaskRow).task.text)
        assertEquals("nested task", (rows[3] as TaskRow).task.text)
        assertEquals("Collapsed", (rows[4] as HeadingRow).heading.title)
        assertFalse(rows.any { it.javaClass == ProseRow::class.java || it.javaClass == BulletRow::class.java || it.javaClass == TableRow::class.java || it.javaClass == CodeRow::class.java })
    }

    @Test
    fun fullMarkdownModeEmitsContinuousRowsInSourceOrder() {
        val rows = DocumentRows.build(doc, ContentMode.MARKDOWN)
        assertEquals(
            listOf(
                HeadingRow::class.java,
                ProseRow::class.java,
                TaskRow::class.java,
                ContinuationRow::class.java,
                BulletRow::class.java,
                TaskRow::class.java,
                TableRow::class.java,
                CodeRow::class.java,
                HeadingRow::class.java,
            ),
            rows.map { it.javaClass },
        )
        // Collapsed section hides cascading content/headings in Full Markdown mode too.
        assertEquals("Collapsed", (rows.last() as HeadingRow).heading.title)
    }
}
