package com.renderinguser.todomd

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.EditText
import android.widget.ScrollView
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.Theme
import dev.todomd.core.ThemeCatalog

/**
 * Shared custom vertical scrollbar used by [DocumentScrollView] and [RawMarkdownEditText]
 * (PLAN.md §7.2): themed thumb/track, proportional geometry, invisible-at-rest / dim-
 * while-scrolling / full-while-pressed states and a reserved right-edge lane that scrubs
 * the scroll offset without touching document rows/edit text.
 */
internal class ScrollbarController(
    private val view: View,
    private val metrics: () -> ScrollbarMetrics,
    private val scrollToOffset: (Int) -> Unit,
    private val onLaneTouch: () -> Unit = {},
) {
    private val density = view.resources.displayMetrics.density
    private var theme: Theme = ThemeCatalog.default
    private var accentRole: AccentRole = AccentRole.LAVENDER
    private var bottomInsetPx = 0

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private var alpha = 0f
    private var targetAlpha = 0f
    private var animator: ValueAnimator? = null
    private var idleRunnable: Runnable? = null
    private var dragging = false
    private var swallowLane = false
    private var pendingLane = false
    private var abortedLane = false
    private var activePointerId = -1
    private var grabOffset = 0f
    private var pendingGrabOffset: Float? = null
    private var laneDownX = 0f
    private var laneDownY = 0f
    private var laneY = 0f
    private var pressActivationRunnable: Runnable? = null
    private val touchSlop = ViewConfiguration.get(view.context).scaledTouchSlop.toFloat()

    fun setTheme(theme: Theme, accentRole: AccentRole) {
        this.theme = theme
        this.accentRole = accentRole
        view.invalidate()
    }

    fun setBottomInsetPx(px: Int) {
        val coerced = px.coerceAtLeast(0)
        if (coerced == bottomInsetPx) return
        bottomInsetPx = coerced
        view.invalidate()
    }

    fun onScrolled() {
        if (currentThumb() == null) {
            if (!dragging) hideImmediately()
            view.invalidate()
            return
        }
        if (dragging) {
            cancelIdleTimer()
            animateAlpha(1f, ScrollbarSpec.FADE_IN_MS)
        } else {
            showScrollingDim()
        }
        view.invalidate()
    }

    fun onLayoutChange() {
        if (currentThumb() == null) {
            if (!dragging) hideImmediately()
            else view.invalidate()
            return
        }
        // Layout/content changes alone do not flash the bar; if a scroll/press state is
        // currently showing, keep its timer running.
        if (!dragging && alpha > 0f) scheduleHide()
        view.invalidate()
    }

    fun onDetached() {
        cancelIdleTimer()
        cancelPressActivation()
        animator?.cancel()
        animator = null
        dragging = false
        swallowLane = false
        pendingLane = false
        abortedLane = false
        activePointerId = -1
        pendingGrabOffset = null
    }

    fun draw(canvas: Canvas) {
        if (alpha <= 0.01f) return
        val thumb = currentThumb() ?: return
        val cx = view.width - dp(ScrollbarSpec.TRACK_CENTER_FROM_RIGHT_DP)
        val trackHalf = dp(ScrollbarSpec.TRACK_WIDTH_DP) / 2f
        val thumbHalf = dp(ScrollbarSpec.THUMB_WIDTH_DP) / 2f
        if (cx + thumbHalf <= 0f || view.height <= 0) return

        trackPaint.color = theme.baseArgb(BaseRole.OVERLAY0)
        trackPaint.alpha = (alpha * 115f).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(
            cx - trackHalf,
            thumb.trackTop,
            cx + trackHalf,
            thumb.trackBottom,
            trackHalf,
            trackHalf,
            trackPaint,
        )

        thumbPaint.color = theme.accentArgb(accentRole)
        thumbPaint.alpha = (alpha * if (dragging) 255f else 238f).toInt().coerceIn(0, 255)
        canvas.drawRoundRect(
            cx - thumbHalf,
            thumb.thumbTop,
            cx + thumbHalf,
            thumb.thumbBottom,
            thumbHalf,
            thumbHalf,
            thumbPaint,
        )
    }

    /**
     * Handle touch events in the right-edge scrollbar lane. Returns true when the event was
     * consumed by the scrollbar (including when content fits so the reserved lane stays inert).
     */
    fun onTouchEvent(event: MotionEvent): Boolean {
        val width = view.width
        if (width <= 0) return false
        val laneLeft = width - dp(ScrollbarSpec.LANE_WIDTH_DP)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.x
                val y = event.y
                if (x < laneLeft || x > width) return false
                val thumb = currentThumb()
                if (thumb == null) {
                    // Reserved lane stays inert when content fits (no scrollbar exists).
                    swallowLane = true
                    pendingLane = false
                    abortedLane = false
                    dragging = false
                    activePointerId = event.getPointerId(0)
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                swallowLane = false
                abortedLane = false
                pendingLane = true
                dragging = false
                activePointerId = event.getPointerId(0)
                laneDownX = x
                laneDownY = y
                laneY = y
                pendingGrabOffset =
                    if (y >= thumb.thumbTop && y <= thumb.thumbBottom) y - thumb.thumbTop else null
                view.parent?.requestDisallowInterceptTouchEvent(true)
                schedulePressActivation()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && !swallowLane && !pendingLane && !abortedLane) return false
                val index = event.findPointerIndex(activePointerId)
                if (index < 0) return true
                val x = event.getX(index)
                val y = event.getY(index)
                if (swallowLane || abortedLane) return true
                if (pendingLane) {
                    laneY = y
                    when (ScrollbarGestureLogic.classify(x - laneDownX, y - laneDownY, touchSlop)) {
                        ScrollbarLaneMove.ABORT_BACK -> {
                            abortLaneGesture()
                            return true
                        }
                        ScrollbarLaneMove.ACTIVATE -> {
                            activateLaneScrub()
                            dragLaneTo(y)
                            return true
                        }
                        ScrollbarLaneMove.PENDING -> return true
                    }
                }
                if (dragging) {
                    laneY = y
                    dragLaneTo(y)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging && !swallowLane && !pendingLane && !abortedLane) return false
                cancelPressActivation()
                if (event.actionMasked == MotionEvent.ACTION_UP && pendingLane && !abortedLane) {
                    val index = event.findPointerIndex(activePointerId)
                    if (index >= 0) {
                        val x = event.getX(index)
                        val y = event.getY(index)
                        laneY = y
                        when (ScrollbarGestureLogic.classify(x - laneDownX, y - laneDownY, touchSlop)) {
                            ScrollbarLaneMove.ABORT_BACK -> abortLaneGesture()
                            ScrollbarLaneMove.ACTIVATE -> {
                                activateLaneScrub()
                                dragLaneTo(y)
                            }
                            ScrollbarLaneMove.PENDING -> activateLaneScrub()
                        }
                    } else {
                        activateLaneScrub()
                    }
                }
                val wasDragging = dragging
                dragging = false
                swallowLane = false
                pendingLane = false
                abortedLane = false
                activePointerId = -1
                pendingGrabOffset = null
                view.parent?.requestDisallowInterceptTouchEvent(false)
                if (wasDragging) {
                    animateAlpha(ScrollbarSpec.DIM_ALPHA, ScrollbarSpec.FADE_OUT_MS)
                    scheduleHide()
                }
                view.invalidate()
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                return dragging || swallowLane || pendingLane || abortedLane
            }
            else -> return dragging || swallowLane || pendingLane || abortedLane
        }
    }

    private fun schedulePressActivation() {
        cancelPressActivation()
        val runnable = Runnable {
            pressActivationRunnable = null
            if (pendingLane && !abortedLane) {
                activateLaneScrub()
                view.invalidate()
            }
        }
        pressActivationRunnable = runnable
        view.postDelayed(runnable, ScrollbarSpec.PRESS_ACTIVATE_MS)
    }

    private fun cancelPressActivation() {
        val runnable = pressActivationRunnable ?: return
        pressActivationRunnable = null
        view.removeCallbacks(runnable)
    }

    private fun abortLaneGesture() {
        cancelPressActivation()
        pendingLane = false
        abortedLane = true
        pendingGrabOffset = null
    }

    private fun activateLaneScrub() {
        if (!pendingLane) return
        val thumb = currentThumb()
        cancelPressActivation()
        pendingLane = false
        if (thumb == null) {
            pendingGrabOffset = null
            return
        }
        onLaneTouch()
        dragging = true
        cancelIdleTimer()
        animateAlpha(1f, ScrollbarSpec.FADE_IN_MS)
        val offset = pendingGrabOffset
        pendingGrabOffset = null
        if (offset != null) {
            grabOffset = offset
        } else {
            grabOffset = thumb.thumbHeight / 2f
            val maxTop = (thumb.trackBottom - thumb.thumbHeight).coerceAtLeast(thumb.trackTop)
            val newTop = (laneY - grabOffset).coerceIn(thumb.trackTop, maxTop)
            scrollToOffset(ScrollbarGeometry.scrollOffsetForThumbTop(newTop, thumb))
        }
        view.invalidate()
    }

    private fun dragLaneTo(y: Float) {
        val thumb = currentThumb() ?: return
        val maxTop = (thumb.trackBottom - thumb.thumbHeight).coerceAtLeast(thumb.trackTop)
        val newTop = (y - grabOffset).coerceIn(thumb.trackTop, maxTop)
        scrollToOffset(ScrollbarGeometry.scrollOffsetForThumbTop(newTop, thumb))
        view.invalidate()
    }

    private fun currentThumb(): ScrollbarThumb? {
        val trackTop = dp(ScrollbarSpec.TRACK_INSET_TOP_DP)
        val trackBottom = (view.height - dp(ScrollbarSpec.TRACK_INSET_BOTTOM_DP) - bottomInsetPx)
            .coerceAtLeast(trackTop)
        return ScrollbarGeometry.computeThumb(
            metrics = metrics(),
            trackTop = trackTop,
            trackBottom = trackBottom,
            minThumbHeight = dp(ScrollbarSpec.MIN_THUMB_HEIGHT_DP),
        )
    }

    private fun showScrollingDim() {
        cancelIdleTimer()
        animateAlpha(ScrollbarSpec.DIM_ALPHA, ScrollbarSpec.FADE_IN_MS)
        scheduleHide()
    }

    private fun scheduleHide() {
        cancelIdleTimer()
        val runnable = Runnable {
            if (!dragging) animateAlpha(0f, ScrollbarSpec.FADE_OUT_MS)
        }
        idleRunnable = runnable
        view.postDelayed(runnable, ScrollbarSpec.AUTO_HIDE_DELAY_MS)
    }

    private fun cancelIdleTimer() {
        val runnable = idleRunnable ?: return
        idleRunnable = null
        view.removeCallbacks(runnable)
    }

    private fun hideImmediately() {
        cancelIdleTimer()
        animator?.cancel()
        animator = null
        targetAlpha = 0f
        if (alpha != 0f) {
            alpha = 0f
            view.invalidate()
        }
    }

    private fun animateAlpha(target: Float, durationMs: Long) {
        if (targetAlpha == target && (animator?.isRunning == true || alpha == target)) return
        animator?.cancel()
        targetAlpha = target
        if (alpha == target) return
        val anim = ValueAnimator.ofFloat(alpha, target)
        anim.duration = durationMs
        anim.addUpdateListener { valueAnimator ->
            alpha = valueAnimator.animatedValue as Float
            view.invalidate()
        }
        animator = anim
        anim.start()
    }

    private fun dp(value: Int): Float = value * density
}

/** Rendered-document [ScrollView] with the shared auto-hiding themed scrollbar. */
class DocumentScrollView(context: Context) : ScrollView(context) {
    private val scrollbar = ScrollbarController(
        view = this,
        metrics = {
            ScrollbarMetrics(
                contentHeight = getChildAt(0)?.height ?: 0,
                viewportHeight = height,
                scrollOffset = scrollY,
            )
        },
        scrollToOffset = { scrollTo(0, it) },
    )

    init {
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
    }

    fun setScrollbarTheme(theme: Theme, accentRole: AccentRole) {
        scrollbar.setTheme(theme, accentRole)
    }

    fun setScrollbarBottomInset(px: Int) {
        scrollbar.setBottomInsetPx(px)
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        scrollbar.onScrolled()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        scrollbar.onLayoutChange()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        // ScrollView leaves the dispatch canvas scrolled by -scrollY; draw the thumb in
        // viewport coordinates so it sits over the right-edge lane regardless of scroll.
        canvas.save()
        canvas.translate(0f, scrollY.toFloat())
        scrollbar.draw(canvas)
        canvas.restore()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (scrollbar.onTouchEvent(event)) return true
        return super.dispatchTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        scrollbar.onDetached()
        super.onDetachedFromWindow()
    }
}

/** Raw Markdown editor [EditText] with the same auto-hiding themed scrollbar. */
class RawMarkdownEditText(context: Context) : EditText(context) {
    var onScrollbarTouched: (() -> Unit)? = null

    private val scrollbar = ScrollbarController(
        view = this,
        metrics = {
            ScrollbarMetrics(
                contentHeight = computeVerticalScrollRange().coerceAtLeast(0),
                viewportHeight = computeVerticalScrollExtent().coerceAtLeast(0),
                scrollOffset = computeVerticalScrollOffset().coerceAtLeast(0),
            )
        },
        scrollToOffset = { scrollTo(0, it) },
        onLaneTouch = { onScrollbarTouched?.invoke() },
    )

    init {
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
    }

    fun setScrollbarTheme(theme: Theme, accentRole: AccentRole) {
        scrollbar.setTheme(theme, accentRole)
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        scrollbar.onScrolled()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        scrollbar.onLayoutChange()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        scrollbar.draw(canvas)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (scrollbar.onTouchEvent(event)) return true
        return super.dispatchTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        scrollbar.onDetached()
        super.onDetachedFromWindow()
    }
}
