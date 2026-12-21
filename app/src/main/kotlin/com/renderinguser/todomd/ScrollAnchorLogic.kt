package com.renderinguser.todomd

/** Pure scroll-anchor row selection used across mode/editor switches (PLAN.md §7.2). */
object ScrollAnchorLogic {
    /**
     * Pick the row index whose source line is the first at/after [anchorLine], falling back
     * to the nearest earlier visible row and finally the last row. Returns -1 for no rows.
     */
    fun selectRestoreRow(sourceLines: List<Int>, anchorLine: Int): Int {
        if (sourceLines.isEmpty()) return -1
        val atOrAfter = sourceLines.indexOfFirst { it >= anchorLine }
        if (atOrAfter >= 0) return atOrAfter
        val atOrBefore = sourceLines.indexOfLast { it <= anchorLine }
        return if (atOrBefore >= 0) atOrBefore else sourceLines.lastIndex
    }
}
