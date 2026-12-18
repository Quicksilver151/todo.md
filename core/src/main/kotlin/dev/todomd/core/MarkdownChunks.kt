package dev.todomd.core

/** App-level document presentation mode (PLAN.md §4.6). */
enum class ViewMode { TODO, ALL }

enum class ChunkKind { TODO, CONTENT }

/**
 * A view-only contiguous chunk of the source document. [startLine]..[endLine] is the exact
 * inclusive raw line range covered by the chunk's blocks (blank lines between blocks inside
 * the chunk are included); moving a chunk moves this range byte-for-byte.
 */
data class DocumentChunk(
    val index: Int,
    val key: String,
    val kind: ChunkKind,
    val startLine: Int,
    val endLine: Int,
    val blocks: List<Block>,
) {
    val isTodo: Boolean get() = kind == ChunkKind.TODO
    val isContent: Boolean get() = kind == ChunkKind.CONTENT
}

/**
 * Smart chunk detection (PLAN.md §4.6): todo-relevant runs (headings/tasks and list trees
 * containing tasks) coalesce into todo chunks; other Markdown blocks coalesce into content
 * chunks. Blank lines do not split chunks. Headings always belong to todo chunks.
 */
object MarkdownChunks {
    fun build(doc: ParsedDocument): List<DocumentChunk> {
        val out = ArrayList<DocumentChunk>()
        var curKind: ChunkKind? = null
        var curStart = 0
        var curEnd = 0
        var curBlocks = ArrayList<Block>()

        fun flush() {
            val kind = curKind ?: return
            if (curBlocks.isEmpty()) return
            val key = chunkKey(doc, kind, curStart, curEnd)
            out.add(DocumentChunk(out.size, key, kind, curStart, curEnd, curBlocks.toList()))
            curBlocks = ArrayList()
        }

        for (block in doc.blocks) {
            val kind = classify(block)
            // Headings are a special case: every heading starts a new todo chunk even when
            // immediately preceded by tasks (blank lines only), while following tasks merge
            // into the heading's chunk.
            if (block is Heading && curKind != null) {
                flush()
                curKind = null
            }
            if (curKind == null) {
                curKind = kind
                curStart = block.startLine
                curEnd = block.endLine
                curBlocks.add(block)
            } else if (kind == curKind) {
                curEnd = maxOf(curEnd, block.endLine)
                curBlocks.add(block)
            } else {
                flush()
                curKind = kind
                curStart = block.startLine
                curEnd = block.endLine
                curBlocks.add(block)
            }
        }
        flush()
        return out
    }

    fun classify(block: Block): ChunkKind = when (block) {
        is Heading, is Task -> ChunkKind.TODO
        is Bullet -> if (containsTask(block)) ChunkKind.TODO else ChunkKind.CONTENT
        is Prose, is CodeFence, is IndentedCode, is Comment, is BlockQuote, is Table, is ThematicBreak -> ChunkKind.CONTENT
    }

    private fun containsTask(item: ListItem): Boolean {
        for (child in item.children) {
            if (child is Task || containsTask(child)) return true
        }
        return false
    }

    private fun chunkKey(doc: ParsedDocument, kind: ChunkKind, start: Int, end: Int): String {
        val first = doc.source.lines.getOrNull(start)?.text.orEmpty()
        val last = doc.source.lines.getOrNull(end)?.text.orEmpty()
        return "${kind.name}:$start:${first.hashCode()}:${last.hashCode()}"
    }
}
