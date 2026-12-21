package com.renderinguser.todomd

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.ScrollView
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.BlockQuote
import dev.todomd.core.Bullet
import dev.todomd.core.DropPosition
import dev.todomd.core.Heading
import dev.todomd.core.InlineParser
import dev.todomd.core.InlineStyle
import dev.todomd.core.InlineText
import dev.todomd.core.ListItem
import dev.todomd.core.ListMarker
import dev.todomd.core.ParsedDocument
import dev.todomd.core.SyntaxHighlighter
import dev.todomd.core.Table
import dev.todomd.core.Task
import dev.todomd.core.TaskStates
import dev.todomd.core.Theme
import dev.todomd.core.ThemeCatalog
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Geometry/style for mounting an inline EditText over a row's text area. */
data class InlineEditGeometry(
    val blockId: Int,
    val left: Int,
    val top: Int,
    val width: Int,
    val textSizeSp: Float,
    val textColor: Int,
    val bold: Boolean,
    val lineSpacingMult: Float,
)

private enum class CollapseAnimationMode { COLLAPSE, EXPAND }

/** Scroll anchor captured before a view-mode rebuild: source line + pixel offset. */
data class DocumentScrollAnchor(val line: Int, val offsetPx: Int)

/**
 * Custom-drawn Markdown document view (PLAN.md §7.2–§7.3). Flattens the visible document
 * into rows, caches a StaticLayout per row for the current width/document/theme and draws
 * only rows intersecting the canvas clip bounds. View mode: whole-row tap toggles tasks,
 * heading tap collapses, long-press opens state picker/menus. Edit mode adds right-edge
 * drag handles, drag-to-reorder with drop indicator/auto-scroll, swipe-left delete with
 * translation/fade, tap-checkbox toggle, and task/bullet text edit callbacks.
 */
class DocumentView(context: Context) : View(context) {
    interface Listener {
        /** Tap task text in View mode (or Full Markdown View) to toggle empty ↔ checked. */
        fun onTaskClick(task: Task)
        /** Tap a task's square/state icon to open the variant picker. */
        fun onTaskCheckboxClick(task: Task)
        /** Long-press task text in Todo mode to enter/update multi-select. */
        fun onTaskTextLongPress(task: Task)
        /** Tap task text in Todo Edit to start in-place editing (or toggle selection while multi-selecting). */
        fun onItemTextClick(item: ListItem)
        /** Tap a heading title in edit mode to start in-place editing. */
        fun onHeadingTitleClick(heading: Heading)
        fun onHeadingClick(heading: Heading)
        /** Long-press on a task/heading/bullet row. */
        fun onRowLongPress(row: DocumentRow, x: Float, y: Float)
        /** Long-press on the edit-mode drag handle (or heading row). */
        fun onHandleLongPress(row: DocumentRow, x: Float, y: Float)
        /** Swipe-left past threshold in edit mode. */
        fun onRowSwipeDelete(row: DocumentRow)
        /** Completed drag-reorder drop in edit mode. */
        fun onReorderDrop(blockId: Int, position: DropPosition)
        /** Completed multi-select group drag drop in Todo Edit. */
        fun onGroupReorderDrop(blockIds: List<Int>, position: DropPosition) {}
        /** Any touch on the document; returns true if an inline editor was active and consumed it. */
        fun onContentTouchDown(): Boolean
        /** Open an external http/https/mailto link from view-mode markdown content. */
        fun onLinkClick(url: String) {}
    }

    private class RowLayout(
        val row: DocumentRow,
        val top: Int,
        val bottom: Int,
        val textLayout: StaticLayout?,
        val textPaint: TextPaint?,
        val textX: Int,
        val textTop: Int,
        val indentLeft: Int,
        val guideDepth: Int = 0,
        val chevronRes: Int = 0,
        val chevronLeft: Int = 0,
        val chevronTop: Int = 0,
        val chevronSize: Int = 0,
        val iconRes: Int = 0,
        val iconTint: Int = 0,
        val iconLeft: Int = 0,
        val iconTop: Int = 0,
        val iconSize: Int = 0,
        val markerLabel: String? = null,
        val markerColor: Int = 0,
        val codeBackground: Boolean = false,
        val rowQuoteBar: Boolean = false,
        val rowQuoteColor: Int = 0,
        val rowRule: Boolean = false,
        val inline: InlineText? = null,
        val table: TableBlockLayout? = null,
    )

    private class TableCellLayout(
        val left: Int,
        val top: Int,
        val layout: StaticLayout,
        val inline: InlineText,
    )

    private class TableBlockLayout(
        val left: Int,
        val right: Int,
        val colLefts: IntArray,
        val colRights: IntArray,
        val rowTops: IntArray,
        val rowBottoms: IntArray,
        val cells: List<TableCellLayout>,
    )

    var listener: Listener? = null

    private var theme: Theme = ThemeCatalog.default
    private var accentRole: AccentRole = AccentRole.LAVENDER
    private var editMode = false
    private var contentMode: ContentMode = ContentMode.TODO
    private var document: ParsedDocument? = null
    private val collapsedCalloutKeys = HashSet<Int>()
    private val expandedCalloutKeys = HashSet<Int>()
    private var cornerRadiusPx: Float = 0f
    private var rows: List<DocumentRow> = emptyList()
    private val optimisticStates = HashMap<Int, Char>()
    private var editingBlockId: Int? = null
    private var selectedTaskIds: Set<Int> = emptySet()
    private var contentBottomPadding = 0
    private var dragCollapsedHeading = false
    private var dragCollapsedHeadingId = -1
    private var rowLayouts: List<RowLayout> = emptyList()
    private var layoutsReady = false
    private var layoutWidth = -1
    private var totalHeight = 0

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    // Touch / edit-mode gesture state
    private var downX = 0f
    private var downY = 0f
    private var downRow: RowLayout? = null
    private var handleCandidate: RowLayout? = null
    private var longPressFired = false
    private var suppressGestureForTouch = false
    private var swiping = false
    private var rippleAnimator: ValueAnimator? = null
    private var rippleActive = false
    private var ripplePressing = false
    private var rippleX = 0f
    private var rippleY = 0f
    private var rippleTop = 0f
    private var rippleBottom = 0f
    private var rippleMaxRadius = 0f
    private var rippleExpand = 0f
    private var rippleFade = 1f
    private var swipeInfo: RowLayout? = null
    private var swipeTranslationX = 0f
    private var dragging = false
    private var dragInfo: RowLayout? = null
    private var dragBlockId = -1
    private var dragStartLine = 0
    private var dragEndLine = 0
    private var dragSectionIndex = -1
    private var dragDownX = 0f
    private var dragDownY = 0f
    private var dragOffsetX = 0f
    private var dragOffsetY = 0f
    private var dragTouchY = 0f
    private var dragAutoScrollRemainder = 0f
    private var dragRows: List<GestureRow> = emptyList()
    private var dragTarget: GestureDrop? = null
    private var dragRowIds: Set<Int> = emptySet()
    private var dragGroupMode = false
    private var dragGroupBlockIds: List<Int> = emptyList()
    private var dragGroupRanges: List<IntRange> = emptyList()

    // Heading collapse/expand slide animation (PLAN.md §7.2, R9.19/R9.20)
    private var collapseAnimator: ValueAnimator? = null
    private var collapseAnimMode = CollapseAnimationMode.COLLAPSE
    private var collapseOldDescendants: List<RowLayout> = emptyList()
    private var collapseHeadingBottom = 0
    private var collapseNewHeadingIndex = -1
    private var collapseShiftPx = 0
    private var collapseProgress = 1f
    private var collapseHeightOffset = 0

    private val isCollapseAnimating: Boolean
        get() = collapseAnimator != null && collapseShiftPx > 0 && collapseProgress < 1f
    private val dragAutoScroll = object : Runnable {
        override fun run() {
            if (!dragging) return
            // DocumentView is wrapped in documentContainer; resolve the ancestor ScrollView.
            val scroll = findScrollView() ?: return
            val viewportTop = scroll.scrollY.toFloat()
            val viewportBottom = viewportTop + scroll.height
            val delta = EditGestureLogic.dragAutoScrollStep(
                viewportTop = viewportTop,
                viewportBottom = viewportBottom,
                touchY = dragTouchY,
                edgeZonePx = dp(EditGestureLogic.DRAG_EDGE_SCROLL_ZONE_DP),
                maxStepPx = dp(EditGestureLogic.DRAG_EDGE_SCROLL_MAX_DP),
            )
            if (delta == 0f) {
                dragAutoScrollRemainder = 0f
                postOnAnimation(this)
                return
            }
            // Accumulate fractions so slow edge speeds still scroll smoothly.
            val wanted = delta + dragAutoScrollRemainder
            val stepInt = wanted.toInt()
            dragAutoScrollRemainder = wanted - stepInt
            if (stepInt != 0) {
                val before = scroll.scrollY
                scroll.scrollBy(0, stepInt)
                val actual = (scroll.scrollY - before).toFloat()
                if (actual != 0f) {
                    dragTouchY += actual
                    dragOffsetY = dragTouchY - dragDownY
                    updateDragTarget()
                    invalidate()
                }
            }
            postOnAnimation(this)
        }
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND
    }
    private val markerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val codeRect = RectF()

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                performClick()
                handleTap(e.x, e.y)
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                longPressFired = true
                handleLongPress(e.x, e.y)
            }
        },
    )

    init {
        isClickable = true
        isFocusable = true
        contentDescription = context.getString(R.string.document_view_description)
    }

    fun hasDocument(): Boolean = document != null

    /** Capture the top visible source line and offset before switching view modes. */
    fun captureScrollAnchor(scrollY: Int): DocumentScrollAnchor? {
        if (!layoutsReady) ensureLayouts()
        if (rowLayouts.isEmpty()) return null
        val info = rowLayouts.firstOrNull { it.bottom > scrollY }
            ?: rowLayouts.lastOrNull { it.top <= scrollY }
            ?: rowLayouts.first()
        return DocumentScrollAnchor(rowSourceLine(info.row), scrollY - info.top)
    }

    /** Restore a captured anchor after view-mode relayout, even if content expanded. */
    fun restoreScrollAnchor(anchor: DocumentScrollAnchor?, scroll: ScrollView) {
        if (anchor == null) return
        ensureLayouts()
        if (rowLayouts.isEmpty()) return
        val index = ScrollAnchorLogic.selectRestoreRow(rowLayouts.map { rowSourceLine(it.row) }, anchor.line)
        if (index < 0) return
        val info = rowLayouts[index]
        val maxScroll = (totalHeight + contentBottomPadding - scroll.height).coerceAtLeast(0)
        val target = (info.top + anchor.offsetPx).coerceIn(0, maxScroll)
        scroll.scrollTo(0, target)
    }

    private fun rowSourceLine(row: DocumentRow): Int {
        val doc = document ?: return 0
        if (row is ContinuationRow) return row.lineIndex
        return doc.block(row.blockId)?.startLine ?: 0
    }

    fun setCornerRadius(px: Float) {
        if (cornerRadiusPx == px) return
        cornerRadiusPx = px.coerceAtLeast(0f)
        invalidate()
    }

    fun setTheme(theme: Theme, accentRole: AccentRole) {
        if (this.theme.id == theme.id && this.accentRole == accentRole) return
        cancelCollapseAnimation()
        cancelRowRipple()
        this.theme = theme
        this.accentRole = accentRole
        invalidateLayouts()
        requestLayout()
        invalidate()
    }

    fun setEditMode(edit: Boolean) {
        if (editMode == edit) return
        cancelCollapseAnimation()
        cancelRowRipple()
        editMode = edit
        resetTransientGestures()
        invalidateLayouts()
        requestLayout()
        invalidate()
    }

    fun setContentMode(mode: ContentMode) {
        if (contentMode == mode) return
        cancelCollapseAnimation()
        cancelRowRipple()
        contentMode = mode
        resetTransientGestures()
        rows = currentRows()
        invalidateLayouts()
        requestLayout()
        invalidate()
    }

    private fun currentRows(
        doc: ParsedDocument? = document,
        forceCollapsedHeadingLevel: Int? = null,
        forceCollapsedHeadingId: Int? = null,
    ): List<DocumentRow> = doc?.let {
        DocumentRows.build(
            it,
            contentMode,
            forceCollapsedHeadingLevel,
            forceCollapsedHeadingId,
        )
    } ?: emptyList()

    /** Extra scrollable blank space below the last row (edit-mode FAB clearance). */
    fun setContentBottomPadding(px: Int) {
        val coerced = px.coerceAtLeast(0)
        if (contentBottomPadding == coerced) return
        contentBottomPadding = coerced
        requestLayout()
        invalidate()
    }

    fun setDocument(document: ParsedDocument?) {
        val oldDocument = this.document
        val oldRows = rows
        val oldLayouts = if (layoutsReady) rowLayouts else emptyList()
        val oldTotalHeight = totalHeight
        val oldWidth = if (width > 0) width else layoutWidth
        cancelCollapseAnimation()
        resetTransientGestures()
        this.document = document
        editingBlockId = null
        optimisticStates.clear()
        val newRows = currentRows(document)
        rows = newRows
        invalidateLayouts()
        val collapseId = CollapseAnimation.collapseTransitionId(oldDocument, document)
        val expandId = if (collapseId == null) {
            CollapseAnimation.expandTransitionId(oldDocument, document)
        } else {
            null
        }
        if ((collapseId != null || expandId != null) && document != null &&
            oldWidth > 0 && oldLayouts.isNotEmpty() && oldLayouts.size == oldRows.size
        ) {
            buildLayouts(oldWidth)
            if (collapseId != null) {
                startCollapseTransitionAnimation(oldRows, oldLayouts, oldTotalHeight, collapseId)
            } else if (expandId != null) {
                startExpandTransitionAnimation(oldRows, oldLayouts, oldTotalHeight, expandId)
            }
        }
        requestLayout()
        invalidate()
    }

    /** Current rows/layouts are collapsed; slide old expanded descendants into the heading. */
    private fun startCollapseTransitionAnimation(
        oldRows: List<DocumentRow>,
        oldLayouts: List<RowLayout>,
        oldTotalHeight: Int,
        headingId: Int,
    ): Boolean {
        val oldHeadingIndex = oldRows.indexOfFirst {
            it is HeadingRow && it.heading.id == headingId
        }
        val newHeadingIndex = rowLayouts.indexOfFirst {
            (it.row as? HeadingRow)?.heading?.id == headingId
        }
        val oldDescendantLayouts = CollapseAnimation
            .collapsingRowIndices(oldRows, headingId)
            .mapNotNull { oldLayouts.getOrNull(it) }
        val collapsedHeight = oldTotalHeight - totalHeight
        val expectedHeight = oldDescendantLayouts
            .sumOf { (it.bottom - it.top).toLong() }
            .toInt()
        if (oldHeadingIndex < 0 || newHeadingIndex < 0 ||
            oldDescendantLayouts.isEmpty() ||
            collapsedHeight <= 0 || collapsedHeight != expectedHeight
        ) {
            return false
        }
        collapseAnimMode = CollapseAnimationMode.COLLAPSE
        collapseOldDescendants = oldDescendantLayouts
        collapseHeadingBottom = oldLayouts[oldHeadingIndex].bottom
        collapseNewHeadingIndex = newHeadingIndex
        collapseShiftPx = collapsedHeight
        collapseHeightOffset = collapsedHeight
        collapseProgress = 0f
        startCollapseAnimator()
        return true
    }

    /** Current rows/layouts are expanded; slide them down out from the collapsed layout. */
    private fun startExpandTransitionAnimation(
        oldRows: List<DocumentRow>,
        oldLayouts: List<RowLayout>,
        oldTotalHeight: Int,
        headingId: Int,
    ): Boolean {
        val oldHeadingIndex = oldRows.indexOfFirst {
            it is HeadingRow && it.heading.id == headingId
        }
        val newHeadingIndex = rowLayouts.indexOfFirst {
            (it.row as? HeadingRow)?.heading?.id == headingId
        }
        val newDescendantLayouts = CollapseAnimation
            .collapsingRowIndices(rows, headingId)
            .mapNotNull { rowLayouts.getOrNull(it) }
        val expandedHeight = totalHeight - oldTotalHeight
        val expectedHeight = newDescendantLayouts
            .sumOf { (it.bottom - it.top).toLong() }
            .toInt()
        if (oldHeadingIndex < 0 || newHeadingIndex < 0 ||
            newDescendantLayouts.isEmpty() ||
            expandedHeight <= 0 || expandedHeight != expectedHeight
        ) {
            return false
        }
        collapseAnimMode = CollapseAnimationMode.EXPAND
        collapseOldDescendants = emptyList()
        collapseHeadingBottom = rowLayouts[newHeadingIndex].bottom
        collapseNewHeadingIndex = newHeadingIndex
        collapseShiftPx = expandedHeight
        collapseHeightOffset = -expandedHeight
        collapseProgress = 0f
        startCollapseAnimator()
        return true
    }

    private fun startCollapseAnimator() {
        collapseAnimator?.cancel()
        val animator = ValueAnimator.ofFloat(0f, 1f)
        animator.duration = CollapseAnimation.DURATION_MS
        animator.interpolator = AccelerateDecelerateInterpolator()
        animator.addUpdateListener { anim ->
            collapseProgress = anim.animatedValue as Float
            // Shrink/grow the measured view height with the moving content bottom (R9.22):
            // keeping a fixed old height clipped expansion to zero when no rows follow.
            val remaining = (collapseShiftPx * (1f - collapseProgress)).roundToInt()
            collapseHeightOffset = when (collapseAnimMode) {
                CollapseAnimationMode.COLLAPSE -> remaining
                CollapseAnimationMode.EXPAND -> -remaining
            }
            requestLayout()
            invalidate()
        }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (collapseAnimator === animation) {
                    collapseAnimator = null
                    collapseProgress = 1f
                    clearCollapseVisualState()
                    requestLayout()
                    invalidate()
                }
            }
        })
        collapseAnimator = animator
        animator.start()
    }

    private fun clearCollapseVisualState() {
        collapseAnimMode = CollapseAnimationMode.COLLAPSE
        collapseOldDescendants = emptyList()
        collapseHeadingBottom = 0
        collapseNewHeadingIndex = -1
        collapseShiftPx = 0
        collapseProgress = 1f
        collapseHeightOffset = 0
    }

    /** Finish any running collapse/expand animation immediately and restore normal drawing. */
    private fun cancelCollapseAnimation() {
        val animator = collapseAnimator
        collapseAnimator = null
        if (animator != null) {
            animator.removeAllListeners()
            animator.removeAllUpdateListeners()
            animator.cancel()
        }
        val hadState = collapseShiftPx > 0 ||
            collapseOldDescendants.isNotEmpty() ||
            collapseHeightOffset != 0
        clearCollapseVisualState()
        if (hadState) {
            requestLayout()
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        cancelCollapseAnimation()
        cancelRowRipple()
        super.onDetachedFromWindow()
    }

    /** Hide the painted text of [blockId] while an inline EditText overlays it. */
    fun setEditingBlock(blockId: Int?) {
        if (editingBlockId == blockId) return
        editingBlockId = blockId
        invalidate()
    }

    fun setSelectedTaskIds(ids: Set<Int>) {
        if (selectedTaskIds == ids) return
        selectedTaskIds = ids
        invalidate()
    }

    fun inlineEditGeometry(blockId: Int): InlineEditGeometry? {
        if (contentMode != ContentMode.TODO) return null
        if (!layoutsReady) ensureLayouts()
        val info = rowLayouts.firstOrNull {
            it.row.blockId == blockId && (it.row is HeadingRow || it.row is TaskRow)
        } ?: return null
        val layout = info.textLayout ?: return null
        val paint = info.textPaint ?: return null
        val spacing = if (info.row is HeadingRow) 1.12f else 1.18f
        return InlineEditGeometry(
            blockId = blockId,
            left = info.textX,
            top = info.textTop,
            width = layout.width.coerceAtLeast(1),
            textSizeSp = paint.textSize / scaledDensity,
            textColor = paint.color,
            bold = paint.typeface?.isBold == true,
            lineSpacingMult = spacing,
        )
    }

    /** Scroll the ancestor ScrollView so [blockId]'s row is comfortably in view. */
    fun scrollBlockIntoView(blockId: Int) {
        if (!layoutsReady) ensureLayouts()
        val info = rowLayouts.firstOrNull { it.row.blockId == blockId } ?: return
        val sv = findScrollView() ?: return
        val scrollOnce = {
            val viewportTop = sv.scrollY.toFloat()
            val viewportBottom = viewportTop + sv.height
            val marginTop = dp(72f)
            val marginBottom = maxOf(dp(24f), contentBottomPadding + dp(8f))
            val maxScroll = (totalHeight + contentBottomPadding - sv.height).coerceAtLeast(0)
            val target = when {
                info.top < viewportTop + marginTop ->
                    (info.top - marginTop).toInt()
                info.bottom > viewportBottom - marginBottom ->
                    (info.bottom + marginBottom - sv.height).toInt()
                else -> null
            }
            if (target != null) sv.smoothScrollTo(0, target.coerceIn(0, maxScroll))
        }
        sv.post(scrollOnce)
        sv.postDelayed(scrollOnce, 350L)
    }

    fun showOptimisticState(taskId: Int, state: Char) {
        optimisticStates[taskId] = state
        if (width > 0) {
            invalidateLayouts()
            buildLayouts(width)
            requestLayout()
            invalidate()
        }
    }

    fun clearOptimisticStates() {
        if (optimisticStates.isEmpty()) return
        optimisticStates.clear()
        invalidateLayouts()
        if (width > 0) buildLayouts(width)
        requestLayout()
        invalidate()
    }

    private fun invalidateLayouts() {
        layoutsReady = false
        layoutWidth = -1
        rowLayouts = emptyList()
        totalHeight = 0
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec).let {
            if (it > 0) it else resources.displayMetrics.widthPixels
        }
        buildLayouts(width)
        setMeasuredDimension(width, totalHeight + contentBottomPadding + collapseHeightOffset)
    }

    private fun ensureLayouts() {
        val width = if (width > 0) width else layoutWidth
        if (width > 0) buildLayouts(width)
    }

    private fun buildLayouts(width: Int) {
        if (width <= 0) return
        if (layoutsReady && layoutWidth == width) return
        layoutWidth = width
        val out = ArrayList<RowLayout>(rows.size)
        var y = 0
        for (row in rows) {
            val info = layoutRow(row, width, y)
            out.add(info)
            y = info.bottom
        }
        rowLayouts = out
        totalHeight = y
        layoutsReady = true
    }

    private fun pagePaddingPx(): Int = dpInt(PAGE_PADDING_DP)

    private fun layoutRow(row: DocumentRow, width: Int, top: Int): RowLayout {
        val theme = this.theme
        val pagePadding = pagePaddingPx()
        val indentStep = dpInt(INDENT_STEP_DP)
        val indentLeft = pagePadding + visualDepth(row.depth) * indentStep

        return when (row) {
            is HeadingRow -> layoutHeading(row, width, top, indentLeft)
            is TaskRow -> layoutTask(row, width, top, indentLeft)
            is BulletRow -> layoutBullet(row, width, top, indentLeft)
            is ContinuationRow -> layoutContinuation(row, width, top, pagePadding, indentStep)
            is ProseRow -> layoutProse(row, width, top, pagePadding)
            is CodeRow -> layoutCode(row, width, top, pagePadding)
            is BlockQuoteRow -> layoutBlockQuote(row, width, top, indentLeft)
            is TableRow -> layoutTable(row, width, top, pagePadding)
            is ThematicBreakRow -> layoutRule(row, width, top)
        }
    }

    private fun layoutHeading(row: HeadingRow, width: Int, top: Int, indentLeft: Int): RowLayout {
        val level = row.heading.level.coerceIn(1, 6)
        val color = theme.accentArgb(HeadingStyles.accentRole(level))
        val paint = textPaint(sp(HeadingStyles.textSizeSp(level)), color, Typeface.DEFAULT_BOLD)
        val inline = InlineParser.parse(row.heading.title)
        val text = buildInlineSpannable(inline, forceStrike = false, boldBase = true)
        val chevronSize = dpInt(18)
        val gap = dpInt(8)
        val textX = indentLeft + chevronSize + gap
        val textWidth = (width - textX - contentRightPadding()).coerceAtLeast(1)
        val layout = createLayout(text, paint, textWidth, 1.12f)
        val topPad = dpInt(
            when (level) {
                1 -> 28
                2 -> 22
                3 -> 18
                4 -> 14
                5 -> 12
                else -> 10
            },
        )
        val bottomPad = dpInt(10)
        val contentHeight = maxOf(layout.height, chevronSize)
        val height = topPad + contentHeight + bottomPad
        val rowBottom = top + height
        return RowLayout(
            row = row,
            top = top,
            bottom = rowBottom,
            textLayout = layout,
            textPaint = paint,
            textX = textX,
            textTop = top + topPad + (contentHeight - layout.height) / 2,
            indentLeft = indentLeft,
            chevronRes = HeadingStyles.chevronRes(row.heading.collapsed),
            chevronLeft = indentLeft,
            chevronTop = top + topPad + (contentHeight - chevronSize) / 2,
            chevronSize = chevronSize,
        )
    }

    private fun layoutTask(row: TaskRow, width: Int, top: Int, indentLeft: Int): RowLayout {
        val stateChar = optimisticStates[row.task.id] ?: row.task.state
        val style = StateStyles.of(TaskStates.kindOf(stateChar))
        val strike = style.strikeText
        val baseColor = if (strike) theme.baseArgb(BaseRole.OVERLAY2) else theme.baseArgb(BaseRole.TEXT)
        val paint = textPaint(sp(BODY_TEXT_SP), baseColor, Typeface.DEFAULT)
        val text = buildInlineSpannable(InlineParser.parse(row.task.text), forceStrike = strike, boldBase = false)
        val iconSize = dpInt(24)
        val gap = dpInt(12)
        val textX = indentLeft + iconSize + gap
        val textWidth = (width - textX - contentRightPadding()).coerceAtLeast(1)
        val layout = createLayout(text, paint, textWidth, 1.18f)
        val minHeight = dpInt(44)
        val vPad = dpInt(10)
        val height = maxOf(minHeight, layout.height + vPad * 2)
        val rowBottom = top + height
        val iconTop = top + (height - iconSize) / 2
        return RowLayout(
            row = row,
            top = top,
            bottom = rowBottom,
            textLayout = layout,
            textPaint = paint,
            textX = textX,
            textTop = top + maxOf(vPad, (height - layout.height) / 2),
            indentLeft = indentLeft,
            guideDepth = visualDepth(row.depth),
            iconRes = style.iconRes,
            iconTint = style.argb(theme),
            iconLeft = indentLeft,
            iconTop = iconTop,
            iconSize = iconSize,
        )
    }

    private fun layoutBullet(row: BulletRow, width: Int, top: Int, indentLeft: Int): RowLayout {
        val paint = textPaint(sp(BODY_TEXT_SP), theme.baseArgb(BaseRole.TEXT), Typeface.DEFAULT)
        val inline = InlineParser.parse(row.bullet.text)
        val text = buildInlineSpannable(inline, forceStrike = false, boldBase = false)
        val iconSize = dpInt(24)
        val gap = dpInt(12)
        val textX = indentLeft + iconSize + gap
        val textWidth = (width - textX - contentRightPadding()).coerceAtLeast(1)
        val layout = createLayout(text, paint, textWidth, 1.18f)
        val height = maxOf(dpInt(40), layout.height + dpInt(16))
        val rowBottom = top + height
        val markerColor = theme.accentArgb(BulletStyles.accentRole(row.bullet.listMarker.kind))
        val markerIcon = BulletStyles.markerIconRes(row.bullet.listMarker.kind)
        val orderedLabel = BulletStyles.orderedLabel(row.bullet.listMarker)
        return RowLayout(
            row = row,
            top = top,
            bottom = rowBottom,
            textLayout = layout,
            textPaint = paint,
            textX = textX,
            textTop = top + maxOf(dpInt(8), (height - layout.height) / 2),
            indentLeft = indentLeft,
            guideDepth = visualDepth(row.depth),
            iconRes = markerIcon ?: 0,
            iconTint = markerColor,
            iconLeft = indentLeft,
            iconTop = top + (height - iconSize) / 2,
            iconSize = if (markerIcon != null) iconSize else 0,
            markerLabel = orderedLabel,
            markerColor = markerColor,
            inline = inline,
        )
    }

    private fun layoutContinuation(
        row: ContinuationRow,
        width: Int,
        top: Int,
        pagePadding: Int,
        indentStep: Int,
    ): RowLayout {
        val color = theme.baseArgb(BaseRole.SUBTEXT0)
        val paint = textPaint(sp(14f), color, Typeface.DEFAULT)
        val text = SpannableStringBuilder(row.text.trim())
        val parentDepth = visualDepth((row.depth - 1).coerceAtLeast(0))
        val textX = pagePadding + parentDepth * indentStep + dpInt(24) + dpInt(12)
        val textWidth = (width - textX - contentRightPadding()).coerceAtLeast(1)
        val layout = createLayout(text, paint, textWidth, 1.15f)
        val height = maxOf(dpInt(28), layout.height + dpInt(8))
        return RowLayout(
            row = row,
            top = top,
            bottom = top + height,
            textLayout = layout,
            textPaint = paint,
            textX = textX,
            textTop = top + maxOf(dpInt(4), (height - layout.height) / 2),
            indentLeft = textX,
            guideDepth = visualDepth(row.depth),
        )
    }

    private fun layoutProse(row: ProseRow, width: Int, top: Int, pagePadding: Int): RowLayout {
        val color = theme.baseArgb(BaseRole.TEXT)
        val paint = textPaint(sp(15f), color, Typeface.DEFAULT)
        val inline = InlineParser.parse(row.prose.lines.joinToString("\n") { it.trim() })
        val text = buildInlineSpannable(inline, forceStrike = false, boldBase = false)
        val textWidth = (width - pagePadding - contentRightPadding()).coerceAtLeast(1)
        val layout = createLayout(text, paint, textWidth, 1.25f)
        val height = maxOf(dpInt(28), layout.height + dpInt(12))
        return RowLayout(
            row = row,
            top = top,
            bottom = top + height,
            textLayout = layout,
            textPaint = paint,
            textX = pagePadding,
            textTop = top + maxOf(dpInt(6), (height - layout.height) / 2),
            indentLeft = pagePadding,
            inline = inline,
        )
    }

    private fun layoutCode(row: CodeRow, width: Int, top: Int, pagePadding: Int): RowLayout {
        val color = theme.accentArgb(AccentRole.PEACH)
        val paint = textPaint(sp(13.5f), color, Typeface.MONOSPACE)
        val joined = row.lines.joinToString("\n")
        val text = buildCodeSpannable(joined, row.info)
        val innerPadding = dpInt(12)
        val textWidth = (width - pagePadding - contentRightPadding() - innerPadding * 2).coerceAtLeast(1)
        val layout = createLayout(text, paint, textWidth, 1.2f)
        val height = layout.height + dpInt(20)
        return RowLayout(
            row = row,
            top = top,
            bottom = top + height,
            textLayout = layout,
            textPaint = paint,
            textX = pagePadding + innerPadding,
            textTop = top + dpInt(10),
            indentLeft = pagePadding,
            codeBackground = true,
        )
    }

    private fun quoteAccent(type: String?): Int {
        val key = type?.lowercase()
        if (key == "quote" || key == "cite") return theme.baseArgb(BaseRole.OVERLAY2)
        val role = when (key) {
            "tip", "hint", "success", "check", "done" -> AccentRole.TEAL
            "important", "example" -> AccentRole.MAUVE
            "warning", "caution", "attention", "question", "help", "faq" -> AccentRole.YELLOW
            "failure", "fail", "missing", "danger", "error", "bug" -> AccentRole.RED
            "abstract", "summary", "tldr", "info", "todo" -> AccentRole.BLUE
            else -> AccentRole.BLUE
        }
        return theme.accentArgb(role)
    }

    private fun layoutBlockQuote(row: BlockQuoteRow, width: Int, top: Int, indentLeft: Int): RowLayout {
        val quote = row.quote
        val accent = quoteAccent(quote.calloutType)
        val bodyLines = if (quote.isCallout) quote.lines.drop(1) else quote.lines
        val raw = if (quote.isCallout) {
            val marker = when (quote.foldMarker) {
                '-' -> if (quote.id in expandedCalloutKeys) "▾ " else "▸ "
                '+' -> if (quote.id in collapsedCalloutKeys) "▸ " else "▾ "
                else -> ""
            }
            val title = marker + (quote.calloutTitle ?: quote.calloutType?.replaceFirstChar { it.uppercase() } ?: "Note")
            if (quote.foldMarker == '-' && quote.id !in expandedCalloutKeys) title
            else if (quote.foldMarker == '+' && quote.id in collapsedCalloutKeys) title
            else title + "\n" + bodyLines.joinToString("\n") { it.trim() }
        } else {
            quote.lines.joinToString("\n") { it.trim() }
        }
        val paint = textPaint(sp(14.5f), theme.baseArgb(BaseRole.TEXT), Typeface.DEFAULT)
        val inline = InlineParser.parse(raw)
        val textWidth = (width - (indentLeft + dpInt(22)) - contentRightPadding()).coerceAtLeast(1)
        val layout = createLayout(buildInlineSpannable(inline, false, false), paint, textWidth, 1.18f)
        val height = layout.height + dpInt(18)
        return RowLayout(
            row = row,
            top = top,
            bottom = top + height,
            textLayout = layout,
            textPaint = paint,
            textX = indentLeft + dpInt(22),
            textTop = top + dpInt(9),
            indentLeft = indentLeft,
            rowQuoteBar = true,
            rowQuoteColor = accent,
            inline = inline,
        )
    }

    private fun layoutTable(row: TableRow, width: Int, top: Int, pagePadding: Int): RowLayout {
        val table = row.table
        val cols = maxOf(
            table.header.size,
            table.alignments.size,
            table.rows.maxOfOrNull { it.size } ?: 0,
            1,
        )
        val tableLeft = pagePadding
        val tableRight = (width - contentRightPadding()).coerceAtLeast(tableLeft + 1)
        val available = (tableRight - tableLeft).coerceAtLeast(1)
        val padH = dpInt(8)
        val padV = dpInt(7)
        val outerV = dpInt(6)
        val headerPaint = textPaint(sp(13f), theme.accentArgb(AccentRole.BLUE), Typeface.DEFAULT_BOLD)
        val bodyPaint = textPaint(sp(13f), theme.baseArgb(BaseRole.TEXT), Typeface.DEFAULT)
        val headerInline = (0 until cols).map { InlineParser.parse(table.header.getOrElse(it) { "" }) }
        val bodyRows = table.rows.map { r -> (0 until cols).map { InlineParser.parse(r.getOrElse(it) { "" }) } }
        val natural = IntArray(cols)
        for (c in 0 until cols) {
            var maxW = headerPaint.measureText(headerInline[c].text)
            for (r in bodyRows.indices) {
                val w = bodyPaint.measureText(bodyRows[r][c].text)
                if (w > maxW) maxW = w
            }
            natural[c] = maxW.toInt() + padH * 2
        }
        val minWidths = IntArray(cols) { c ->
            var minW = 0
            fun considerWords(inline: InlineText, paint: TextPaint) {
                for (word in inline.text.split(Regex("\\s+"))) {
                    if (word.isEmpty()) continue
                    val w = paint.measureText(word).toInt() + padH * 2
                    if (w > minW) minW = w
                }
            }
            considerWords(headerInline[c], headerPaint)
            for (r in bodyRows.indices) considerWords(bodyRows[r][c], bodyPaint)
            maxOf(minW, dpInt(28))
        }
        val widths = TableColumnLayout.computeWidths(natural, available, minWidths)
        val colLefts = IntArray(cols)
        val colRights = IntArray(cols)
        var x = tableLeft
        for (c in 0 until cols) {
            colLefts[c] = x
            x += widths[c]
            colRights[c] = x
        }
        val totalRows = 1 + bodyRows.size
        val rowTops = IntArray(totalRows)
        val rowBottoms = IntArray(totalRows)
        val cells = ArrayList<TableCellLayout>(totalRows * cols)
        var y = top + outerV
        for (r in 0 until totalRows) {
            val isHeader = r == 0
            val rowInline = if (isHeader) headerInline else bodyRows[r - 1]
            var maxH = 0
            for (c in 0 until cols) {
                val cellWidth = (widths[c] - padH * 2).coerceAtLeast(1)
                val align = when (table.alignments.getOrElse(c) { "none" }) {
                    "right" -> Layout.Alignment.ALIGN_OPPOSITE
                    "center" -> Layout.Alignment.ALIGN_CENTER
                    else -> Layout.Alignment.ALIGN_NORMAL
                }
                val text = buildInlineSpannable(rowInline[c], forceStrike = false, boldBase = isHeader)
                // Body cells use bodyPaint; StaticLayout keeps the paint it was built with.
                val paint = if (isHeader) headerPaint else bodyPaint
                val layout = createLayoutAligned(text, paint, cellWidth, 1.18f, align)
                if (layout.height > maxH) maxH = layout.height
                cells.add(
                    TableCellLayout(
                        left = colLefts[c] + padH,
                        top = y + padV,
                        layout = layout,
                        inline = rowInline[c],
                    ),
                )
            }
            val rowHeight = maxOf(maxH + padV * 2, dpInt(34))
            rowTops[r] = y
            y += rowHeight
            rowBottoms[r] = y
        }
        val rowBottom = y + outerV
        val block = TableBlockLayout(
            left = tableLeft,
            right = tableRight,
            colLefts = colLefts,
            colRights = colRights,
            rowTops = rowTops,
            rowBottoms = rowBottoms,
            cells = cells,
        )
        return RowLayout(
            row = row,
            top = top,
            bottom = rowBottom,
            textLayout = null,
            textPaint = null,
            textX = tableLeft,
            textTop = top + outerV,
            indentLeft = pagePadding,
            table = block,
        )
    }

    private fun createLayoutAligned(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        spacingMult: Float,
        alignment: Layout.Alignment,
    ): StaticLayout {
        val textCopy = if (text is Spanned) text else SpannableStringBuilder(text)
        return StaticLayout.Builder.obtain(textCopy, 0, textCopy.length, paint, width.coerceAtLeast(1))
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(0f, spacingMult)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()
    }

    private fun layoutRule(row: ThematicBreakRow, width: Int, top: Int): RowLayout {
        val height = dpInt(28)
        return RowLayout(
            row = row,
            top = top,
            bottom = top + height,
            textLayout = null,
            textPaint = null,
            textX = pagePaddingPx(),
            textTop = top,
            indentLeft = pagePaddingPx(),
            rowRule = true,
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(theme.baseArgb(BaseRole.BASE))
        if (!layoutsReady) ensureLayouts()
        if (rowLayouts.isEmpty()) return

        val clip = canvas.clipBounds
        val activeSwipe = swipeInfo
        val collapseActive = isCollapseAnimating
        if (collapseActive && collapseAnimMode == CollapseAnimationMode.EXPAND) {
            // Heading and rows above stay put.
            val upTo = collapseNewHeadingIndex.coerceAtMost(rowLayouts.lastIndex)
            for (index in 0..upTo) {
                val info = rowLayouts[index]
                if (info === activeSwipe) continue
                if (dragging && info.row.blockId in dragRowIds) continue
                if (info.bottom < clip.top) continue
                if (info.top > clip.bottom) break
                drawRowContents(canvas, info)
            }
            // Expanded rows slide down out from under the heading bottom.
            val expandingOffset = CollapseAnimation.expandingTranslateY(
                collapseShiftPx.toFloat(),
                collapseProgress,
            )
            canvas.save()
            canvas.clipRect(
                0f,
                collapseHeadingBottom.toFloat(),
                width.toFloat(),
                height.toFloat(),
            )
            val startIndex = (collapseNewHeadingIndex + 1).coerceAtLeast(0)
            for (index in startIndex until rowLayouts.size) {
                val info = rowLayouts[index]
                if (info === activeSwipe) continue
                if (dragging && info.row.blockId in dragRowIds) continue
                val top = info.top + expandingOffset
                val bottom = info.bottom + expandingOffset
                if (bottom < clip.top) continue
                if (top > clip.bottom) break
                drawRowTranslated(canvas, info, 0f, expandingOffset, 255)
            }
            canvas.restore()
        } else {
            val followingOffset = if (collapseActive) {
                CollapseAnimation.followingTranslateY(collapseShiftPx.toFloat(), collapseProgress)
            } else {
                0f
            }
            for (index in rowLayouts.indices) {
                val info = rowLayouts[index]
                if (info === activeSwipe) continue
                if (dragging && info.row.blockId in dragRowIds) continue
                val dy = if (collapseActive && index > collapseNewHeadingIndex) followingOffset else 0f
                if (info.bottom + dy < clip.top) continue
                if (info.top + dy > clip.bottom) break
                if (dy == 0f) {
                    drawRowContents(canvas, info)
                } else {
                    drawRowTranslated(canvas, info, 0f, dy, 255)
                }
            }
            if (collapseActive && collapseAnimMode == CollapseAnimationMode.COLLAPSE) {
                val collapsingDy = CollapseAnimation.collapsingTranslateY(
                    collapseShiftPx.toFloat(),
                    collapseProgress,
                )
                val alpha = ((1f - collapseProgress) * 255f).toInt().coerceIn(0, 255)
                canvas.save()
                canvas.clipRect(
                    0f,
                    collapseHeadingBottom.toFloat(),
                    width.toFloat(),
                    height.toFloat(),
                )
                for (info in collapseOldDescendants) {
                    val top = info.top + collapsingDy
                    val bottom = info.bottom + collapsingDy
                    if (bottom < clip.top || top > clip.bottom) continue
                    drawRowTranslated(canvas, info, 0f, collapsingDy, alpha)
                }
                canvas.restore()
            }
        }
        if (activeSwipe != null) {
            drawSwipeRow(canvas, activeSwipe)
        }
        if (dragging) {
            for (info in rowLayouts) {
                if (info.row.blockId in dragRowIds) {
                    drawRowTranslated(canvas, info, dragOffsetX, dragOffsetY, 225)
                }
            }
            dragTarget?.let { drawDropIndicator(canvas, it) }
        }
        drawRowRipple(canvas)
    }

    private fun drawRowRipple(canvas: Canvas) {
        if (!rippleActive) return
        val top = rippleTop
        val bottom = rippleBottom
        if (bottom < 0f || top > height.toFloat()) return
        val radius = rippleMaxRadius * rippleExpand
        val alpha = (0x33 * rippleFade).toInt().coerceIn(0, 255)
        if (alpha <= 0 || radius <= 0f) return
        ripplePaint.color = if (theme.isLight) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        ripplePaint.alpha = alpha
        canvas.save()
        canvas.clipRect(0f, top, width.toFloat(), bottom)
        canvas.drawCircle(rippleX, rippleY, radius, ripplePaint)
        canvas.restore()
    }

    private fun drawRowContents(canvas: Canvas, info: RowLayout) {
        val theme = this.theme
        val rowTask = (info.row as? TaskRow)?.task
        if (rowTask != null && rowTask.id in selectedTaskIds) {
            fillPaint.color = theme.baseArgb(BaseRole.SURFACE1)
            canvas.drawRect(0f, info.top.toFloat(), width.toFloat(), info.bottom.toFloat(), fillPaint)
        }
        if (info.guideDepth > 0) {
            drawIndentGuides(canvas, info)
        }
        if (info.codeBackground) {
            fillPaint.color = theme.baseArgb(BaseRole.MANTLE)
            codeRect.set(
                dp(18f),
                info.top + dp(2f),
                (width - maxOf(dp(18f), contentRightPadding().toFloat())),
                info.bottom - dp(2f),
            )
            canvas.drawRoundRect(codeRect, cornerRadiusPx, cornerRadiusPx, fillPaint)
        }
        if (info.rowQuoteBar) {
            fillPaint.color = info.rowQuoteColor
            canvas.drawRect(
                dp(20f),
                info.top + dp(6f),
                dp(23f),
                info.bottom - dp(6f),
                fillPaint,
            )
        }
        if (info.rowRule) {
            guidePaint.color = theme.baseArgb(BaseRole.SURFACE2)
            guidePaint.strokeWidth = dp(1f)
            val cy = (info.top + info.bottom) / 2f
            val right = width - maxOf(dp(18f), contentRightPadding().toFloat())
            canvas.drawLine(dp(18f), cy, right, cy, guidePaint)
        }
        if (info.chevronRes != 0) {
            val level = (info.row as? HeadingRow)?.heading?.level ?: 1
            drawIcon(
                canvas,
                info.chevronRes,
                theme.accentArgb(HeadingStyles.accentRole(level)),
                info.chevronLeft,
                info.chevronTop,
                info.chevronSize,
            )
        }
        if (info.iconRes != 0) {
            drawIcon(canvas, info.iconRes, info.iconTint, info.iconLeft, info.iconTop, info.iconSize)
        }
        if (info.markerLabel != null && info.textLayout != null) {
            markerPaint.textSize = sp(BODY_TEXT_SP)
            markerPaint.typeface = Typeface.DEFAULT
            markerPaint.color = info.markerColor
            val baseline = info.textTop + info.textLayout.getLineBaseline(0)
            canvas.drawText(info.markerLabel, info.indentLeft.toFloat(), baseline.toFloat(), markerPaint)
        }
        val table = info.table
        if (table != null) {
            fillPaint.color = theme.baseArgb(BaseRole.MANTLE)
            codeRect.set(table.left.toFloat(), info.top + dp(2f), table.right.toFloat(), info.bottom - dp(2f))
            canvas.drawRoundRect(codeRect, cornerRadiusPx, cornerRadiusPx, fillPaint)
            if (table.rowTops.isNotEmpty()) {
                fillPaint.color = theme.baseArgb(BaseRole.SURFACE0)
                codeRect.set(
                    table.left.toFloat(),
                    table.rowTops[0].toFloat(),
                    table.right.toFloat(),
                    table.rowBottoms[0].toFloat(),
                )
                canvas.drawRoundRect(codeRect, cornerRadiusPx, cornerRadiusPx, fillPaint)
            }
            guidePaint.color = theme.baseArgb(BaseRole.SURFACE1)
            guidePaint.strokeWidth = dp(1f)
            val topLine = table.rowTops.firstOrNull()?.toFloat() ?: info.top.toFloat()
            val bottomLine = table.rowBottoms.lastOrNull()?.toFloat() ?: info.bottom.toFloat()
            for (r in table.rowTops.indices) {
                canvas.drawLine(table.left.toFloat(), table.rowTops[r].toFloat(), table.right.toFloat(), table.rowTops[r].toFloat(), guidePaint)
            }
            canvas.drawLine(table.left.toFloat(), bottomLine, table.right.toFloat(), bottomLine, guidePaint)
            if (table.rowTops.isNotEmpty()) {
                guidePaint.color = theme.baseArgb(BaseRole.SURFACE2)
                canvas.drawLine(
                    table.left.toFloat(),
                    table.rowBottoms[0].toFloat(),
                    table.right.toFloat(),
                    table.rowBottoms[0].toFloat(),
                    guidePaint,
                )
            }
            guidePaint.color = theme.baseArgb(BaseRole.SURFACE1)
            for (c in table.colLefts.indices) {
                canvas.drawLine(table.colLefts[c].toFloat(), topLine, table.colLefts[c].toFloat(), bottomLine, guidePaint)
            }
            canvas.drawLine(table.right.toFloat(), topLine, table.right.toFloat(), bottomLine, guidePaint)
            for (cell in table.cells) {
                canvas.save()
                canvas.translate(cell.left.toFloat(), cell.top.toFloat())
                cell.layout.draw(canvas)
                canvas.restore()
            }
        }
        val textLayout = info.textLayout
        val textPaint = info.textPaint
        if (textLayout != null && textPaint != null && info.row.blockId != editingBlockId) {
            canvas.save()
            canvas.translate(info.textX.toFloat(), info.textTop.toFloat())
            textLayout.draw(canvas)
            canvas.restore()
        }
        if (editMode && rowHasHandle(info.row)) {
            val handleSize = dpInt(24)
            val handleLeft = width - dpInt(ScrollbarSpec.LANE_WIDTH_DP) - handleSize
            val handleTop = info.top + (info.bottom - info.top - handleSize) / 2
            drawIcon(
                canvas,
                R.drawable.ic_drag_handle,
                theme.baseArgb(BaseRole.SUBTEXT0),
                handleLeft,
                handleTop,
                handleSize,
            )
        }
    }

    private fun drawSwipeRow(canvas: Canvas, info: RowLayout) {
        if (swipeTranslationX >= 0f) {
            drawRowTranslated(canvas, info, swipeTranslationX, 0f, 255)
            return
        }
        // Red delete backing with a trash glyph revealed behind the left-moving row.
        fillPaint.color = theme.accentArgb(AccentRole.RED)
        canvas.drawRect(0f, info.top.toFloat(), width.toFloat(), info.bottom.toFloat(), fillPaint)
        val trashSize = dpInt(26)
        val trashLeft = width - dpInt(24) - trashSize
        val trashTop = info.top + (info.bottom - info.top - trashSize) / 2
        drawIcon(
            canvas,
            R.drawable.ic_delete,
            theme.baseArgb(BaseRole.CRUST),
            trashLeft,
            trashTop,
            trashSize,
        )
        val alpha = EditGestureLogic.swipeAlpha(swipeTranslationX, width)
        drawRowTranslated(
            canvas,
            info,
            swipeTranslationX,
            0f,
            alpha,
            background = theme.baseArgb(BaseRole.BASE),
        )
    }

    private fun drawRowTranslated(
        canvas: Canvas,
        info: RowLayout,
        dx: Float,
        dy: Float,
        alpha: Int,
        background: Int? = null,
    ) {
        canvas.save()
        canvas.translate(dx, dy)
        if (alpha < 255) {
            canvas.saveLayerAlpha(
                0f,
                info.top.toFloat() - dp(8f),
                width.toFloat(),
                info.bottom.toFloat() + dp(8f),
                alpha,
            )
            if (background != null) {
                fillPaint.color = background
                canvas.drawRect(0f, info.top.toFloat(), width.toFloat(), info.bottom.toFloat(), fillPaint)
            }
            drawRowContents(canvas, info)
            canvas.restore()
        } else {
            if (background != null) {
                fillPaint.color = background
                canvas.drawRect(0f, info.top.toFloat(), width.toFloat(), info.bottom.toFloat(), fillPaint)
            }
            drawRowContents(canvas, info)
        }
        canvas.restore()
    }

    private fun drawDropIndicator(canvas: Canvas, drop: GestureDrop) {
        dropPaint.color = theme.mainAccentArgb(accentRole)
        val right = (width - contentRightPadding()).toFloat()
        val left = drop.indicatorLeft.coerceIn(0f, right)
        canvas.drawLine(left, drop.indicatorY, right, drop.indicatorY, dropPaint)
    }

    private fun drawIndentGuides(canvas: Canvas, info: RowLayout) {
        guidePaint.color = theme.baseArgb(BaseRole.SURFACE1)
        val pagePadding = pagePaddingPx().toFloat()
        val step = dp(INDENT_STEP_DP.toFloat())
        val top = info.top + dp(6f)
        val bottom = info.bottom - dp(6f)
        val depth = info.guideDepth.coerceAtMost(DocumentRows.MAX_VISUAL_DEPTH)
        for (d in 1..depth) {
            val x = pagePadding + d * step - dp(6f)
            canvas.drawLine(x, top, x, bottom, guidePaint)
        }
    }

    private fun drawIcon(canvas: Canvas, resId: Int, color: Int, left: Int, top: Int, size: Int) {
        if (size <= 0) return
        val drawable = context.getDrawable(resId)?.mutate() ?: return
        drawable.setTint(color)
        drawable.setBounds(left, top, left + size, top + size)
        drawable.draw(canvas)
    }

    private fun buildInlineSpannable(inline: InlineText, forceStrike: Boolean, boldBase: Boolean): CharSequence {
        val sb = SpannableStringBuilder(inline.text)
        if (sb.isEmpty()) return sb
        if (boldBase) {
            sb.setSpan(StyleSpan(Typeface.BOLD), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (forceStrike) {
            sb.setSpan(StrikethroughSpan(), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        for (span in inline.spans) {
            val start = span.start.coerceIn(0, sb.length)
            val end = span.end.coerceIn(start, sb.length)
            if (start >= end) continue
            val flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            if (InlineStyle.BOLD in span.styles) sb.setSpan(StyleSpan(Typeface.BOLD), start, end, flags)
            if (InlineStyle.ITALIC in span.styles) sb.setSpan(StyleSpan(Typeface.ITALIC), start, end, flags)
            if (InlineStyle.STRIKETHROUGH in span.styles) sb.setSpan(StrikethroughSpan(), start, end, flags)
            if (InlineStyle.CODE in span.styles) {
                sb.setSpan(TypefaceSpan("monospace"), start, end, flags)
                sb.setSpan(ForegroundColorSpan(theme.accentArgb(AccentRole.PEACH)), start, end, flags)
                sb.setSpan(BackgroundColorSpan(theme.baseArgb(BaseRole.SURFACE0)), start, end, flags)
            }
            if (InlineStyle.LINK in span.styles) {
                sb.setSpan(ForegroundColorSpan(theme.accentArgb(AccentRole.BLUE)), start, end, flags)
                sb.setSpan(UnderlineSpan(), start, end, flags)
            }
        }
        return sb
    }

    private fun buildCodeSpannable(raw: String, info: String): CharSequence {
        val sb = SpannableStringBuilder(raw)
        val spans = SyntaxHighlighter.highlight(raw, info)
        for (span in spans) {
            val start = span.start.coerceIn(0, sb.length)
            val end = span.end.coerceIn(start, sb.length)
            if (start >= end) continue
            val color = when (span.kind) {
                dev.todomd.core.HighlightKind.KEYWORD -> theme.accentArgb(AccentRole.MAUVE)
                dev.todomd.core.HighlightKind.STRING -> theme.accentArgb(AccentRole.GREEN)
                dev.todomd.core.HighlightKind.COMMENT -> theme.baseArgb(BaseRole.OVERLAY0)
                dev.todomd.core.HighlightKind.NUMBER -> theme.accentArgb(AccentRole.PEACH)
                dev.todomd.core.HighlightKind.LITERAL -> theme.accentArgb(AccentRole.YELLOW)
            }
            sb.setSpan(ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (span.kind == dev.todomd.core.HighlightKind.COMMENT) {
                sb.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return sb
    }

    private fun openLinkAt(info: RowLayout, x: Float, y: Float): Boolean {
        val table = info.table
        if (table != null) {
            for (cell in table.cells) {
                val cellRight = cell.left + cell.layout.width
                val cellBottom = cell.top + cell.layout.height
                if (x >= cell.left && x <= cellRight && y >= cell.top && y <= cellBottom) {
                    val localY = (y - cell.top).toInt()
                    val line = cell.layout.getLineForVertical(localY.coerceIn(0, cell.layout.height - 1))
                    val offset = cell.layout.getOffsetForHorizontal(line, (x - cell.left).coerceAtLeast(0f))
                    val url = cell.inline.urlAt(offset.coerceIn(0, (cell.inline.text.length - 1).coerceAtLeast(0)))
                    if (!url.isNullOrBlank()) {
                        listener?.onLinkClick(url)
                        return true
                    }
                    return false
                }
            }
            return false
        }
        val inline = info.inline ?: return false
        val layout = info.textLayout ?: return false
        val localY = (y - info.textTop).toInt()
        val line = layout.getLineForVertical(localY.coerceIn(0, layout.height - 1))
        val offset = layout.getOffsetForHorizontal(line, (x - info.textX).coerceAtLeast(0f))
        val url = inline.urlAt(offset.coerceIn(0, (inline.text.length - 1).coerceAtLeast(0))) ?: return false
        if (url.isNotBlank()) listener?.onLinkClick(url)
        return true
    }

    private fun textPaint(sizeSp: Float, color: Int, typeface: Typeface): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizeSp
            this.color = color
            this.typeface = typeface
            linkColor = color
        }

    private fun createLayout(text: CharSequence, paint: TextPaint, width: Int, spacingMult: Float): StaticLayout {
        val textCopy = if (text is Spanned) text else SpannableStringBuilder(text)
        return StaticLayout.Builder.obtain(textCopy, 0, textCopy.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(0f, spacingMult)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Cancel a running collapse/expand only on a new touch gesture; the heading-grab
        // collapse animation must survive the drag's own MOVE/UP/CANCEL events.
        if (event.actionMasked == MotionEvent.ACTION_DOWN && isCollapseAnimating) {
            cancelCollapseAnimation()
        }
        if (!isEnabled) return false
        if (!layoutsReady) ensureLayouts()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                longPressFired = false
                suppressGestureForTouch = listener?.onContentTouchDown() ?: false
                downRow = findRowAt(event.y)
                if (suppressGestureForTouch) {
                    handleCandidate = null
                    requestParentDisallow(false)
                    return true
                }
                val info = downRow
                handleCandidate = if (editMode && info != null && isHandleTouch(info, event.x)) {
                    requestParentDisallow(true)
                    info
                } else {
                    null
                }
                if (info != null && handleCandidate == null &&
                    !isInScrollbarLane(event.x) && rowShowsRipple(info)
                ) {
                    startRowRipple(info, event.x, event.y)
                }
                gestureDetector.onTouchEvent(event)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (suppressGestureForTouch) return true
                if (rippleActive && !longPressFired) {
                    val rdx = event.x - downX
                    val rdy = event.y - downY
                    if (rdx * rdx + rdy * rdy > touchSlop * touchSlop) cancelRowRipple()
                }
                val candidate = handleCandidate
                if (candidate != null && !dragging) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (dx * dx + dy * dy > touchSlop * touchSlop) {
                        cancelGestureDetector(event)
                        if (candidate.row is TaskRow || candidate.row is HeadingRow) {
                            startDrag(candidate, event)
                        } else {
                            requestParentDisallow(false)
                            resetDownState()
                        }
                        return true
                    }
                    if (longPressFired) return true
                    gestureDetector.onTouchEvent(event)
                    return true
                }
                if (dragging) {
                    updateDragMove(event)
                    return true
                }
                val info = downRow
                if (editMode && !swiping && !longPressFired && info != null && canStartSwipe(info.row)) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (dx < -touchSlop && abs(dx) > abs(dy) * 1.5f) {
                        swiping = true
                        swipeInfo = info
                        swipeTranslationX = 0f
                        requestParentDisallow(true)
                        cancelGestureDetector(event)
                    }
                }
                if (swiping) {
                    swipeTranslationX = (event.x - downX).coerceIn(-width.toFloat(), 0f)
                    invalidate()
                    return true
                }
                gestureDetector.onTouchEvent(event)
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (suppressGestureForTouch) {
                    suppressGestureForTouch = false
                    handleCandidate = null
                    requestParentDisallow(false)
                    resetDownState()
                    return true
                }
                releaseRowRipple()
                if (dragging) {
                    finishDrag()
                    return true
                }
                if (swiping) {
                    val info = swipeInfo
                    val shouldDelete = EditGestureLogic.shouldSwipeDelete(swipeTranslationX, width, density)
                    resetSwipe()
                    requestParentDisallow(false)
                    resetDownState()
                    if (shouldDelete && info != null) listener?.onRowSwipeDelete(info.row)
                    return true
                }
                if (handleCandidate != null) {
                    requestParentDisallow(false)
                }
                gestureDetector.onTouchEvent(event)
                resetDownState()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                suppressGestureForTouch = false
                cancelRowRipple()
                if (dragging) cancelDrag()
                if (swiping) resetSwipe()
                requestParentDisallow(false)
                // Forward cancel to the detector so a pending long-press timer (e.g. when
                // ScrollView intercepts a scroll) cannot fire the picker/menu afterwards.
                gestureDetector.onTouchEvent(event)
                resetDownState()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun handleTap(x: Float, y: Float) {
        if (x >= width - dp(ScrollbarSpec.LANE_WIDTH_DP.toFloat())) return
        val info = findRowAt(y) ?: return
        if (editMode && isHandleTouch(info, x)) return
        val row = info.row
        when (row) {
            is HeadingRow -> {
                if (editMode && x >= info.textX - dp(4f)) {
                    listener?.onHeadingTitleClick(row.heading)
                } else {
                    listener?.onHeadingClick(row.heading)
                }
            }
            is TaskRow -> {
                val checkboxHit = x <= info.indentLeft + dp(36f)
                if (checkboxHit) {
                    listener?.onTaskCheckboxClick(row.task)
                } else if (contentMode == ContentMode.TODO && editMode) {
                    listener?.onItemTextClick(row.task)
                } else {
                    listener?.onTaskClick(row.task)
                }
            }
            is BlockQuoteRow -> {
                val q = row.quote
                if (q.foldMarker == '-') {
                    if (!expandedCalloutKeys.add(q.id)) expandedCalloutKeys.remove(q.id)
                    invalidateLayouts(); requestLayout(); invalidate()
                    return
                }
                if (q.foldMarker == '+') {
                    if (!collapsedCalloutKeys.add(q.id)) collapsedCalloutKeys.remove(q.id)
                    invalidateLayouts(); requestLayout(); invalidate()
                    return
                }
                if (!openLinkAt(info, x, y)) Unit
            }
            is BulletRow, is ProseRow -> if (!editMode) openLinkAt(info, x, y)
            is TableRow -> openLinkAt(info, x, y)
            else -> Unit
        }
    }

    private fun handleLongPress(x: Float, y: Float) {
        if (x >= width - dp(ScrollbarSpec.LANE_WIDTH_DP.toFloat())) return
        val info = findRowAt(y) ?: return
        if (editMode && isHandleTouch(info, x)) {
            listener?.onHandleLongPress(info.row, x, y)
            return
        }
        when (val row = info.row) {
            is HeadingRow -> listener?.onRowLongPress(row, x, y)
            is TaskRow -> {
                val checkboxHit = x <= info.indentLeft + dp(36f)
                if (contentMode == ContentMode.TODO) {
                    if (checkboxHit) listener?.onTaskCheckboxClick(row.task)
                    else listener?.onTaskTextLongPress(row.task)
                } else {
                    listener?.onRowLongPress(row, x, y)
                }
            }
            else -> Unit
        }
    }

    private fun isHandleTouch(info: RowLayout, x: Float): Boolean {
        if (!editMode || !rowHasHandle(info.row)) return false
        val laneLeft = width - dp(ScrollbarSpec.LANE_WIDTH_DP.toFloat())
        return x >= laneLeft - dp(ScrollbarSpec.HANDLE_TOUCH_WIDTH_DP.toFloat()) && x < laneLeft
    }

    private fun rowHasHandle(row: DocumentRow): Boolean =
        row is HeadingRow || row is TaskRow

    private fun canStartSwipe(row: DocumentRow): Boolean =
        selectedTaskIds.isEmpty() && (row is HeadingRow || row is TaskRow)

    private fun requestParentDisallow(disallow: Boolean) {
        (parent as? ViewGroup)?.requestDisallowInterceptTouchEvent(disallow)
    }

    private fun cancelGestureDetector(event: MotionEvent) {
        val cancel = MotionEvent.obtain(
            event.downTime,
            event.eventTime,
            MotionEvent.ACTION_CANCEL,
            event.x,
            event.y,
            0,
        )
        gestureDetector.onTouchEvent(cancel)
        cancel.recycle()
    }

    private fun isInScrollbarLane(x: Float): Boolean =
        x >= width - dp(ScrollbarSpec.LANE_WIDTH_DP.toFloat())

    private fun rowShowsRipple(info: RowLayout): Boolean = when (val row = info.row) {
        is TaskRow, is HeadingRow -> true
        is BlockQuoteRow -> row.quote.foldMarker != null
        else -> false
    }

    private fun startRowRipple(info: RowLayout, x: Float, y: Float) {
        cancelRowRipple()
        val top = info.top.toFloat()
        val bottom = info.bottom.toFloat()
        rippleTop = top
        rippleBottom = bottom
        rippleX = x
        rippleY = y
        val maxDist = maxOf(
            hypot(x, y - top),
            hypot(width - x, y - top),
            hypot(x, y - bottom),
            hypot(width - x, y - bottom),
        )
        rippleMaxRadius = maxDist.coerceAtLeast(1f)
        rippleExpand = 0f
        rippleFade = 1f
        ripplePressing = true
        rippleActive = true
        startRippleExpand()
        invalidate()
    }

    private fun startRippleExpand() {
        val anim = ValueAnimator.ofFloat(rippleExpand, 1f).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animation ->
                rippleExpand = animation.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (rippleAnimator === animation) {
                        rippleAnimator = null
                        rippleExpand = 1f
                        if (rippleActive && !ripplePressing) startRippleFade() else invalidate()
                    }
                }
            })
        }
        rippleAnimator = anim
        anim.start()
    }

    private fun releaseRowRipple() {
        if (!rippleActive || !ripplePressing) return
        ripplePressing = false
        if (rippleAnimator == null) {
            startRippleFade()
        }
    }

    private fun startRippleFade() {
        val anim = ValueAnimator.ofFloat(rippleFade, 0f).apply {
            duration = 180L
            addUpdateListener { animation ->
                rippleFade = animation.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (rippleAnimator === animation) {
                        rippleAnimator = null
                        rippleActive = false
                        rippleFade = 0f
                        invalidate()
                    }
                }
            })
        }
        rippleAnimator = anim
        anim.start()
    }

    private fun cancelRowRipple() {
        val anim = rippleAnimator
        rippleAnimator = null
        ripplePressing = false
        val wasActive = rippleActive
        rippleActive = false
        rippleExpand = 0f
        rippleFade = 1f
        if (anim != null) {
            anim.removeAllListeners()
            anim.cancel()
        }
        if (wasActive) invalidate()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) cancelRowRipple()
    }

    private fun resetDownState() {
        handleCandidate = null
        downRow = null
        longPressFired = false
    }

    private fun resetSwipe() {
        swiping = false
        swipeInfo = null
        swipeTranslationX = 0f
        invalidate()
    }

    private fun resetTransientGestures() {
        removeCallbacks(dragAutoScroll)
        val hadCollapsedHeading = dragCollapsedHeading
        dragCollapsedHeading = false
        dragCollapsedHeadingId = -1
        if (hadCollapsedHeading) {
            rows = currentRows()
            invalidateLayouts()
        }
        dragging = false
        dragGroupMode = false
        dragGroupBlockIds = emptyList()
        dragGroupRanges = emptyList()
        dragInfo = null
        dragTarget = null
        dragAutoScrollRemainder = 0f
        dragRows = emptyList()
        dragRowIds = emptySet()
        dragBlockId = -1
        swiping = false
        swipeInfo = null
        swipeTranslationX = 0f
        handleCandidate = null
        downRow = null
        longPressFired = false
        requestParentDisallow(false)
    }

    private fun startDrag(info: RowLayout, event: MotionEvent) {
        cancelRowRipple()
        val doc = document ?: return
        if (info.row !is HeadingRow && info.row !is TaskRow) return
        if (contentMode != ContentMode.TODO) return
        val rowTask = (info.row as? TaskRow)?.task
        if (selectedTaskIds.isNotEmpty()) {
            if (rowTask != null && rowTask.id in selectedTaskIds) {
                startGroupDrag(doc, info, event)
            }
            return
        }
        dragging = true
        handleCandidate = null
        dragDownX = event.x
        dragOffsetX = 0f
        dragOffsetY = 0f
        var workingInfo = info
        var workingDownY = event.y
        var workingTouchY = event.y
        var initialOffsetY = 0f
        if (info.row is HeadingRow) {
            val heading = info.row.heading
            cancelCollapseAnimation()
            val oldRows = rows
            val oldLayouts = if (layoutsReady) rowLayouts else emptyList()
            val oldTotalHeight = totalHeight
            val w = if (width > 0) width else layoutWidth
            dragCollapsedHeading = true
            dragCollapsedHeadingId = heading.id
            rows = currentRows(doc, forceCollapsedHeadingId = heading.id)
            invalidateLayouts()
            if (w > 0) buildLayouts(w)
            if (oldLayouts.isNotEmpty() && oldLayouts.size == oldRows.size && w > 0) {
                startCollapseTransitionAnimation(oldRows, oldLayouts, oldTotalHeight, heading.id)
            }
            val newInfo = rowLayouts.firstOrNull {
                (it.row as? HeadingRow)?.heading?.id == heading.id
            } ?: info
            val delta = newInfo.top - info.top
            val sv = findScrollView()
            val before = sv?.scrollY ?: 0
            if (sv != null && delta != 0) sv.scrollBy(0, delta)
            val actual = ((sv?.scrollY ?: 0) - before).toFloat()
            initialOffsetY = actual - delta
            workingDownY = event.y + delta
            workingTouchY = event.y + actual
            workingInfo = newInfo
        }
        dragOffsetY = initialOffsetY
        dragTouchY = workingTouchY
        dragInfo = workingInfo
        dragBlockId = workingInfo.row.blockId
        val block = doc.block(dragBlockId)
        dragStartLine = block?.startLine ?: 0
        dragEndLine = if (workingInfo.row is HeadingRow) {
            headingSectionEndLine(doc, workingInfo.row.heading)
        } else {
            block?.endLine ?: dragStartLine
        }
        dragSectionIndex = sectionIndexForLine(dragStartLine)
        dragDownY = workingDownY
        dragRows = buildGestureRows()
        dragRowIds = rowLayouts.filter { rowInfo ->
            val rowBlock = doc.block(rowInfo.row.blockId)
            val rowLine = rowBlock?.startLine ?: -1
            rowLine in dragStartLine..dragEndLine || rowInfo.row.blockId == dragBlockId
        }.map { it.row.blockId }.toSet()
        dragAutoScrollRemainder = 0f
        updateDragTarget()
        postOnAnimation(dragAutoScroll)
        invalidate()
    }

    private fun startGroupDrag(doc: ParsedDocument, info: RowLayout, event: MotionEvent) {
        cancelRowRipple()
        val selected = selectedTaskIds.mapNotNull { doc.block(it) as? Task }.sortedBy { it.startLine }
        if (selected.isEmpty()) return
        dragging = true
        dragGroupMode = true
        handleCandidate = null
        dragGroupBlockIds = selected.map { it.id }
        dragGroupRanges = selected.map { it.startLine..it.endLine }
        dragInfo = info
        dragBlockId = info.row.blockId
        dragDownX = event.x
        dragDownY = event.y
        dragOffsetX = 0f
        dragOffsetY = 0f
        dragTouchY = event.y
        dragStartLine = selected.first().startLine
        dragEndLine = selected.last().endLine
        dragSectionIndex = sectionIndexForLine(dragStartLine)
        dragRows = buildGestureRows()
        dragRowIds = rowLayouts.filter { ri ->
            val block = doc.block(ri.row.blockId)
            val line = block?.startLine ?: -1
            dragGroupRanges.any { line in it } || ri.row.blockId in selectedTaskIds
        }.map { it.row.blockId }.toSet()
        dragTarget = null
        dragAutoScrollRemainder = 0f
        requestParentDisallow(true)
        updateDragTarget()
        postOnAnimation(dragAutoScroll)
        invalidate()
    }

    private fun findScrollView(): ScrollView? {
        var node: android.view.ViewParent? = parent
        while (node != null) {
            if (node is ScrollView) return node
            node = node.parent
        }
        return null
    }

    private fun headingSectionEndLine(doc: ParsedDocument, heading: Heading): Int {
        val next = doc.allBlocks().filterIsInstance<Heading>()
            .filter { it.startLine > heading.startLine && it.level <= heading.level }
            .minByOrNull { it.startLine }
        return if (next != null) {
            (next.startLine - 1).coerceAtLeast(heading.startLine)
        } else {
            doc.source.lines.lastIndex.coerceAtLeast(heading.startLine)
        }
    }

    private fun updateDragMove(event: MotionEvent) {
        dragTouchY = event.y
        dragOffsetY = event.y - dragDownY
        dragOffsetX = (event.x - dragDownX).coerceIn(-dp(48f), dp(48f))
        updateDragTarget()
        invalidate()
    }

    private fun updateDragTarget() {
        val info = dragInfo ?: return
        val centerY = (info.top + info.bottom) / 2f + dragOffsetY
        if (dragGroupMode) {
            dragTarget = EditGestureLogic.resolveGroupDrop(
                rows = dragRows,
                selectedBlockIds = dragGroupBlockIds.toSet(),
                selectedRanges = dragGroupRanges,
                dragCenterY = centerY,
            )
            return
        }
        dragTarget = EditGestureLogic.resolveDropTarget(
            rows = dragRows,
            draggedBlockId = dragBlockId,
            draggedStartLine = dragStartLine,
            draggedEndLine = dragEndLine,
            draggedSectionIndex = dragSectionIndex,
            dragCenterY = centerY,
            horizontalDragPx = dragOffsetX,
            indentStepPx = dpInt(INDENT_STEP_DP).toFloat(),
        )
    }

    private fun finishDrag() {
        val blockId = dragBlockId
        val target = dragTarget
        val group = dragGroupMode
        val groupIds = dragGroupBlockIds
        endDragState()
        if (target != null && blockId >= 0) {
            if (group) {
                listener?.onGroupReorderDrop(groupIds, target.position)
            } else if (!target.noChange) {
                listener?.onReorderDrop(blockId, target.position)
            }
        }
    }

    private fun cancelDrag() {
        endDragState()
    }

    private fun endDragState() {
        removeCallbacks(dragAutoScroll)
        val hadCollapsedHeading = dragCollapsedHeading
        val collapsedHeadingId = dragCollapsedHeadingId
        dragCollapsedHeading = false
        dragCollapsedHeadingId = -1
        dragging = false
        dragGroupMode = false
        dragGroupBlockIds = emptyList()
        dragGroupRanges = emptyList()
        dragInfo = null
        dragTarget = null
        dragAutoScrollRemainder = 0f
        dragRows = emptyList()
        dragRowIds = emptySet()
        dragBlockId = -1
        if (hadCollapsedHeading) {
            cancelCollapseAnimation()
            val oldRows = rows
            val oldLayouts = if (layoutsReady) rowLayouts else emptyList()
            val oldTotalHeight = totalHeight
            val w = if (width > 0) width else layoutWidth
            rows = currentRows()
            invalidateLayouts()
            if (w > 0) buildLayouts(w)
            if (collapsedHeadingId >= 0 && oldLayouts.isNotEmpty() &&
                oldLayouts.size == oldRows.size && w > 0
            ) {
                startExpandTransitionAnimation(oldRows, oldLayouts, oldTotalHeight, collapsedHeadingId)
            }
            requestLayout()
        }
        requestParentDisallow(false)
        resetDownState()
        invalidate()
    }

    private fun buildGestureRows(): List<GestureRow> {
        val doc = document ?: return emptyList()
        val out = ArrayList<GestureRow>()
        for (info in rowLayouts) {
            val kind = when (info.row) {
                is HeadingRow -> GestureRowKind.HEADING
                is TaskRow -> GestureRowKind.TASK
                else -> continue
            }
            val block = doc.block(info.row.blockId) ?: continue
            val startLine = block.startLine
            val endLine = if (info.row is HeadingRow) {
                headingSectionEndLine(doc, info.row.heading)
            } else {
                block.endLine
            }
            out.add(
                GestureRow(
                    blockId = info.row.blockId,
                    kind = kind,
                    startLine = startLine,
                    endLine = endLine,
                    sectionIndex = sectionIndexForLine(startLine),
                    depth = info.row.depth,
                    indentLeft = info.indentLeft.toFloat(),
                    top = info.top.toFloat(),
                    bottom = info.bottom.toFloat(),
                    headingLevel = (info.row as? HeadingRow)?.heading?.level ?: 0,
                ),
            )
        }
        return out
    }

    private fun sectionIndexForLine(line: Int): Int {
        val sections = document?.sections ?: return 0
        for (i in sections.indices) {
            val section = sections[i]
            if (section.endLine >= section.startLine && line >= section.startLine && line <= section.endLine) {
                return i
            }
        }
        return 0
    }

    private fun contentRightPadding(): Int =
        dpInt(ScrollbarSpec.LANE_WIDTH_DP) +
            if (editMode) dpInt(ScrollbarSpec.HANDLE_TOUCH_WIDTH_DP) else 0

    private fun findRowAt(y: Float): RowLayout? {
        var low = 0
        var high = rowLayouts.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val info = rowLayouts[mid]
            when {
                y < info.top -> high = mid - 1
                y >= info.bottom -> low = mid + 1
                else -> return info
            }
        }
        return null
    }

    private fun dp(value: Float): Float = value * density
    private fun dpInt(value: Int): Int = (value * density + 0.5f).toInt()
    private fun sp(value: Float): Float = value * scaledDensity

    companion object {
        private const val PAGE_PADDING_DP = 16
        private const val INDENT_STEP_DP = 18
        private const val BODY_TEXT_SP = 16f
    }
}
