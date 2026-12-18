package com.renderinguser.todomd

import dev.todomd.core.BlockQuote
import dev.todomd.core.Bullet
import dev.todomd.core.ChunkKind
import dev.todomd.core.CodeFence
import dev.todomd.core.Comment
import dev.todomd.core.Continuation
import dev.todomd.core.DocumentChunk
import dev.todomd.core.Heading
import dev.todomd.core.IndentedCode
import dev.todomd.core.ListItem
import dev.todomd.core.MarkdownChunks
import dev.todomd.core.ParsedDocument
import dev.todomd.core.Prose
import dev.todomd.core.Table
import dev.todomd.core.Task
import dev.todomd.core.ThematicBreak
import dev.todomd.core.ViewMode

/** One visual row in the document view. */
sealed interface DocumentRow {
    val blockId: Int
    val depth: Int
    val chunkKey: String? get() = null
}

data class HeadingRow(
    val heading: Heading,
    override val chunkKey: String? = null,
) : DocumentRow {
    override val blockId: Int get() = heading.id
    override val depth: Int get() = 0
}

data class TaskRow(
    val task: Task,
    override val chunkKey: String? = null,
) : DocumentRow {
    override val blockId: Int get() = task.id
    override val depth: Int get() = task.depth
}

data class BulletRow(
    val bullet: Bullet,
    override val chunkKey: String? = null,
) : DocumentRow {
    override val blockId: Int get() = bullet.id
    override val depth: Int get() = bullet.depth
}

data class ContinuationRow(
    override val blockId: Int,
    val ownerId: Int,
    val lineIndex: Int,
    val text: String,
    override val depth: Int,
    override val chunkKey: String? = null,
) : DocumentRow

data class ProseRow(
    val prose: Prose,
    override val chunkKey: String? = null,
) : DocumentRow {
    override val blockId: Int get() = prose.id
    override val depth: Int get() = 0
}

data class CodeRow(
    override val blockId: Int,
    val lines: List<String>,
    val info: String = "",
    override val chunkKey: String? = null,
) : DocumentRow {
    override val depth: Int get() = 0
}

data class TableRow(
    val table: Table,
    override val chunkKey: String? = null,
) : DocumentRow {
    override val blockId: Int get() = table.id
    override val depth: Int get() = 0
}

data class BlockQuoteRow(
    val quote: BlockQuote,
    override val chunkKey: String? = null,
) : DocumentRow {
    override val blockId: Int get() = quote.id
    override val depth: Int get() = 0
}

data class ThematicBreakRow(
    val rule: ThematicBreak,
    override val chunkKey: String? = null,
) : DocumentRow {
    override val blockId: Int get() = rule.id
    override val depth: Int get() = 0
}

/** Header stub for a content chunk card in All view (tap toggles view-only collapse). */
data class ContentCardHeaderRow(
    override val chunkKey: String,
    val chunkIndex: Int,
    val chunkKind: ChunkKind,
    val title: String,
    val subtitle: String,
    val collapsed: Boolean,
) : DocumentRow {
    override val blockId: Int get() = -(chunkIndex + 1) - 1_000_000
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

    /**
     * Flatten for the chosen app view mode (PLAN.md §4.6): Todo view emits only todo chunks
     * as flat headings/tasks; All view emits every chunk in order, adding a
     * [ContentCardHeaderRow] for content chunks and skipping their inner rows when collapsed.
     */
    fun buildChunked(
        document: ParsedDocument,
        viewMode: ViewMode,
        collapsedContentKeys: Set<String> = emptySet(),
        forceCollapsedHeadingLevel: Int? = null,
        forceCollapsedHeadingId: Int? = null,
    ): List<DocumentRow> {
        val rows = ArrayList<DocumentRow>()
        val chunks = MarkdownChunks.build(document)
        var hiddenBelowLevel: Int? = null
        for (chunk in chunks) {
            val visible = ArrayList<dev.todomd.core.Block>()
            for (block in chunk.blocks) {
                val hidden = hiddenBelowLevel
                if (hidden != null) {
                    if (block is Heading && block.level <= hidden) {
                        hiddenBelowLevel = null
                    } else {
                        continue
                    }
                }
                visible.add(block)
                if (block is Heading && (
                        block.collapsed ||
                            block.level == forceCollapsedHeadingLevel ||
                            block.id == forceCollapsedHeadingId
                        )
                ) {
                    hiddenBelowLevel = block.level
                }
            }
            if (visible.isEmpty()) continue
            if (viewMode == ViewMode.TODO && chunk.kind == ChunkKind.CONTENT) continue
            if (viewMode == ViewMode.ALL && chunk.kind == ChunkKind.CONTENT) {
                val collapsed = chunk.key in collapsedContentKeys
                val (title, subtitle) = contentCardLabel(document, chunk)
                rows.add(
                    ContentCardHeaderRow(
                        chunkKey = chunk.key,
                        chunkIndex = chunk.index,
                        chunkKind = chunk.kind,
                        title = title,
                        subtitle = subtitle,
                        collapsed = collapsed,
                    ),
                )
                if (collapsed) continue
            }
            for (block in visible) {
                appendBlock(document, block, rows, chunk.key, includeBulletRows = viewMode != ViewMode.TODO)
            }
        }
        return rows
    }

    private fun contentCardLabel(document: ParsedDocument, chunk: DocumentChunk): Pair<String, String> {
        val lines = document.source.lines
        val firstLine = (chunk.startLine..chunk.endLine)
            .mapNotNull { lines.getOrNull(it)?.text?.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: "Content"
        val preview = if (firstLine.length > 60) firstLine.take(59) + "…" else firstLine
        val count = chunk.blocks.sumOf { b ->
            when (b) {
                is Prose -> b.lines.size
                is CodeFence -> (b.endLine - b.startLine + 1)
                is IndentedCode -> b.lines.size
                is Table -> 1
                is BlockQuote -> b.lines.size
                else -> 1
            }
        }.coerceAtLeast(1)
        return preview to "$count lines"
    }

    private fun appendBlock(
        document: ParsedDocument,
        block: dev.todomd.core.Block,
        rows: MutableList<DocumentRow>,
        chunkKey: String? = null,
        includeBulletRows: Boolean = true,
    ) {
        when (block) {
            is Heading -> rows.add(HeadingRow(block, chunkKey))
            is Task -> appendItem(block, rows, chunkKey, includeBulletRows)
            is Bullet -> appendItem(block, rows, chunkKey, includeBulletRows)
            is Prose -> if (block.lines.isNotEmpty()) rows.add(ProseRow(block, chunkKey))
            is CodeFence -> {
                val lines = codeLines(document, block)
                if (lines.isNotEmpty()) rows.add(CodeRow(block.id, lines, block.info, chunkKey))
            }
            is Comment -> Unit // comments stay hidden by default
            is IndentedCode -> if (block.lines.isNotEmpty()) {
                rows.add(CodeRow(block.id, block.lines, "", chunkKey))
            }
            is BlockQuote -> rows.add(BlockQuoteRow(block, chunkKey))
            is Table -> rows.add(TableRow(block, chunkKey))
            is ThematicBreak -> rows.add(ThematicBreakRow(block, chunkKey))
        }
    }

    private fun appendItem(
        item: ListItem,
        rows: MutableList<DocumentRow>,
        chunkKey: String? = null,
        includeBulletRows: Boolean = true,
    ) {
        val includeSelf = item !is Bullet || includeBulletRows
        if (includeSelf) {
            when (item) {
                is Task -> rows.add(TaskRow(item, chunkKey))
                is Bullet -> rows.add(BulletRow(item, chunkKey))
            }
            for (continuation in item.continuationLines) {
                rows.add(
                    ContinuationRow(
                        blockId = item.id,
                        ownerId = item.id,
                        lineIndex = continuation.line,
                        text = continuation.text,
                        depth = (item.depth + 1).coerceAtMost(MAX_VISUAL_DEPTH),
                        chunkKey = chunkKey,
                    ),
                )
            }
        }
        for (child in item.children) {
            appendItem(child, rows, chunkKey, includeBulletRows)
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
