package com.renderinguser.tomd

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.EditEngine
import dev.todomd.core.Heading
import dev.todomd.core.ParsedDocument
import dev.todomd.core.Task
import dev.todomd.core.TaskStateKind
import dev.todomd.core.TaskStates

/**
 * Single Activity shell (PLAN.md §7.1): themed top bar with a clickable file-switcher title
 * (open file's name or "select file") + mode / folder / settings icons, an error banner,
 * empty state, SAF picking, recent-files quick-switch popup and the background [DocumentStore].
 * The document view/editor arrives in later phases.
 */
class MainActivity : Activity(), DocumentStore.Listener, DocumentView.Listener {
    private lateinit var prefs: AppPreferences
    private lateinit var themeManager: ThemeManager
    private lateinit var recentFiles: RecentFilesStore
    private lateinit var documentStore: DocumentStore

    private lateinit var root: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var modeButton: ImageButton
    private lateinit var folderButton: ImageButton
    private lateinit var settingsButton: ImageButton
    private lateinit var bannerView: TextView
    private lateinit var contentFrame: FrameLayout
    private lateinit var emptyView: LinearLayout
    private lateinit var emptyTitle: TextView
    private lateinit var emptyBody: TextView
    private lateinit var emptyButton: Button
    private lateinit var documentPlaceholder: TextView
    private lateinit var documentScroll: ScrollView
    private lateinit var documentView: DocumentView

    private var currentDocument: ParsedDocument? = null
    private var editMode = false
    private var fileSwitcherPopup: PopupWindow? = null
    private var stateDialog: Dialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = AppPreferences(this)
        themeManager = ThemeManager(prefs)
        recentFiles = RecentFilesStore(this)
        AppIconManager(this).reconcile()
        editMode = prefs.editMode
        documentStore = DocumentStore(this, this)

        enableEdgeToEdge()
        buildUi()
        themeManager.applyToWindow(this)
        applyTheme()
        root.requestApplyInsets()
        updateModeButton()
        restoreCurrentDocument()
    }

    /** Draw behind the system bars on every supported API; insets pad the top bar/content. */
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

    private fun applyWindowInsets(insets: WindowInsets) {
        val left: Int
        val top: Int
        val right: Int
        val bottom: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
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
        // The mantle top bar extends behind the status bar; its content starts below it.
        topBar.setPadding(dp(16), top, dp(4), 0)
        val params = topBar.layoutParams
        val wantedHeight = dp(56) + top
        if (params.height != wantedHeight) {
            params.height = wantedHeight
            topBar.layoutParams = params
        }
        // Keep content clear of the gesture/navigation bar and landscape cutouts.
        contentFrame.setPadding(0, 0, 0, bottom)
        root.setPadding(left, 0, right, 0)
    }

    override fun onResume() {
        super.onResume()
        if (::themeManager.isInitialized) applyTheme()
        if (::documentStore.isInitialized) documentStore.startPolling()
    }

    override fun onPause() {
        super.onPause()
        fileSwitcherPopup?.dismiss()
        fileSwitcherPopup = null
        stateDialog?.dismiss()
        stateDialog = null
        if (::documentStore.isInitialized) documentStore.stopPolling()
    }

    override fun onDestroy() {
        super.onDestroy()
        fileSwitcherPopup?.dismiss()
        fileSwitcherPopup = null
        stateDialog?.dismiss()
        stateDialog = null
        if (::documentStore.isInitialized) documentStore.close()
    }

    // ----- UI construction ----------------------------------------------------------------

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56))
            setPadding(dp(16), 0, dp(4), 0)
        }
        val titleBackground = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, titleBackground, true)
        titleView = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            text = getString(R.string.select_file)
            contentDescription = getString(R.string.cd_file_switcher)
            setBackgroundResource(titleBackground.resourceId)
            isClickable = true
            setOnClickListener { onTitleClick() }
        }
        modeButton = makeTopBarButton(R.drawable.ic_eye, R.string.cd_mode_view) { toggleMode() }
        folderButton = makeTopBarButton(R.drawable.ic_folder, R.string.cd_open_file) { openFilePicker() }
        settingsButton = makeTopBarButton(R.drawable.ic_settings, R.string.cd_settings) {
            Toast.makeText(this, R.string.settings_not_ready, Toast.LENGTH_SHORT).show()
        }
        for (button in listOf(modeButton, folderButton, settingsButton)) topBar.addView(button)
        topBar.addView(titleView, 0)

        bannerView = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            textSize = 14f
            visibility = View.GONE
            isClickable = true
            setOnClickListener { openFilePicker() }
        }

        contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        emptyView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        emptyTitle = TextView(this).apply {
            text = getString(R.string.empty_title)
            textSize = 30f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        emptyView.addView(
            emptyTitle,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        emptyBody = TextView(this).apply {
            text = getString(R.string.empty_body)
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(12), dp(32), 0)
            setLineSpacing(0f, 1.15f)
        }
        emptyView.addView(
            emptyBody,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        emptyButton = Button(this).apply {
            text = getString(R.string.action_open_markdown)
            isAllCaps = false
            textSize = 16f
            setPadding(dp(20), dp(10), dp(20), dp(10))
            setOnClickListener { openFilePicker() }
        }
        emptyView.addView(
            emptyButton,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(22)
            },
        )

        documentView = DocumentView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            listener = this@MainActivity
        }
        documentScroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            isFillViewport = false
            visibility = View.GONE
            addView(documentView)
        }
        documentPlaceholder = TextView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
            gravity = Gravity.CENTER
            textSize = 16f
            setLineSpacing(0f, 1.25f)
            setPadding(dp(24), 0, dp(24), 0)
            visibility = View.GONE
        }

        contentFrame.addView(emptyView)
        contentFrame.addView(documentPlaceholder)
        contentFrame.addView(documentScroll)
        root.addView(topBar)
        root.addView(bannerView)
        root.addView(contentFrame)
        root.setOnApplyWindowInsetsListener { _, insets ->
            applyWindowInsets(insets)
            insets
        }
        setContentView(root)
    }

    private fun makeTopBarButton(iconRes: Int, contentDescRes: Int, onClick: () -> Unit): ImageButton {
        val out = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, out, true)
        return ImageButton(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundResource(out.resourceId)
            setImageResource(iconRes)
            contentDescription = getString(contentDescRes)
            setOnClickListener { onClick() }
        }
    }

    private fun applyTheme() {
        val theme = themeManager.theme()
        val accent = themeManager.mainAccentArgb()
        root.setBackgroundColor(theme.baseArgb(BaseRole.BASE))
        topBar.setBackgroundColor(theme.baseArgb(BaseRole.MANTLE))
        titleView.setTextColor(accent)
        for (button in listOf(modeButton, folderButton, settingsButton)) {
            button.setColorFilter(accent)
        }
        bannerView.setBackgroundColor(theme.baseArgb(BaseRole.SURFACE0))
        bannerView.setTextColor(theme.accentArgb(AccentRole.RED))
        contentFrame.setBackgroundColor(theme.baseArgb(BaseRole.BASE))
        emptyTitle.setTextColor(accent)
        emptyBody.setTextColor(theme.baseArgb(BaseRole.SUBTEXT0))
        emptyButton.setTextColor(theme.baseArgb(BaseRole.CRUST))
        emptyButton.backgroundTintList = ColorStateList.valueOf(accent)
        documentPlaceholder.setTextColor(theme.baseArgb(BaseRole.SUBTEXT0))
        documentScroll.setBackgroundColor(theme.baseArgb(BaseRole.BASE))
        documentView.setTheme(theme, themeManager.accentRole())
        updateModeButtonIcon()
        themeManager.applyToWindow(this)
    }

    private fun updateModeButton() {
        updateModeButtonIcon()
    }

    private fun updateModeButtonIcon() {
        if (!::modeButton.isInitialized) return
        modeButton.setImageResource(if (editMode) R.drawable.ic_pencil else R.drawable.ic_eye)
        modeButton.contentDescription = getString(if (editMode) R.string.cd_mode_edit else R.string.cd_mode_view)
        modeButton.setColorFilter(themeManager.mainAccentArgb())
    }

    private fun toggleMode() {
        editMode = !editMode
        prefs.editMode = editMode
        updateModeButton()
    }

    private fun setTitleText(name: String?) {
        titleView.text = name?.takeIf { it.isNotBlank() } ?: getString(R.string.select_file)
    }

    // ----- Document state / content area --------------------------------------------------

    private fun restoreCurrentDocument() {
        val current = recentFiles.state().current()
        if (current == null) {
            setTitleText(null)
            showEmptyState()
        } else {
            setTitleText(current.displayName)
            loadDocument(Uri.parse(current.uri))
        }
    }

    private fun loadDocument(uri: Uri) {
        currentDocument = null
        stateDialog?.dismiss()
        stateDialog = null
        documentView.setDocument(null)
        documentScroll.visibility = View.GONE
        documentPlaceholder.text = getString(R.string.loading_document)
        emptyView.visibility = View.GONE
        documentPlaceholder.visibility = View.VISIBLE
        documentStore.load(uri)
    }

    private fun showEmptyState() {
        documentView.setDocument(null)
        documentScroll.visibility = View.GONE
        emptyView.visibility = View.VISIBLE
        documentPlaceholder.visibility = View.GONE
    }

    private fun showBanner(message: String) {
        bannerView.text = message
        bannerView.visibility = View.VISIBLE
    }

    private fun hideBanner() {
        bannerView.visibility = View.GONE
    }

    override fun onDocumentUpdate(document: ParsedDocument, reason: DocumentUpdateReason) {
        stateDialog?.dismiss()
        stateDialog = null
        currentDocument = document
        hideBanner()
        val current = recentFiles.state().current()
        val name = current?.displayName?.takeIf { it.isNotBlank() } ?: getString(R.string.select_file)
        setTitleText(name)
        emptyView.visibility = View.GONE
        documentPlaceholder.visibility = View.GONE
        documentScroll.visibility = View.VISIBLE
        val keepScroll = documentView.hasDocument() && reason != DocumentUpdateReason.LOADED
        val savedScroll = documentScroll.scrollY
        documentView.setDocument(document)
        documentScroll.post {
            documentScroll.scrollTo(0, if (keepScroll) savedScroll else 0)
        }
    }

    override fun onNotice(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onError(message: String) {
        showBanner(message)
        if (currentDocument == null) {
            showEmptyState()
        } else {
            documentView.clearOptimisticStates()
        }
    }

    // ----- Document view interactions (view mode) ----------------------------------------

    override fun onTaskClick(task: Task) {
        val document = currentDocument ?: return
        val nextState = when {
            task.state == TaskStates.UNCHECKED_CHAR -> document.dominantCheckedChar
            task.isChecked -> TaskStates.UNCHECKED_CHAR
            else -> document.dominantCheckedChar
        }
        documentView.showOptimisticState(task.id, nextState)
        if (!documentStore.applyPending(EditEngine.pendingToggle(document, task.id))) {
            documentView.clearOptimisticStates()
            Toast.makeText(this, R.string.edit_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onHeadingClick(heading: Heading) {
        val document = currentDocument ?: return
        documentStore.applyPending(EditEngine.pendingSetCollapsed(document, heading.id, !heading.collapsed))
    }

    override fun onRowLongPress(row: DocumentRow, x: Float, y: Float) {
        when (row) {
            is TaskRow -> {
                val document = currentDocument ?: return
                showStatePicker(row.task, document)
            }
            else -> {
                // Heading/bullet context menus are implemented in Phase 9.
            }
        }
    }

    private fun showStatePicker(task: Task, document: ParsedDocument) {
        val appTheme = themeManager.theme()
        val accent = themeManager.mainAccentArgb()
        val subtext = appTheme.baseArgb(BaseRole.SUBTEXT0)
        val padH = dp(StatePickerStyles.SHEET_PADDING_H_DP)
        val padTop = dp(StatePickerStyles.SHEET_PADDING_TOP_DP)
        val padBottomBase = dp(StatePickerStyles.SHEET_PADDING_BOTTOM_DP)
        val handleHeight = dp(StatePickerStyles.HANDLE_HEIGHT_DP)
        val handleMarginBottom = dp(StatePickerStyles.HANDLE_MARGIN_BOTTOM_DP)
        val navInsetEstimate = currentNavigationBarInset()
        val initialBottomPad = padBottomBase + navInsetEstimate
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                val radius = dp(StatePickerStyles.SHEET_RADIUS_DP).toFloat()
                cornerRadii = floatArrayOf(
                    radius, radius,
                    radius, radius,
                    0f, 0f,
                    0f, 0f,
                )
                setColor(appTheme.baseArgb(StatePickerStyles.sheetBackgroundRole()))
            }
            setPadding(padH, padTop, padH, initialBottomPad)
        }
        val handle = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(StatePickerStyles.HANDLE_RADIUS_DP).toFloat()
                setColor(appTheme.baseArgb(StatePickerStyles.handleRole()))
            }
        }
        sheet.addView(
            handle,
            LinearLayout.LayoutParams(
                dp(StatePickerStyles.HANDLE_WIDTH_DP),
                handleHeight,
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = handleMarginBottom
            },
        )
        val grid = GridLayout(this).apply {
            columnCount = StatePickerStyles.COLUMNS
            alignmentMode = GridLayout.ALIGN_BOUNDS
            useDefaultMargins = false
        }
        var dialogRef: Dialog? = null
        for (kind in StatePickerStyles.states) {
            val style = StateStyles.of(kind)
            val selected = task.stateKind == kind
            val symbol = StatePickerStyles.symbolLabel(kind)
            val sample = "[$symbol]"
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                isClickable = true
                contentDescription = getString(R.string.state_cell_desc, kind.displayName, sample)
            }
            val tile = ImageView(this).apply {
                setImageResource(style.iconRes)
                setColorFilter(style.argb(appTheme))
                val tilePadding = dp(StatePickerStyles.TILE_PADDING_DP)
                setPadding(tilePadding, tilePadding, tilePadding, tilePadding)
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(StatePickerStyles.TILE_RADIUS_DP).toFloat()
                    setColor(appTheme.baseArgb(StatePickerStyles.tileBackgroundRole(selected)))
                    if (selected) {
                        setStroke(dp(StatePickerStyles.SELECTED_STROKE_DP), accent)
                    }
                }
            }
            val tileSize = dp(StatePickerStyles.TILE_SIZE_DP)
            cell.addView(tile, LinearLayout.LayoutParams(tileSize, tileSize))
            val symbolView = TextView(this).apply {
                text = symbol
                textSize = StatePickerStyles.SYMBOL_TEXT_SP
                gravity = Gravity.CENTER
                setTypeface(Typeface.DEFAULT_BOLD)
                setTextColor(if (selected) accent else subtext)
                includeFontPadding = false
                minHeight = dp(StatePickerStyles.SYMBOL_MIN_HEIGHT_DP)
            }
            cell.addView(
                symbolView,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(StatePickerStyles.SYMBOL_TOP_MARGIN_DP) },
            )
            cell.setOnClickListener {
                val newState = kind.canonicalChar
                dialogRef?.dismiss()
                stateDialog = null
                documentView.showOptimisticState(task.id, newState)
                if (!documentStore.applyPending(EditEngine.pendingSetState(document, task.id, newState))) {
                    documentView.clearOptimisticStates()
                    Toast.makeText(this, R.string.edit_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
            val marginH = dp(StatePickerStyles.CELL_MARGIN_H_DP)
            val marginV = dp(StatePickerStyles.CELL_MARGIN_V_DP)
            val params = GridLayout.LayoutParams().apply {
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                rowSpec = GridLayout.spec(GridLayout.UNDEFINED)
                width = 0
                height = ViewGroup.LayoutParams.WRAP_CONTENT
                setMargins(marginH, marginV, marginH, marginV)
            }
            grid.addView(cell, params)
        }
        // Measure the grid so the sheet can be capped at half the screen height; the grid
        // scrolls inside that cap when needed.
        val metrics = resources.displayMetrics
        val gridWidth = (metrics.widthPixels - padH * 2).coerceAtLeast(1)
        grid.measure(
            View.MeasureSpec.makeMeasureSpec(gridWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val desiredGridHeight = grid.measuredHeight
        val maxSheetHeight = StatePickerStyles.maxSheetHeightPx(metrics.heightPixels)
        val handleBlock = handleHeight + handleMarginBottom
        fun cappedGridHeight(bottomPad: Int): Int =
            minOf(desiredGridHeight, (maxSheetHeight - padTop - bottomPad - handleBlock).coerceAtLeast(0))
        val initialScrollHeight = cappedGridHeight(initialBottomPad)
        val scroll = ScrollView(this).apply {
            isFillViewport = false
            addView(
                grid,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        sheet.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                initialScrollHeight,
            ),
        )
        val dialog = Dialog(this, R.style.Theme_TodoMd_BottomSheet)
        dialog.setContentView(sheet)
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.apply {
            setGravity(Gravity.BOTTOM)
            setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            setDimAmount(0.55f)
        }
        dialog.setOnDismissListener {
            if (stateDialog === dialog) stateDialog = null
        }
        dialogRef = dialog
        stateDialog = dialog
        dialog.show()
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        sheet.setOnApplyWindowInsetsListener { view, insets ->
            val bottomInset = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            val bottomPad = padBottomBase + bottomInset
            view.setPadding(padH, padTop, padH, bottomPad)
            val scrollHeight = cappedGridHeight(bottomPad)
            val lp = scroll.layoutParams as LinearLayout.LayoutParams
            if (lp.height != scrollHeight) {
                lp.height = scrollHeight
                scroll.layoutParams = lp
            }
            insets
        }
        sheet.requestApplyInsets()
    }

    @Suppress("DEPRECATION")
    private fun currentNavigationBarInset(): Int {
        val rootInsets = window.decorView.rootWindowInsets
        if (rootInsets != null) {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                rootInsets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                rootInsets.systemWindowInsetBottom
            }
        }
        val resId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else 0
    }

    // ----- SAF picker ---------------------------------------------------------------------

    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            // text/* first; */* fallback covers providers that report .md as octet-stream or other.
            setType("*/*")
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("text/*", "text/markdown", "text/x-markdown", "application/octet-stream", "*/*"),
            )
            try {
                putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents"),
                )
            } catch (_: Exception) {
                // Initial location is only a hint; ignore providers that reject it.
            }
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_OPEN_DOCUMENT)
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: getString(R.string.action_open_markdown), Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_OPEN_DOCUMENT || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        persistPermission(uri)
        val displayName = queryDisplayName(uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: getString(R.string.select_file)
        hideBanner()
        val state = recentFiles.open(uri.toString(), displayName, DocumentPath.forUri(uri.toString()))
        val current = state.current()
        setTitleText(current?.displayName ?: displayName)
        loadDocument(uri)
    }

    private fun persistPermission(uri: Uri) {
        val readWrite = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            contentResolver.takePersistableUriPermission(uri, readWrite)
        } catch (_: SecurityException) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Provider does not offer persistable permission; the load below will report
                // any access problem through the error banner.
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index < 0 || cursor.isNull(index)) null
                else cursor.getString(index)?.takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    // ----- File switcher: title click + top-left anchored quick-switch popup --------------

    private fun onTitleClick() {
        val existingPopup = fileSwitcherPopup
        if (existingPopup != null && existingPopup.isShowing) {
            existingPopup.dismiss()
            return
        }
        if (recentFiles.state().entries.isEmpty()) {
            openFilePicker()
        } else {
            showFileSwitcherPopup()
        }
    }

    private fun showFileSwitcherPopup() {
        val state = recentFiles.state()
        val entries = state.entries
        if (entries.isEmpty()) {
            openFilePicker()
            return
        }
        val appTheme = themeManager.theme()
        val accent = themeManager.mainAccentArgb()
        val normalColor = appTheme.baseArgb(BaseRole.TEXT)
        val subtextColor = appTheme.baseArgb(BaseRole.SUBTEXT0)
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = entries.size
            override fun getItem(position: Int): Any = entries[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val entry = entries[position]
                val isCurrent = entry.uri == state.currentUri
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18), dp(12), dp(18), dp(12))
                    layoutParams = AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                }
                val nameView = TextView(this@MainActivity).apply {
                    text = if (isCurrent) {
                        getString(R.string.recent_files_current_format, entry.displayName)
                    } else {
                        entry.displayName
                    }
                    textSize = 16f
                    setTypeface(typeface, if (isCurrent) Typeface.BOLD else Typeface.NORMAL)
                    setTextColor(if (isCurrent) accent else normalColor)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }
                val pathView = TextView(this@MainActivity).apply {
                    text = entry.path.ifBlank { DocumentPath.forUri(entry.uri) }
                    textSize = 11f
                    setTextColor(subtextColor)
                    setLineSpacing(0f, 1.1f)
                }
                row.addView(
                    nameView,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
                )
                row.addView(
                    pathView,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dp(2)
                    },
                )
                return row
            }
        }
        val listView = ListView(this).apply {
            setAdapter(adapter)
            setDivider(null)
            dividerHeight = 0
            setPadding(0, dp(8), 0, dp(8))
            clipToPadding = false
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
        val popupWidth = minOf(resources.displayMetrics.widthPixels - dp(32), dp(420)).coerceAtLeast(dp(240))
        val popupBackground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(appTheme.baseArgb(BaseRole.SURFACE0))
            setStroke(dp(1), appTheme.baseArgb(BaseRole.SURFACE1))
        }
        val popup = PopupWindow(listView, popupWidth, ViewGroup.LayoutParams.WRAP_CONTENT, true).apply {
            isOutsideTouchable = true
            elevation = dp(8).toFloat()
            setBackgroundDrawable(popupBackground)
        }
        listView.setOnItemClickListener { _, _, position, _ ->
            val entry = entries.getOrNull(position) ?: return@setOnItemClickListener
            popup.dismiss()
            selectRecent(entry)
        }
        listView.setOnItemLongClickListener { _, _, position, _ ->
            val entry = entries.getOrNull(position) ?: return@setOnItemLongClickListener true
            popup.dismiss()
            if (entry.uri == state.currentUri) {
                Toast.makeText(this, R.string.current_cant_forget, Toast.LENGTH_SHORT).show()
            } else {
                confirmForget(entry)
            }
            true
        }
        fileSwitcherPopup?.dismiss()
        fileSwitcherPopup = popup
        popup.setOnDismissListener {
            if (fileSwitcherPopup === popup) fileSwitcherPopup = null
        }
        // Expand from the top-left, just below the ribbon, with a 16dp screen margin.
        popup.showAtLocation(root, Gravity.TOP or Gravity.START, dp(16), topBar.bottom + dp(4))
    }

    private fun selectRecent(entry: RecentFile) {
        val selected = recentFiles.select(entry.uri)
        if (selected == null) {
            Toast.makeText(this, R.string.recent_files_empty, Toast.LENGTH_SHORT).show()
            return
        }
        val current = selected.current() ?: return
        setTitleText(current.displayName)
        hideBanner()
        loadDocument(Uri.parse(current.uri))
    }

    private fun confirmForget(entry: RecentFile) {
        AlertDialog.Builder(this, R.style.Theme_TodoMd_Dialog)
            .setTitle(R.string.forget_file_title)
            .setMessage(getString(R.string.forget_file_message, entry.displayName))
            .setPositiveButton(R.string.forget) { _, _ ->
                if (recentFiles.forget(entry.uri)) {
                    Toast.makeText(this, getString(R.string.forgotten_format, entry.displayName), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    companion object {
        private const val REQUEST_OPEN_DOCUMENT = 1001
    }
}
