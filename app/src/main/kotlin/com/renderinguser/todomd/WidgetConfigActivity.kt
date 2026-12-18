package com.renderinguser.todomd

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.todomd.core.BaseRole
import dev.todomd.core.ThemeCatalog

/**
 * Built-in Android widget settings hook (PLAN.md §8): registered as the app widget
 * configuration activity (`android:configure` + APPWIDGET_CONFIGURE) so the system/launcher
 * launches it when the widget is added or reconfigured. Per widget it selects which file
 * to show (Follow current app file or any recent-file entry by name + path) and edits the
 * shared widget background (any color + continuous transparency) with the upgraded sample
 * preview/swatch/colored-channel editor. Save returns RESULT_OK with the widget id;
 * Cancel/Back returns RESULT_CANCELED (also aborting adding a new widget).
 */
class WidgetConfigActivity : Activity() {
    private lateinit var prefs: AppPreferences
    private lateinit var themeManager: ThemeManager
    private lateinit var editor: WidgetBackgroundEditor

    private var selectedFileUri: String? = null
    private var selectedThemeId: String? = null
    private val fileRows = ArrayList<FileRow>()
    private lateinit var themeRow: LinearLayout
    private lateinit var themeValue: TextView
    private lateinit var editorContainer: LinearLayout
    private var backgroundTouched = false

    private inner class FileRow(
        val uri: String?,
        val root: LinearLayout,
        val name: TextView,
        val subtitle: TextView,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = AppPreferences(this)
        themeManager = ThemeManager(prefs, applicationContext)
        val widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        setResult(
            RESULT_CANCELED,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
        )
        selectedFileUri = prefs.widgetFileUri(widgetId)
        selectedThemeId = prefs.widgetThemeId(widgetId)?.takeIf { ThemeCatalog.byId(it) != null }
        enableEdgeToEdge()
        buildUi(widgetId)
        themeManager.applyToWindow(this)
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

    private fun buildUi(widgetId: Int) {
        val theme = themeManager.theme()
        val accent = themeManager.mainAccentArgb()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.baseArgb(BaseRole.BASE))
        }
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.baseArgb(BaseRole.MANTLE))
        }
        val title = TextView(this).apply {
            text = getString(R.string.settings_widget_title)
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(accent)
            setPadding(dp(20f), dp(16f), dp(20f), dp(14f))
        }
        topBar.addView(title)

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
            isFillViewport = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        }

        // ---- File selection (per widget) ------------------------------------------------
        content.addView(
            sectionLabel(getString(R.string.settings_widget_file_section)),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(4f) },
        )
        val recentState = RecentFilesStore(this).state()
        val current = recentState.current()
        val followSubtitle = current?.let { "${it.displayName} · ${it.path}" }
            ?: getString(R.string.settings_widget_file_no_current)
        addFileOption(
            content,
            uri = null,
            nameText = getString(R.string.settings_widget_file_follow),
            subtitleText = followSubtitle,
        )
        if (recentState.entries.isEmpty()) {
            val empty = TextView(this).apply {
                text = getString(R.string.settings_widget_file_none)
                textSize = 13f
                setTextColor(theme.baseArgb(BaseRole.SUBTEXT0))
                setPadding(dp(10f), dp(2f), dp(10f), dp(10f))
            }
            content.addView(
                empty,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        } else {
            for (entry in recentState.entries) {
                addFileOption(
                    content,
                    uri = entry.uri,
                    nameText = entry.displayName,
                    subtitleText = entry.path,
                )
            }
        }
        val stored = selectedFileUri
        if (stored != null && recentState.entries.none { it.uri == stored }) {
            addFileOption(
                content,
                uri = stored,
                nameText = getString(R.string.settings_widget_file_selected),
                subtitleText = stored,
            )
        }

        // ---- Per-widget theme -----------------------------------------------------------
        content.addView(
            sectionLabel(getString(R.string.settings_widget_theme_section)),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(6f); bottomMargin = dp(4f) },
        )
        themeRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            minimumHeight = dp(52f)
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            setOnClickListener { showThemeDialog(widgetId) }
        }
        val themeTitle = TextView(this).apply {
            text = getString(R.string.settings_widget_theme_section)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(theme.baseArgb(BaseRole.TEXT))
        }
        themeValue = TextView(this).apply {
            textSize = 12f
            setPadding(0, dp(2f), 0, 0)
            setTextColor(theme.baseArgb(BaseRole.SUBTEXT0))
        }
        themeRow.addView(
            themeTitle,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        themeRow.addView(
            themeValue,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        content.addView(
            themeRow,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(6f) },
        )

        // ---- Background editor ----------------------------------------------------------
        content.addView(
            sectionLabel(getString(R.string.settings_widget_background_section)),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12f); bottomMargin = dp(2f) },
        )
        val currentBackground = currentWidgetBackground(widgetId)
        editorContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        editor = createBackgroundEditor(currentBackground)
        editorContainer.addView(
            editor.view(),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        content.addView(
            editorContainer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        scrollView.addView(
            content,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val cancel = actionButton(android.R.string.cancel, primary = false) {
            finish()
        }
        val save = actionButton(R.string.save, primary = true) {
            val background = editor.backgroundOrNull()
            if (background == null) {
                editor.showInvalidError()
            } else {
                prefs.setWidgetBackground(widgetId, background)
                prefs.setWidgetFileUri(widgetId, selectedFileUri)
                prefs.setWidgetThemeId(widgetId, selectedThemeId)
                WidgetRefresh.requestRefresh(applicationContext, fullUpdate = true)
                setResult(
                    RESULT_OK,
                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
                )
                finish()
            }
        }
        actions.addView(
            cancel,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(6f)
            },
        )
        actions.addView(
            save,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(6f)
            },
        )

        root.addView(topBar)
        root.addView(scrollView)
        root.addView(actions)
        setContentView(root)
        updateFileRows()
        updateThemeRow()

        root.setOnApplyWindowInsetsListener { _, insets ->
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
                @Suppress("DEPRECATION")
                left = insets.systemWindowInsetLeft
                @Suppress("DEPRECATION")
                top = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                right = insets.systemWindowInsetRight
                @Suppress("DEPRECATION")
                bottom = insets.systemWindowInsetBottom
            }
            topBar.setPadding(left, top, right, 0)
            scrollView.setPadding(left, 0, right, 0)
            actions.setPadding(
                left + dp(16f),
                dp(8f),
                right + dp(16f),
                dp(16f) + bottom,
            )
            insets
        }
        root.requestApplyInsets()
    }

    private fun addFileOption(
        parent: LinearLayout,
        uri: String?,
        nameText: String,
        subtitleText: String,
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            minimumHeight = dp(52f)
            setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
            setOnClickListener {
                selectedFileUri = uri
                updateFileRows()
            }
        }
        val name = TextView(this).apply {
            text = nameText
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        }
        val subtitle = TextView(this).apply {
            text = subtitleText
            textSize = 11f
            setPadding(0, dp(2f), 0, 0)
        }
        row.addView(
            name,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        row.addView(
            subtitle,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        parent.addView(
            row,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(6f) },
        )
        fileRows.add(FileRow(uri, row, name, subtitle))
    }

    private fun updateFileRows() {
        val theme = themeManager.theme()
        val accent = themeManager.mainAccentArgb()
        for (row in fileRows) {
            val selected = row.uri == selectedFileUri
            row.name.setTextColor(if (selected) accent else theme.baseArgb(BaseRole.TEXT))
            row.subtitle.setTextColor(theme.baseArgb(BaseRole.SUBTEXT0))
            row.root.background = roundedBackground(
                theme.baseArgb(BaseRole.MANTLE),
                if (selected) accent else theme.baseArgb(BaseRole.SURFACE0),
                dp(if (selected) 2f else 1f),
            )
            row.root.isSelected = selected
            row.root.contentDescription = getString(
                if (selected) R.string.settings_selected_format else R.string.settings_item_format,
                row.name.text,
            )
        }
    }

    private fun showThemeDialog(widgetId: Int) {
        val themes = ThemeCatalog.all
        val labels = ArrayList<String>(themes.size + 1)
        labels.add(getString(R.string.settings_widget_theme_follow))
        for (theme in themes) labels.add(theme.displayName)
        val checked = selectedThemeId?.let { id ->
            themes.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.plus(1)
        } ?: 0
        val hasBackgroundOverride = prefs.widgetBackgroundColor(widgetId) != null ||
            prefs.widgetBackgroundOpacity(widgetId) != null
        val dialog = AlertDialog.Builder(this, R.style.Theme_TodoMd_Dialog)
            .setTitle(R.string.settings_widget_theme_dialog_title)
            .setSingleChoiceItems(labels.toTypedArray(), checked) { d, which ->
                val draft = editor.draftBackground()
                val newThemeId = if (which == 0) null else themes[which - 1].id
                // A widget still following the global default background adopts the chosen
                // theme's background so per-widget themes visibly differ; explicit per-widget
                // backgrounds or in-session background edits are preserved.
                val adoptThemeBackground = newThemeId != null &&
                    !backgroundTouched && !hasBackgroundOverride
                selectedThemeId = newThemeId
                updateThemeRow()
                rebuildBackgroundEditor(
                    if (adoptThemeBackground) draft.copy(customHex = null) else draft,
                )
                d.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                ?.setTextColor(themeManager.mainAccentArgb())
        }
        dialog.show()
    }

    private fun currentWidgetBackground(widgetId: Int): WidgetBackground =
        TodoWidgetLogic.resolveWidgetBackground(
            prefs.widgetBackgroundColor(widgetId),
            prefs.widgetBackgroundOpacity(widgetId),
            prefs.widgetBackground,
            prefs.widgetBackgroundOpacity,
        )

    private fun effectiveWidgetTheme(): ResolvedWidgetTheme {
        val appTheme = themeManager.theme()
        return TodoWidgetLogic.resolveWidgetTheme(
            selectedThemeId,
            appTheme,
            themeManager.accentRole(),
        )
    }

    private fun createBackgroundEditor(background: WidgetBackground): WidgetBackgroundEditor {
        val resolved = effectiveWidgetTheme()
        return WidgetBackgroundEditor(
            this,
            background,
            resolved.theme,
            resolved.theme.mainAccentArgb(resolved.accentRole),
            onBackgroundEdited = { backgroundTouched = true },
        )
    }

    private fun rebuildBackgroundEditor(background: WidgetBackground) {
        editorContainer.removeAllViews()
        editor = createBackgroundEditor(background)
        editorContainer.addView(
            editor.view(),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
    }

    private fun updateThemeRow() {
        val theme = themeManager.theme()
        val accent = themeManager.mainAccentArgb()
        val label = selectedThemeId?.let { ThemeCatalog.byId(it)?.displayName }
            ?: getString(R.string.settings_widget_theme_follow)
        themeValue.text = label
        themeValue.setTextColor(
            if (selectedThemeId != null) accent else theme.baseArgb(BaseRole.SUBTEXT0),
        )
        themeRow.background = roundedBackground(
            theme.baseArgb(BaseRole.MANTLE),
            theme.baseArgb(BaseRole.SURFACE0),
            dp(1f),
        )
        themeRow.isSelected = selectedThemeId != null
        themeRow.contentDescription = getString(
            R.string.settings_widget_theme_current_format,
            label,
        )
    }

    private fun sectionLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        letterSpacing = 0.06f
        setTextColor(themeManager.theme().baseArgb(BaseRole.SUBTEXT0))
        setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
    }

    private fun roundedBackground(fill: Int, stroke: Int, strokePx: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = UiRoundness.radiusPx(this@WidgetConfigActivity)
            setColor(fill)
            setStroke(strokePx.coerceAtLeast(1), stroke)
        }

    private fun actionButton(textRes: Int, primary: Boolean, onClick: () -> Unit): TextView {
        val theme = themeManager.theme()
        return TextView(this).apply {
            text = getString(textRes)
            textSize = 15f
            gravity = Gravity.CENTER
            minimumHeight = dp(48f)
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            isClickable = true
            isFocusable = true
            setTextColor(
                if (primary) themeManager.mainAccentArgb() else theme.baseArgb(BaseRole.TEXT),
            )
            background = roundedBackground(
                theme.baseArgb(BaseRole.MANTLE),
                theme.baseArgb(BaseRole.SURFACE0),
                dp(1f),
            )
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Float): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value,
        resources.displayMetrics,
    ).toInt()
}
