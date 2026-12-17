package dev.todomd.core

/** A recorded successful edit: [after] is what the document must still contain to undo. */
data class UndoSnapshot(
    val label: String,
    val before: SourceFile,
    val after: SourceFile,
)

/**
 * In-memory bounded undo stack (PLAN.md §5): up to [capacity] (default 20) snapshots for the
 * session. Restoring writes the previous content back through the same precondition check
 * (the current document must still equal the recorded post-edit snapshot).
 */
class UndoStack(val capacity: Int = DEFAULT_CAPACITY) {
    init {
        require(capacity > 0) { "capacity must be positive" }
    }

    private val entries = ArrayDeque<UndoSnapshot>()

    val size: Int get() = entries.size
    val canUndo: Boolean get() = entries.isNotEmpty()

    fun peek(): UndoSnapshot? = entries.lastOrNull()

    fun clear() {
        entries.clear()
    }

    /** Record a successful edit; returns true when a snapshot was pushed. */
    fun record(label: String, result: EditResult): Boolean {
        if (result !is EditResult.Success) return false
        return record(label, result.before, result.after)
    }

    fun record(label: String, before: SourceFile, after: SourceFile): Boolean {
        if (before.render() == after.render()) return false
        entries.addLast(UndoSnapshot(label, before, after))
        while (entries.size > capacity) entries.removeFirst()
        return true
    }

    /**
     * Undo the most recent edit. [currentSource] is the document as it currently exists (read
     * fresh from disk); if it no longer equals the recorded post-edit snapshot the undo is
     * refused with [EditFailure.STALE_SNAPSHOT] (and the entry is kept).
     */
    fun undo(currentSource: SourceFile): EditResult {
        val entry = entries.lastOrNull()
            ?: return EditResult.Failure(EditFailure.NOTHING_TO_UNDO, "Nothing to undo")
        if (currentSource.render() != entry.after.render()) {
            return EditResult.Failure(EditFailure.STALE_SNAPSHOT, PendingEdit.STALE_MESSAGE)
        }
        entries.removeLast()
        val restored = entry.before
        val touched = changedLineIndices(entry.after, restored)
        return EditResult.Success(
            before = entry.after,
            after = restored,
            document = MarkdownParser.parse(restored),
            touchedLines = touched,
            touchedRanges = emptyList(),
        )
    }

    private fun changedLineIndices(before: SourceFile, after: SourceFile): List<Int> {
        val max = maxOf(before.lines.size, after.lines.size)
        val out = ArrayList<Int>()
        for (i in 0 until max) {
            val a = before.lines.getOrNull(i)
            val b = after.lines.getOrNull(i)
            if (a != b) out.add(i)
        }
        return out
    }

    companion object {
        const val DEFAULT_CAPACITY = 20
    }
}
