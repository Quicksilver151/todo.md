package dev.todomd.app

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
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.Bullet
import dev.todomd.core.Heading
import dev.todomd.core.InlineParser
import dev.todomd.core.InlineStyle
import dev.todomd.core.InlineText
import dev.todomd.core.ListMarker
import dev.todomd.core.ParsedDocument
import dev.todomd.core.Task
import dev.todomd.core.TaskStates
import dev.todomd.core.Theme
import dev.todomd.core.ThemeCatalog

/**
 * Custom-drawn Markdown document view (PLAN.md §7.2). Flattens the visible document into
 * rows, caches a StaticLayout per row for the current width/document/theme and draws only
 * rows intersecting the canvas clip bounds. View mode interactions: checkbox tap toggles,
 * task text tap opens the state picker (host callback), heading tap toggles collapse,
 * long-press reports the row (context menu arrives in Phase 9).
 */
class DocumentView(context: Context) : View(context) {
    interface Listener {
        fun onTaskCheckboxClick(task: Task)
        fun onTaskTextClick(task: Task)
        fun onHeadingClick(heading: Heading)
        fun onRowLongPress(row: DocumentRow, x: Float, y: Float)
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
        val checkboxHit: RectF? = null,
        val markerLabel: String? = null,
        val markerColor: Int = 0,
        val codeBackground: Boolean = false,
    )

    var listener: Listener? = null

    private var theme: Theme = ThemeCatalog.default
    private var accentRole: AccentRole = AccentRole.LAVENDER
    private var document: ParsedDocument? = null
    private var rows: List<DocumentRow> = emptyList()
    private val optimisticStates = HashMap<Int, Char>()
    private var rowLayouts: List<RowLayout> = emptyList()
    private var layoutsReady = false
    private var layoutWidth = -1
    private var totalHeight = 0

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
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

    fun setTheme(theme: Theme, accentRole: AccentRole) {
        if (this.theme.id == theme.id && this.accentRole == accentRole) return
        this.theme = theme
        this.accentRole = accentRole
        invalidateLayouts()
        requestLayout()
        invalidate()
    }

    fun setDocument(document: ParsedDocument?) {
        this.document = document
        optimisticStates.clear()
        rows = if (document == null) emptyList() else DocumentRows.build(document)
        invalidateLayouts()
        requestLayout()
        invalidate()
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
        setMeasuredDimension(width, totalHeight)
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

    private fun layoutRow(row: DocumentRow, width: Int, top: Int): RowLayout {
        val theme = this.theme
        val pagePadding = dpInt(PAGE_PADDING_DP)
        val indentStep = dpInt(INDENT_STEP_DP)
        val indentLeft = pagePadding + visualDepth(row.depth) * indentStep

        return when (row) {
            is HeadingRow -> layoutHeading(row, width, top, indentLeft)
            is TaskRow -> layoutTask(row, width, top, indentLeft)
            is BulletRow -> layoutBullet(row, width, top, indentLeft)
            is ContinuationRow -> layoutContinuation(row, width, top, pagePadding, indentStep)
            is ProseRow -> layoutProse(row, width, top, pagePadding)
            is CodeRow -> layoutCode(row, width, top, pagePadding)
        }
    }

    private fun layoutHeading(row: HeadingRow, width: Int, top: Int, indentLeft: Int): RowLayout {
        val level = row.heading.level.coerceIn(1, 6)
        val color = theme.accentArgb(HeadingStyles.accentRole(level))
        val paint = textPaint(sp(HeadingStyles.textSizeSp(level)), color, Typeface.DEFAULT_BOLD)
        val inline = InlineParser.parse(row.heading.title)
        val text = buildInlineSpannable(inline, forceStrike = false, boldBase = true)
        val chevronSize = dpInt(18)
        val iconSize = dpInt(22)
        val gap = dpInt(4)
        val iconGap = dpInt(8)
        val textX = indentLeft + chevronSize + gap + iconSize + iconGap
        val textWidth = (width - textX - dpInt(PAGE_PADDING_DP)).coerceAtLeast(1)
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
        val contentHeight = maxOf(layout.height, maxOf(iconSize, chevronSize))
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
            iconRes = HeadingStyles.iconRes(level),
            iconTint = color,
            iconLeft = indentLeft + chevronSize + gap,
            iconTop = top + topPad + (contentHeight - iconSize) / 2,
            iconSize = iconSize,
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
        val textWidth = (width - textX - dpInt(PAGE_PADDING_DP)).coerceAtLeast(1)
        val layout = createLayout(text, paint, textWidth, 1.18f)
        val minHeight = dpInt(44)
        val vPad = dpInt(10)
        val height = maxOf(minHeight, layout.height + vPad * 2)
        val rowBottom = top + height
        val iconTop = top + (height - iconSize) / 2
        val hitHalf = dpInt(20)
        val hitCy = top + height / 2
        val checkboxHit = RectF(
            (indentLeft - dpInt(8)).toFloat(),
            (hitCy - hitHalf).toFloat(),
            (indentLeft + dpInt(32)).toFloat(),
            (hitCy + hitHalf).toFloat(),
        )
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
            checkboxHit = checkboxHit,
        )
    }

    private fun layoutBullet(row: BulletRow, width: Int, top: Int, indentLeft: Int): RowLayout {
        val paint = textPaint(sp(BODY_TEXT_SP), theme.baseArgb(BaseRole.TEXT), Typeface.DEFAULT)
        val text = buildInlineSpannable(InlineParser.parse(row.bullet.text), forceStrike = false, boldBase = false)
        val iconSize = dpInt(24)
        val gap = dpInt(12)
        val textX = indentLeft + iconSize + gap
        val textWidth = (width - textX - dpInt(PAGE_PADDING_DP)).coerceAtLeast(1)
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
        val textWidth = (width - textX - pagePadding).coerceAtLeast(1)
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
        val color = theme.baseArgb(BaseRole.SUBTEXT0)
        val paint = textPaint(sp(15f), color, Typeface.DEFAULT)
        val text = SpannableStringBuilder(row.prose.lines.joinToString("\n") { it.trim() })
        val textWidth = (width - pagePadding * 2).coerceAtLeast(1)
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
        )
    }

    private fun layoutCode(row: CodeRow, width: Int, top: Int, pagePadding: Int): RowLayout {
        val color = theme.accentArgb(AccentRole.PEACH)
        val paint = textPaint(sp(13.5f), color, Typeface.MONOSPACE)
        val text = SpannableStringBuilder(row.lines.joinToString("\n"))
        val innerPadding = dpInt(12)
        val textWidth = (width - pagePadding * 2 - innerPadding * 2).coerceAtLeast(1)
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

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(theme.baseArgb(BaseRole.BASE))
        if (!layoutsReady) ensureLayouts()
        if (rowLayouts.isEmpty()) return

        val clip = canvas.clipBounds
        val theme = this.theme
        for (info in rowLayouts) {
            if (info.bottom < clip.top) continue
            if (info.top > clip.bottom) break

            if (info.guideDepth > 0) {
                drawIndentGuides(canvas, info)
            }
            if (info.codeBackground) {
                fillPaint.color = theme.baseArgb(BaseRole.SURFACE0)
                codeRect.set(
                    dp(16f),
                    info.top.toFloat(),
                    (width - dp(16f)),
                    info.bottom.toFloat(),
                )
                canvas.drawRoundRect(codeRect, dp(8f), dp(8f), fillPaint)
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
            val textLayout = info.textLayout
            val textPaint = info.textPaint
            if (textLayout != null && textPaint != null) {
                canvas.save()
                canvas.translate(info.textX.toFloat(), info.textTop.toFloat())
                textLayout.draw(canvas)
                canvas.restore()
            }
        }
    }

    private fun drawIndentGuides(canvas: Canvas, info: RowLayout) {
        guidePaint.color = theme.baseArgb(BaseRole.SURFACE1)
        val pagePadding = dp(16f)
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
        if (!isEnabled) return false
        if (!layoutsReady) ensureLayouts()
        if (gestureDetector.onTouchEvent(event)) return true
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun handleTap(x: Float, y: Float) {
        val info = findRowAt(y) ?: return
        when (val row = info.row) {
            is HeadingRow -> listener?.onHeadingClick(row.heading)
            is TaskRow -> {
                val hit = info.checkboxHit
                if (hit != null && hit.contains(x, y)) {
                    listener?.onTaskCheckboxClick(row.task)
                } else {
                    listener?.onTaskTextClick(row.task)
                }
            }
            else -> Unit
        }
    }

    private fun handleLongPress(x: Float, y: Float) {
        val info = findRowAt(y) ?: return
        when (info.row) {
            is HeadingRow, is TaskRow, is BulletRow -> listener?.onRowLongPress(info.row, x, y)
            else -> Unit
        }
    }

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
