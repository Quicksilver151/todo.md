package com.renderinguser.tomd

import dev.todomd.core.DropPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditGestureLogicTest {
    @Test
    fun swipeThresholdUsesWidthFractionOr96dpCap() {
        // Wide phone: 35% of 1000px = 350px, 96dp at density 1 = 96px -> first reached is 96px.
        assertEquals(96f, EditGestureLogic.swipeDeleteThresholdPx(1000, 1f), 0.01f)
        assertFalse(EditGestureLogic.shouldSwipeDelete(-95f, 1000, 1f))
        assertTrue(EditGestureLogic.shouldSwipeDelete(-96f, 1000, 1f))
        assertFalse(EditGestureLogic.shouldSwipeDelete(120f, 1000, 1f))
        // Narrow view: 35% of 200px = 70px < 96dp, so 70px triggers.
        assertEquals(70f, EditGestureLogic.swipeDeleteThresholdPx(200, 1f), 0.01f)
        assertFalse(EditGestureLogic.shouldSwipeDelete(-69f, 200, 1f))
        assertTrue(EditGestureLogic.shouldSwipeDelete(-70f, 200, 1f))
        // Density scales the dp-side threshold.
        assertEquals(192f, EditGestureLogic.swipeDeleteThresholdPx(2000, 2f), 0.01f)
        // Degenerate dimensions never trigger a delete.
        assertEquals(0f, EditGestureLogic.swipeDeleteThresholdPx(0, 1f), 0.01f)
        assertFalse(EditGestureLogic.shouldSwipeDelete(-10f, 0, 1f))
    }

    @Test
    fun swipeAlphaFadesWithDistanceAndClamps() {
        assertEquals(255, EditGestureLogic.swipeAlpha(0f, 1000))
        assertEquals(255, EditGestureLogic.swipeAlpha(20f, 1000))
        val mid = EditGestureLogic.swipeAlpha(-350f, 1000)
        assertTrue(mid in 61..254)
        assertTrue(mid < 255)
        assertTrue(EditGestureLogic.swipeAlpha(-900f, 1000) >= 60)
    }

    private fun row(
        id: Int,
        kind: GestureRowKind,
        start: Int,
        end: Int,
        section: Int,
        indent: Float,
        top: Float,
        bottom: Float,
    ) = GestureRow(id, kind, start, end, section, 0, indent, top, bottom)

    private val rows = listOf(
        row(1, GestureRowKind.TASK, 0, 1, 1, 0f, 0f, 40f),      // A (child line 1)
        row(2, GestureRowKind.TASK, 1, 1, 1, 18f, 40f, 80f),    // A1
        row(3, GestureRowKind.TASK, 2, 2, 1, 0f, 80f, 120f),    // B
        row(4, GestureRowKind.TASK, 3, 3, 1, 0f, 120f, 160f),   // C
        row(5, GestureRowKind.BULLET, 4, 4, 1, 0f, 160f, 200f), // D bullet
        row(6, GestureRowKind.TASK, 5, 5, 2, 0f, 200f, 240f),   // E next section
    )

    @Test
    fun dropBeforeAndAfterByVerticalPosition() {
        val before = EditGestureLogic.resolveDropTarget(
            rows, draggedBlockId = 4, draggedStartLine = 3, draggedEndLine = 3,
            draggedSectionIndex = 1, dragCenterY = 10f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(1, before.targetBlockId)
        assertEquals(DropPosition.Before(1), before.position)
        assertEquals(0f, before.indicatorY, 0.01f)
        assertEquals(0f, before.indicatorLeft, 0.01f)

        val after = EditGestureLogic.resolveDropTarget(
            rows, draggedBlockId = 4, draggedStartLine = 3, draggedEndLine = 3,
            draggedSectionIndex = 1, dragCenterY = 115f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(3, after.targetBlockId)
        assertEquals(DropPosition.After(3), after.position)
        assertEquals(120f, after.indicatorY, 0.01f)
        assertEquals(0f, after.indicatorLeft, 0.01f)
    }

    @Test
    fun dropChildWhenDraggedRightByAnIndentStep() {
        val child = EditGestureLogic.resolveDropTarget(
            rows, draggedBlockId = 4, draggedStartLine = 3, draggedEndLine = 3,
            draggedSectionIndex = 1, dragCenterY = 115f, horizontalDragPx = 18f, indentStepPx = 18f,
        )!!
        assertEquals(3, child.targetBlockId)
        assertEquals(DropPosition.ChildOf(3), child.position)
        assertEquals(120f, child.indicatorY, 0.01f)
        assertEquals(18f, child.indicatorLeft, 0.01f)
    }

    @Test
    fun dropIgnoresOwnSubtreeAndCrossSectionRows() {
        // Dragging A (lines 0..1) must never target its child A1; nearest eligible is B.
        val drop = EditGestureLogic.resolveDropTarget(
            rows.filter { it.blockId == 1 || it.blockId == 2 },
            draggedBlockId = 1, draggedStartLine = 0, draggedEndLine = 1,
            draggedSectionIndex = 1, dragCenterY = 50f, horizontalDragPx = 0f, indentStepPx = 18f,
        )
        assertNull(drop)
        // Dragging C near E (section 2) stays within section 1 candidates, never E.
        val cross = EditGestureLogic.resolveDropTarget(
            rows, draggedBlockId = 4, draggedStartLine = 3, draggedEndLine = 3,
            draggedSectionIndex = 1, dragCenterY = 230f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertTrue(cross.targetBlockId != 6)
        assertEquals(5, cross.targetBlockId)
        assertEquals(DropPosition.After(5), cross.position)
    }

    @Test
    fun dropReturnsNullWithoutEligibleTargets() {
        assertNull(
            EditGestureLogic.resolveDropTarget(
                rows.filter { it.blockId == 1 },
                draggedBlockId = 1, draggedStartLine = 0, draggedEndLine = 0,
                draggedSectionIndex = 1, dragCenterY = 20f, horizontalDragPx = 0f, indentStepPx = 18f,
            ),
        )
        assertNull(
            EditGestureLogic.resolveDropTarget(
                emptyList(), draggedBlockId = 1, draggedStartLine = 0, draggedEndLine = 0,
                draggedSectionIndex = 1, dragCenterY = 20f, horizontalDragPx = 0f, indentStepPx = 18f,
            ),
        )
    }

    @Test
    fun headingDropTargetsSameLevelSiblingsBeforeOrAfter() {
        val headings = listOf(
            GestureRow(10, GestureRowKind.HEADING, 0, 3, 0, 0, 0f, 0f, 40f, headingLevel = 1),
            GestureRow(11, GestureRowKind.HEADING, 4, 5, 1, 0, 0f, 40f, 80f, headingLevel = 1),
            GestureRow(12, GestureRowKind.HEADING, 6, 8, 2, 0, 0f, 80f, 120f, headingLevel = 1),
            GestureRow(13, GestureRowKind.HEADING, 9, 10, 3, 0, 0f, 120f, 160f, headingLevel = 2),
        )
        val before = EditGestureLogic.resolveDropTarget(
            headings, draggedBlockId = 12, draggedStartLine = 6, draggedEndLine = 8,
            draggedSectionIndex = 2, dragCenterY = 45f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(11, before.targetBlockId)
        assertEquals(DropPosition.Before(11), before.position)
        assertEquals(40f, before.indicatorY, 0.01f)
        val after = EditGestureLogic.resolveDropTarget(
            headings, draggedBlockId = 10, draggedStartLine = 0, draggedEndLine = 3,
            draggedSectionIndex = 0, dragCenterY = 110f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(12, after.targetBlockId)
        assertEquals(DropPosition.After(12), after.position)
        assertEquals(120f, after.indicatorY, 0.01f)
        // Higher-level (smaller number) heading is a parent drop target -> ChildOf.
        val parentDrop = EditGestureLogic.resolveDropTarget(
            headings, draggedBlockId = 13, draggedStartLine = 9, draggedEndLine = 10,
            draggedSectionIndex = 3, dragCenterY = 20f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(10, parentDrop.targetBlockId)
        assertEquals(DropPosition.ChildOf(10), parentDrop.position)
        assertEquals(40f, parentDrop.indicatorY, 0.01f)
        // Deeper-level (larger number) heading is not a valid parent/sibling target.
        val deeperDragged = EditGestureLogic.resolveDropTarget(
            listOf(headings[0], headings[3]), draggedBlockId = 10, draggedStartLine = 0, draggedEndLine = 3,
            draggedSectionIndex = 0, dragCenterY = 140f, horizontalDragPx = 0f, indentStepPx = 18f,
        )
        assertNull(deeperDragged)
    }
}
