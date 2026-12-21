package com.renderinguser.todomd

import dev.todomd.core.BlockQuote
import dev.todomd.core.Bullet
import dev.todomd.core.CodeFence
import dev.todomd.core.Comment
import dev.todomd.core.Heading
import dev.todomd.core.IndentedCode
import dev.todomd.core.ListItem
import dev.todomd.core.ParsedDocument
import dev.todomd.core.Prose
import dev.todomd.core.Table
import dev.todomd.core.Task
import dev.todomd.core.ThematicBreak

/** One visual row in the continuous document view. */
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
    val info: String = "",
) : DocumentRow {
    override val depth: Int get() = 0
}

data class TableRow(val table: Table) : DocumentRow {
    override val blockId: Int get() = table.id
    override val depth: Int get() = 0
}

data class BlockQuoteRow(val quote: BlockQuote) : DocumentRow {
    override val blockId: Int get() = quote.id
    override val depth: Int get() = 0
}

data class ThematicBreakRow(val rule: ThematicBreak) : DocumentRow {
    override val blockId: Int get() = rule.id
    override val depth: Int get() = 0
}

/**
 * Flattens a parsed document into the ordered visible rows of the document view (PLAN.md
 * §4.6/§7.2). Collapsed headings hide their cascading section and HTML comments stay hidden.
 * Todo mode emits only headings, tasks and task continuation lines (nested tasks under plain
 * bullets remain visible); Full Markdown mode emits every visible block continuously in exact
 * source order with no chunk/card wrappers.
 */
object DocumentRows {
    fun build(
        document: ParsedDocument,
        contentMode: ContentMode = ContentMode.MARKDOWN,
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
            appendBlock(document, block, rows, contentMode)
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
        contentMode: ContentMode,
    ) {
        val includeContent = contentMode == ContentMode.MARKDOWN
        when (block) {
            is Heading -> rows.add(HeadingRow(block))
            is Task -> appendItem(block, rows, includeBulletRows = includeContent, includeBulletSelf = true)
            is Bullet -> appendItem(block, rows, includeBulletRows = includeContent, includeBulletSelf = includeContent)
            is Prose -> if (includeContent && block.lines.isNotEmpty()) rows.add(ProseRow(block))
            is CodeFence -> if (includeContent) {
                val lines = codeLines(document, block)
                if (lines.isNotEmpty()) rows.add(CodeRow(block.id, lines, block.info))
            }
            is Comment -> Unit // comments stay hidden by default
            is IndentedCode -> if (includeContent && block.lines.isNotEmpty()) {
                rows.add(CodeRow(block.id, block.lines, ""))
            }
            is BlockQuote -> if (includeContent) rows.add(BlockQuoteRow(block))
            is Table -> if (includeContent) rows.add(TableRow(block))
            is ThematicBreak -> if (includeContent) rows.add(ThematicBreakRow(block))
        }
    }

    private fun appendItem(
        item: ListItem,
        rows: MutableList<DocumentRow>,
        includeBulletRows: Boolean,
        includeBulletSelf: Boolean,
    ) {
        val includeSelf = when (item) {
            is Task -> true
            is Bullet -> includeBulletSelf
        }
        if (includeSelf) {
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
        }
        for (child in item.children) {
            // Nested tasks under a plain bullet stay visible in Todo mode; plain bullets are
            // context only and are omitted there along with their continuations.
            val childIsTask = child is Task
            appendItem(
                child,
                rows,
                includeBulletRows = includeBulletRows,
                includeBulletSelf = includeBulletRows || childIsTask,
            )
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
