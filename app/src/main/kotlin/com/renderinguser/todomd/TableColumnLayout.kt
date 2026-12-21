package com.renderinguser.todomd

/**
 * Pure GFM table column-width distribution (PLAN.md §4.6): given natural content widths,
 * available table width and a minimum column width, produce integer column widths summing
 * exactly to [availableWidth]. Columns never go below the effective minimum; spare width is
 * distributed evenly, while overflow shrinks flexible widths proportionally.
 */
object TableColumnLayout {
    fun computeWidths(naturalWidths: IntArray, availableWidth: Int, minColumnWidth: Int): IntArray {
        val cols = naturalWidths.size
        if (cols == 0) return IntArray(0)
        val available = availableWidth.coerceAtLeast(cols)
        val minW = minColumnWidth.coerceAtLeast(1).coerceAtMost(available / cols)
        return computeWidths(naturalWidths, available, IntArray(cols) { minW })
    }

    fun computeWidths(naturalWidths: IntArray, availableWidth: Int, minimumWidths: IntArray): IntArray {
        val cols = naturalWidths.size
        if (cols == 0) return IntArray(0)
        val available = availableWidth.coerceAtLeast(cols)
        val mins = IntArray(cols) { (minimumWidths.getOrElse(it) { 1 }).coerceAtLeast(1) }
        if (mins.sum() > available) {
            // Not enough room for every column's preferred minimum; share evenly.
            val uniform = (available / cols).coerceAtLeast(1)
            return computeWidths(naturalWidths, available, uniform)
        }
        val widths = mins.copyOf()
        var remaining = available - widths.sum()
        if (remaining <= 0) return widths
        val extras = IntArray(cols) { (naturalWidths[it] - mins[it]).coerceAtLeast(0) }
        val totalExtra = extras.sum()
        if (totalExtra == 0) {
            distributeEvenly(widths, remaining)
            return widths
        }
        if (remaining >= totalExtra) {
            for (i in 0 until cols) widths[i] += extras[i]
            remaining -= totalExtra
            distributeEvenly(widths, remaining)
            return widths
        }
        // Overflow: distribute the remaining budget proportionally to desired extras.
        val fractions = DoubleArray(cols)
        var used = 0
        for (i in 0 until cols) {
            val exact = remaining.toDouble() * extras[i] / totalExtra
            val whole = exact.toInt()
            widths[i] += whole
            used += whole
            fractions[i] = exact - whole
        }
        var left = remaining - used
        // Give remaining pixels to columns with the largest fractional remainder.
        val order = (0 until cols).sortedWith(
            compareByDescending<Int> { fractions[it] }.thenBy { it },
        )
        var k = 0
        while (left > 0) {
            widths[order[k % cols]]++
            left--
            k++
        }
        return widths
    }

    private fun distributeEvenly(widths: IntArray, remainingIn: Int) {
        var remaining = remainingIn
        var i = 0
        while (remaining > 0) {
            widths[i % widths.size]++
            remaining--
            i++
        }
    }
}
