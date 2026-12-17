package dev.todomd.core

enum class EditFailure {
    NO_CHANGE,
    BLOCK_NOT_FOUND,
    WRONG_BLOCK_TYPE,
    PROTECTED_BLOCK,
    INVALID_STATE,
    INVALID_LEVEL,
    INVALID_TEXT,
    INVALID_ANCHOR,
    INVALID_SECTION,
    INVALID_INDENT,
    NO_SIBLING,
    CROSS_SECTION,
    INVALID_DROP_TARGET,
    STALE_SNAPSHOT,
    NOTHING_TO_UNDO,
}

/**
 * Result of a surgical edit operation.
 *
 * [Success.before] and [Success.after] are the exact source snapshots; [Success.document] is
 * `after` parsed. [Success.touchedLines] lists original line indices that were replaced,
 * removed or (for pure insertions) the original index at which new lines were inserted
 * (`lines.size` for an append). [Success.touchedRanges] holds the half-open character ranges
 * on original lines that were replaced or removed (an empty range is an insertion point);
 * it is empty for pure line insertions/deletions/moves.
 */
sealed interface EditResult {
    data class Success(
        val before: SourceFile,
        val after: SourceFile,
        val document: ParsedDocument,
        val touchedLines: List<Int> = emptyList(),
        val touchedRanges: List<TextRange> = emptyList(),
    ) : EditResult {
        val changed: Boolean get() = before.render() != after.render()
    }

    data class Failure(
        val reason: EditFailure,
        val message: String,
    ) : EditResult
}

/** The exact raw lines a block expects at [startLine] in the source it was parsed from. */
data class ExpectedLines(
    val startLine: Int,
    val lines: List<RawLine>,
) {
    val endLine: Int get() = startLine + lines.size - 1

    fun matches(source: SourceFile): Boolean {
        if (startLine < 0 || startLine + lines.size > source.lines.size) return false
        for (i in lines.indices) {
            if (source.lines[startLine + i] != lines[i]) return false
        }
        return true
    }
}

/** Exact snapshot expectation for the lines [startLine]..[endLineInclusive]. */
fun ParsedDocument.expectedLines(startLine: Int, endLineInclusive: Int): ExpectedLines {
    require(startLine >= 0) { "startLine must be >= 0" }
    require(endLineInclusive >= startLine) { "endLine must be >= startLine" }
    require(endLineInclusive < source.lines.size) { "endLine out of range" }
    return ExpectedLines(startLine, source.lines.subList(startLine, endLineInclusive + 1).toList())
}

/** Exact snapshot expectation for a single line. */
fun ParsedDocument.expectedLine(line: Int): ExpectedLines = expectedLines(line, line)

/**
 * Parse a potentially modified source and resolve [anchor] to a unique block. Returns null
 * when no block or more than one block matches.
 */
fun ParsedDocument.resolveAnchor(anchor: BlockAnchor): Block? = findByAnchor(anchor)
