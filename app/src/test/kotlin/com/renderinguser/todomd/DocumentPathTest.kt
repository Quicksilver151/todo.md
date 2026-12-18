package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentPathTest {
    @Test
    fun resolvesPrimaryExternalStorageDocuments() {
        assertEquals(
            "/storage/emulated/0/Documents/todo.md",
            DocumentPath.forUri("content://com.android.externalstorage.documents/document/primary%3ADocuments%2Ftodo.md"),
        )
        assertEquals(
            "/storage/emulated/0/Sync/my notes/ü.md",
            DocumentPath.forUri(
                "content://com.android.externalstorage.documents/tree/primary%3ASync/document/primary%3ASync%2Fmy%20notes%2F%C3%BC.md",
            ),
        )
        assertEquals(
            "/storage/emulated/0",
            DocumentPath.forUri("content://com.android.externalstorage.documents/document/primary%3A"),
        )
    }

    @Test
    fun resolvesRemovableVolumeExternalStorageDocuments() {
        assertEquals(
            "/storage/1A2B-3C4D/Notes/a.md",
            DocumentPath.forUri("content://com.android.externalstorage.documents/document/1A2B-3C4D%3ANotes%2Fa.md"),
        )
    }

    @Test
    fun resolvesRawDocumentIdsFromExternalStorageAndDownloads() {
        assertEquals(
            "/storage/emulated/0/Download/todo.md",
            DocumentPath.forUri(
                "content://com.android.externalstorage.documents/document/raw%3A%2Fstorage%2Femulated%2F0%2FDownload%2Ftodo.md",
            ),
        )
        assertEquals(
            "/storage/emulated/0/Download/todo.md",
            DocumentPath.forUri(
                "content://com.android.providers.downloads.documents/document/raw%3A%2Fstorage%2Femulated%2F0%2FDownload%2Ftodo.md",
            ),
        )
    }

    @Test
    fun genericProvidersFallBackToDecodedUriOrAbsoluteDocumentId() {
        assertEquals(
            "content://com.example.provider/document/abc 123",
            DocumentPath.forUri("content://com.example.provider/document/abc%20123"),
        )
        assertEquals(
            "content://com.example.app/notes/my note.md",
            DocumentPath.forUri("content://com.example.app/notes/my%20note.md"),
        )
        assertEquals(
            "/mnt/data/file.md",
            DocumentPath.forUri("content://com.example.provider/document/%2Fmnt%2Fdata%2Ffile.md"),
        )
    }

    @Test
    fun stripsQueryAndFragmentBeforeResolving() {
        assertEquals(
            "/storage/emulated/0/Documents/todo.md",
            DocumentPath.forUri(
                "content://com.android.externalstorage.documents/document/primary%3ADocuments%2Ftodo.md?foo=bar#frag",
            ),
        )
    }
}
