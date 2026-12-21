package com.renderinguser.todomd

import dev.todomd.core.DropPosition
import kotlin.math.abs

/** Row kinds relevant to edit-mode drag/swipe gesture resolution. */
enum class GestureRowKind { HEADING, TASK, BULLET, OTHER }

/** Snapshot of one laid-out visible row in document coordinates (pixels). */
data class GestureRow(
    val blockId: Int,
    val kind: GestureRowKind,
    val startLine: Int,
    val endLine: Int,
    val sectionIndex: Int,
    val depth: Int,
    val indentLeft: Float,
    val top: Float,
    val bottom: Float,
    val headingLevel: Int = 0,
)

/** Resolved drop destination plus the geometry of the 2dp drop indicator. */
data class GestureDrop(
    val targetBlockId: Int,
    val position: DropPosition,
    val indicatorY: Float,
    val indicatorLeft: Float,
    /** True when dropping here leaves the block exactly where it started (no edit/write). */
    val noChange: Boolean = false,
)

private data class HeadingDropSlot(
    val y: Float,
    val drop: GestureDrop,
    val priority: Int,
    val order: Int,
)

/**
 * Pure edit-mode gesture math (PLAN.md §7.3): swipe-delete threshold decisions and
 * drag-reorder target/indicator resolution, kept free of Android classes for JVM tests.
 */
object EditGestureLogic {
    const val SWIPE_DELETE_WIDTH_FRACTION = 0.35f
    const val SWIPE_DELETE_DP = 96f
    const val DRAG_EDGE_SCROLL_ZONE_DP = 48f
    const val DRAG_EDGE_SCROLL_MAX_DP = 24f

    /**
     * Signed per-frame drag auto-scroll step (negative = scroll up/toward top, positive =
     * scroll down/toward bottom). Speed ramps linearly from 0 at the inner edge-zone
     * boundary to ±[maxStepPx] at/past the viewport edge (PLAN.md §7.3).
     */
    fun dragAutoScrollStep(
        viewportTop: Float,
        viewportBottom: Float,
        touchY: Float,
        edgeZonePx: Float,
        maxStepPx: Float,
    ): Float {
        if (edgeZonePx <= 0f || maxStepPx <= 0f) return 0f
        if (touchY < viewportTop + edgeZonePx) {
            val depth = (viewportTop + edgeZonePx - touchY).coerceIn(0f, edgeZonePx)
            return -maxStepPx * (depth / edgeZonePx)
        }
        if (touchY > viewportBottom - edgeZonePx) {
            val depth = (touchY - (viewportBottom - edgeZonePx)).coerceIn(0f, edgeZonePx)
            return maxStepPx * (depth / edgeZonePx)
        }
        return 0f
    }

    /** Delete once the leftward drag passes 35% of view width or 96dp (whichever is reached first). */
    fun swipeDeleteThresholdPx(widthPx: Int, density: Float): Float =
        minOf(
            widthPx.coerceAtLeast(0) * SWIPE_DELETE_WIDTH_FRACTION,
            SWIPE_DELETE_DP * density.coerceAtLeast(0f),
        )

    fun shouldSwipeDelete(translationX: Float, widthPx: Int, density: Float): Boolean {
        if (translationX >= 0f) return false
        val threshold = swipeDeleteThresholdPx(widthPx, density)
        return threshold > 0f && -translationX >= threshold
    }

    /** Fade alpha (0..255) for a row translated left by [translationX] during swipe. */
    fun swipeAlpha(translationX: Float, widthPx: Int): Int {
        if (translationX >= 0f || widthPx <= 0) return 255
        val progress = (-translationX / widthPx).coerceIn(0f, 0.75f)
        return (255f * (1f - progress * 0.75f)).toInt().coerceIn(60, 255)
    }

    /**
     * Resolve a multi-select group drag drop: the selected task blocks move together as one
     * float block; candidates are unselected task/heading rows not inside selected subtrees.
     * The nearest candidate row's top/bottom half selects Before/After.
     */
    fun resolveGroupDrop(
        rows: List<GestureRow>,
        selectedBlockIds: Set<Int>,
        selectedRanges: List<IntRange>,
        dragCenterY: Float,
    ): GestureDrop? {
        val target = rows
            .filter { it.blockId !in selectedBlockIds && selectedRanges.none { r -> it.startLine in r } }
            .minByOrNull { abs((it.top + it.bottom) / 2f - dragCenterY) }
            ?: return null
        val mid = (target.top + target.bottom) / 2f
        val after = dragCenterY >= mid
        return GestureDrop(
            targetBlockId = target.blockId,
            position = if (after) DropPosition.After(target.blockId) else DropPosition.Before(target.blockId),
            indicatorY = if (after) target.bottom else target.top,
            indicatorLeft = target.indentLeft,
        )
    }

    /**
     * Resolve where [draggedBlockId] should drop for the current drag pointer. Only sibling
     * list items in the same heading section and outside the dragged subtree are eligible.
     * A horizontal drag rightward enough to reach the next indent level nests as a child;
     * otherwise the upper/lower half of the nearest row selects before/after.
     */
    fun resolveDropTarget(
        rows: List<GestureRow>,
        draggedBlockId: Int,
        draggedStartLine: Int,
        draggedEndLine: Int,
        draggedSectionIndex: Int,
        dragCenterY: Float,
        horizontalDragPx: Float,
        indentStepPx: Float,
    ): GestureDrop? {
        if (rows.isEmpty()) return null
        val dragged = rows.firstOrNull { it.blockId == draggedBlockId } ?: return null
        fun originalSlot(): GestureDrop = GestureDrop(
            targetBlockId = dragged.blockId,
            position = DropPosition.Before(dragged.blockId),
            indicatorY = dragged.top,
            indicatorLeft = dragged.indentLeft,
            noChange = true,
        )
        val overOwnSlot = dragCenterY >= dragged.top && dragCenterY <= dragged.bottom
        if (dragged.kind == GestureRowKind.HEADING) {
            val draggedLines = draggedStartLine..draggedEndLine
            fun inDraggedSubtree(row: GestureRow): Boolean =
                row.blockId == draggedBlockId || row.startLine in draggedLines
            val slots = ArrayList<HeadingDropSlot>()
            var order = 0
            // Returning to the original slot is always a valid no-op gap.
            slots.add(
                HeadingDropSlot(
                    y = dragged.top,
                    drop = GestureDrop(
                        targetBlockId = dragged.blockId,
                        position = DropPosition.Before(dragged.blockId),
                        indicatorY = dragged.top,
                        indicatorLeft = dragged.indentLeft,
                        noChange = true,
                    ),
                    priority = 0,
                    order = order++,
                ),
            )
            for (h in rows) {
                if (h.kind != GestureRowKind.HEADING) continue
                if (inDraggedSubtree(h)) continue
                // Valid gap 1: immediately above a visible heading (Before that heading).
                // Skip the boundary right after the dragged section: it is the original slot
                // (already represented by the no-op gap) even though it sits at dragged.bottom.
                if (h.startLine != draggedEndLine + 1) {
                    slots.add(
                        HeadingDropSlot(
                            y = h.top,
                            drop = GestureDrop(
                                targetBlockId = h.blockId,
                                position = DropPosition.Before(h.blockId),
                                indicatorY = h.top,
                                indicatorLeft = h.indentLeft,
                            ),
                            priority = 1,
                            order = order++,
                        ),
                    )
                }
                // Valid gap 2: end of h's cascading section — bottom of its last visible
                // non-dragged row. This is where After/ChildOf actually inserts.
                var bottom = h.bottom
                for (r in rows) {
                    if (r.startLine in h.startLine..h.endLine && !inDraggedSubtree(r)) {
                        if (r.bottom > bottom) bottom = r.bottom
                    }
                }
                val child = h.headingLevel < dragged.headingLevel
                slots.add(
                    HeadingDropSlot(
                        y = bottom,
                        drop = GestureDrop(
                            targetBlockId = h.blockId,
                            position = if (child) DropPosition.ChildOf(h.blockId) else DropPosition.After(h.blockId),
                            indicatorY = bottom,
                            indicatorLeft = if (child) h.indentLeft + indentStepPx else h.indentLeft,
                        ),
                        priority = 2,
                        order = order++,
                    ),
                )
            }
            // Collapse coincident gap lines (after previous section = before next heading =
            // child of containing heading) deterministically: no-op > Before > section end.
            val sorted = slots.sortedWith(
                compareBy<HeadingDropSlot> { it.y }.thenBy { it.priority }.thenBy { it.order },
            )
            val unique = ArrayList<HeadingDropSlot>(sorted.size)
            for (slot in sorted) {
                val last = unique.lastOrNull()
                if (last != null && abs(slot.y - last.y) < 0.5f) {
                    if (slot.priority < last.priority ||
                        (slot.priority == last.priority && slot.order < last.order)
                    ) {
                        unique[unique.lastIndex] = slot
                    }
                } else {
                    unique.add(slot)
                }
            }
            return unique.minWithOrNull(
                compareBy<HeadingDropSlot> { abs(it.y - dragCenterY) }
                    .thenBy { it.priority }
                    .thenBy { it.order },
            )?.drop
        }
        if (dragged.kind != GestureRowKind.TASK && dragged.kind != GestureRowKind.BULLET) return null
        val candidates = rows.filter {
            it.blockId != draggedBlockId &&
                it.startLine !in draggedStartLine..draggedEndLine
        }
        if (candidates.isEmpty()) return if (overOwnSlot) originalSlot() else null
        val target = candidates.minByOrNull { abs((it.top + it.bottom) / 2f - dragCenterY) } ?: return null
        val step = if (indentStepPx > 0f) indentStepPx else 1f
        val effectiveIndent = dragged.indentLeft + horizontalDragPx
        val canNest = target.kind == GestureRowKind.TASK || target.kind == GestureRowKind.BULLET
        val drop = if (canNest && effectiveIndent >= target.indentLeft + step * 0.75f) {
            GestureDrop(
                targetBlockId = target.blockId,
                position = DropPosition.ChildOf(target.blockId),
                indicatorY = target.bottom,
                indicatorLeft = target.indentLeft + step,
            )
        } else if (dragCenterY < (target.top + target.bottom) / 2f) {
            GestureDrop(
                targetBlockId = target.blockId,
                position = DropPosition.Before(target.blockId),
                indicatorY = target.top,
                indicatorLeft = target.indentLeft,
            )
        } else {
            GestureDrop(
                targetBlockId = target.blockId,
                position = DropPosition.After(target.blockId),
                indicatorY = target.bottom,
                indicatorLeft = target.indentLeft,
            )
        }
        // Back over its own row (without an intentional horizontal nest) -> leave it in place.
        return if (overOwnSlot && drop.position !is DropPosition.ChildOf) originalSlot() else drop
    }
}
