package dev.todomd.core

enum class ListMarkerKind { DASH, PLUS, STAR, ORDERED_DOT, ORDERED_PAREN }

data class ListMarker(val raw: String, val kind: ListMarkerKind)

/** A non-list line indented under a list item, belonging to that item's subtree. */
data class Continuation(val line: Int, val text: String, val indentColumns: Int)

/**
 * A parsed block. Blocks are immutable views into [ParsedDocument.source]; nothing here can
 * rewrite the source.
 */
sealed interface Block {
    /** Pre-order index, stable within one parse. */
    val id: Int
    val startLine: Int

    /** Inclusive last line of this block's whole subtree. */
    val endLine: Int

    /** Nesting depth: 0 for top-level blocks and top-level list items. */
    val depth: Int
}

sealed interface ListItem : Block {
    val listMarker: ListMarker

    /** Raw leading whitespace of the marker line. */
    val indent: String

    /** Visual column (tabs = 4) where the list marker starts. */
    val markerColumn: Int

    /** Visual column (tabs = 4) where the item's content starts. */
    val contentColumn: Int

    /** Raw text after the marker (or after `[s] ` for tasks). */
    val textRange: TextRange
    val text: String
    val children: List<ListItem>
    val continuationLines: List<Continuation>
}

data class Heading(
    override val id: Int,
    override val startLine: Int,
    val level: Int,
    val collapsed: Boolean,
    /** Title text only (without markers, collapse flag, or closing hashes). */
    val titleRange: TextRange,
    /** Everything after the heading/collapse prefix to end of line, closing hashes included. */
    val rawTextRange: TextRange,
    val title: String,
) : Block {
    override val endLine: Int get() = startLine
    override val depth: Int get() = 0
}

data class Task(
    override val id: Int,
    override val startLine: Int,
    override val endLine: Int,
    override val depth: Int,
    /** The state character exactly as written in the file (e.g. `x` or `X`, space, `/` …). */
    val state: Char,
    override val listMarker: ListMarker,
    override val indent: String,
    override val markerColumn: Int,
    override val contentColumn: Int,
    /** Range of the whole `[s]` token. */
    val checkboxRange: TextRange,
    /** Range of the single state character between the brackets. */
    val stateRange: TextRange,
    override val textRange: TextRange,
    override val text: String,
    override val children: List<ListItem>,
    override val continuationLines: List<Continuation>,
) : ListItem {
    val stateKind: TaskStateKind get() = TaskStates.kindOf(state)
    val isChecked: Boolean get() = TaskStates.isCheckedChar(state)
}

data class Bullet(
    override val id: Int,
    override val startLine: Int,
    override val endLine: Int,
    override val depth: Int,
    override val listMarker: ListMarker,
    override val indent: String,
    override val markerColumn: Int,
    override val contentColumn: Int,
    override val textRange: TextRange,
    override val text: String,
    override val children: List<ListItem>,
    override val continuationLines: List<Continuation>,
) : ListItem

data class Prose(
    override val id: Int,
    override val startLine: Int,
    override val endLine: Int,
    val lines: List<String>,
) : Block {
    override val depth: Int get() = 0
}

data class CodeFence(
    override val id: Int,
    override val startLine: Int,
    override val endLine: Int,
    val fenceChar: Char,
    val fenceLength: Int,
    val info: String,
    val closed: Boolean,
) : Block {
    override val depth: Int get() = 0
}

data class Comment(
    override val id: Int,
    override val startLine: Int,
    override val endLine: Int,
) : Block {
    override val depth: Int get() = 0
}

/** A blockquote or GitHub/Obsidian callout; lines are stored with the leading `>` removed. */
data class BlockQuote(
    override val id: Int,
    override val startLine: Int,
    override val endLine: Int,
    val lines: List<String>,
    val calloutType: String? = null,
    val calloutTitle: String? = null,
    val foldMarker: Char? = null,
) : Block {
    override val depth: Int get() = 0
    val isCallout: Boolean get() = calloutType != null
}

/** A GFM pipe table; cells are raw trimmed text (inline Markdown is parsed at render time). */
data class Table(
    override val id: Int,
    override val startLine: Int,
    override val endLine: Int,
    val header: List<String>,
    val alignments: List<String>,
    val rows: List<List<String>>,
) : Block {
    override val depth: Int get() = 0
}

/** A 4-space/tab indented code block (lines are stored verbatim after the 4-column indent). */
data class IndentedCode(
    override val id: Int,
    override val startLine: Int,
    override val endLine: Int,
    val lines: List<String>,
) : Block {
    override val depth: Int get() = 0
}

/** A thematic break (`---`, `***`, `___`). */
data class ThematicBreak(
    override val id: Int,
    override val startLine: Int,
) : Block {
    override val endLine: Int get() = startLine
    override val depth: Int get() = 0
}

/**
 * A heading plus everything until the next heading of any level. The preamble before the
 * first heading is always section 0 (the root section, `headingId == null`).
 */
data class Section(
    val index: Int,
    val headingId: Int?,
    val headingLevel: Int?,
    val startLine: Int,
    /** Inclusive last line; `-1` for an empty root section. */
    val endLine: Int,
    /** Top-level content blocks of the section, excluding its heading. */
    val blockIds: List<Int>,
)

/**
 * Read-only result of parsing a [SourceFile]. Every block points at line indices/ranges of
 * the original source.
 */
class ParsedDocument(
    val source: SourceFile,
    /** Top-level blocks in document order; task/bullet children live inside their parent. */
    val blocks: List<Block>,
    val sections: List<Section>,
    /** Checked spelling to use when newly checking an unchecked task. */
    val dominantCheckedChar: Char,
) {
    private val byId: Map<Int, Block> = buildMap {
        fun putTree(block: Block) {
            put(block.id, block)
            if (block is ListItem) {
                for (child in block.children) putTree(child)
            }
        }
        for (block in blocks) putTree(block)
    }

    fun block(id: Int): Block? = byId[id]

    /** All blocks in pre-order, including blocks hidden by collapsed headings. */
    fun allBlocks(): List<Block> = buildList {
        fun addTree(block: Block) {
            add(block)
            if (block is ListItem) for (child in block.children) addTree(child)
        }
        for (block in blocks) addTree(block)
    }

    /**
     * Blocks as the document view should show them, in pre-order: collapsed headings (and
     * everything they hide, including nested headings and tasks) are skipped.
     */
    fun visibleBlocks(): List<Block> {
        val out = ArrayList<Block>()
        var hiddenBelowLevel: Int? = null

        fun addTree(block: Block) {
            out.add(block)
            if (block is ListItem) for (child in block.children) addTree(child)
        }

        for (block in blocks) {
            val hiddenLevel = hiddenBelowLevel
            if (hiddenLevel != null) {
                if (block is Heading && block.level <= hiddenLevel) {
                    hiddenBelowLevel = null
                } else {
                    continue
                }
            }
            addTree(block)
            if (block is Heading && block.collapsed) {
                hiddenBelowLevel = block.level
            }
        }
        return out
    }

    /** Whether [block] is currently hidden by a collapsed heading. */
    fun isHidden(block: Block): Boolean = visibleBlocks().none { it.id == block.id }
}
