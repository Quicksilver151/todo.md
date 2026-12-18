package com.renderinguser.todomd

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.Theme
import dev.todomd.core.ThemeCatalog
import dev.todomd.core.ThemeFamily

/**
 * Settings screen (PLAN.md §7.6/§7.7, Phase 10): theme cards with mini previews, accent
 * swatch grid + reset, launcher app-icon picker and About. All changes persist immediately
 * through [ThemeManager]/[AppIconManager] and apply live to this screen; MainActivity
 * re-applies the active theme in onResume.
 */
class SettingsActivity : Activity() {
    private lateinit var prefs: AppPreferences
    private lateinit var themeManager: ThemeManager
    private lateinit var iconManager: AppIconManager

    private lateinit var root: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var backButton: ImageButton
    private lateinit var titleView: TextView
    private lateinit var scrollView: ScrollView
    private lateinit var content: LinearLayout

    private val sectionHeaders = ArrayList<TextView>()
    private val bodyTexts = ArrayList<TextView>()
    private val themeFamilyGroups = ArrayList<ThemeFamilyGroup>()
    private val swatches = ArrayList<AccentSwatchView>()
    private val iconViews = ArrayList<AppIconView>()
    private lateinit var resetAccentView: TextView
    private lateinit var widgetBackgroundButton: TextView
    private lateinit var widgetBackgroundSummary: TextView
    private lateinit var roundnessSeek: SeekBar
    private lateinit var roundnessValue: TextView
    private var cornerRadiusPx: Float = 0f
    private var syncingRoundness = false

    private class ThemeVariantCard(
        val theme: Theme,
        val root: View,
        val name: TextView,
        val preview: ThemePreviewView,
    )

    private class ThemeFamilyGroup(
        val family: ThemeFamily,
        val header: TextView,
        val cards: List<ThemeVariantCard>,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = AppPreferences(this)
        themeManager = ThemeManager(prefs, applicationContext)
        iconManager = AppIconManager(this)
        enableEdgeToEdge()
        buildUi()
        refreshSettingsTheme()
        root.requestApplyInsets()
    }

    override fun onResume() {
        super.onResume()
        if (::root.isInitialized) refreshSettingsTheme()
    }

    @Suppress("DEPRECATION")
    private fun enableEdgeToEdge() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        } else {
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56f))
        }
        val rippleAttr = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, rippleAttr, true)
        backButton = ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48f), dp(48f))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
            setBackgroundResource(rippleAttr.resourceId)
            setImageResource(R.drawable.ic_back)
            contentDescription = getString(R.string.cd_back)
            setOnClickListener { finish() }
        }
        titleView = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(48f),
            )
            text = getString(R.string.settings_title)
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4f), 0, dp(8f), 0)
        }
        topBar.addView(backButton)
        topBar.addView(titleView)

        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
            isFillViewport = false
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(12f), dp(16f), dp(32f))
        }
        scrollView.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        root.addView(topBar)
        root.addView(scrollView)
        setContentView(root)

        buildAccentSection()
        buildCornerRoundnessSection()
        buildThemeSection()
        buildIconSection()
        buildWidgetSection()
        buildAboutSection()

        root.setOnApplyWindowInsetsListener { _, insets ->
            applyWindowInsets(insets)
            insets
        }
    }

    private fun addSectionHeader(titleRes: Int) {
        val view = TextView(this).apply {
            text = getString(titleRes)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(dp(4f), dp(20f), dp(4f), dp(8f))
        }
        sectionHeaders.add(view)
        content.addView(view)
    }

    private fun addBodyText(body: CharSequence) {
        val view = TextView(this).apply {
            text = body
            textSize = 14f
            setLineSpacing(0f, 1.2f)
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
        }
        bodyTexts.add(view)
        content.addView(view)
    }

    private fun buildThemeSection() {
        addSectionHeader(R.string.settings_theme_section)
        for (family in ThemeCatalog.families) {
            // Standalone family label in the gap between rows of individual theme cards.
            val header = TextView(this).apply {
                text = family.displayName
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                letterSpacing = 0.04f
                setPadding(dp(4f), dp(14f), dp(4f), dp(6f))
            }
            content.addView(
                header,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val count = family.themes.size
            val previewHeightDp = when {
                count >= 4 -> 64f
                count == 3 -> 80f
                count == 2 -> 104f
                else -> 128f
            }
            val cards = ArrayList<ThemeVariantCard>()
            for (theme in family.themes) {
                val cardRoot = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(2f), dp(4f), dp(2f), dp(4f))
                    isClickable = true
                    isFocusable = true
                }
                val preview = ThemePreviewView(theme)
                cardRoot.addView(
                    preview,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(previewHeightDp),
                    ),
                )
                val name = TextView(this).apply {
                    text = family.shortName(theme)
                    textSize = 12f
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(0, dp(6f), 0, 0)
                    includeFontPadding = false
                    setAutoSizeTextTypeUniformWithConfiguration(
                        8,
                        12,
                        1,
                        TypedValue.COMPLEX_UNIT_SP,
                    )
                }
                cardRoot.addView(
                    name,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ),
                )
                cardRoot.setOnClickListener {
                    if (themeManager.setTheme(theme.id)) refreshSettingsTheme()
                }
                cards.add(ThemeVariantCard(theme, cardRoot, name, preview))
                row.addView(
                    cardRoot,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        leftMargin = dp(4f)
                        rightMargin = dp(4f)
                    },
                )
            }
            content.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
            themeFamilyGroups.add(ThemeFamilyGroup(family, header, cards))
        }
    }

    private fun buildAccentSection() {
        addSectionHeader(R.string.settings_accent_section)
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (rowRoles in AccentRole.entries.toList().chunked(7)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for (role in rowRoles) {
                val swatch = AccentSwatchView(role)
                swatch.layoutParams = LinearLayout.LayoutParams(0, dp(48f), 1f)
                swatch.setOnClickListener {
                    themeManager.setAccentRole(role)
                    refreshSettingsTheme()
                }
                swatches.add(swatch)
                row.addView(swatch)
            }
            grid.addView(row)
        }
        content.addView(grid)
        resetAccentView = TextView(this).apply {
            text = getString(R.string.settings_reset_accent)
            textSize = 14f
            gravity = Gravity.CENTER
            minimumHeight = dp(48f)
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                themeManager.resetAccentToThemeDefault()
                refreshSettingsTheme()
            }
        }
        content.addView(
            resetAccentView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(10f) },
        )
    }

    private fun buildCornerRoundnessSection() {
        addSectionHeader(R.string.settings_corner_roundness_section)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4f), dp(2f), dp(4f), dp(2f))
        }
        roundnessValue = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.END
            minWidth = dp(52f)
            setPadding(dp(8f), 0, 0, 0)
        }
        roundnessSeek = SeekBar(this).apply {
            max = UiRoundness.MAX_DP
            progress = prefs.cornerRadiusDp
            contentDescription = getString(R.string.settings_corner_roundness_section)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (syncingRoundness) return
                    prefs.cornerRadiusDp = progress
                    cornerRadiusPx = dp(progress.toFloat()).toFloat()
                    roundnessValue.text = getString(R.string.settings_corner_roundness_value, progress)
                    if (!fromUser) return
                    refreshSettingsTheme()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        row.addView(roundnessSeek, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(roundnessValue, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        content.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addBodyText(getString(R.string.settings_corner_roundness_note))
    }

    private fun buildIconSection() {
        addSectionHeader(R.string.settings_app_icon_section)
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val dark = IconCatalog.variants.filter { !it.isLight }
        val light = IconCatalog.variants.filter { it.isLight }
        val rowCount = maxOf((dark.size + 1) / 2, (light.size + 1) / 2)
        for (rowIndex in 0 until rowCount) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (column in 0 until 4) {
                val variant = when (column) {
                    0 -> dark.getOrNull(rowIndex * 2)
                    1 -> dark.getOrNull(rowIndex * 2 + 1)
                    2 -> light.getOrNull(rowIndex * 2)
                    else -> light.getOrNull(rowIndex * 2 + 1)
                }
                if (variant == null) {
                    row.addView(View(this), LinearLayout.LayoutParams(0, dp(64f), 1f))
                    continue
                }
                val iconView = buildIconCard(variant)
                row.addView(
                    iconView,
                    LinearLayout.LayoutParams(0, dp(64f), 1f).apply {
                        leftMargin = dp(2f)
                        rightMargin = dp(2f)
                    },
                )
            }
            grid.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        content.addView(grid)
        addBodyText(getString(R.string.settings_app_icon_note))
    }

    private fun buildIconCard(variant: AppIconVariant): View {
        val view = AppIconView(variant).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (iconManager.setIcon(variant.id)) refreshSettingsTheme()
            }
        }
        iconViews.add(view)
        return view
    }

    private fun buildWidgetSection() {
        addSectionHeader(R.string.settings_widget_section)
        widgetBackgroundButton = TextView(this).apply {
            text = getString(R.string.settings_widget_background_button)
            textSize = 15f
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56f)
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            isClickable = true
            isFocusable = true
            setOnClickListener { showWidgetBackgroundDialog() }
        }
        content.addView(
            widgetBackgroundButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        widgetBackgroundSummary = TextView(this).apply {
            textSize = 13f
            setPadding(dp(4f), dp(6f), dp(4f), dp(4f))
        }
        content.addView(
            widgetBackgroundSummary,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        addBodyText(getString(R.string.settings_widget_background_note))
    }

    private fun showWidgetBackgroundDialog() {
        val theme = themeManager.theme()
        val accent = themeManager.mainAccentArgb()
        val current = WidgetBackground.parse(
            prefs.widgetBackground,
            prefs.widgetBackgroundOpacity,
        )
        val editor = WidgetBackgroundEditor(this, current, theme, accent)
        val editorScroll = ScrollView(this).apply {
            addView(
                editor.view(),
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        val dialog = AlertDialog.Builder(this, R.style.Theme_TodoMd_Dialog)
            .setTitle(R.string.settings_widget_background_button)
            .setView(editorScroll)
            .setPositiveButton(R.string.apply, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            val buttonAccent = themeManager.mainAccentArgb()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.apply {
                setTextColor(buttonAccent)
                setOnClickListener {
                    val background = editor.backgroundOrNull()
                    if (background == null) {
                        editor.showInvalidError()
                    } else {
                        prefs.widgetBackground = background.colorPrefValue()
                        prefs.widgetBackgroundOpacity = background.opacityPercent
                        WidgetRefresh.requestRefresh(applicationContext, fullUpdate = true)
                        refreshSettingsTheme()
                        dialog.dismiss()
                    }
                }
            }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(buttonAccent)
        }
        dialog.show()
    }

    private fun buildAboutSection() {
        addSectionHeader(R.string.settings_about_section)
        val version = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName ?: "0.1.0"
        } catch (_: Exception) {
            "0.1.0"
        }
        addBodyText(getString(R.string.settings_about_body, version))
    }

    private fun refreshSettingsTheme() {
        val theme = themeManager.theme()
        cornerRadiusPx = UiRoundness.radiusPx(this)
        val accentRole = themeManager.accentRole()
        val mainAccent = theme.accentArgb(accentRole)
        val base = theme.baseArgb(BaseRole.BASE)
        val text = theme.baseArgb(BaseRole.TEXT)
        val subtext = theme.baseArgb(BaseRole.SUBTEXT0)
        val surface0 = theme.baseArgb(BaseRole.SURFACE0)
        val surface1 = theme.baseArgb(BaseRole.SURFACE1)
        val surface2 = theme.baseArgb(BaseRole.SURFACE2)
        val buttonFill = theme.baseArgb(BaseRole.MANTLE)

        root.setBackgroundColor(base)
        scrollView.setBackgroundColor(base)
        content.setBackgroundColor(base)
        topBar.setBackgroundColor(theme.baseArgb(BaseRole.MANTLE))
        backButton.setColorFilter(mainAccent)
        titleView.setTextColor(mainAccent)
        for (view in sectionHeaders) view.setTextColor(subtext)
        for (view in bodyTexts) view.setTextColor(subtext)

        for (group in themeFamilyGroups) {
            val familySelected = group.family.themes.any { it.id == theme.id }
            group.header.setTextColor(if (familySelected) mainAccent else text)
            for (card in group.cards) {
                val selected = card.theme.id == theme.id
                card.root.background = null
                card.name.setTextColor(if (selected) mainAccent else text)
                card.preview.isChosen = selected
                card.preview.outlineColor = mainAccent
                card.preview.invalidate()
                card.root.isSelected = selected
                card.root.contentDescription = getString(
                    if (selected) R.string.settings_selected_format else R.string.settings_item_format,
                    card.theme.displayName,
                )
            }
        }

        if (::roundnessSeek.isInitialized) {
            syncingRoundness = true
            val r = prefs.cornerRadiusDp
            if (roundnessSeek.progress != r) roundnessSeek.progress = r
            syncingRoundness = false
            roundnessSeek.progressTintList = ColorStateList.valueOf(mainAccent)
            roundnessSeek.thumbTintList = ColorStateList.valueOf(mainAccent)
            roundnessSeek.progressBackgroundTintList = ColorStateList.valueOf(surface1)
            roundnessValue.text = getString(R.string.settings_corner_roundness_value, r)
            roundnessValue.setTextColor(subtext)
        }
        for (swatch in swatches) {
            val selected = swatch.role == accentRole
            swatch.fillColor = theme.accentArgb(swatch.role)
            swatch.ringColor = text
            swatch.checkColor = theme.baseArgb(BaseRole.CRUST)
            swatch.isChosen = selected
            swatch.isSelected = selected
            swatch.contentDescription = getString(
                if (selected) R.string.settings_selected_format else R.string.settings_item_format,
                swatch.role.displayName,
            )
            swatch.invalidate()
        }
        resetAccentView.background = cardBackground(buttonFill, surface0, dp(1f))
        resetAccentView.setTextColor(mainAccent)

        val currentIconId = iconManager.storedId()
        for (view in iconViews) {
            val selected = view.variant.id == currentIconId
            view.isChosen = selected
            view.outlineColor = mainAccent
            view.isSelected = selected
            view.contentDescription = getString(
                if (selected) R.string.settings_selected_format else R.string.settings_item_format,
                view.variant.displayName,
            )
            view.invalidate()
        }

        val currentBackground = WidgetBackground.parse(
            prefs.widgetBackground,
            prefs.widgetBackgroundOpacity,
        )
        val widgetColorText = currentBackground.customHex
            ?: getString(R.string.settings_widget_color_theme)
        widgetBackgroundSummary.text = getString(
            R.string.settings_widget_background_summary,
            widgetColorText,
            currentBackground.transparencyPercent,
        )
        widgetBackgroundSummary.setTextColor(subtext)
        widgetBackgroundButton.background = cardBackground(buttonFill, surface0, dp(1f))
        widgetBackgroundButton.setTextColor(mainAccent)
        widgetBackgroundButton.contentDescription = getString(
            R.string.settings_widget_background_button,
        )

        themeManager.applyToWindow(this)
    }

    private fun cardBackground(fill: Int, stroke: Int, strokePx: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = UiRoundness.radiusPx(this@SettingsActivity)
            setColor(fill)
            setStroke(strokePx.coerceAtLeast(1), stroke)
        }


    @Suppress("DEPRECATION")
    private fun applyWindowInsets(insets: WindowInsets) {
        val left: Int
        val top: Int
        val right: Int
        val bottom: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            left = bars.left
            top = bars.top
            right = bars.right
            bottom = bars.bottom
        } else {
            left = insets.systemWindowInsetLeft
            top = insets.systemWindowInsetTop
            right = insets.systemWindowInsetRight
            bottom = insets.systemWindowInsetBottom
        }
        topBar.setPadding(left, top, right, 0)
        val params = topBar.layoutParams
        val wantedHeight = dp(56f) + top
        if (params.height != wantedHeight) {
            params.height = wantedHeight
            topBar.layoutParams = params
        }
        scrollView.setPadding(left, 0, right, bottom)
    }

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics,
        ).toInt()

    private val PREVIEW_ACCENT_ROLES = listOf(
        AccentRole.RED,
        AccentRole.PEACH,
        AccentRole.YELLOW,
        AccentRole.GREEN,
        AccentRole.BLUE,
        AccentRole.MAUVE,
    )

    private inner class ThemePreviewView(
        private val theme: Theme,
    ) : View(this@SettingsActivity) {
        var isChosen: Boolean = false
        var outlineColor: Int = 0
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(1f).toFloat()
        }
        private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2.5f).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = dp(11f).toFloat()
            typeface = Typeface.DEFAULT
        }
        private val checkPath = Path()

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val corner = minOf(h * 0.18f, cornerRadiusPx)
            fillPaint.color = theme.baseArgb(BaseRole.BASE)
            canvas.drawRoundRect(0f, 0f, w, h, corner, corner, fillPaint)

            val padY = h * 0.10f
            val padX = minOf(w * 0.08f, h * 0.15f)
            val box = h * 0.22f
            val gapY = h * 0.06f
            val gapX = h * 0.08f
            val boxX = w - padX - box
            val boxRadius = minOf(box * 0.22f, cornerRadiusPx)
            val topY = padY

            // Top row: text sample "Aa" + empty/unchecked checkbox.
            textPaint.textSize = h * 0.25f
            textPaint.typeface = Typeface.DEFAULT_BOLD
            textPaint.color = theme.baseArgb(BaseRole.TEXT)
            val fm = textPaint.fontMetrics
            val textBaseline = topY + box / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText("Aa", padX, textBaseline, textPaint)
            strokePaint.strokeWidth = maxOf(1f, h * 0.035f)
            strokePaint.color = theme.baseArgb(BaseRole.OVERLAY2)
            canvas.drawRoundRect(
                boxX,
                topY,
                boxX + box,
                topY + box,
                boxRadius,
                boxRadius,
                strokePaint,
            )

            // Bottom-left: 3x2 grid of six major accent color rounded squares, centered in
            // the area left of the checkbox column.
            val gridTop = topY + box + gapY
            val gridBottom = h - padY
            val gridAreaW = w - padX * 2f - box - gapX
            val gridAreaH = gridBottom - gridTop
            val cellGap = maxOf(0.8f, h * 0.035f)
            val cell = minOf(
                (gridAreaW - cellGap * 2f) / 3f,
                (gridAreaH - cellGap) / 2f,
            ).coerceAtLeast(1f)
            val gridW = cell * 3f + cellGap * 2f
            val gridH = cell * 2f + cellGap
            val gridX = padX + (gridAreaW - gridW) / 2f
            val gridY = gridTop + (gridAreaH - gridH) / 2f
            val cellRadius = minOf(maxOf(0.8f, cell * 0.22f), cornerRadiusPx)
            for ((index, role) in PREVIEW_ACCENT_ROLES.withIndex()) {
                val col = index % 3
                val row = index / 3
                val x = gridX + col * (cell + cellGap)
                val y = gridY + row * (cell + cellGap)
                fillPaint.color = theme.accentArgb(role)
                canvas.drawRoundRect(x, y, x + cell, y + cell, cellRadius, cellRadius, fillPaint)
            }

            // Bottom-right: checked rounded-square checkbox (green fill + check).
            val checkY = gridTop + (gridAreaH - box) / 2f
            fillPaint.color = theme.accentArgb(AccentRole.GREEN)
            canvas.drawRoundRect(
                boxX,
                checkY,
                boxX + box,
                checkY + box,
                boxRadius,
                boxRadius,
                fillPaint,
            )
            checkPaint.color = theme.baseArgb(BaseRole.CRUST)
            checkPaint.strokeWidth = maxOf(1f, h * 0.04f)
            checkPath.reset()
            checkPath.moveTo(boxX + box * 0.25f, checkY + box * 0.52f)
            checkPath.lineTo(boxX + box * 0.43f, checkY + box * 0.70f)
            checkPath.lineTo(boxX + box * 0.76f, checkY + box * 0.32f)
            canvas.drawPath(checkPath, checkPaint)

            // Outer thumbnail border; selected variant gets an accent outline.
            if (isChosen) {
                val stroke = maxOf(dp(2f).toFloat(), h * 0.04f)
                strokePaint.strokeWidth = stroke
                strokePaint.color = outlineColor
                val inset = stroke / 2f
                canvas.drawRoundRect(
                    inset,
                    inset,
                    w - inset,
                    h - inset,
                    (corner - inset).coerceAtLeast(0f),
                    (corner - inset).coerceAtLeast(0f),
                    strokePaint,
                )
            } else {
                strokePaint.strokeWidth = dp(1f).toFloat()
                strokePaint.color = theme.baseArgb(BaseRole.SURFACE2)
                canvas.drawRoundRect(0f, 0f, w, h, corner, corner, strokePaint)
            }
        }
    }

    private inner class AppIconView(val variant: AppIconVariant) : View(this@SettingsActivity) {
        private val background: Int = context.getColor(variant.backgroundRes)
        private val foreground: Drawable? = context.getDrawable(variant.foregroundRes)?.mutate()
        private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val rect = RectF()
        var isChosen: Boolean = false
        var outlineColor: Int = 0

        override fun onDraw(canvas: Canvas) {
            val pad = dp(3f).toFloat()
            val size = minOf(width.toFloat(), height.toFloat()) - pad * 2f
            if (size <= 0f) return
            val left = (width - size) / 2f
            val top = (height - size) / 2f
            val radius = minOf(size * 25f / 108f, cornerRadiusPx)
            // Draw the rounded-square tile + foreground ourselves so the tile geometry is
            // exact and matches the selected outline radius for both dark and light icons.
            tilePaint.color = background
            canvas.drawRoundRect(left, top, left + size, top + size, radius, radius, tilePaint)
            foreground?.let {
                // Adaptive launcher icons draw foreground layers with the 108dp viewport
                // zoomed by 1.5 around the center; apply the same scale so preview glyphs
                // fill the tile like the real app icon instead of looking tiny.
                val fgScale = 1.5f
                val fgExtra = size * (fgScale - 1f) / 2f
                it.setBounds(
                    (left - fgExtra).toInt(),
                    (top - fgExtra).toInt(),
                    (left + size + fgExtra).toInt(),
                    (top + size + fgExtra).toInt(),
                )
                it.draw(canvas)
            }
            if (isChosen) {
                outlinePaint.strokeWidth = dp(2.5f).toFloat()
                outlinePaint.color = outlineColor
                rect.set(left, top, left + size, top + size)
                canvas.drawRoundRect(rect, radius, radius, outlinePaint)
            }
        }
    }

    private inner class AccentSwatchView(val role: AccentRole) : View(this@SettingsActivity) {
        var fillColor: Int = 0
        var ringColor: Int = 0
        var checkColor: Int = 0
        var isChosen: Boolean = false
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2f).toFloat()
        }
        private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2.5f).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val checkPath = Path()

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val radius = dp(15f).toFloat()
            if (isChosen) {
                ringPaint.color = ringColor
                canvas.drawCircle(cx, cy, radius + dp(3f), ringPaint)
            }
            fillPaint.color = fillColor
            canvas.drawCircle(cx, cy, radius, fillPaint)
            if (isChosen) {
                checkPaint.color = checkColor
                checkPath.reset()
                checkPath.moveTo(cx - radius * 0.45f, cy)
                checkPath.lineTo(cx - radius * 0.1f, cy + radius * 0.32f)
                checkPath.lineTo(cx + radius * 0.48f, cy - radius * 0.35f)
                canvas.drawPath(checkPath, checkPaint)
            }
        }
    }
}
