package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollbarGeometryTest {
    private val trackTop = 8f
    private val trackBottom = 1008f
    private val trackHeight = trackBottom - trackTop

    @Test
    fun contentThatFitsHasNoThumb() {
        assertNull(
            ScrollbarGeometry.computeThumb(
                ScrollbarMetrics(contentHeight = 1000, viewportHeight = 1000, scrollOffset = 0),
                trackTop,
                trackBottom,
                minThumbHeight = 48f,
            ),
        )
        assertNull(
            ScrollbarGeometry.computeThumb(
                ScrollbarMetrics(contentHeight = 500, viewportHeight = 1000, scrollOffset = 0),
                trackTop,
                trackBottom,
                minThumbHeight = 48f,
            ),
        )
        assertNull(
            ScrollbarGeometry.computeThumb(
                ScrollbarMetrics(contentHeight = 5000, viewportHeight = 0, scrollOffset = 0),
                trackTop,
                trackBottom,
                minThumbHeight = 48f,
            ),
        )
    }

    @Test
    fun thumbHeightIsProportionalWithMinimum() {
        val proportional = ScrollbarGeometry.computeThumb(
            ScrollbarMetrics(contentHeight = 4000, viewportHeight = 1000, scrollOffset = 0),
            trackTop,
            trackBottom,
            minThumbHeight = 48f,
        )!!
        assertEquals(trackHeight * 0.25f, proportional.thumbHeight, 0.01f)

        val tiny = ScrollbarGeometry.computeThumb(
            ScrollbarMetrics(contentHeight = 100_000, viewportHeight = 1000, scrollOffset = 0),
            trackTop,
            trackBottom,
            minThumbHeight = 48f,
        )!!
        assertEquals(48f, tiny.thumbHeight, 0.01f)
        assertTrue(tiny.thumbHeight >= 48f)
    }

    @Test
    fun thumbTravelsLinearlyFromTopToBottom() {
        val atTop = ScrollbarGeometry.computeThumb(
            ScrollbarMetrics(4000, 1000, 0),
            trackTop,
            trackBottom,
            48f,
        )!!
        assertEquals(trackTop, atTop.thumbTop, 0.01f)
        assertEquals(3000, atTop.maxScroll)

        val atMid = ScrollbarGeometry.computeThumb(
            ScrollbarMetrics(4000, 1000, 1500),
            trackTop,
            trackBottom,
            48f,
        )!!
        val travel = trackHeight - atMid.thumbHeight
        assertEquals(trackTop + travel / 2f, atMid.thumbTop, 0.01f)

        val atBottom = ScrollbarGeometry.computeThumb(
            ScrollbarMetrics(4000, 1000, 3000),
            trackTop,
            trackBottom,
            48f,
        )!!
        assertEquals(trackBottom - atBottom.thumbHeight, atBottom.thumbTop, 0.01f)
        assertEquals(trackBottom, atBottom.thumbBottom, 0.01f)
    }

    @Test
    fun thumbTopMapsBackToScrollOffsetAndClamps() {
        val thumb = ScrollbarGeometry.computeThumb(
            ScrollbarMetrics(4000, 1000, 1500),
            trackTop,
            trackBottom,
            48f,
        )!!
        assertEquals(0, ScrollbarGeometry.scrollOffsetForThumbTop(trackTop - 500f, thumb))
        assertEquals(3000, ScrollbarGeometry.scrollOffsetForThumbTop(trackBottom + 500f, thumb))
        val midTop = trackTop + (trackHeight - thumb.thumbHeight) / 2f
        assertEquals(1500, ScrollbarGeometry.scrollOffsetForThumbTop(midTop, thumb))
        assertTrue(ScrollbarGeometry.scrollOffsetForThumbTop(midTop, thumb) != 0)
    }

    @Test
    fun horizontalEdgeSwipeAbortsLaneGesture() {
        // Right-edge system Back gesture: horizontal-dominant swipe to the left.
        assertEquals(
            ScrollbarLaneMove.ABORT_BACK,
            ScrollbarGestureLogic.classify(dx = -30f, dy = 4f, touchSlop = 20f),
        )
        assertEquals(
            ScrollbarLaneMove.ABORT_BACK,
            ScrollbarGestureLogic.classify(dx = 30f, dy = 10f, touchSlop = 20f),
        )
    }

    @Test
    fun verticalLaneMotionActivatesAndJitterStaysPending() {
        assertEquals(
            ScrollbarLaneMove.ACTIVATE,
            ScrollbarGestureLogic.classify(dx = 3f, dy = 30f, touchSlop = 20f),
        )
        assertEquals(
            ScrollbarLaneMove.ACTIVATE,
            ScrollbarGestureLogic.classify(dx = -10f, dy = 25f, touchSlop = 20f),
        )
        assertEquals(
            ScrollbarLaneMove.PENDING,
            ScrollbarGestureLogic.classify(dx = 6f, dy = -5f, touchSlop = 20f),
        )
        assertEquals(
            ScrollbarLaneMove.PENDING,
            ScrollbarGestureLogic.classify(dx = -18f, dy = 2f, touchSlop = 20f),
        )
    }

    @Test
    fun degenerateTrackReturnsNull() {
        assertNull(
            ScrollbarGeometry.computeThumb(
                ScrollbarMetrics(4000, 1000, 0),
                trackTop = 100f,
                trackBottom = 100f,
                minThumbHeight = 48f,
            ),
        )
    }
}
