package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollAnchorLogicTest {
    @Test
    fun findsExactOrNextVisibleLine() {
        val lines = listOf(0, 2, 4, 8)
        assertEquals(1, ScrollAnchorLogic.selectRestoreRow(lines, 2))
        assertEquals(2, ScrollAnchorLogic.selectRestoreRow(lines, 3)) // hidden content line -> next visible
        assertEquals(3, ScrollAnchorLogic.selectRestoreRow(lines, 8))
    }

    @Test
    fun fallsBackToLastRowPastEndAndHandlesEmpty() {
        assertEquals(3, ScrollAnchorLogic.selectRestoreRow(listOf(0, 2, 4, 8), 99))
        assertEquals(-1, ScrollAnchorLogic.selectRestoreRow(emptyList(), 0))
    }
}
