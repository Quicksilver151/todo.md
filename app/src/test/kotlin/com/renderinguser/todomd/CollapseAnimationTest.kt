package com.renderinguser.todomd

import dev.todomd.core.Heading
import dev.todomd.core.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CollapseAnimationTest {
    private val expanded = MarkdownParser.parse(
        "# A\n- [ ] a\n## A1\n- [ ] a1\n# B\n- [ ] b\n",
    )

    @Test
    fun collapseTransitionOnlyForSingleExpandedToCollapsedHeading() {
        val collapsed = MarkdownParser.parse(
            "# > A\n- [ ] a\n## A1\n- [ ] a1\n# B\n- [ ] b\n",
        )
        val headingA = expanded.blocks.filterIsInstance<Heading>().first { it.title == "A" }
        assertEquals(headingA.id, CollapseAnimation.collapseTransitionId(expanded, collapsed))
        // Expanding (collapsed -> expanded) is not a collapse transition, but is an expand transition.
        assertNull(CollapseAnimation.collapseTransitionId(collapsed, expanded))
        assertEquals(headingA.id, CollapseAnimation.expandTransitionId(collapsed, expanded))
        assertNull(CollapseAnimation.expandTransitionId(expanded, collapsed))
        // Unrelated update.
        val toggled = MarkdownParser.parse(
            "# A\n- [x] a\n## A1\n- [ ] a1\n# B\n- [ ] b\n",
        )
        assertNull(CollapseAnimation.collapseTransitionId(expanded, toggled))
        assertNull(CollapseAnimation.expandTransitionId(expanded, toggled))
        assertNull(CollapseAnimation.collapseTransitionId(null, collapsed))
        assertNull(CollapseAnimation.collapseTransitionId(expanded, null))
        assertNull(CollapseAnimation.expandTransitionId(null, expanded))
        assertNull(CollapseAnimation.expandTransitionId(collapsed, null))
    }

    @Test
    fun collapsingRowIndicesStopAtSameOrHigherLevelHeading() {
        val rows = DocumentRows.build(expanded)
        val headingA = expanded.blocks.filterIsInstance<Heading>().first { it.title == "A" }
        val headingA1 = expanded.blocks.filterIsInstance<Heading>().first { it.title == "A1" }
        assertEquals(
            listOf("A", "a", "A1", "a1", "B", "b"),
            rows.mapNotNull {
                when (it) {
                    is HeadingRow -> it.heading.title
                    is TaskRow -> it.task.text
                    else -> null
                }
            },
        )
        // Collapsing A hides a, nested A1 and a1 until sibling H1 B.
        val hiddenByA = CollapseAnimation.collapsingRowIndices(rows, headingA.id)
        val labelsByA = hiddenByA.map { index ->
            when (val row = rows[index]) {
                is HeadingRow -> row.heading.title
                is TaskRow -> row.task.text
                else -> "?"
            }
        }
        assertEquals(listOf("a", "A1", "a1"), labelsByA)
        // Collapsing A1 only hides its own content until the next heading level <= 2.
        val hiddenByA1 = CollapseAnimation.collapsingRowIndices(rows, headingA1.id)
        val labelsByA1 = hiddenByA1.map { index -> (rows[index] as? TaskRow)?.task?.text }
        assertEquals(listOf("a1"), labelsByA1)
        assertEquals(emptyList<Int>(), CollapseAnimation.collapsingRowIndices(rows, 9999))
    }

    @Test
    fun collapseOffsetsSlideRowsUpIntoHeadingAndFollowingRowsUpToNewPosition() {
        assertEquals(0f, CollapseAnimation.collapsingTranslateY(200f, 0f), 0.001f)
        assertEquals(-100f, CollapseAnimation.collapsingTranslateY(200f, 0.5f), 0.001f)
        assertEquals(-200f, CollapseAnimation.collapsingTranslateY(200f, 1f), 0.001f)
        assertEquals(-200f, CollapseAnimation.collapsingTranslateY(200f, 1.5f), 0.001f)
        assertEquals(0f, CollapseAnimation.collapsingTranslateY(200f, -1f), 0.001f)
        assertEquals(200f, CollapseAnimation.followingTranslateY(200f, 0f), 0.1f)
        assertEquals(100f, CollapseAnimation.followingTranslateY(200f, 0.5f), 0.1f)
        assertEquals(0f, CollapseAnimation.followingTranslateY(200f, 1f), 0.1f)
        assertEquals(0f, CollapseAnimation.followingTranslateY(200f, 1.5f), 0.1f)
        assertEquals(200f, CollapseAnimation.followingTranslateY(200f, -1f), 0.1f)
        // Reverse expansion starts shifted up into the heading and slides down to 0.
        assertEquals(-200f, CollapseAnimation.expandingTranslateY(200f, 0f), 0.1f)
        assertEquals(-100f, CollapseAnimation.expandingTranslateY(200f, 0.5f), 0.1f)
        assertEquals(0f, CollapseAnimation.expandingTranslateY(200f, 1f), 0.1f)
        assertEquals(0f, CollapseAnimation.expandingTranslateY(200f, 1.5f), 0.1f)
        assertEquals(-200f, CollapseAnimation.expandingTranslateY(200f, -1f), 0.1f)
    }
}
