package com.renderinguser.todomd

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TableColumnLayoutTest {
    @Test
    fun widthsSumExactlyToAvailableAndRespectMinimum() {
        val natural = intArrayOf(120, 600, 240, 80)
        val widths = TableColumnLayout.computeWidths(natural, 900, 64)
        assertEquals(900, widths.sum())
        for (w in widths) assertTrue("min width", w >= 64)
    }

    @Test
    fun spareWidthFillsTableEvenlyAfterNaturalSizes() {
        val widths = TableColumnLayout.computeWidths(intArrayOf(100, 150), 600, 50)
        assertArrayEquals(intArrayOf(275, 325), widths)
        assertEquals(600, widths.sum())
    }

    @Test
    fun emptyColumns() {
        assertArrayEquals(IntArray(0), TableColumnLayout.computeWidths(IntArray(0), 500, 50))
    }

    @Test
    fun preferredMinimumWidthsAvoidMidWordWrapping() {
        // Wide col A + short col B whose header word needs 150px: B must not be squeezed below it.
        val widths = TableColumnLayout.computeWidths(intArrayOf(900, 160), 900, intArrayOf(80, 150))
        assertEquals(900, widths.sum())
        assertTrue(widths[1] >= 150)
        assertTrue(widths[0] >= 500)
        assertEquals(900 - widths[1], widths[0])
    }

    @Test
    fun manyColumnsShareAvailableWidth() {
        val widths = TableColumnLayout.computeWidths(IntArray(8) { 300 }, 480, 64)
        assertEquals(480, widths.sum())
        assertEquals(60, widths.minOrNull())
    }
}
