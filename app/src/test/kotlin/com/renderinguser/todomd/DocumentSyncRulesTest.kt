package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentSyncRulesTest {
    private val meta = DocumentMetadata(lastModified = 1_700_000_000_000L, size = 512L)

    @Test
    fun noSnapshotAlwaysReadsFile() {
        assertEquals(
            PollDecision.READ_FILE,
            DocumentSyncRules.pollDecision(false, meta, meta),
        )
    }

    @Test
    fun matchingMetadataSkipsByteRead() {
        assertEquals(
            PollDecision.SKIP_UNCHANGED,
            DocumentSyncRules.pollDecision(true, meta, meta.copy()),
        )
    }

    @Test
    fun changedModifiedTimeOrSizeReadsFile() {
        assertEquals(
            PollDecision.READ_FILE,
            DocumentSyncRules.pollDecision(true, meta, meta.copy(lastModified = meta.lastModified!! + 1)),
        )
        assertEquals(
            PollDecision.READ_FILE,
            DocumentSyncRules.pollDecision(true, meta, meta.copy(size = meta.size!! + 1)),
        )
    }

    @Test
    fun missingMetadataFallsBackToByteCompare() {
        assertEquals(
            PollDecision.READ_FILE,
            DocumentSyncRules.pollDecision(true, DocumentMetadata(null, 512L), meta),
        )
        assertEquals(
            PollDecision.READ_FILE,
            DocumentSyncRules.pollDecision(true, meta, DocumentMetadata(meta.lastModified, null)),
        )
        assertEquals(
            PollDecision.READ_FILE,
            DocumentSyncRules.pollDecision(
                true,
                DocumentMetadata(null, null),
                DocumentMetadata(null, null),
            ),
        )
    }
}
