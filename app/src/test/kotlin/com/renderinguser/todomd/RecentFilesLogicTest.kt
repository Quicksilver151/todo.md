package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentFilesLogicTest {
    private fun stateWith(count: Int, currentIndex: Int = 0): RecentFilesState {
        val entries = (0 until count).map { RecentFile("content://docs/file$it.md", "file$it.md") }
        return RecentFilesState(entries, entries.getOrNull(currentIndex)?.uri)
    }

    @Test
    fun openPutsFileFirstAndMakesItCurrent() {
        var state = RecentFilesState()
        val update = RecentFilesLogic.open(state, "content://docs/a.md", "a.md")
        assertTrue(update.releasedPermissionsFor.isEmpty())
        state = update.state
        assertEquals(listOf("a.md"), state.entries.map { it.displayName })
        assertEquals("content://docs/a.md", state.currentUri)
        assertEquals("a.md", state.current()!!.displayName)

        val update2 = RecentFilesLogic.open(state, "content://docs/b.md", "b.md")
        state = update2.state
        assertEquals(listOf("b.md", "a.md"), state.entries.map { it.displayName })
        assertEquals("content://docs/b.md", state.currentUri)
        assertTrue(update2.releasedPermissionsFor.isEmpty())
    }

    @Test
    fun openExistingMovesToTopWithoutDuplicating() {
        var state = stateWith(3, currentIndex = 0)
        val existing = state.entries[2]
        val update = RecentFilesLogic.open(state, existing.uri, "renamed.md")
        state = update.state
        assertEquals(3, state.entries.size)
        assertEquals(listOf(existing.uri, "content://docs/file0.md", "content://docs/file1.md"), state.entries.map { it.uri })
        assertEquals("renamed.md", state.entries.first().displayName)
        assertEquals(existing.uri, state.currentUri)
        assertTrue(update.releasedPermissionsFor.isEmpty())
    }

    @Test
    fun blankDisplayNameKeepsPreviousNameOrFallsBackToUri() {
        val existing = RecentFilesLogic.open(RecentFilesState(), "content://docs/a.md", "notes.md").state
        val moved = RecentFilesLogic.open(existing, "content://docs/a.md", "   ")
        assertEquals("notes.md", moved.state.entries.single().displayName)

        val fresh = RecentFilesLogic.open(RecentFilesState(), "content://docs/raw.md", "")
        assertEquals("content://docs/raw.md", fresh.state.entries.single().displayName)
    }

    @Test
    fun openCapsAtTenAndReleasesEvictedPermission() {
        var state = RecentFilesState()
        val uris = (0 until 11).map { "content://docs/f$it.md" }
        for (i in 0 until 10) {
            state = RecentFilesLogic.open(state, uris[i], "f$i.md").state
        }
        assertEquals(10, state.entries.size)
        assertEquals(uris[0], state.entries.last().uri)

        // Opening the 11th keeps 10, evicts the oldest (uris[0]), and releases its permission.
        val update = RecentFilesLogic.open(state, uris[10], "f10.md")
        state = update.state
        assertEquals(10, state.entries.size)
        assertEquals(uris[10], state.entries.first().uri)
        assertEquals(uris[1], state.entries.last().uri)
        assertFalse(state.entries.any { it.uri == uris[0] })
        assertEquals(listOf(uris[0]), update.releasedPermissionsFor)

        // Re-opening an existing entry at capacity evicts nothing.
        val reorder = RecentFilesLogic.open(state, uris[5], "f5.md")
        assertEquals(10, reorder.state.entries.size)
        assertTrue(reorder.releasedPermissionsFor.isEmpty())
        assertEquals(uris[5], reorder.state.entries.first().uri)

        // Re-opening the evicted entry evicts the next oldest (uris[1]).
        val back = RecentFilesLogic.open(state, uris[0], "f0.md")
        assertEquals(listOf(uris[1]), back.releasedPermissionsFor)
        assertEquals(uris[0], back.state.entries.first().uri)
    }

    @Test
    fun selectMovesEntryToTopAndMakesItCurrent() {
        val state = stateWith(3, currentIndex = 0)
        val selected = RecentFilesLogic.select(state, "content://docs/file2.md")!!
        assertEquals("content://docs/file2.md", selected.currentUri)
        assertEquals(
            listOf("content://docs/file2.md", "content://docs/file0.md", "content://docs/file1.md"),
            selected.entries.map { it.uri },
        )
        assertEquals(3, selected.entries.size)
        assertNull(RecentFilesLogic.select(state, "content://docs/missing.md"))
    }

    @Test
    fun forgetRefusesCurrentAndUnknownButReleasesForgottenNonCurrent() {
        val state = stateWith(3, currentIndex = 0)
        assertNull(RecentFilesLogic.forget(state, "content://docs/file0.md")) // current
        assertNull(RecentFilesLogic.forget(state, "content://docs/missing.md"))

        val update = RecentFilesLogic.forget(state, "content://docs/file2.md")!!
        assertEquals(listOf("content://docs/file2.md"), update.releasedPermissionsFor)
        assertEquals(
            listOf("content://docs/file0.md", "content://docs/file1.md"),
            update.state.entries.map { it.uri },
        )
        assertEquals(state.currentUri, update.state.currentUri)
        assertFalse(update.state.entries.any { it.uri == "content://docs/file2.md" })
    }

    @Test
    fun encodeDecodeRoundTripsEmptyAndWeirdStates() {
        val empty = RecentFilesState()
        assertEquals(empty, RecentFilesLogic.decode(RecentFilesLogic.encode(empty)))

        val weird = RecentFilesState(
            entries = listOf(
                RecentFile(
                    "content://docs/My%20Notes/ü.md",
                    "ü notes\twith tab\nand newline 🌍",
                    "/storage/emulated/0/My Notes/ü.md",
                ),
                RecentFile("content://docs/second.md", "“quoted” name", "/somewhere/second.md"),
            ),
            currentUri = "content://docs/My%20Notes/ü.md",
        )
        val encoded = RecentFilesLogic.encode(weird)
        assertEquals(weird, RecentFilesLogic.decode(encoded))
        // Encoding is deterministic and non-empty.
        assertEquals(encoded, RecentFilesLogic.encode(weird))
    }

    @Test
    fun decodeRejectsMalformedInputAndNormalizesWeirdData() {
        assertEquals(RecentFilesState(), RecentFilesLogic.decode(null))
        assertEquals(RecentFilesState(), RecentFilesLogic.decode(""))
        assertEquals(RecentFilesState(), RecentFilesLogic.decode("garbage"))
        assertEquals(RecentFilesState(), RecentFilesLogic.decode("v2\n\n"))
        assertEquals(RecentFilesState(), RecentFilesLogic.decode("v1\n%%%not-base64%%%\n"))
        // Wrong version.
        assertEquals(RecentFilesState(), RecentFilesLogic.decode("v0\n" + RecentFilesLogic.encode(stateWith(1)).substringAfter('\n')))

        // Malformed entry lines are skipped; valid ones survive.
        val valid = RecentFilesLogic.encode(RecentFilesState(listOf(RecentFile("content://a", "a.md")), "content://a"))
        val lines = valid.trimEnd('\n').split('\n').toMutableList()
        lines.add("badline")
        lines.add("also\ttoo-few")
        lines.add("too\tmany\tcolumns\there")
        val decoded = RecentFilesLogic.decode(lines.joinToString("\n"))
        assertEquals(listOf(RecentFile("content://a", "a.md")), decoded.entries)
        assertEquals("content://a", decoded.currentUri)

        // Current URI missing from entries becomes null; >10 entries truncate to 10.
        val many = RecentFilesState((0 until 10).map { RecentFile("content://f$it", "f$it") }, "content://f0")
        val rawMany = RecentFilesLogic.encode(many)
        val withExtra = rawMany + RecentFilesLogic.encode(RecentFilesState(listOf(RecentFile("content://extra", "e")), null)).trimEnd('\n').split('\n').drop(2).joinToString("\n", postfix = "\n")
        val decodedMany = RecentFilesLogic.decode(withExtra)
        assertEquals(10, decodedMany.entries.size)
        assertEquals("content://f0", decodedMany.currentUri)
        assertFalse(decodedMany.entries.any { it.uri == "content://extra" })

        val missingCurrent = RecentFilesLogic.encode(RecentFilesState(listOf(RecentFile("content://a", "a")), null))
            .replaceFirst(Regex("\n\n"), "\n" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString("content://gone".toByteArray()) + "\n")
        val decodedMissing = RecentFilesLogic.decode(missingCurrent)
        assertEquals(1, decodedMissing.entries.size)
        assertNull(decodedMissing.currentUri)
    }

    @Test
    fun openStoresResolvedFullPathAndRefreshesItOnReopen() {
        val uri = "content://com.android.externalstorage.documents/document/primary%3ASync%2Ftodo.md"
        val opened = RecentFilesLogic.open(
            RecentFilesState(),
            uri,
            "todo.md",
            "/storage/emulated/0/Sync/todo.md",
        ).state
        assertEquals("/storage/emulated/0/Sync/todo.md", opened.entries.single().path)

        // Re-opening with a new path updates it; blank name/path keep the previous values.
        val moved = RecentFilesLogic.open(opened, uri, "", "")
        assertEquals("todo.md", moved.state.entries.single().displayName)
        assertEquals("/storage/emulated/0/Sync/todo.md", moved.state.entries.single().path)
        val updated = RecentFilesLogic.open(opened, uri, "renamed.md", "/storage/emulated/0/Sync/renamed.md")
        assertEquals("renamed.md", updated.state.entries.single().displayName)
        assertEquals("/storage/emulated/0/Sync/renamed.md", updated.state.entries.single().path)

        // Opening a brand-new entry without an explicit path derives it from the SAF URI.
        val derived = RecentFilesLogic.open(RecentFilesState(), uri, "todo.md").state
        assertEquals("/storage/emulated/0/Sync/todo.md", derived.entries.single().path)
    }

    @Test
    fun legacyV1HistoryDecodesAndDerivesFullPaths() {
        fun b64(value: String): String =
            java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))
        val uri = "content://com.android.externalstorage.documents/document/primary%3ADocuments%2Ftodo.md"
        val raw = buildString {
            append("v1\n")
            append(b64(uri)).append('\n')
            append(b64(uri)).append('\t').append(b64("todo.md")).append('\n')
        }
        val decoded = RecentFilesLogic.decode(raw)
        assertEquals(listOf(RecentFile(uri, "todo.md", "/storage/emulated/0/Documents/todo.md")), decoded.entries)
        assertEquals(uri, decoded.currentUri)
    }

    @Test
    fun historyEntriesAreCappedAtTenByInvariant() {
        val state = stateWith(10)
        assertEquals(10, state.entries.size)
        try {
            RecentFilesState((0..10).map { RecentFile("u$it", "n$it") })
            throw AssertionError("expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }
}
