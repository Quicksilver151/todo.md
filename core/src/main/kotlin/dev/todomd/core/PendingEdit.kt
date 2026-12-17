package dev.todomd.core

/**
 * A pending edit bound to a snapshot plus the anchor(s) of its target block(s), so it can be
 * re-applied safely after the file changes underneath.
 *
 * Write contract for callers (DocumentStore, widget):
 * 1. Parse a snapshot from bytes read at time T0 and build the [PendingEdit] against it.
 * 2. Before writing, re-read the current bytes of the document from the URI.
 * 3. Call [applyToFresh] with the freshly read source.
 *    - Identical bytes: the edit applies directly to the snapshot.
 *    - Changed bytes: the fresh source is parsed and each target is re-resolved by its
 *      [BlockAnchor] (same kind, same section path, same original raw line text, unique
 *      match). If every anchor resolves, the edit is applied to the fresh document; if any
 *      anchor is missing or ambiguous the result is [EditFailure.STALE_SNAPSHOT] and nothing
 *      may be written.
 * 4. On [EditResult.Success], write `result.after.render()` to the URI (SAF `"wt"`) and
 *    replace the in-memory snapshot with `result.document`. Never write on failure.
 */
class PendingEdit internal constructor(
    val snapshot: ParsedDocument,
    val description: String,
    private val blockAnchors: List<BlockAnchor?>,
    private val targetIds: List<Int?>,
    private val operation: (ParsedDocument, List<Int?>) -> EditResult,
) {
    /** Anchor of the primary target (null for document-level edits). */
    val anchor: BlockAnchor? get() = blockAnchors.firstOrNull()

    /** Apply without re-reading (the file is assumed unchanged since [snapshot]). */
    fun apply(): EditResult = operation(snapshot, targetIds)

    /**
     * Apply against freshly re-read [freshSource]. See the class KDoc for the write contract.
     */
    fun applyToFresh(freshSource: SourceFile): EditResult {
        if (freshSource.render() == snapshot.source.render()) return apply()
        val freshDoc = MarkdownParser.parse(freshSource)
        if (blockAnchors.isEmpty() || blockAnchors.all { it == null }) {
            return stale()
        }
        val mappedIds = ArrayList<Int?>(blockAnchors.size)
        for (anchor in blockAnchors) {
            if (anchor == null) {
                mappedIds.add(null)
                continue
            }
            val block = freshDoc.findByAnchor(anchor) ?: return stale()
            mappedIds.add(block.id)
        }
        return operation(freshDoc, mappedIds)
    }

    private fun stale(): EditResult.Failure =
        EditResult.Failure(EditFailure.STALE_SNAPSHOT, STALE_MESSAGE)

    companion object {
        const val STALE_MESSAGE = "File changed on disk — refreshed"
    }
}
