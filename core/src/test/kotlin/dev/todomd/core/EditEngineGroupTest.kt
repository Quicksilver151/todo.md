package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditEngineGroupTest {
    private fun taskIds(doc: ParsedDocument): List<Int> = doc.blocks.filterIsInstance<Task>().map { it.id }

    @Test
    fun moveSelectedGroupUpOneMatchesOwnerExample() {
        val original = "- [ ] a\n- [ ] b\n- [ ] c\n- [ ] d\n"
        val doc = MarkdownParser.parse(original)
        val ids = taskIds(doc)
        val result = EditEngine.moveTaskGroup(doc, listOf(ids[1], ids[3]), DropPosition.Before(ids[0]))
        assertTrue(result is EditResult.Success)
        val success = result as EditResult.Success
        assertEquals("- [ ] b\n- [ ] d\n- [ ] a\n- [ ] c\n", success.after.render())
        // Only reordered lines; no task text/state changed.
        assertEquals(listOf("a", "b", "c", "d"), doc.blocks.filterIsInstance<Task>().map { it.text })
    }

    @Test
    fun moveGroupPreservesBytesAndNoOpOriginalSlot() {
        val original = "# H\n\n- [ ] a\n- [ ] b\n- [ ] c\n- [ ] d\n"
        val doc = MarkdownParser.parse(original)
        val ids = taskIds(doc)
        val moved = EditEngine.moveTaskGroup(doc, listOf(ids[1], ids[3]), DropPosition.Before(ids[0])) as EditResult.Success
        assertEquals("# H\n\n- [ ] b\n- [ ] d\n- [ ] a\n- [ ] c\n", moved.after.render())
        // Move the float block b,d after a -> a,b,d,c (group stays contiguous in original order).
        val doc2 = MarkdownParser.parse(moved.after.render())
        val ids2 = taskIds(doc2)
        val back = EditEngine.moveTaskGroup(doc2, listOf(ids2[0], ids2[1]), DropPosition.After(ids2[2])) as EditResult.Success
        assertEquals("# H\n\n- [ ] a\n- [ ] b\n- [ ] d\n- [ ] c\n", back.after.render())
        // Already immediately before the target (a,b selected, target c) is a NO_CHANGE failure.
        val noop = EditEngine.moveTaskGroup(doc, listOf(ids[0], ids[1]), DropPosition.Before(ids[2]))
        assertTrue(noop is EditResult.Failure)
        assertEquals(EditFailure.NO_CHANGE, (noop as EditResult.Failure).reason)
        // Dropping onto itself is refused.
        val self = EditEngine.moveTaskGroup(doc, listOf(ids[1], ids[3]), DropPosition.After(ids[1]))
        assertEquals(EditFailure.INVALID_DROP_TARGET, (self as EditResult.Failure).reason)
    }

    @Test
    fun selectedAncestorCoversDescendantOnce() {
        val original = "- [ ] a\n  - [ ] child\n- [ ] b\n"
        val doc = MarkdownParser.parse(original)
        val tasks = doc.blocks.filterIsInstance<Task>()
        val a = tasks[0]
        val child = tasks[0].children.filterIsInstance<Task>().first()
        val b = tasks[1]
        val del = EditEngine.deleteTasks(doc, listOf(a.id, child.id)) as EditResult.Success
        assertEquals("- [ ] b\n", del.after.render())
        val indentDoc = MarkdownParser.parse("- [ ] a\n- [ ] b\n  - [ ] c\n")
        val t = indentDoc.blocks.filterIsInstance<Task>()
        // Selecting b and its child c: child is covered by b's subtree once, not double-indented.
        val res = EditEngine.indentTasks(indentDoc, listOf(t[1].id, t[1].children[0].id)) as EditResult.Success
        assertEquals("- [ ] a\n  - [ ] b\n    - [ ] c\n", res.after.render())
    }

    @Test
    fun groupStateDeleteIndentOutdentAreAtomicAndSurgical() {
        val original = "# H\n- [ ] a\n- [ ] b\n  - [ ] child\n- [x] c\n"
        val doc = MarkdownParser.parse(original)
        val tasks = doc.blocks.filterIsInstance<Task>()
        val a = tasks[0]; val b = tasks[1]; val c = tasks[2]
        val state = EditEngine.setTasksState(doc, listOf(a.id, b.id), '!') as EditResult.Success
        assertTrue(state.after.render().contains("- [!] a\n- [!] b\n  - [ ] child\n- [x] c\n"))
        assertEquals(listOf(1, 2), state.touchedLines)

        val doc2 = MarkdownParser.parse(state.after.render())
        val tasks2 = doc2.blocks.filterIsInstance<Task>()
        val b2 = tasks2[1]
        val ind = EditEngine.indentTasks(doc2, listOf(b2.id)) as EditResult.Success
        assertEquals("# H\n- [!] a\n  - [!] b\n    - [ ] child\n- [x] c\n", ind.after.render())
        val out = EditEngine.outdentTasks(ind.document, listOf(b2.id)) as EditResult.Success
        assertEquals(state.after.render(), out.after.render())

        val del = EditEngine.deleteTasks(doc, listOf(a.id, c.id)) as EditResult.Success
        assertEquals("# H\n- [ ] b\n  - [ ] child\n", del.after.render())
    }

    @Test
    fun remapMovedGroupSelectionPreservesSelectedTasksAndDescendants() {
        val original = "- [ ] a\n- [ ] b\n- [ ] c\n- [ ] d\n"
        val doc = MarkdownParser.parse(original)
        val ids = taskIds(doc)
        val selected = listOf(ids[1], ids[3])
        val moved = EditEngine.moveTaskGroup(doc, selected, DropPosition.Before(ids[0])) as EditResult.Success
        val remapped = EditEngine.remapMovedTaskGroupSelection(
            doc, moved.document, selected, DropPosition.Before(ids[0]),
        )
        val remappedTasks = remapped.map { moved.document.block(it) as Task }.sortedBy { it.startLine }
        assertEquals(listOf("b", "d"), remappedTasks.map { it.text })
        assertEquals(setOf(0, 1), remapped)

        // Selected ancestor + selected descendant both stay selected after the group move.
        val nested = MarkdownParser.parse("- [ ] a\n- [ ] parent\n  - [ ] child\n- [ ] b\n")
        val tasks = nested.blocks.filterIsInstance<Task>()
        val parent = tasks[1]
        val child = parent.children.filterIsInstance<Task>().first()
        val nestedSelection = listOf(parent.id, child.id)
        val nestedMoved = EditEngine.moveTaskGroup(
            nested, nestedSelection, DropPosition.After(tasks[2].id),
        ) as EditResult.Success
        val nestedRemapped = EditEngine.remapMovedTaskGroupSelection(
            nested, nestedMoved.document, nestedSelection, DropPosition.After(tasks[2].id),
        )
        val remappedTexts = nestedRemapped
            .map { nestedMoved.document.block(it) as Task }
            .sortedBy { it.startLine }
            .map { it.text }
        assertEquals(listOf("parent", "child"), remappedTexts)
    }

    @Test
    fun pendingGroupMoveResolvesAnchorsAndRejectsStale() {
        val original = "- [ ] a\n- [ ] b\n- [ ] c\n- [ ] d\n"
        val doc = MarkdownParser.parse(original)
        val ids = taskIds(doc)
        val pending = EditEngine.pendingMoveTaskGroup(doc, listOf(ids[1], ids[3]), ids[0], after = false)
        val same = pending.applyToFresh(SourceFile.fromText(original)) as EditResult.Success
        assertEquals("- [ ] b\n- [ ] d\n- [ ] a\n- [ ] c\n", same.after.render())
        // If target task text changed underneath, anchor no longer resolves -> stale snapshot.
        val changed = "- [ ] a edited\n- [ ] b\n- [ ] c\n- [ ] d\n"
        val stale = pending.applyToFresh(SourceFile.fromText(changed))
        assertTrue(stale is EditResult.Failure)
        assertEquals(EditFailure.STALE_SNAPSHOT, (stale as EditResult.Failure).reason)
    }
}
