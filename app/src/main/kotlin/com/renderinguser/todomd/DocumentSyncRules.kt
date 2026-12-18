package com.renderinguser.todomd

/** Last-modified/size metadata read from a SAF provider (either field may be unavailable). */
internal data class DocumentMetadata(val lastModified: Long?, val size: Long?)

internal enum class PollDecision { SKIP_UNCHANGED, READ_FILE }

/** Pure polling rules for [DocumentStore]: metadata match skips the byte read; anything else reads. */
internal object DocumentSyncRules {
    fun pollDecision(
        hasSnapshot: Boolean,
        cached: DocumentMetadata,
        fresh: DocumentMetadata,
    ): PollDecision {
        if (!hasSnapshot) return PollDecision.READ_FILE
        val cachedModified = cached.lastModified
        val cachedSize = cached.size
        val freshModified = fresh.lastModified
        val freshSize = fresh.size
        if (cachedModified == null || cachedSize == null || freshModified == null || freshSize == null) {
            return PollDecision.READ_FILE // provider lacks metadata -> byte compare fallback
        }
        return if (cachedModified == freshModified && cachedSize == freshSize) {
            PollDecision.SKIP_UNCHANGED
        } else {
            PollDecision.READ_FILE
        }
    }
}
