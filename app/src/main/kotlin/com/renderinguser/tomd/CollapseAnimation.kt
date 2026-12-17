package com.renderinguser.tomd

import dev.todomd.core.Heading
import dev.todomd.core.ParsedDocument

/**
 * Pure transition/geometry helpers for the heading collapse slide animation
 * (PLAN.md §7.2, R9.19), kept free of Android classes for JVM tests.
 */
object CollapseAnimation {
    const val DURATION_MS = 180L

    /**
     * Returns the heading block id that changed from expanded to collapsed in this document
     * update, when it is the only such transition. Expansion and unrelated updates return null.
     */
    fun collapseTransitionId(oldDocument: ParsedDocument?, newDocument: ParsedDocument?): Int? {
        if (oldDocument == null || newDocument == null) return null
        val newHeadings = newDocument.allBlocks().filterIsInstance<Heading>().associateBy { it.id }
        val transitions = oldDocument.allBlocks().filterIsInstance<Heading>().filter { old ->
            val updated = newHeadings[old.id] ?: return@filter false
            !old.collapsed && updated.collapsed && old.level == updated.level
        }
        return transitions.singleOrNull()?.id
    }

    /** Indices in [oldRows] of visible rows hidden by collapsing [headingBlockId]. */
    fun collapsingRowIndices(oldRows: List<DocumentRow>, headingBlockId: Int): List<Int> {
        val start = oldRows.indexOfFirst {
            it is HeadingRow && it.heading.id == headingBlockId
        }
        if (start < 0) return emptyList()
        val level = (oldRows[start] as HeadingRow).heading.level
        val result = ArrayList<Int>()
        var i = start + 1
        while (i < oldRows.size) {
            val row = oldRows[i]
            if (row is HeadingRow && row.heading.level <= level) break
            result.add(i)
            i++
        }
        return result
    }

    /** Vertical offset of collapsing descendant rows: slides upward toward/under the heading. */
    fun collapsingTranslateY(shiftPx: Float, progress: Float): Float =
        -shiftPx * progress.coerceIn(0f, 1f)

    /** Vertical offset of rows after the collapsed section: slides from old to new position. */
    fun followingTranslateY(shiftPx: Float, progress: Float): Float =
        shiftPx * (1f - progress.coerceIn(0f, 1f))
}
