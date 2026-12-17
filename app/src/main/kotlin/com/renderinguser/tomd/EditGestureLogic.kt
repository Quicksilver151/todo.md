package com.renderinguser.tomd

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
)

/**
 * Pure edit-mode gesture math (PLAN.md §7.3): swipe-delete threshold decisions and
 * drag-reorder target/indicator resolution, kept free of Android classes for JVM tests.
 */
object EditGestureLogic {
    const val SWIPE_DELETE_WIDTH_FRACTION = 0.35f
    const val SWIPE_DELETE_DP = 96f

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
        if (dragged.kind == GestureRowKind.HEADING) {
            val candidates = rows.filter {
                it.kind == GestureRowKind.HEADING &&
                    it.blockId != draggedBlockId &&
                    it.headingLevel in 1..dragged.headingLevel &&
                    (it.startLine > draggedEndLine || it.endLine < draggedStartLine)
            }
            if (candidates.isEmpty()) return null
            val target = candidates.minByOrNull { abs((it.top + it.bottom) / 2f - dragCenterY) } ?: return null
            if (target.headingLevel < dragged.headingLevel) {
                return GestureDrop(
                    targetBlockId = target.blockId,
                    position = DropPosition.ChildOf(target.blockId),
                    indicatorY = target.bottom,
                    indicatorLeft = target.indentLeft + indentStepPx,
                )
            }
            val before = dragCenterY < (target.top + target.bottom) / 2f
            return GestureDrop(
                targetBlockId = target.blockId,
                position = if (before) DropPosition.Before(target.blockId) else DropPosition.After(target.blockId),
                indicatorY = if (before) target.top else target.bottom,
                indicatorLeft = target.indentLeft,
            )
        }
        if (dragged.kind != GestureRowKind.TASK && dragged.kind != GestureRowKind.BULLET) return null
        val candidates = rows.filter {
            (it.kind == GestureRowKind.TASK || it.kind == GestureRowKind.BULLET) &&
                it.sectionIndex == draggedSectionIndex &&
                it.blockId != draggedBlockId &&
                (it.startLine > draggedEndLine || it.endLine < draggedStartLine)
        }
        if (candidates.isEmpty()) return null
        val target = candidates.minByOrNull { abs((it.top + it.bottom) / 2f - dragCenterY) } ?: return null
        val step = if (indentStepPx > 0f) indentStepPx else 1f
        val nestThreshold = target.indentLeft + step * 0.75f
        val effectiveIndent = dragged.indentLeft + horizontalDragPx
        return if (effectiveIndent >= nestThreshold) {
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
    }
}
