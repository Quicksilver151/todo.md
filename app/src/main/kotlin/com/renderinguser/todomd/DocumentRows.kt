package com.renderinguser.todomd

import dev.todomd.core.Bullet
import dev.todomd.core.CodeFence
import dev.todomd.core.Comment
import dev.todomd.core.Continuation
import dev.todomd.core.Heading
import dev.todomd.core.ListItem
import dev.todomd.core.ParsedDocument
import dev.todomd.core.Prose
import dev.todomd.core.Task

/** One visual row in the document view. */
sealed interface DocumentRow {
    val blockId: Int
    val depth: Int
}

data class HeadingRow(val heading: Heading) : DocumentRow {
    override val blockId: Int get() = heading.id
    override val depth: Int get() = 0
}

data class TaskRow(val task: Task) : DocumentRow {
    override val blockId: Int get() = task.id
    override val depth: Int get() = task.depth
}

data class BulletRow(val bullet: Bullet) : DocumentRow {
    override val blockId: Int get() = bullet.id
    override val depth: Int get() = bullet.depth
}

data class ContinuationRow(
    override val blockId: Int,
    val ownerId: Int,
    val lineIndex: Int,
    val text: String,
    override val depth: Int,
) : DocumentRow

data class ProseRow(val prose: Prose) : DocumentRow {
    override val blockId: Int get() = prose.id
    override val depth: Int get() = 0
}

data class CodeRow(
    override val blockId: Int,
    val lines: List<String>,
) : DocumentRow {
    override val depth: Int get() = 0
}

/**
 * Flattens a parsed document into the ordered visible rows of the document view (PLAN.md
 * §7.2): collapsed sections and HTML comments are skipped; each list item is followed by its
 * continuation lines and then its children; code fences show only their content lines.
 */
object DocumentRows {
    /**
     * Flatten visible blocks. [forceCollapsedHeadingLevel] temporarily treats every heading
     * of that level as collapsed (used while dragging a heading section so same-level
     * headings compactly reorder as cascading sections).
     *
     * [forceCollapsedHeadingId] temporarily collapses just that one heading during a drag
     * (R9.13): all normal document rows/items remain visible in place, only the dragged
     * heading's own cascading descendant section (child headings and their content/items)
     * is hidden so the single grabbed heading floats without reshuffling the list.
     */
    fun build(
        document: ParsedDocument,
        forceCollapsedHeadingLevel: Int? = null,
        forceCollapsedHeadingId: Int? = null,
    ): List<DocumentRow> {
        val rows = ArrayList<DocumentRow>()
        var hiddenBelowLevel: Int? = null
        for (block in document.blocks) {
            val hidden = hiddenBelowLevel
            if (hidden != null) {
                if (block is Heading && block.level <= hidden) {
                    hiddenBelowLevel = null
                } else {
                    continue
                }
            }
            appendBlock(document, block, rows)
            if (block is Heading && (
                    block.collapsed ||
                        block.level == forceCollapsedHeadingLevel ||
                        block.id == forceCollapsedHeadingId
                    )
            ) {
                hiddenBelowLevel = block.level
            }
        }
        return rows
    }

    private fun appendBlock(
        document: ParsedDocument,
        block: dev.todomd.core.Block,
        rows: MutableList<DocumentRow>,
    ) {
        when (block) {
            is Heading -> rows.add(HeadingRow(block))
            is Task -> appendItem(block, rows)
            is Bullet -> appendItem(block, rows)
            is Prose -> if (block.lines.isNotEmpty()) rows.add(ProseRow(block))
            is CodeFence -> {
                val lines = codeLines(document, block)
                if (lines.isNotEmpty()) rows.add(CodeRow(block.id, lines))
            }
            is Comment -> Unit // comments stay hidden by default
        }
    }

    private fun appendItem(item: ListItem, rows: MutableList<DocumentRow>) {
        when (item) {
            is Task -> rows.add(TaskRow(item))
            is Bullet -> rows.add(BulletRow(item))
        }
        for (continuation in item.continuationLines) {
            rows.add(
                ContinuationRow(
                    blockId = item.id,
                    ownerId = item.id,
                    lineIndex = continuation.line,
                    text = continuation.text,
                    depth = (item.depth + 1).coerceAtMost(MAX_VISUAL_DEPTH),
                ),
            )
        }
        for (child in item.children) {
            appendItem(child, rows)
        }
    }

    private fun codeLines(document: ParsedDocument, fence: CodeFence): List<String> {
        val lines = document.source.lines
        val first = fence.startLine + 1
        val lastExclusive = if (fence.closed) fence.endLine else fence.endLine + 1
        if (first >= lastExclusive) return emptyList()
        val out = ArrayList<String>(lastExclusive - first)
        for (line in first until lastExclusive) {
            if (line in lines.indices) out.add(lines[line].text)
        }
        return out
    }

    const val MAX_VISUAL_DEPTH = 10
}

/** Applies the same indent cap to nested task/bullet rows. */
internal fun visualDepth(depth: Int): Int = depth.coerceIn(0, DocumentRows.MAX_VISUAL_DEPTH)
