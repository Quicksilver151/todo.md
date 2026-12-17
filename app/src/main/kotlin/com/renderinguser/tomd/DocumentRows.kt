package com.renderinguser.tomd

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
    fun build(document: ParsedDocument): List<DocumentRow> {
        val visibleIds = HashSet<Int>()
        for (block in document.visibleBlocks()) visibleIds.add(block.id)

        val rows = ArrayList<DocumentRow>()
        for (block in document.blocks) {
            if (block.id !in visibleIds) continue
            appendBlock(document, block, visibleIds, rows)
        }
        return rows
    }

    private fun appendBlock(
        document: ParsedDocument,
        block: dev.todomd.core.Block,
        visibleIds: Set<Int>,
        rows: MutableList<DocumentRow>,
    ) {
        when (block) {
            is Heading -> rows.add(HeadingRow(block))
            is Task -> appendItem(block, visibleIds, rows)
            is Bullet -> appendItem(block, visibleIds, rows)
            is Prose -> if (block.lines.isNotEmpty()) rows.add(ProseRow(block))
            is CodeFence -> {
                val lines = codeLines(document, block)
                if (lines.isNotEmpty()) rows.add(CodeRow(block.id, lines))
            }
            is Comment -> Unit // comments stay hidden by default
        }
    }

    private fun appendItem(item: ListItem, visibleIds: Set<Int>, rows: MutableList<DocumentRow>) {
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
            if (child.id in visibleIds) appendItem(child, visibleIds, rows)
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
