package com.renderinguser.todomd

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.TaskStateKind
import dev.todomd.core.Theme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Shared widget-background editor (PLAN.md §8): theme or any custom `#RRGGBB` color,
 * theme accent color swatches, colored gradient RGB + transparency channel controls,
 * hex field, and a sample-widget preview (header, color-coded category, sample checkbox
 * rows) over the chosen background/transparency. Used by Settings → Widget and by
 * [WidgetConfigActivity] (the Android APPWIDGET_CONFIGURE hook screen).
 */
class WidgetBackgroundEditor(
    private val activity: Activity,
    initial: WidgetBackground,
    /** Effective widget theme/accent: used only for preview content and swatches. */
    private val theme: Theme,
    private val accent: Int,
    /** Active app theme/accent: used for all editor chrome outside preview/swatches. */
    private val appTheme: Theme,
    private val appAccent: Int,
    private val onBackgroundEdited: (() -> Unit)? = null,
) {
    private var customHex: String? = initial.customHex
    private var opacityPercent: Int = initial.opacityPercent.coerceIn(0, 100)
    private var rgb: Int =
        (initial.customHex?.let { parseHex(it) } ?: theme.baseArgb(BaseRole.BASE)) and 0x00FFFFFF
    private var inputValid: Boolean = true
    private var syncing: Boolean = false

    private lateinit var preview: SampleWidgetPreviewView
    private lateinit var statusView: TextView
    private lateinit var hexField: EditText
    private lateinit var redBar: ChannelSliderView
    private lateinit var greenBar: ChannelSliderView
    private lateinit var blueBar: ChannelSliderView
    private lateinit var transparencyBar: ChannelSliderView
    private lateinit var redValue: TextView
    private lateinit var greenValue: TextView
    private lateinit var blueValue: TextView
    private lateinit var transparencyValue: TextView
    private lateinit var themeResetButton: TextView
    private val swatches = ArrayList<SwatchView>()
    private var rootView: LinearLayout? = null

    init {
        build()
    }

    fun view(): View {
        if (rootView == null) build()
        return rootView!!
    }

    /** Returns null when the hex field is invalid so callers can show the error. */
    fun backgroundOrNull(): WidgetBackground? {
        if (!inputValid) return null
        return WidgetBackground(customHex = customHex, opacityPercent = opacityPercent)
    }

    /** Last valid draft background, used when rebuilding the editor for another theme. */
    fun draftBackground(): WidgetBackground =
        WidgetBackground(customHex = customHex, opacityPercent = opacityPercent)

    fun showInvalidError() {
        inputValid = false
        hexField.error = activity.getString(R.string.settings_widget_custom_invalid)
        hexField.requestFocus()
    }

    private fun build() {
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
        }
        preview = SampleWidgetPreviewView(activity)
        root.addView(
            preview,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(164f),
            ).apply { bottomMargin = dp(8f) },
        )

        // Theme accent color swatches (2 rows of 7).
        root.addView(
            sectionLabel(activity.getString(R.string.settings_widget_swatches)),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(2f); bottomMargin = dp(2f) },
        )
        fun addSwatchRow(specs: List<SwatchSpec>) {
            val swatchRow = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (spec in specs) {
                val swatch = SwatchView(spec)
                swatch.layoutParams = LinearLayout.LayoutParams(0, dp(38f), 1f)
                swatch.setOnClickListener { setCustomHex(spec.hex) }
                swatches.add(swatch)
                swatchRow.addView(swatch)
            }
            root.addView(
                swatchRow,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        // Background/base roles first (Crust, Mantle, Base, Surface 0–2), then accents.
        addSwatchRow(
            listOf(
                BaseRole.CRUST to R.string.settings_widget_swatch_crust,
                BaseRole.MANTLE to R.string.settings_widget_swatch_mantle,
                BaseRole.BASE to R.string.settings_widget_swatch_base,
                BaseRole.SURFACE0 to R.string.settings_widget_swatch_surface0,
                BaseRole.SURFACE1 to R.string.settings_widget_swatch_surface1,
                BaseRole.SURFACE2 to R.string.settings_widget_swatch_surface2,
                BaseRole.OVERLAY0 to R.string.settings_widget_swatch_overlay0,
            ).map { (role, labelRes) ->
                SwatchSpec(
                    hex = theme.baseHex(role).lowercase(),
                    label = activity.getString(labelRes),
                    baseRole = role,
                )
            },
        )
        for (rowRoles in AccentRole.entries.toList().chunked(7)) {
            addSwatchRow(
                rowRoles.map { role ->
                    SwatchSpec(
                        hex = theme.accentHex(role).lowercase(),
                        label = role.displayName,
                        accentRole = role,
                    )
                },
            )
        }

        val statusRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusView = TextView(activity).apply {
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(appTheme.baseArgb(BaseRole.TEXT))
        }
        statusRow.addView(
            statusView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        themeResetButton = TextView(activity).apply {
            text = activity.getString(R.string.settings_widget_use_theme_color)
            textSize = 13f
            setTextColor(appAccent)
            gravity = Gravity.CENTER
            minimumHeight = dp(40f)
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = UiRoundness.radiusPx(activity)
                setColor(appTheme.baseArgb(BaseRole.MANTLE))
                setStroke(dp(1f), appTheme.baseArgb(BaseRole.SURFACE0))
            }
            setOnClickListener { setThemeColor() }
        }
        statusRow.addView(
            themeResetButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        root.addView(statusRow)

        val hexRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        hexRow.addView(
            channelLabel(activity.getString(R.string.settings_widget_hex)),
            LinearLayout.LayoutParams(dp(64f), ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        hexField = EditText(activity).apply {
            setText(formatHex(rgb))
            hint = activity.getString(R.string.settings_widget_custom_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(InputFilter.LengthFilter(7))
            isSingleLine = true
            textSize = 15f
            setTextColor(appTheme.baseArgb(BaseRole.TEXT))
            setHintTextColor(appTheme.baseArgb(BaseRole.OVERLAY0))
            setSelection(text.length)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (syncing) return
                    val normalized = WidgetBackground.normalizeHex(s?.toString() ?: "")
                    if (normalized != null) {
                        customHex = normalized
                        rgb = parseHex(normalized) and 0x00FFFFFF
                        inputValid = true
                        hexField.error = null
                        syncBarsFromRgb()
                        updateAllVisuals()
                        onBackgroundEdited?.invoke()
                    } else {
                        inputValid = false
                    }
                }
            })
        }
        hexRow.addView(
            hexField,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        root.addView(hexRow)

        val redRow = channelRow(
            label = activity.getString(R.string.settings_widget_red),
            max = 255,
            initialProgress = (rgb shr 16) and 0xFF,
            onChange = { onRgbChannelChanged(0, it) },
        )
        redBar = redRow.slider
        redValue = redRow.value
        root.addView(redRow.row)

        val greenRow = channelRow(
            label = activity.getString(R.string.settings_widget_green),
            max = 255,
            initialProgress = (rgb shr 8) and 0xFF,
            onChange = { onRgbChannelChanged(1, it) },
        )
        greenBar = greenRow.slider
        greenValue = greenRow.value
        root.addView(greenRow.row)

        val blueRow = channelRow(
            label = activity.getString(R.string.settings_widget_blue),
            max = 255,
            initialProgress = rgb and 0xFF,
            onChange = { onRgbChannelChanged(2, it) },
        )
        blueBar = blueRow.slider
        blueValue = blueRow.value
        root.addView(blueRow.row)

        val transparencyRow = channelRow(
            label = activity.getString(R.string.settings_widget_transparency),
            max = 100,
            initialProgress = 100 - opacityPercent,
            checkerBehind = true,
            onChange = { progress ->
                if (!syncing) {
                    opacityPercent = (100 - progress).coerceIn(0, 100)
                    updateTransparencyValue(progress)
                    updateAllVisuals()
                    onBackgroundEdited?.invoke()
                }
            },
        )
        transparencyBar = transparencyRow.slider
        transparencyValue = transparencyRow.value
        root.addView(transparencyRow.row)

        updateAllVisuals()
        rootView = root
    }

    private fun channelRow(
        label: String,
        max: Int,
        initialProgress: Int,
        checkerBehind: Boolean = false,
        onChange: (Int) -> Unit,
    ): ChannelRow {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val name = channelLabel(label).apply {
            maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(
                10,
                14,
                1,
                TypedValue.COMPLEX_UNIT_SP,
            )
        }
        val slider = ChannelSliderView(activity, label, max).apply {
            progress = initialProgress
            this.checkerBehind = checkerBehind
            onProgressChanged = onChange
        }
        val value = valueLabel()
        row.addView(name, LinearLayout.LayoutParams(dp(96f), ViewGroup.LayoutParams.WRAP_CONTENT))
        row.addView(slider, LinearLayout.LayoutParams(0, dp(40f), 1f))
        row.addView(
            value,
            LinearLayout.LayoutParams(dp(44f), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.END
            },
        )
        return ChannelRow(row, slider, value)
    }

    private data class ChannelRow(
        val row: LinearLayout,
        val slider: ChannelSliderView,
        val value: TextView,
    )

    private fun onRgbChannelChanged(channel: Int, progress: Int) {
        if (syncing) return
        val p = progress.coerceIn(0, 255)
        rgb = when (channel) {
            0 -> (rgb and 0x0000FFFF) or (p shl 16)
            1 -> (rgb and 0x00FF00FF) or (p shl 8)
            else -> (rgb and 0x00FFFF00) or p
        }
        customHex = formatHex(rgb)
        inputValid = true
        hexField.error = null
        syncing = true
        hexField.setText(customHex)
        hexField.setSelection(hexField.text.length)
        syncing = false
        updateAllVisuals()
        onBackgroundEdited?.invoke()
    }

    private fun setCustomHex(hex: String) {
        customHex = hex
        rgb = parseHex(hex) and 0x00FFFFFF
        inputValid = true
        hexField.error = null
        syncing = true
        hexField.setText(hex)
        hexField.setSelection(hexField.text.length)
        syncing = false
        syncBarsFromRgb()
        updateAllVisuals()
        onBackgroundEdited?.invoke()
    }

    private fun setThemeColor() {
        customHex = null
        rgb = theme.baseArgb(BaseRole.BASE) and 0x00FFFFFF
        inputValid = true
        syncing = true
        hexField.error = null
        hexField.setText(formatHex(rgb))
        hexField.setSelection(hexField.text.length)
        syncing = false
        syncBarsFromRgb()
        updateAllVisuals()
        onBackgroundEdited?.invoke()
    }

    private fun syncBarsFromRgb() {
        syncing = true
        redBar.progress = (rgb shr 16) and 0xFF
        greenBar.progress = (rgb shr 8) and 0xFF
        blueBar.progress = rgb and 0xFF
        syncing = false
    }

    private fun updateChannelColors() {
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        redBar.startColor = Color.rgb(0, 0, 0)
        redBar.endColor = Color.rgb(255, 0, 0)
        greenBar.startColor = Color.rgb(0, 0, 0)
        greenBar.endColor = Color.rgb(0, 255, 0)
        blueBar.startColor = Color.rgb(0, 0, 0)
        blueBar.endColor = Color.rgb(0, 0, 255)
        transparencyBar.startColor = Color.rgb(r, g, b)
        transparencyBar.endColor = Color.argb(0, r, g, b)
        redBar.invalidate()
        greenBar.invalidate()
        blueBar.invalidate()
        transparencyBar.invalidate()
    }

    private fun updateAllVisuals() {
        updateChannelColors()
        redValue.text = String.format(Locale.US, "%d", (rgb shr 16) and 0xFF)
        greenValue.text = String.format(Locale.US, "%d", (rgb shr 8) and 0xFF)
        blueValue.text = String.format(Locale.US, "%d", rgb and 0xFF)
        updateTransparencyValue(100 - opacityPercent)
        statusView.text = if (customHex == null) {
            activity.getString(R.string.settings_widget_color_theme)
        } else {
            activity.getString(R.string.settings_widget_color_custom_format, customHex)
        }
        themeResetButton.isEnabled = customHex != null
        themeResetButton.alpha = if (customHex != null) 1f else 0.5f
        val selectedHex = customHex
        for (swatch in swatches) {
            val chosen = selectedHex != null &&
                swatch.spec.hex.equals(selectedHex, ignoreCase = true)
            swatch.isChosen = chosen
            swatch.isSelected = chosen
            swatch.invalidate()
        }
        preview.update(theme, customHex, opacityPercent)
    }

    private fun updateTransparencyValue(transparency: Int) {
        transparencyValue.text = activity.getString(
            R.string.settings_widget_transparency_value,
            transparency,
        )
    }

    private fun sectionLabel(text: String): TextView = TextView(activity).apply {
        this.text = text
        textSize = 12f
        setTypeface(typeface, Typeface.BOLD)
        letterSpacing = 0.06f
        setTextColor(appTheme.baseArgb(BaseRole.SUBTEXT0))
    }

    private fun channelLabel(text: String): TextView = TextView(activity).apply {
        this.text = text
        textSize = 14f
        setTextColor(appTheme.baseArgb(BaseRole.TEXT))
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun valueLabel(): TextView = TextView(activity).apply {
        textSize = 13f
        setTextColor(appTheme.baseArgb(BaseRole.SUBTEXT0))
        gravity = Gravity.END
    }

    private fun formatHex(value: Int): String =
        String.format(Locale.US, "#%06x", value and 0x00FFFFFF)

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        activity.resources.displayMetrics,
    ).toInt()

    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        value,
        activity.resources.displayMetrics,
    )

    /** Custom gradient-track slider used for the R/G/B and transparency channels. */
    private inner class ChannelSliderView(
        context: Context,
        private val label: String,
        val max: Int,
    ) : View(context) {
        var progress: Int = 0
            set(value) {
                field = value.coerceIn(0, max)
                contentDescription = "$label: $field"
                invalidate()
            }
        var startColor: Int = Color.BLACK
            set(value) {
                field = value
                shaderDirty = true
            }
        var endColor: Int = Color.WHITE
            set(value) {
                field = value
                shaderDirty = true
            }
        var checkerBehind: Boolean = false
        var onProgressChanged: ((Int) -> Unit)? = null
        private var shader: LinearGradient? = null
        private var shaderDirty: Boolean = true
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val checkerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val thumbFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val thumbStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2f).toFloat()
            color = appAccent
        }
        private val rect = RectF()
        private val clipPath = Path()
        private val thumbRadius = dp(10f).toFloat()
        private val trackHeight = dp(14f).toFloat()

        init {
            isClickable = true
            isFocusable = true
            contentDescription = label
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = getDefaultSize(suggestedMinimumWidth, widthMeasureSpec)
            setMeasuredDimension(width, resolveSize(dp(40f), heightMeasureSpec))
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            shaderDirty = true
        }

        override fun onDraw(canvas: Canvas) {
            val left = thumbRadius
            val right = width - thumbRadius
            if (right <= left) return
            val top = (height - trackHeight) / 2f
            val bottom = top + trackHeight
            val radius = minOf(trackHeight / 2f, UiRoundness.radiusPx(activity))
            rect.set(left, top, right, bottom)
            if (checkerBehind) {
                clipPath.reset()
                clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW)
                canvas.save()
                canvas.clipPath(clipPath)
                val cell = dp(5f).toFloat()
                var row = 0
                var y = top
                while (y < bottom) {
                    var col = 0
                    var x = left
                    while (x < right) {
                        checkerPaint.color = if ((row + col) % 2 == 0) {
                            CHECKER_DARK
                        } else {
                            CHECKER_LIGHT
                        }
                        canvas.drawRect(
                            x,
                            y,
                            minOf(x + cell, right),
                            minOf(y + cell, bottom),
                            checkerPaint,
                        )
                        x += cell
                        col++
                    }
                    y += cell
                    row++
                }
                canvas.restore()
            }
            if (shaderDirty || shader == null) {
                shader = LinearGradient(
                    left,
                    0f,
                    right,
                    0f,
                    startColor,
                    endColor,
                    Shader.TileMode.CLAMP,
                )
                shaderDirty = false
            }
            trackPaint.shader = shader
            canvas.drawRoundRect(rect, radius, radius, trackPaint)
            trackPaint.shader = null
            val t = if (max > 0) progress.toFloat() / max else 0f
            val cx = left + (right - left) * t
            val cy = height / 2f
            thumbFill.color = appTheme.baseArgb(BaseRole.BASE)
            canvas.drawCircle(cx, cy, thumbRadius, thumbFill)
            canvas.drawCircle(cx, cy, thumbRadius, thumbStroke)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    val left = thumbRadius
                    val right = width - thumbRadius
                    if (right > left) {
                        val t = ((event.x - left) / (right - left)).coerceIn(0f, 1f)
                        val newProgress = (t * max).roundToInt().coerceIn(0, max)
                        if (newProgress != progress) {
                            progress = newProgress
                            onProgressChanged?.invoke(newProgress)
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    performClick()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> return true
            }
            return super.onTouchEvent(event)
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }
    }

    private class SwatchSpec(
        val hex: String,
        val label: String,
        val accentRole: AccentRole? = null,
        val baseRole: BaseRole? = null,
    )

    /** A widget-theme palette swatch (background role or accent); selected state outlined. */
    private inner class SwatchView(val spec: SwatchSpec) : View(activity) {
        var isChosen: Boolean = false
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val rect = RectF()

        init {
            contentDescription = activity.getString(
                R.string.settings_widget_swatch_format,
                spec.label,
            )
        }

        override fun onDraw(canvas: Canvas) {
            val size = minOf(width.toFloat(), height.toFloat()) - dp(8f)
            if (size <= 0f) return
            val left = (width - size) / 2f
            val top = (height - size) / 2f
            val radius = minOf(size * 0.30f, UiRoundness.radiusPx(activity))
            rect.set(left, top, left + size, top + size)
            fillPaint.color = spec.accentRole?.let { theme.accentArgb(it) }
                ?: theme.baseArgb(spec.baseRole!!)
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            if (isChosen) {
                ringPaint.strokeWidth = dp(2.5f).toFloat()
                ringPaint.color = appTheme.baseArgb(BaseRole.TEXT)
                canvas.drawRoundRect(rect, radius, radius, ringPaint)
            }
        }
    }

    /** Proper sample-widget preview over a checkerboard showing chosen color + alpha. */
    private inner class SampleWidgetPreviewView(context: Context) : View(context) {
        private var fillColor: Int = theme.baseArgb(BaseRole.BASE)
        private var alphaPercent: Int = opacityPercent
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val checkerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strikePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val rect = RectF()
        private val cardRect = RectF()
        private val clipPath = Path()
        private val uncheckedIcon: Drawable? =
            context.getDrawable(R.drawable.ic_state_unchecked)?.mutate()
        private val checkedIcon: Drawable? =
            context.getDrawable(R.drawable.ic_state_checked)?.mutate()
        private val chevronIcon: Drawable? =
            context.getDrawable(R.drawable.ic_chevron_down)?.mutate()
        private val refreshIcon: Drawable? =
            context.getDrawable(R.drawable.ic_refresh)?.mutate()

        init {
            contentDescription = activity.getString(R.string.settings_widget_preview_description)
        }

        fun update(theme: Theme, customHex: String?, opacityPercent: Int) {
            fillColor = customHex?.let { parseHex(it) } ?: theme.baseArgb(BaseRole.BASE)
            alphaPercent = opacityPercent.coerceIn(0, 100)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val outerInset = dp(2f).toFloat()
            val outerRadius = UiRoundness.radiusPx(activity)
            rect.set(outerInset, outerInset, w - outerInset, h - outerInset)
            clipPath.reset()
            clipPath.addRoundRect(rect, outerRadius, outerRadius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clipPath)
            // Checkerboard stands in for wallpaper so transparency is visible.
            val cell = dp(7f).toFloat()
            var row = 0
            var y = 0f
            while (y < h) {
                var col = 0
                var x = 0f
                while (x < w) {
                    checkerPaint.color = if ((row + col) % 2 == 0) {
                        CHECKER_DARK
                    } else {
                        CHECKER_LIGHT
                    }
                    canvas.drawRect(x, y, minOf(x + cell, w), minOf(y + cell, h), checkerPaint)
                    x += cell
                    col++
                }
                y += cell
                row++
            }
            // Widget card fill, rounded 16dp, with chosen color and alpha.
            val cardInset = dp(8f).toFloat()
            val cardRadius = UiRoundness.radiusPx(activity)
            cardRect.set(cardInset, cardInset, w - cardInset, h - cardInset)
            if (alphaPercent > 0) {
                val alpha = ((alphaPercent * 255) + 50) / 100
                fillPaint.color = (fillColor and 0x00FFFFFF) or (alpha shl 24)
                canvas.drawRoundRect(cardRect, cardRadius, cardRadius, fillPaint)
            }
            canvas.restore()

            // Sample widget content: header, heading category, two task rows.
            val contentLeft = cardInset + dp(12f)
            val contentRight = w - cardInset - dp(12f)
            var top = cardInset + dp(10f)
            val textColor = theme.baseArgb(BaseRole.TEXT)
            val subtext = theme.baseArgb(BaseRole.SUBTEXT0)
            val overlay2 = theme.baseArgb(BaseRole.OVERLAY2)

            // Header row.
            val headerCenterY = top + dp(12f)
            textPaint.typeface = Typeface.DEFAULT_BOLD
            textPaint.textSize = sp(16f)
            textPaint.color = accent
            canvas.drawText("todo.md", contentLeft, centerBaseline(headerCenterY), textPaint)
            val titleWidth = textPaint.measureText("todo.md")
            textPaint.typeface = Typeface.DEFAULT
            textPaint.textSize = sp(11f)
            textPaint.color = subtext
            canvas.drawText(
                "todo.md · 3/7",
                contentLeft + titleWidth + dp(8f),
                centerBaseline(headerCenterY),
                textPaint,
            )
            refreshIcon?.let { icon ->
                val iconSize = dp(16f).toInt()
                drawTintedIcon(
                    canvas,
                    icon,
                    accent,
                    (contentRight - iconSize).toInt(),
                    (headerCenterY - iconSize / 2f).toInt(),
                    iconSize,
                )
            }
            top += dp(26f)

            // Category row (color-coded heading).
            val categoryCenterY = top + dp(12f)
            val categoryColor = theme.accentArgb(HeadingStyles.accentRole(2))
            chevronIcon?.let { icon ->
                val iconSize = dp(14f).toInt()
                drawTintedIcon(
                    canvas,
                    icon,
                    categoryColor,
                    contentLeft.toInt(),
                    (categoryCenterY - iconSize / 2f).toInt(),
                    iconSize,
                )
            }
            textPaint.typeface = Typeface.DEFAULT_BOLD
            textPaint.textSize = sp(17f)
            textPaint.color = categoryColor
            canvas.drawText(
                "Category",
                contentLeft + dp(18f),
                centerBaseline(categoryCenterY),
                textPaint,
            )
            top += dp(28f)

            // Task row 1 (unchecked).
            val task1CenterY = top + dp(11f)
            val checkboxSize = dp(17f).toInt()
            val uncheckedStyle = StateStyles.of(TaskStateKind.UNCHECKED)
            uncheckedIcon?.let { icon ->
                drawTintedIcon(
                    canvas,
                    icon,
                    uncheckedStyle.argb(theme),
                    contentLeft.toInt(),
                    (task1CenterY - checkboxSize / 2f).toInt(),
                    checkboxSize,
                )
            }
            textPaint.typeface = Typeface.DEFAULT
            textPaint.textSize = sp(14f)
            textPaint.color = textColor
            canvas.drawText(
                "First task",
                contentLeft + dp(24f),
                centerBaseline(task1CenterY),
                textPaint,
            )
            top += dp(26f)

            // Task row 2 (checked, dimmed + struck).
            val task2CenterY = top + dp(11f)
            val checkedStyle = StateStyles.of(TaskStateKind.CHECKED)
            checkedIcon?.let { icon ->
                drawTintedIcon(
                    canvas,
                    icon,
                    checkedStyle.argb(theme),
                    contentLeft.toInt(),
                    (task2CenterY - checkboxSize / 2f).toInt(),
                    checkboxSize,
                )
            }
            textPaint.typeface = Typeface.DEFAULT
            textPaint.textSize = sp(14f)
            textPaint.color = overlay2
            val taskTextX = contentLeft + dp(24f)
            canvas.drawText("Done task", taskTextX, centerBaseline(task2CenterY), textPaint)
            val strikeTextWidth = textPaint.measureText("Done task")
            strikePaint.strokeWidth = dp(1.2f).toFloat()
            strikePaint.color = overlay2
            canvas.drawLine(
                taskTextX,
                task2CenterY,
                taskTextX + strikeTextWidth,
                task2CenterY,
                strikePaint,
            )
        }

        private fun centerBaseline(centerY: Float): Float {
            val fm = textPaint.fontMetrics
            return centerY - (fm.ascent + fm.descent) / 2f
        }

        private fun drawTintedIcon(
            canvas: Canvas,
            icon: Drawable,
            color: Int,
            left: Int,
            top: Int,
            size: Int,
        ) {
            icon.setTint(color)
            icon.setBounds(left, top, left + size, top + size)
            icon.draw(canvas)
        }
    }

    private companion object {
        /** Fixed neutral checkerboard colors independent of app/widget theme. */
        val CHECKER_DARK: Int = Color.rgb(0x66, 0x66, 0x66)
        val CHECKER_LIGHT: Int = Color.rgb(0x99, 0x99, 0x99)
    }
}
