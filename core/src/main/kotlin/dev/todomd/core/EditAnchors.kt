package dev.todomd.core

enum class BlockKind { HEADING, TASK, BULLET, PROSE, CODE_FENCE, COMMENT, BLOCK_QUOTE, TABLE, THEMATIC_BREAK, INDENTED_CODE }

/**
 * Conflict-resolution identity of a block: same kind, same heading path, same original raw
 * line text (without EOL). Used to re-apply a pending edit after the file changed on disk.
 */
data class BlockAnchor(
    val kind: BlockKind,
    val sectionPath: List<String>,
    val lineText: String,
)

internal fun blockKindOf(block: Block): BlockKind = when (block) {
    is Heading -> BlockKind.HEADING
    is Task -> BlockKind.TASK
    is Bullet -> BlockKind.BULLET
    is Prose -> BlockKind.PROSE
    is CodeFence -> BlockKind.CODE_FENCE
    is Comment -> BlockKind.COMMENT
    is BlockQuote -> BlockKind.BLOCK_QUOTE
    is Table -> BlockKind.TABLE
    is ThematicBreak -> BlockKind.THEMATIC_BREAK
    is IndentedCode -> BlockKind.INDENTED_CODE
}

internal fun ParsedDocument.computeAnchors(): Map<Int, BlockAnchor> {
    val result = HashMap<Int, BlockAnchor>()
    val headingStack = ArrayDeque<Pair<Int, String>>() // level to raw title

    fun addTree(block: Block, path: List<String>) {
        result[block.id] = BlockAnchor(
            kind = blockKindOf(block),
            sectionPath = path,
            lineText = source.lines[block.startLine].text,
        )
        if (block is ListItem) {
            for (child in block.children) addTree(child, path)
        }
    }

    for (block in blocks) {
        if (block is Heading) {
            while (headingStack.isNotEmpty() && headingStack.last().first >= block.level) {
                headingStack.removeLast()
            }
            val path = headingStack.map { it.second }
            result[block.id] = BlockAnchor(
                kind = BlockKind.HEADING,
                sectionPath = path,
                lineText = source.lines[block.startLine].text,
            )
            headingStack.addLast(block.level to block.title)
        } else {
            addTree(block, headingStack.map { it.second })
        }
    }
    return result
}

/** Anchor identity of [blockId] in this parse, or null when the id does not exist. */
fun ParsedDocument.anchorOf(blockId: Int): BlockAnchor? = computeAnchors()[blockId]

/** Resolve [anchor] in this parse; only a unique match counts, otherwise null. */
fun ParsedDocument.findByAnchor(anchor: BlockAnchor): Block? {
    val anchors = computeAnchors()
    var matchId: Int? = null
    for ((id, candidate) in anchors) {
        if (candidate == anchor) {
            if (matchId != null) return null // ambiguous
            matchId = id
        }
    }
    return matchId?.let { block(it) }
}
