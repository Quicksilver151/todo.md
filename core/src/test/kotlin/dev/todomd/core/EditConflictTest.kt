package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditConflictTest {
    private fun parse(text: String): ParsedDocument = MarkdownParser.parse(text)

    private fun EditResult.ok(): EditResult.Success =
        this as? EditResult.Success ?: throw AssertionError("Expected success but was $this")

    private fun EditResult.err(): EditResult.Failure =
        this as? EditResult.Failure ?: throw AssertionError("Expected failure but was $this")

    private fun ParsedDocument.task(text: String): Task =
        allBlocks().filterIsInstance<Task>().first { it.text == text }

    private fun ParsedDocument.heading(title: String): Heading =
        allBlocks().filterIsInstance<Heading>().first { it.title == title }

    // ----- anchors ----------------------------------------------------------------------

    @Test
    fun anchorsUseKindSectionPathAndRawLineText() {
        val text = listOf(
            "# A",
            "- [ ] a",
            "## B",
            "- [ ] b",
            "### C",
            "- [ ] c1",
            "### D",
            "- [ ] d1",
            "# E",
            "- [ ] e",
        ).joinToString("\n") + "\n"
        val doc = parse(text)

        assertEquals(BlockAnchor(BlockKind.TASK, listOf("A"), "- [ ] a"), doc.anchorOf(doc.task("a").id))
        assertEquals(BlockAnchor(BlockKind.TASK, listOf("A", "B"), "- [ ] b"), doc.anchorOf(doc.task("b").id))
        // Same level heading (### D) replaces ### C in the ancestor path.
        assertEquals(BlockAnchor(BlockKind.TASK, listOf("A", "B", "D"), "- [ ] d1"), doc.anchorOf(doc.task("d1").id))
        assertEquals(BlockAnchor(BlockKind.TASK, listOf("E"), "- [ ] e"), doc.anchorOf(doc.task("e").id))
        assertEquals(BlockAnchor(BlockKind.HEADING, listOf("A"), "## B"), doc.anchorOf(doc.heading("B").id))
        assertEquals(BlockAnchor(BlockKind.HEADING, emptyList(), "# A"), doc.anchorOf(doc.heading("A").id))
        // Nested items get the same path prefix.
        val nestedDoc = parse("# A\n- [ ] p\n  - [x] c\n")
        assertEquals(BlockAnchor(BlockKind.TASK, listOf("A"), "  - [x] c"), nestedDoc.anchorOf(nestedDoc.task("c").id))
        // Root preamble.
        val rootDoc = parse("preamble\n- [ ] t")
        assertEquals(BlockAnchor(BlockKind.PROSE, emptyList(), "preamble"), rootDoc.anchorOf(rootDoc.blocks[0].id))
        assertEquals(BlockAnchor(BlockKind.TASK, emptyList(), "- [ ] t"), rootDoc.anchorOf(rootDoc.task("t").id))
        assertNull(doc.anchorOf(999))
    }

    @Test
    fun anchorResolutionRequiresAUniqueMatch() {
        val text = "# A\n- [ ] dup\n- [ ] dup\n# B\n- [ ] dup\n"
        val doc = parse(text)
        val anchorA = doc.anchorOf(doc.allBlocks().filterIsInstance<Task>().first().id)!!
        assertEquals(BlockAnchor(BlockKind.TASK, listOf("A"), "- [ ] dup"), anchorA)
        // Two identical tasks in section A -> ambiguous.
        assertNull(doc.findByAnchor(anchorA))
        // Section B's identical line is a different anchor because of its section path.
        val anchorB = BlockAnchor(BlockKind.TASK, listOf("B"), "- [ ] dup")
        val foundB = doc.findByAnchor(anchorB)
        assertNotNull(foundB)
        assertEquals(anchorB, doc.anchorOf(foundB!!.id))
        assertEquals("dup", (foundB as Task).text)
        // No match.
        assertNull(doc.findByAnchor(BlockAnchor(BlockKind.TASK, listOf("A"), "- [ ] nope")))
        assertEquals(foundB, doc.resolveAnchor(anchorB))
    }

    // ----- expected lines / preconditions -----------------------------------------------

    @Test
    fun expectedLinesMatchExactRawLines() {
        val doc = parse("# H\r\n- [ ] a\r\n")
        val expected = doc.expectedLine(1)
        assertEquals(ExpectedLines(1, listOf(RawLine("- [ ] a", "\r\n"))), expected)
        assertTrue(expected.matches(doc.source))
        assertTrue(doc.expectedLines(0, 1).matches(doc.source))

        // Different EOL or text no longer matches.
        assertFalse(expected.matches(SourceFile.fromText("# H\n- [ ] a\n")))
        assertFalse(expected.matches(SourceFile.fromText("# H\r\n- [x] a\r\n")))
        // Out-of-range / shifted lines do not match.
        assertFalse(doc.expectedLine(1).matches(SourceFile.fromText("- [ ] a\r\n")))
        assertFalse(doc.expectedLine(1).matches(SourceFile.EMPTY))
        assertFalse(ExpectedLines(5, listOf(RawLine("x", "\n"))).matches(doc.source))
        assertFalse(ExpectedLines(-1, listOf(RawLine("x", "\n"))).matches(doc.source))
    }

    // ----- PendingEdit conflict handling ------------------------------------------------

    @Test
    fun pendingEditAppliesDirectlyWhenFreshSourceMatches() {
        val doc = parse("# H\n- [ ] a\n")
        val pending = EditEngine.pendingToggle(doc, doc.task("a").id)
        assertEquals(BlockAnchor(BlockKind.TASK, listOf("H"), "- [ ] a"), pending.anchor)

        // An equal fresh source (different object) takes the unchanged path.
        val fresh = SourceFile.fromText("# H\n- [ ] a\n")
        val r = pending.applyToFresh(fresh).ok()
        assertEquals("# H\n- [x] a\n", r.after.render())
        assertEquals(pending.apply().let { (it as EditResult.Success).after.render() }, r.after.render())
    }

    @Test
    fun pendingEditReappliesByAnchorAfterUnrelatedChanges() {
        val snapshot = parse("# H\n- [ ] a\n- [ ] b\n")
        val pending = EditEngine.pendingToggle(snapshot, snapshot.task("a").id)

        // Syncthing added a heading before and another task after.
        val fresh = SourceFile.fromText("intro\n# H\n- [ ] zero\n- [ ] a\n- [ ] b\n- [ ] c\n")
        val r = pending.applyToFresh(fresh).ok()
        assertEquals("intro\n# H\n- [ ] zero\n- [x] a\n- [ ] b\n- [ ] c\n", r.after.render())
        assertEquals('x', r.document.task("a").state)
        assertEquals("- [ ] zero", fresh.lines[2].text)
    }

    @Test
    fun pendingEditReappliesAcrossLineEndingChanges() {
        val snapshot = parse("# H\n- [ ] a\n")
        val pending = EditEngine.pendingSetState(snapshot, snapshot.task("a").id, '/')
        val fresh = SourceFile.fromText("# H\r\n- [ ] a\r\n")
        val r = pending.applyToFresh(fresh).ok()
        assertEquals("# H\r\n- [/] a\r\n", r.after.render())
        assertTrue(r.after.lines.all { it.eol == "\r\n" })
    }

    @Test
    fun pendingEditFailsStaleWhenTargetLineChanged() {
        val snapshot = parse("# H\n- [ ] a\n")
        val pending = EditEngine.pendingToggle(snapshot, snapshot.task("a").id)

        // Someone already checked the same task (the anchor line text no longer exists).
        val fresh = SourceFile.fromText("# H\n- [x] a\n")
        val failure = pending.applyToFresh(fresh).err()
        assertEquals(EditFailure.STALE_SNAPSHOT, failure.reason)
        assertEquals("File changed on disk — refreshed", failure.message)
    }

    @Test
    fun pendingEditFailsStaleWhenAnchorBecomesAmbiguousOrMissing() {
        val snapshot = parse("# H\n- [ ] a\n- [ ] b\n")
        val pending = EditEngine.pendingToggle(snapshot, snapshot.task("a").id)

        // Another identical task line appears in the same section -> ambiguous.
        val duplicated = SourceFile.fromText("# H\n- [ ] a\n- [ ] a\n- [ ] b\n")
        assertEquals(EditFailure.STALE_SNAPSHOT, pending.applyToFresh(duplicated).err().reason)

        // The task was deleted.
        val removed = SourceFile.fromText("# H\n- [ ] b\n")
        assertEquals(EditFailure.STALE_SNAPSHOT, pending.applyToFresh(removed).err().reason)

        // The heading was renamed, changing the section path.
        val renamed = SourceFile.fromText("# Renamed\n- [ ] a\n- [ ] b\n")
        assertEquals(EditFailure.STALE_SNAPSHOT, pending.applyToFresh(renamed).err().reason)
    }

    @Test
    fun pendingEditWorksForAllTargetOperations() {
        val snapshot = parse("# H\n- [ ] a\n- [ ] b\n## Sub\n  - [ ] c\n")
        val fresh = SourceFile.fromText("pre\n# H\n- [ ] a\n- [ ] b\n## Sub\n  - [ ] c\n")

        // setItemText
        val rText = EditEngine.pendingSetItemText(snapshot, snapshot.task("a").id, "A edited").applyToFresh(fresh).ok()
        assertEquals("- [ ] A edited", rText.after.lines[2].text)

        // setState / setCollapsed / editHeading
        val rState = EditEngine.pendingSetState(snapshot, snapshot.task("b").id, '?').applyToFresh(fresh).ok()
        assertEquals("- [?] b", rState.after.lines[3].text)
        val rCollapse = EditEngine.pendingSetCollapsed(snapshot, snapshot.heading("H").id, true).applyToFresh(fresh).ok()
        assertEquals("# > H", rCollapse.after.lines[1].text)
        val rHeading = EditEngine.pendingEditHeading(snapshot, snapshot.heading("Sub").id, title = "Renamed").applyToFresh(fresh).ok()
        assertEquals("## Renamed", rHeading.after.lines[4].text)

        // deleteBlock
        val rDelete = EditEngine.pendingDeleteBlock(snapshot, snapshot.task("a").id).applyToFresh(fresh).ok()
        assertFalse(rDelete.after.render().contains("- [ ] a\n"))

        // moveUp / moveDown / indent / outdent
        val rMoveUp = EditEngine.pendingMoveUp(snapshot, snapshot.task("b").id).applyToFresh(fresh).ok()
        assertEquals(listOf("- [ ] b", "- [ ] a"), rMoveUp.after.lines.subList(2, 4).map { it.text })
        val rMoveDown = EditEngine.pendingMoveDown(snapshot, snapshot.task("a").id).applyToFresh(fresh).ok()
        assertEquals(listOf("- [ ] b", "- [ ] a"), rMoveDown.after.lines.subList(2, 4).map { it.text })
        val rIndent = EditEngine.pendingIndent(snapshot, snapshot.task("b").id).applyToFresh(fresh).ok()
        assertEquals("  - [ ] b", rIndent.after.lines[3].text)
        assertEquals(1, rIndent.document.task("b").depth)
        val rOutdent = EditEngine.pendingOutdent(snapshot, snapshot.task("c").id).applyToFresh(fresh).ok()
        assertEquals("- [ ] c", rOutdent.after.lines[5].text)

        // addTask with anchor
        val rAdd = EditEngine.pendingAddTask(snapshot, snapshot.task("a").id, "new").applyToFresh(fresh).ok()
        assertEquals("- [ ] new", rAdd.after.lines[3].text)

        // reorder with two anchors (fresh change is before both)
        val rReorder = EditEngine.pendingReorder(snapshot, snapshot.task("b").id, DropPosition.Before(snapshot.task("a").id))
            .applyToFresh(fresh).ok()
        assertEquals(
            listOf("# H", "- [ ] b", "- [ ] a", "## Sub", "  - [ ] c"),
            rReorder.after.lines.drop(1).take(5).map { it.text },
        )
    }

    @Test
    fun pendingAddHeadingReanchorsToSectionHeading() {
        val snapshot = parse("# A\n- [ ] a\n# B\n- [ ] b\n")
        // Add a heading after section A (index 1, headingId of # A).
        val pending = EditEngine.pendingAddHeading(snapshot, 1, 2, "New")
        assertEquals(BlockAnchor(BlockKind.HEADING, emptyList(), "# A"), pending.anchor)

        // Fresh file gained a new top heading before A; the anchor still finds A uniquely.
        val fresh = SourceFile.fromText("# Top\n\n# A\n- [ ] a\n# B\n- [ ] b\n")
        val r = pending.applyToFresh(fresh).ok()
        assertEquals("# Top\n\n# A\n- [ ] a\n\n## New\n\n# B\n- [ ] b\n", r.after.render())
    }

    @Test
    fun pendingDocumentLevelEditsGoStaleWhenFileChanged() {
        val snapshot = parse("# A\n- [ ] a\n")
        val addTask = EditEngine.pendingAddTask(snapshot, null, "b")
        val addHeading = EditEngine.pendingAddHeading(snapshot, null, 1, "B")
        val addRootHeading = EditEngine.pendingAddHeading(snapshot, 0, 1, "B")
        val fresh = SourceFile.fromText("# A\n- [ ] a\n- [ ] changed\n")

        assertEquals(EditFailure.STALE_SNAPSHOT, addTask.applyToFresh(fresh).err().reason)
        assertEquals(EditFailure.STALE_SNAPSHOT, addHeading.applyToFresh(fresh).err().reason)
        assertEquals(EditFailure.STALE_SNAPSHOT, addRootHeading.applyToFresh(fresh).err().reason)

        // Unchanged source still works.
        assertTrue(addTask.applyToFresh(SourceFile.fromText("# A\n- [ ] a\n")) is EditResult.Success)
        assertTrue(addHeading.applyToFresh(SourceFile.fromText("# A\n- [ ] a\n")) is EditResult.Success)
    }

    @Test
    fun pendingWithMissingTargetFailsNotFoundOnSnapshot() {
        val snapshot = parse("# A\n- [ ] a\n")
        assertEquals(
            EditFailure.BLOCK_NOT_FOUND,
            EditEngine.pendingToggle(snapshot, 999).apply().err().reason,
        )
    }

    // ----- undo stack -------------------------------------------------------------------

    @Test
    fun undoRestoresExactPreviousBytes() {
        val original = parse("# H\n- [ ] a\n- [x] b\n")
        val edit = EditEngine.toggle(original, original.task("a").id).ok()
        val stack = UndoStack()
        assertTrue(stack.record("Toggle", edit))
        assertEquals(1, stack.size)
        assertTrue(stack.canUndo)
        assertEquals("Toggle", stack.peek()!!.label)

        // Undo with the current (post-edit) source succeeds and restores exact bytes.
        val undone = stack.undo(edit.after).ok()
        assertEquals(original.source.render(), undone.after.render())
        val restoredA = undone.document.task("a")
        assertEquals("a", restoredA.text)
        assertEquals(' ', restoredA.state)
        assertFalse(stack.canUndo)
        assertEquals(0, stack.size)

        // Nothing left to undo.
        assertEquals(EditFailure.NOTHING_TO_UNDO, stack.undo(undone.after).err().reason)
    }

    @Test
    fun undoRefusesStaleCurrentSourceAndKeepsEntry() {
        val original = parse("- [ ] a\n")
        val edit = EditEngine.toggle(original, original.task("a").id).ok()
        val stack = UndoStack()
        stack.record("Toggle", edit)

        // File changed again on disk: current no longer matches the recorded post-edit state.
        val changed = SourceFile.fromText("- [x] a\n- [ ] newer\n")
        val stale = stack.undo(changed).err()
        assertEquals(EditFailure.STALE_SNAPSHOT, stale.reason)
        assertEquals(1, stack.size) // entry kept

        // Once the current source matches again, undo works.
        assertEquals(original.source.render(), stack.undo(edit.after).ok().after.render())
    }

    @Test
    fun undoStackIsBoundedToCapacity() {
        val stack = UndoStack(capacity = 3)
        var doc = parse("")
        for (i in 1..5) {
            val edit = EditEngine.addTask(doc, null, "task$i").ok()
            assertTrue(stack.record("Add $i", edit))
            doc = edit.document
            if (i >= 3) assertEquals(3, stack.size)
        }
        assertEquals("Add 5", stack.peek()!!.label)
        // Undo three times: reaches the state after the 2nd edit (oldest two snapshots dropped).
        var current = doc.source
        val labels = ArrayList<String>()
        repeat(3) {
            val entry = stack.peek()!!
            labels.add(entry.label)
            current = stack.undo(current).ok().after
        }
        assertEquals(listOf("Add 5", "Add 4", "Add 3"), labels)
        assertEquals("- [ ] task1\n- [ ] task2", current.render())
        assertFalse(stack.canUndo)
        assertEquals(EditFailure.NOTHING_TO_UNDO, stack.undo(current).err().reason)
    }

    @Test
    fun undoStackIgnoresFailuresAndNoOps() {
        val doc = parse("- [ ] a\n")
        val stack = UndoStack()
        assertFalse(stack.record("fail", EditResult.Failure(EditFailure.NO_CHANGE, "x")))
        assertFalse(stack.record("same", doc.source, SourceFile.fromText(doc.source.render())))
        assertEquals(0, stack.size)
        assertFalse(stack.canUndo)

        val edit = EditEngine.toggle(doc, doc.task("a").id).ok()
        assertTrue(stack.record("Toggle", edit))
        stack.clear()
        assertEquals(0, stack.size)
    }
}
