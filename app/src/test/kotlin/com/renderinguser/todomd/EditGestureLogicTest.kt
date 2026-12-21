package com.renderinguser.todomd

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
    fun dragAutoScrollSpeedRampsWithEdgeDepthAndDirection() {
        val top = 100f
        val bottom = 1100f
        val zone = 100f
        val maxStep = 24f
        // Outside both edge zones -> no scroll.
        assertEquals(0f, EditGestureLogic.dragAutoScrollStep(top, bottom, 500f, zone, maxStep), 0.001f)
        // Exactly at inner zone boundaries -> zero speed.
        assertEquals(0f, EditGestureLogic.dragAutoScrollStep(top, bottom, 200f, zone, maxStep), 0.001f)
        assertEquals(0f, EditGestureLogic.dragAutoScrollStep(top, bottom, 1000f, zone, maxStep), 0.001f)
        // Halfway into either edge zone -> half speed, correct direction.
        assertEquals(-12f, EditGestureLogic.dragAutoScrollStep(top, bottom, 150f, zone, maxStep), 0.001f)
        assertEquals(12f, EditGestureLogic.dragAutoScrollStep(top, bottom, 1050f, zone, maxStep), 0.001f)
        // At or past the viewport edge -> capped max speed.
        assertEquals(-24f, EditGestureLogic.dragAutoScrollStep(top, bottom, 100f, zone, maxStep), 0.001f)
        assertEquals(-24f, EditGestureLogic.dragAutoScrollStep(top, bottom, 20f, zone, maxStep), 0.001f)
        assertEquals(24f, EditGestureLogic.dragAutoScrollStep(top, bottom, 1100f, zone, maxStep), 0.001f)
        assertEquals(24f, EditGestureLogic.dragAutoScrollStep(top, bottom, 1300f, zone, maxStep), 0.001f)
        // Quarter-depth in bottom zone -> quarter speed (adjustable continuously).
        assertEquals(6f, EditGestureLogic.dragAutoScrollStep(top, bottom, 1025f, zone, maxStep), 0.001f)
        // Degenerate configuration never scrolls.
        assertEquals(0f, EditGestureLogic.dragAutoScrollStep(top, bottom, 100f, 0f, maxStep), 0.001f)
        assertEquals(0f, EditGestureLogic.dragAutoScrollStep(top, bottom, 100f, zone, 0f), 0.001f)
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
        // Items may drop across heading sections (dragging C onto E in section 2).
        val cross = EditGestureLogic.resolveDropTarget(
            rows, draggedBlockId = 4, draggedStartLine = 3, draggedEndLine = 3,
            draggedSectionIndex = 1, dragCenterY = 230f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(6, cross.targetBlockId)
        assertEquals(DropPosition.After(6), cross.position)
    }

    @Test
    fun dropReturnsNullWithoutEligibleTargets() {
        assertNull(
            EditGestureLogic.resolveDropTarget(
                rows.filter { it.blockId == 1 },
                draggedBlockId = 1, draggedStartLine = 0, draggedEndLine = 0,
                draggedSectionIndex = 1, dragCenterY = 200f, horizontalDragPx = 0f, indentStepPx = 18f,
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
        // Coincident gap before the next heading wins deterministically (same insertion line).
        assertEquals(13, after.targetBlockId)
        assertEquals(DropPosition.Before(13), after.position)
        assertEquals(120f, after.indicatorY, 0.01f)
        // Gap between sibling headings maps to Before the next heading (same place as child of
        // the previous heading) and never flickers to a different line.
        val parentDrop = EditGestureLogic.resolveDropTarget(
            headings, draggedBlockId = 13, draggedStartLine = 9, draggedEndLine = 10,
            draggedSectionIndex = 3, dragCenterY = 30f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(11, parentDrop.targetBlockId)
        assertEquals(DropPosition.Before(11), parentDrop.position)
        assertEquals(40f, parentDrop.indicatorY, 0.01f)
        // Any visible heading (including a deeper-level heading) can be a before/after target.
        val deeperTarget = EditGestureLogic.resolveDropTarget(
            listOf(headings[0], headings[3]), draggedBlockId = 10, draggedStartLine = 0, draggedEndLine = 3,
            draggedSectionIndex = 0, dragCenterY = 150f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(13, deeperTarget.targetBlockId)
        assertEquals(DropPosition.After(13), deeperTarget.position)
        assertEquals(160f, deeperTarget.indicatorY, 0.01f)
    }

    @Test
    fun returningDraggedRowToOwnSlotIsNoChange() {
        // Item C (id 4) originally spans y=120..160: dropping back on its own row is a no-op.
        val item = EditGestureLogic.resolveDropTarget(
            rows, draggedBlockId = 4, draggedStartLine = 3, draggedEndLine = 3,
            draggedSectionIndex = 1, dragCenterY = 140f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertTrue(item.noChange)
        assertEquals(4, item.targetBlockId)
        assertEquals(120f, item.indicatorY, 0.01f)
        assertEquals(0f, item.indicatorLeft, 0.01f)
        // Horizontal drag right still nests under the nearest item instead of a no-op.
        val nested = EditGestureLogic.resolveDropTarget(
            rows, draggedBlockId = 4, draggedStartLine = 3, draggedEndLine = 3,
            draggedSectionIndex = 1, dragCenterY = 140f, horizontalDragPx = 18f, indentStepPx = 18f,
        )!!
        assertFalse(nested.noChange)
        assertEquals(DropPosition.ChildOf(3), nested.position)
        // Single-row document over own slot is also a valid no-op (not null).
        val single = EditGestureLogic.resolveDropTarget(
            rows.filter { it.blockId == 1 },
            draggedBlockId = 1, draggedStartLine = 0, draggedEndLine = 1,
            draggedSectionIndex = 1, dragCenterY = 20f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertTrue(single.noChange)
        assertEquals(1, single.targetBlockId)
    }

    @Test
    fun returningDraggedHeadingToOwnSlotIsNoChange() {
        val headings = listOf(
            GestureRow(10, GestureRowKind.HEADING, 0, 3, 0, 0, 0f, 0f, 40f, headingLevel = 1),
            GestureRow(11, GestureRowKind.HEADING, 4, 5, 1, 0, 0f, 40f, 80f, headingLevel = 1),
            GestureRow(12, GestureRowKind.HEADING, 6, 8, 2, 0, 0f, 80f, 120f, headingLevel = 1),
        )
        val back = EditGestureLogic.resolveDropTarget(
            headings, draggedBlockId = 12, draggedStartLine = 6, draggedEndLine = 8,
            draggedSectionIndex = 2, dragCenterY = 100f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertTrue(back.noChange)
        assertEquals(12, back.targetBlockId)
        assertEquals(80f, back.indicatorY, 0.01f)
    }

    @Test
    fun headingDropIndicatorOnlyAtValidHeadingBoundaries() {
        // Owner example: # h1 / - item / # h2. Dragging # h2 has only two valid line spots:
        // above # h1 or below - item (never between # h1 and - item).
        val docRows = listOf(
            GestureRow(1, GestureRowKind.HEADING, 0, 1, 0, 0, 0f, 0f, 60f, headingLevel = 1),   // # h1 (section lines 0..1)
            GestureRow(2, GestureRowKind.TASK, 1, 1, 0, 0, 0f, 60f, 108f),                       // - item
            GestureRow(3, GestureRowKind.HEADING, 2, 2, 1, 0, 0f, 108f, 168f, headingLevel = 1), // # h2
        )
        val nearH1 = EditGestureLogic.resolveDropTarget(
            docRows, draggedBlockId = 3, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 1, dragCenterY = 50f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(1, nearH1.targetBlockId)
        assertEquals(DropPosition.Before(1), nearH1.position)
        assertEquals(0f, nearH1.indicatorY, 0.01f)
        // Hovering over - item snaps to the original slot gap below it (never between h1/item).
        val overItem = EditGestureLogic.resolveDropTarget(
            docRows, draggedBlockId = 3, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 1, dragCenterY = 84f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertTrue(overItem.noChange)
        assertEquals(3, overItem.targetBlockId)
        assertEquals(108f, overItem.indicatorY, 0.01f)
        // Above # h1 is the only earlier valid line.
        val aboveH1 = EditGestureLogic.resolveDropTarget(
            docRows, draggedBlockId = 3, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 1, dragCenterY = 10f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(1, aboveH1.targetBlockId)
        assertEquals(DropPosition.Before(1), aboveH1.position)
        assertEquals(0f, aboveH1.indicatorY, 0.01f)

        // Onto a higher-level parent also lands at the end of its section content, not
        // directly under the parent heading line.
        val parentRows = listOf(
            GestureRow(10, GestureRowKind.HEADING, 0, 2, 0, 0, 0f, 0f, 60f, headingLevel = 1),
            GestureRow(11, GestureRowKind.TASK, 1, 1, 0, 0, 0f, 60f, 108f),
            GestureRow(12, GestureRowKind.HEADING, 3, 4, 1, 0, 0f, 108f, 168f, headingLevel = 1),
            GestureRow(13, GestureRowKind.HEADING, 5, 6, 2, 0, 0f, 168f, 220f, headingLevel = 2),
        )
        val gapAfterParentContent = EditGestureLogic.resolveDropTarget(
            parentRows, draggedBlockId = 13, draggedStartLine = 5, draggedEndLine = 6,
            draggedSectionIndex = 2, dragCenterY = 100f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(12, gapAfterParentContent.targetBlockId)
        assertEquals(DropPosition.Before(12), gapAfterParentContent.position)
        assertEquals(108f, gapAfterParentContent.indicatorY, 0.01f)
        // Without a next heading at that gap, the section end resolves ChildOf the parent.
        val parentOnly = listOf(parentRows[0], parentRows[1], parentRows[3])
        val underParent = EditGestureLogic.resolveDropTarget(
            parentOnly, draggedBlockId = 13, draggedStartLine = 5, draggedEndLine = 6,
            draggedSectionIndex = 2, dragCenterY = 100f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(10, underParent.targetBlockId)
        assertEquals(DropPosition.ChildOf(10), underParent.position)
        assertEquals(108f, underParent.indicatorY, 0.01f)
        assertEquals(18f, underParent.indicatorLeft, 0.01f)
    }

    @Test
    fun headingUpperHalfBeforeWorksOnHigherLevelTargets() {
        val outline = listOf(
            GestureRow(30, GestureRowKind.HEADING, 0, 4, 0, 0, 0f, 0f, 60f, headingLevel = 1),    // # H1 (whole section)
            GestureRow(31, GestureRowKind.HEADING, 1, 2, 1, 0, 0f, 60f, 110f, headingLevel = 2),   // ## H2a
            GestureRow(32, GestureRowKind.HEADING, 2, 2, 1, 0, 0f, 110f, 160f, headingLevel = 3),  // ### H3 dragged
            GestureRow(33, GestureRowKind.HEADING, 3, 4, 2, 0, 0f, 160f, 210f, headingLevel = 2),  // ## H2b
        )
        // Upper half of H2a -> Before(H2a): line right under H1 / above H2a.
        val beforeH2a = EditGestureLogic.resolveDropTarget(
            outline, draggedBlockId = 32, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 1, dragCenterY = 75f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(31, beforeH2a.targetBlockId)
        assertEquals(DropPosition.Before(31), beforeH2a.position)
        assertEquals(60f, beforeH2a.indicatorY, 0.01f)
        // H3 is already H2a's last child: the gap at H2a section end is the original
        // no-op slot (no flicker between a ChildOf and original position on the same line).
        val childH2a = EditGestureLogic.resolveDropTarget(
            outline, draggedBlockId = 32, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 1, dragCenterY = 100f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertTrue(childH2a.noChange)
        assertEquals(32, childH2a.targetBlockId)
        assertEquals(110f, childH2a.indicatorY, 0.01f)
        // Upper half of ancestor H1 -> Before(H1) line above H1.
        val beforeH1 = EditGestureLogic.resolveDropTarget(
            outline, draggedBlockId = 32, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 1, dragCenterY = 20f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(30, beforeH1.targetBlockId)
        assertEquals(DropPosition.Before(30), beforeH1.position)
        assertEquals(0f, beforeH1.indicatorY, 0.01f)
        // Gap at the end of ancestor H1 section -> ChildOf(H1) line below its content.
        val childH1 = EditGestureLogic.resolveDropTarget(
            outline, draggedBlockId = 32, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 1, dragCenterY = 220f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(30, childH1.targetBlockId)
        assertEquals(DropPosition.ChildOf(30), childH1.position)
        assertEquals(210f, childH1.indicatorY, 0.01f)
        assertEquals(18f, childH1.indicatorLeft, 0.01f)
    }

    @Test
    fun headingCanDropUnderHigherLevelAncestorHeading() {
        val outline = listOf(
            GestureRow(20, GestureRowKind.HEADING, 0, 6, 0, 0, 0f, 0f, 60f, headingLevel = 1),    // # H1 ancestor
            GestureRow(21, GestureRowKind.HEADING, 1, 2, 0, 0, 0f, 60f, 110f, headingLevel = 2),   // ## H2a
            GestureRow(22, GestureRowKind.HEADING, 2, 2, 0, 0, 0f, 110f, 160f, headingLevel = 3),  // ### H3 dragged
            GestureRow(23, GestureRowKind.HEADING, 4, 5, 0, 0, 0f, 160f, 210f, headingLevel = 2),   // ## H2b
            GestureRow(24, GestureRowKind.HEADING, 5, 6, 0, 0, 0f, 210f, 260f, headingLevel = 3),  // ### H3b
        )
        // H3 at the H1 section-end gap: ChildOf the H1 grandparent (2 levels higher).
        val underH1 = EditGestureLogic.resolveDropTarget(
            outline, draggedBlockId = 22, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 0, dragCenterY = 250f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(20, underH1.targetBlockId)
        assertEquals(DropPosition.ChildOf(20), underH1.position)
        assertEquals(260f, underH1.indicatorY, 0.01f)
        assertEquals(18f, underH1.indicatorLeft, 0.01f)
        // H3 is already H2a's last child, so its section-end gap is the original no-op slot.
        val underH2 = EditGestureLogic.resolveDropTarget(
            outline, draggedBlockId = 22, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 0, dragCenterY = 85f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertTrue(underH2.noChange)
        assertEquals(22, underH2.targetBlockId)
        assertEquals(110f, underH2.indicatorY, 0.01f)
    }

    @Test
    fun headingGapSnapSweepIsMonotonicWithNoWildJumps() {
        // Owner scenario: H3 dragged among H1/t1/H2a/a/H3/H2b/t4 (H3's child t3 hidden).
        // Valid heading gaps are: above H1 (0), above H2a (100, right under H1),
        // original H3 slot (190), and end of H1 section (340).
        val sweepRows = listOf(
            GestureRow(1, GestureRowKind.HEADING, 0, 7, 0, 0, 0f, 0f, 60f, headingLevel = 1),
            GestureRow(2, GestureRowKind.TASK, 1, 1, 0, 0, 0f, 60f, 100f),
            GestureRow(3, GestureRowKind.HEADING, 2, 5, 1, 0, 0f, 100f, 150f, headingLevel = 2),
            GestureRow(4, GestureRowKind.TASK, 3, 3, 1, 0, 0f, 150f, 190f),
            GestureRow(5, GestureRowKind.HEADING, 4, 5, 1, 0, 0f, 190f, 250f, headingLevel = 3), // H3 dragged
            GestureRow(6, GestureRowKind.HEADING, 6, 7, 2, 0, 0f, 250f, 300f, headingLevel = 2),
            GestureRow(7, GestureRowKind.TASK, 7, 7, 2, 0, 0f, 300f, 340f),
        )
        fun dropAt(y: Float) = EditGestureLogic.resolveDropTarget(
            sweepRows, draggedBlockId = 5, draggedStartLine = 4, draggedEndLine = 5,
            draggedSectionIndex = 1, dragCenterY = y, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        val seen = ArrayList<Float>()
        var previousY = -1f
        var y = -20f
        while (y <= 360f) {
            val drop = dropAt(y)
            assertTrue("indicator must move monotonically at y=$y", drop.indicatorY + 0.01f >= previousY)
            previousY = drop.indicatorY
            if (seen.isEmpty() || seen.last() != drop.indicatorY) seen.add(drop.indicatorY)
            y += 2f
        }
        assertEquals(listOf(0f, 100f, 190f, 340f), seen)
        // Gap right under H1 content (above H2a) puts H3 before H2a.
        val underH1 = dropAt(105f)
        assertEquals(3, underH1.targetBlockId)
        assertEquals(DropPosition.Before(3), underH1.position)
        assertEquals(100f, underH1.indicatorY, 0.01f)
        assertFalse(underH1.noChange)
        // Middle gap is the original slot (deduped no-op beats ChildOf H2a at same line).
        val original = dropAt(200f)
        assertTrue(original.noChange)
        assertEquals(5, original.targetBlockId)
        assertEquals(190f, original.indicatorY, 0.01f)
        // Last gap is end of H1 section -> ChildOf H1 (deterministic dedupe among members).
        val end = dropAt(300f)
        assertEquals(1, end.targetBlockId)
        assertEquals(DropPosition.ChildOf(1), end.position)
        assertEquals(340f, end.indicatorY, 0.01f)
        assertEquals(18f, end.indicatorLeft, 0.01f)
    }

    @Test
    fun itemDropTargetsHeadingsProseAndOtherSections() {
        val mixed = listOf(
            GestureRow(1, GestureRowKind.HEADING, 0, 0, 0, 0, 0f, 0f, 40f, headingLevel = 1),
            GestureRow(2, GestureRowKind.HEADING, 1, 1, 1, 0, 0f, 40f, 80f, headingLevel = 2),
            GestureRow(3, GestureRowKind.TASK, 2, 2, 2, 0, 0f, 80f, 128f),
            GestureRow(4, GestureRowKind.OTHER, 3, 3, 2, 0, 0f, 128f, 168f),
            GestureRow(5, GestureRowKind.OTHER, 4, 4, 2, 0, 0f, 168f, 208f),
        )
        // Dragging task 3 up over heading 2 lower/upper halves targets heading 2 before/after.
        val beforeHeading = EditGestureLogic.resolveDropTarget(
            mixed, draggedBlockId = 3, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 2, dragCenterY = 45f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(2, beforeHeading.targetBlockId)
        assertEquals(DropPosition.Before(2), beforeHeading.position)
        val afterHeading = EditGestureLogic.resolveDropTarget(
            mixed, draggedBlockId = 3, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 2, dragCenterY = 75f, horizontalDragPx = 0f, indentStepPx = 18f,
        )!!
        assertEquals(2, afterHeading.targetBlockId)
        assertEquals(DropPosition.After(2), afterHeading.position)
        // Horizontal drag does not attempt ChildOf a heading/prose row.
        val overProse = EditGestureLogic.resolveDropTarget(
            mixed, draggedBlockId = 3, draggedStartLine = 2, draggedEndLine = 2,
            draggedSectionIndex = 2, dragCenterY = 150f, horizontalDragPx = 40f, indentStepPx = 18f,
        )!!
        assertEquals(4, overProse.targetBlockId)
        assertEquals(DropPosition.After(4), overProse.position)
    }
}

class EditGestureLogicGroupTest {
    private fun row(id: Int, top: Float, bottom: Float, kind: GestureRowKind = GestureRowKind.TASK, start: Int = id) =
        GestureRow(id, kind, start, start, 0, 0, 0f, top, bottom)

    @Test
    fun selectedRowsAreSkippedAndNearestUnselectedTargetChosen() {
        val rows = listOf(
            row(0, 0f, 100f),
            row(1, 100f, 200f),
            row(2, 200f, 300f),
            row(3, 300f, 400f),
        )
        // b,d selected; drag center over a's top half -> Before a.
        val up = EditGestureLogic.resolveGroupDrop(rows, setOf(1, 3), listOf(1..1, 3..3), 40f)
        assertEquals(0, up!!.targetBlockId)
        assertTrue(up.position is DropPosition.Before)
        assertEquals(0f, up.indicatorY)
        // Drag center over a's lower half -> After a.
        val after = EditGestureLogic.resolveGroupDrop(rows, setOf(1, 3), listOf(1..1, 3..3), 80f)
        assertEquals(0, after!!.targetBlockId)
        assertTrue(after.position is DropPosition.After)
        assertEquals(100f, after.indicatorY)
    }

    @Test
    fun descendantsInsideSelectedRangeAreNotTargets() {
        val rows = listOf(
            row(0, 0f, 100f, start = 0),
            row(1, 100f, 200f, start = 1),
            row(2, 200f, 300f, kind = GestureRowKind.HEADING, start = 2),
        )
        // row 0 selected with subtree covering line 1 (child row 1); only heading row 2 is target.
        val drop = EditGestureLogic.resolveGroupDrop(rows, setOf(0), listOf(0..1), 150f)
        assertEquals(2, drop!!.targetBlockId)
    }
}
