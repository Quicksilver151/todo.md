package com.renderinguser.todomd

import kotlin.math.abs
import kotlin.math.roundToInt

/** Layout/timing constants and pure math for the custom scrollbar (PLAN.md §7.2). */
object ScrollbarSpec {
    const val LANE_WIDTH_DP = 24
    const val TRACK_CENTER_FROM_RIGHT_DP = 12
    const val TRACK_WIDTH_DP = 3
    const val THUMB_WIDTH_DP = 6
    const val TRACK_INSET_TOP_DP = 8
    const val TRACK_INSET_BOTTOM_DP = 8
    const val MIN_THUMB_HEIGHT_DP = 48
    const val HANDLE_TOUCH_WIDTH_DP = 40
    const val AUTO_HIDE_DELAY_MS = 500L
    const val FADE_IN_MS = 100L
    const val FADE_OUT_MS = 220L
    const val DIM_ALPHA = 0.35f
    const val PRESS_ACTIVATE_MS = 180L
}

/** Pure direction decision while a scrollbar-lane touch is still pending. */
enum class ScrollbarLaneMove { PENDING, ACTIVATE, ABORT_BACK }

object ScrollbarGestureLogic {
    /**
     * Classify a lane touch delta: horizontal-dominant swipes (Android right-edge Back
     * gesture) abort without activating the scrollbar; vertical-dominant movement beyond
     * slop activates scrubbing; small jitter stays pending.
     */
    fun classify(dx: Float, dy: Float, touchSlop: Float): ScrollbarLaneMove {
        val adx = abs(dx)
        val ady = abs(dy)
        val slop = touchSlop.coerceAtLeast(0f)
        if (adx > slop && adx > ady) return ScrollbarLaneMove.ABORT_BACK
        if (ady > slop && ady >= adx) return ScrollbarLaneMove.ACTIVATE
        return ScrollbarLaneMove.PENDING
    }
}

data class ScrollbarMetrics(
    val contentHeight: Int,
    val viewportHeight: Int,
    val scrollOffset: Int,
) {
    val maxScroll: Int get() = (contentHeight - viewportHeight).coerceAtLeast(0)
}

data class ScrollbarThumb(
    val trackTop: Float,
    val trackBottom: Float,
    val thumbTop: Float,
    val thumbHeight: Float,
    val maxScroll: Int,
) {
    val travel: Float get() = (trackBottom - trackTop - thumbHeight).coerceAtLeast(0f)
    val thumbBottom: Float get() = thumbTop + thumbHeight
}

/** Pure scrollbar thumb geometry shared by the rendered document and raw editor. */
object ScrollbarGeometry {
    /** Returns null when the content fits (no scrollbar) or the track has no usable height. */
    fun computeThumb(
        metrics: ScrollbarMetrics,
        trackTop: Float,
        trackBottom: Float,
        minThumbHeight: Float,
    ): ScrollbarThumb? {
        if (metrics.viewportHeight <= 0 || metrics.contentHeight <= 0) return null
        val maxScroll = metrics.maxScroll
        if (maxScroll <= 0) return null
        val trackHeight = trackBottom - trackTop
        if (trackHeight <= 0f) return null
        val ratio = (metrics.viewportHeight.toFloat() / metrics.contentHeight.toFloat())
            .coerceIn(0f, 1f)
        val thumbHeight = maxOf(minThumbHeight, trackHeight * ratio).coerceAtMost(trackHeight)
        val travel = (trackHeight - thumbHeight).coerceAtLeast(0f)
        val offset = metrics.scrollOffset.coerceIn(0, maxScroll)
        val progress = offset.toFloat() / maxScroll.toFloat()
        return ScrollbarThumb(
            trackTop = trackTop,
            trackBottom = trackBottom,
            thumbTop = trackTop + progress * travel,
            thumbHeight = thumbHeight,
            maxScroll = maxScroll,
        )
    }

    /** Map a thumb top position (clamped to the track) to a scroll offset. */
    fun scrollOffsetForThumbTop(thumbTop: Float, thumb: ScrollbarThumb): Int {
        if (thumb.maxScroll <= 0 || thumb.travel <= 0f) return 0
        val maxTop = thumb.trackBottom - thumb.thumbHeight
        val clamped = thumbTop.coerceIn(thumb.trackTop, maxTop.coerceAtLeast(thumb.trackTop))
        val progress = ((clamped - thumb.trackTop) / thumb.travel).coerceIn(0f, 1f)
        return (progress * thumb.maxScroll.toDouble()).roundToInt().coerceIn(0, thumb.maxScroll)
    }
}
