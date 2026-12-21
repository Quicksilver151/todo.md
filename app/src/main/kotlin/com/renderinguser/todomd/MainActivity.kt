package com.renderinguser.todomd

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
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
import java.io.File
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.Block
import dev.todomd.core.Bullet
import dev.todomd.core.DropPosition
import dev.todomd.core.EditEngine
import dev.todomd.core.Heading
import dev.todomd.core.ListItem
import dev.todomd.core.ParsedDocument
import dev.todomd.core.PendingEdit
import dev.todomd.core.RawEditorText
import dev.todomd.core.RawHighlightKind
import dev.todomd.core.RawMarkdownHighlighter
import dev.todomd.core.SourceFile
import dev.todomd.core.Task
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
    private lateinit var contentButton: ImageButton
    private lateinit var modeButton: ImageButton
    private lateinit var settingsButton: ImageButton
    private lateinit var bannerView: TextView
    private lateinit var rawEditor: RawMarkdownEditText
    private lateinit var selectionBar: LinearLayout
    private lateinit var selectionCount: TextView
    private lateinit var selectionClose: ImageButton
    private lateinit var selectionCheck: ImageButton
    private lateinit var selectionDelete: ImageButton
    private lateinit var selectionIndent: ImageButton
    private lateinit var selectionOutdent: ImageButton
    private lateinit var contentFrame: FrameLayout
    private lateinit var emptyView: LinearLayout
    private lateinit var emptyTitle: TextView
    private lateinit var emptyBody: TextView
    private lateinit var emptyButton: Button
    private lateinit var documentPlaceholder: TextView
    private lateinit var documentScroll: DocumentScrollView
    private lateinit var documentContainer: FrameLayout
    private lateinit var documentView: DocumentView

    private lateinit var fabTask: TextView
    private lateinit var fabHeading: TextView
    private var scrollFabPaddingPx = 0
    private lateinit var undoPill: TextView

    private var currentDocument: ParsedDocument? = null
    private var pendingOpenUri: Uri? = null
    private var editMode = false
    private var contentMode: ContentMode = ContentMode.TODO
    private var fileSwitcherPopup: PopupWindow? = null
    private var stateDialog: Dialog? = null
    private var currentSectionIndex: Int? = null
    private var undoRecord: UndoRecord? = null
    private var undoHideRunnable: Runnable? = null
    private var inlineEditor: EditText? = null
    private var inlineEditBlockId: Int? = null
    private var finishingInlineEdit = false
    private var inlineImeSeen = false
    private val selectedTaskIds = LinkedHashSet<Int>()
    private var rawSuppressWatcher = false
    private var rawDirty = false
    private var rawSaving = false
    private var rawConflict = false
    private var rawSessionStart: SourceFile? = null
    private var rawLastSaved: SourceFile? = null
    private var rawSessionChanged = false
    private var rawAfterSaveAction: (() -> Unit)? = null
    private var rawIdleRunnable: Runnable? = null
    private var rawMaxRunnable: Runnable? = null
    private var rawMaxScheduled = false
    private var rawHighlighting = false
    private var rawAnchorOffset = -1
    private var rawAnchorLayoutListener: ViewTreeObserver.OnGlobalLayoutListener? = null
    private val rawAppliedSpans = ArrayList<Any>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private data class UndoRecord(val before: SourceFile, val after: SourceFile)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = AppPreferences(this)
        if (prefs.wasReset) {
            WidgetRefresh.requestRefresh(applicationContext, fullUpdate = true)
        }
        themeManager = ThemeManager(prefs, applicationContext)
        recentFiles = RecentFilesStore(this)
        AppIconManager(this).reconcile()
        contentMode = prefs.contentMode
        editMode = prefs.editMode
        documentStore = DocumentStore(this, this)

        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        enableEdgeToEdge()
        buildUi()
        themeManager.applyToWindow(this)
        applyTheme()
        root.requestApplyInsets()
        updateModeButton()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            ) {
                if (!handleBack()) finish()
            }
        }
        if (savedInstanceState == null && handleIncomingViewIntent(intent)) {
            // Opened via "Open with" from another app.
        } else {
            restoreCurrentDocument()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingViewIntent(intent)
    }

    /** Handle ACTION_VIEW from "Open with" for Markdown file URIs. */
    private fun handleIncomingViewIntent(intent: Intent?): Boolean {
        if (intent?.action != Intent.ACTION_VIEW) return false
        val uri = intent.data ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "content" && scheme != "file") return false
        if (uri.toString().isBlank()) return false
        return openIncomingUri(uri, candidateViewUris(intent, uri), intent.flags)
    }

    private fun openIncomingUri(uri: Uri, candidates: List<Uri>, flags: Int): Boolean {
        if (inlineEditor != null) cancelInlineEdit()
        if (isRawEditActive()) requestRawSave()
        val readable = candidates.firstOrNull { canReadUri(it) }
        val resolvedPath = resolveFilePath(uri)
            ?: readable?.let { resolveFilePath(it) }
        // With All files access, prefer the real file path (persists across restarts/edits).
        if (allFilesAccessGranted() && resolvedPath != null) {
            val file = File(resolvedPath)
            if (file.canRead()) {
                return loadResolvedDocument(Uri.fromFile(file), resolvedPath, flags)
            }
        }
        if (readable != null) {
            val path = resolvedPath ?: DocumentPath.forUri(readable.toString())
            return loadResolvedDocument(readable, path, flags)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !allFilesAccessGranted()) {
            pendingOpenUri = uri
            requestAllFilesAccess()
            return true
        }
        return loadResolvedDocument(
            uri,
            resolvedPath ?: DocumentPath.forUri(uri.toString()),
            flags,
        )
    }

    private fun loadResolvedDocument(chosen: Uri, resolvedPath: String, flags: Int): Boolean {
        if (chosen.scheme.equals("content", ignoreCase = true) &&
            (flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0
        ) {
            persistPermission(chosen)
        }
        hideBanner()
        val path = resolvedPath.takeIf { it.startsWith("/") }
        val name = queryDisplayName(chosen)
            ?: displayNameFromPath(path)
            ?: displayNameFromUri(chosen)
        saveCurrentScrollPosition()
        val state = recentFiles.open(chosen.toString(), name, path ?: resolvedPath)
        val current = state.current()
        setTitleText(current?.displayName ?: name)
        loadDocument(chosen)
        return true
    }

    /** Resolve a real filesystem path for display/recent entries from a content URI. */
    private fun resolveFilePath(uri: Uri): String? {
        if (uri.scheme.equals("file", ignoreCase = true)) return uri.path
        when (uri.authority) {
            "media" -> return queryMediaPath(uri)
            "com.android.providers.media.documents" -> {
                val id = uri.lastPathSegment ?: return null
                val mediaId = id.substringAfter("document:", "").substringAfter(':', "")
                if (mediaId.isNotBlank()) {
                    return queryMediaPath(
                        Uri.parse("content://media/external/file/$mediaId"),
                    )
                }
            }
        }
        val docPath = DocumentPath.forUri(uri.toString())
        return docPath.takeIf { it.startsWith("/") }
    }

    private fun queryMediaPath(uri: Uri): String? {
        fun query(projection: Array<String>): String? = try {
            contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val dataIdx = c.getColumnIndex("_data")
                if (dataIdx >= 0 && !c.isNull(dataIdx)) {
                    val data = c.getString(dataIdx)
                    if (!data.isNullOrBlank() && data.startsWith("/")) return@use data
                }
                val relIdx = c.getColumnIndex("relative_path")
                val nameIdx = c.getColumnIndex("_display_name")
                if (relIdx >= 0 && nameIdx >= 0 && !c.isNull(relIdx) && !c.isNull(nameIdx)) {
                    val rel = c.getString(relIdx).orEmpty().trimStart('/')
                    val name = c.getString(nameIdx).orEmpty()
                    if (name.isNotBlank()) {
                        return@use "/storage/emulated/0/$rel$name"
                    }
                }
                null
            }
        } catch (_: Exception) {
            null
        }
        return query(arrayOf("_data", "relative_path", "_display_name"))
            ?: query(arrayOf("relative_path", "_display_name"))
    }

    private fun displayNameFromPath(path: String?): String? =
        path?.substringAfterLast('/')?.takeIf { it.isNotBlank() }

    private fun candidateViewUris(intent: Intent, data: Uri): List<Uri> {
        val out = ArrayList<Uri>()
        fun add(uri: Uri?) {
            if (uri != null && out.none { it == uri }) out.add(uri)
        }
        add(data)
        // File managers sometimes attach the readable grant to ClipData/EXTRA_STREAM
        // while intent.data holds an ungranted MediaStore URI.
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) add(clip.getItemAt(i).uri)
        }
        @Suppress("DEPRECATION")
        val stream = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        add(stream)
        for (candidate in out.toList()) {
            val segments = candidate.pathSegments
            if (candidate.authority == "media" && segments.size >= 3 &&
                segments[0] == "external" && segments[1] == "file"
            ) {
                val id = segments[2]
                add(
                    Uri.parse(
                        "content://com.android.providers.media.documents/document/document%3A$id",
                    ),
                )
            }
        }
        return out
    }

    private fun canReadUri(uri: Uri): Boolean = try {
        contentResolver.openInputStream(uri)?.use { true } ?: false
    } catch (_: Exception) {
        false
    }

    private fun displayNameFromUri(uri: Uri): String {
        val raw = uri.lastPathSegment
            ?: return getString(R.string.select_file)
        val decoded = try {
            Uri.decode(raw)
        } catch (_: Exception) {
            raw
        }
        return decoded.substringAfterLast('/').substringAfterLast(':').ifBlank {
            getString(R.string.select_file)
        }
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
        // The mantle top bar extends behind the status bar and side insets; its content
        // stays clear of the cutout/system bars (title supplies its own 16dp start padding
        // so the bounded ripple reaches the left content edge).
        topBar.setPadding(left, top, dp(4) + right, 0)
        val params = topBar.layoutParams
        val wantedHeight = dp(56) + top
        if (params.height != wantedHeight) {
            params.height = wantedHeight
            topBar.layoutParams = params
        }
        // Resize the content above the on-screen keyboard as well as clear of nav bars/cutouts.
        val imeBottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            insets.getInsets(WindowInsets.Type.ime()).bottom
        } else {
            0
        }
        contentFrame.setPadding(left, 0, right, maxOf(bottom, imeBottom))
        root.setPadding(0, 0, 0, 0)
        if (inlineEditor != null) {
            if (imeBottom > 0) {
                inlineImeSeen = true
                val blockId = inlineEditBlockId
                if (blockId != null) {
                    documentView.post {
                        if (inlineEditor != null && inlineEditBlockId == blockId) {
                            documentView.scrollBlockIntoView(blockId)
                        }
                    }
                }
            } else if (inlineImeSeen) {
                inlineImeSeen = false
                mainHandler.post { if (inlineEditor != null) commitInlineEdit() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::themeManager.isInitialized) applyTheme()
        resumePendingOpen()
        if (::documentStore.isInitialized && !isRawEditActive()) documentStore.startPolling()
    }

    private fun allFilesAccessGranted(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()

    private fun resumePendingOpen() {
        val pending = pendingOpenUri ?: return
        pendingOpenUri = null
        if (allFilesAccessGranted()) {
            val intent = Intent(Intent.ACTION_VIEW).setData(pending)
            if (!openIncomingUri(pending, candidateViewUris(intent, pending), 0)) {
                showBanner(getString(R.string.storage_permission_needed))
            }
        } else {
            showBanner(getString(R.string.storage_permission_needed))
        }
    }

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        Toast.makeText(this, R.string.storage_permission_needed, Toast.LENGTH_LONG).show()
        try {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName"),
                ),
            )
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (_: Exception) {
                showBanner(getString(R.string.storage_permission_needed))
            }
        }
    }

    override fun onPause() {
        if (inlineEditor != null) commitInlineEdit()
        if (isRawEditActive()) requestRawSave()
        saveCurrentScrollPosition()
        super.onPause()
        fileSwitcherPopup?.dismiss()
        fileSwitcherPopup = null
        stateDialog?.dismiss()
        stateDialog = null
        hideUndoPill()
        if (::documentStore.isInitialized) documentStore.stopPolling()
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelRawTimers()
        cancelInlineEdit()
        fileSwitcherPopup?.dismiss()
        fileSwitcherPopup = null
        stateDialog?.dismiss()
        stateDialog = null
        mainHandler.removeCallbacksAndMessages(null)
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
            elevation = dp(6).toFloat()
        }
        titleView = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(16), 0, dp(8), 0)
            text = getString(R.string.select_file)
            contentDescription = getString(R.string.cd_file_switcher)
            isClickable = true
            setOnClickListener { onTitleClick() }
        }
        contentButton = makeTopBarButton(R.drawable.ic_view_todo, R.string.cd_content_todo) { toggleContentMode() }
        modeButton = makeTopBarButton(R.drawable.ic_open_book, R.string.cd_mode_view) { toggleEditMode() }
        settingsButton = makeTopBarButton(R.drawable.ic_settings, R.string.cd_settings) {
            if (inlineEditor != null) commitInlineEdit()
            if (isRawEditActive()) requestRawSave()
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        for (button in listOf(contentButton, modeButton, settingsButton)) topBar.addView(button)
        topBar.addView(titleView, 0)
        selectionBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48),
            )
            visibility = View.GONE
        }
        selectionClose = makeTopBarButton(R.drawable.ic_close, R.string.action_close_selection) { clearSelection() }
        selectionCount = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
        }
        selectionCheck = makeTopBarButton(R.drawable.ic_check_box, R.string.action_check_selected) { checkSelectedTasks() }
        selectionDelete = makeTopBarButton(R.drawable.ic_delete, R.string.action_delete_selected) { deleteSelectedTasks() }
        selectionIndent = makeTopBarButton(R.drawable.ic_indent, R.string.action_indent_selected) { indentSelectedTasks() }
        selectionOutdent = makeTopBarButton(R.drawable.ic_outdent, R.string.action_outdent_selected) { outdentSelectedTasks() }
        selectionBar.addView(selectionClose)
        selectionBar.addView(selectionCount)
        selectionBar.addView(selectionCheck)
        selectionBar.addView(selectionDelete)
        selectionBar.addView(selectionIndent)
        selectionBar.addView(selectionOutdent)
        topBar.addView(selectionBar)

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
        documentContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            addView(
                documentView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        documentScroll = DocumentScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            isFillViewport = false
            visibility = View.GONE
            addView(
                documentContainer,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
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

        rawEditor = RawMarkdownEditText(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            visibility = View.GONE
            gravity = Gravity.TOP or Gravity.START
            setSingleLine(false)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setHorizontallyScrolling(false)
            typeface = Typeface.MONOSPACE
            textSize = 14f
            setLineSpacing(0f, 1.12f)
            setPadding(dp(12), dp(12), dp(12 + ScrollbarSpec.LANE_WIDTH_DP), dp(24))
            setTextIsSelectable(true)
            imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }

        rawEditor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (rawSuppressWatcher || rawHighlighting || !isRawEditActive()) return
                clearRawAnchorPending()
                rawDirty = true
                if (!rawConflict) scheduleRawAutoSave()
                applyRawHighlighting()
            }
        })

        rawEditor.setOnTouchListener { _, _ ->
            clearRawAnchorPending()
            false
        }
        rawEditor.onScrollbarTouched = { clearRawAnchorPending() }

        contentFrame.addView(emptyView)
        contentFrame.addView(documentPlaceholder)
        contentFrame.addView(documentScroll)
        contentFrame.addView(rawEditor)

        fabTask = TextView(this).apply {
            text = "+"
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            contentDescription = getString(R.string.cd_add_task)
            isClickable = true
            isFocusable = true
            elevation = dp(6).toFloat()
            setOnClickListener { addEmptyTaskAtBottom() }
        }
        fabHeading = TextView(this).apply {
            text = "H+"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            contentDescription = getString(R.string.cd_add_heading)
            isClickable = true
            isFocusable = true
            elevation = dp(6).toFloat()
            setOnClickListener { addEmptyHeadingAtBottom() }
            setOnLongClickListener {
                if (inlineEditor != null) commitInlineEdit()
                showHeadingLevelPickerForNewHeading()
                true
            }
        }
        val fabSize = dp(56)
        val fabMargin = dp(16)
        val fabGap = dp(12)
        scrollFabPaddingPx = fabSize + fabMargin + dp(16)
        contentFrame.addView(
            fabTask,
            FrameLayout.LayoutParams(fabSize, fabSize, Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = fabMargin
                bottomMargin = fabMargin
            },
        )
        contentFrame.addView(
            fabHeading,
            FrameLayout.LayoutParams(fabSize, fabSize, Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = fabMargin + fabSize + fabGap
                bottomMargin = fabMargin
            },
        )
        undoPill = TextView(this).apply {
            text = getString(R.string.deleted_undo)
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            isClickable = true
            isFocusable = true
            visibility = View.GONE
            setOnClickListener { onUndoPillClick() }
        }
        contentFrame.addView(
            undoPill,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.START,
            ).apply {
                leftMargin = fabMargin
                bottomMargin = fabMargin
            },
        )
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
        titleView.background = titleRippleDrawable(accent)
        for (button in listOf(contentButton, modeButton, settingsButton)) {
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
        documentScroll.setScrollbarTheme(theme, themeManager.accentRole())
        documentView.setTheme(theme, themeManager.accentRole())
        documentView.setCornerRadius(UiRoundness.radiusPx(this))
        if (::rawEditor.isInitialized) {
            rawEditor.setTextColor(theme.baseArgb(BaseRole.TEXT))
            rawEditor.setHintTextColor(theme.baseArgb(BaseRole.SUBTEXT0))
            rawEditor.setBackgroundColor(theme.baseArgb(BaseRole.BASE))
            rawEditor.setScrollbarTheme(theme, themeManager.accentRole())
            applyRawHighlighting()
        }
        if (::selectionBar.isInitialized) {
            selectionCount.setTextColor(accent)
            for (b in listOf(selectionClose, selectionCheck, selectionDelete, selectionIndent, selectionOutdent)) {
                b.setColorFilter(accent)
            }
        }
        applyEditChromeTheme(theme, accent)
        updateModeUi()
        themeManager.applyToWindow(this)
    }

    private fun applyEditChromeTheme(theme: dev.todomd.core.Theme, accent: Int) {
        if (!::fabTask.isInitialized) return
        val crust = theme.baseArgb(BaseRole.CRUST)
        fabHeading.background = roundedRect(accent, 16f)
        fabHeading.setTextColor(crust)
        fabTask.background = roundedRect(accent, 16f)
        fabTask.setTextColor(crust)
        undoPill.background = roundedRect(theme.baseArgb(BaseRole.SURFACE1), 12f)
        undoPill.setTextColor(theme.baseArgb(BaseRole.TEXT))
    }

    private fun titleRippleDrawable(accent: Int): RippleDrawable {
        val rippleColor = ColorStateList.valueOf(
            android.graphics.Color.argb(
                0x33,
                android.graphics.Color.red(accent),
                android.graphics.Color.green(accent),
                android.graphics.Color.blue(accent),
            ),
        )
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = UiRoundness.radiusPx(this@MainActivity)
            setColor(android.graphics.Color.WHITE)
        }
        return RippleDrawable(rippleColor, null, mask)
    }

    private fun roundedRect(color: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = UiRoundness.radiusPx(this@MainActivity)
            setColor(color)
        }

    private fun updateModeButton() {
        updateModeUi()
    }

    private fun isRawEditActive(): Boolean =
        contentMode == ContentMode.MARKDOWN && editMode && currentDocument != null

    private fun updateModeUi() {
        if (!::modeButton.isInitialized) return
        val accent = themeManager.mainAccentArgb()
        val todoMode = contentMode == ContentMode.TODO
        contentButton.setImageResource(if (todoMode) R.drawable.ic_view_todo else R.drawable.ic_markdown)
        contentButton.contentDescription = getString(if (todoMode) R.string.cd_content_todo else R.string.cd_content_markdown)
        contentButton.setColorFilter(accent)
        modeButton.setImageResource(if (editMode) R.drawable.ic_pencil else R.drawable.ic_open_book)
        modeButton.contentDescription = getString(if (editMode) R.string.cd_mode_edit else R.string.cd_mode_view)
        modeButton.setColorFilter(accent)
        val rawActive = isRawEditActive()
        if (::documentView.isInitialized) {
            documentView.setContentMode(contentMode)
            documentView.setEditMode(editMode && todoMode)
            documentView.setSelectedTaskIds(selectedTaskIds.toSet())
        }
        if (::rawEditor.isInitialized) {
            rawEditor.visibility = if (rawActive) View.VISIBLE else View.GONE
            if (rawActive) documentScroll.visibility = View.GONE
        }
        val showChrome = editMode && todoMode && currentDocument != null
        if (::fabTask.isInitialized) {
            fabTask.visibility = if (showChrome) View.VISIBLE else View.GONE
            fabHeading.visibility = if (showChrome) View.VISIBLE else View.GONE
        }
        if (::documentView.isInitialized) {
            documentView.setContentBottomPadding(if (showChrome) scrollFabPaddingPx else 0)
        }
        if (::documentScroll.isInitialized) {
            documentScroll.setScrollbarBottomInset(if (showChrome) scrollFabPaddingPx else 0)
        }
        if (!showChrome && !(contentMode == ContentMode.MARKDOWN && !editMode)) hideUndoPill()
        updateSelectionUi()
    }

    private fun captureAnchor(): DocumentScrollAnchor? =
        if (::documentView.isInitialized && currentDocument != null && !isRawEditActive()) {
            documentView.captureScrollAnchor(documentScroll.scrollY)
        } else {
            null
        }

    private fun restoreAnchor(anchor: DocumentScrollAnchor?, onDone: (() -> Unit)? = null) {
        if (anchor == null) {
            onDone?.invoke()
            return
        }
        val target = documentView
        val scroll = documentScroll
        // Wait for the post-mode-change layout pass; scrolling before ScrollView's child is
        // re-measured would clamp the target to the previous mode's shorter content height.
        val observer = target.viewTreeObserver
        val listener = object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                if (target.viewTreeObserver.isAlive) {
                    target.viewTreeObserver.removeOnGlobalLayoutListener(this)
                } else if (observer.isAlive) {
                    observer.removeOnGlobalLayoutListener(this)
                }
                target.restoreScrollAnchor(anchor, scroll)
                onDone?.invoke()
            }
        }
        target.viewTreeObserver.addOnGlobalLayoutListener(listener)
        target.requestLayout()
    }

    private fun toggleContentMode() {
        if (inlineEditor != null) commitInlineEdit()
        if (isRawEditActive()) {
            val leaving = contentMode
            leaveRawEditThen {
                contentMode = if (leaving == ContentMode.TODO) ContentMode.MARKDOWN else ContentMode.TODO
                prefs.contentMode = contentMode
                stateDialog?.dismiss()
                stateDialog = null
                updateModeUi()
                applyTheme()
            }
            return
        }
        clearSelection()
        val anchor = captureAnchor()
        contentMode = if (contentMode == ContentMode.TODO) ContentMode.MARKDOWN else ContentMode.TODO
        prefs.contentMode = contentMode
        stateDialog?.dismiss()
        stateDialog = null
        if (contentMode == ContentMode.MARKDOWN && editMode) {
            enterRawEdit(anchor)
        }
        updateModeUi()
        applyTheme()
        restoreAnchor(anchor)
    }

    private fun toggleEditMode() {
        if (inlineEditor != null) commitInlineEdit()
        clearSelection()
        if (contentMode == ContentMode.MARKDOWN) {
            if (editMode) {
                leaveRawEditThen {
                    editMode = false
                    prefs.editMode = false
                    stateDialog?.dismiss()
                    stateDialog = null
                    updateModeUi()
                    applyTheme()
                }
            } else {
                val anchor = captureAnchor()
                editMode = true
                prefs.editMode = true
                stateDialog?.dismiss()
                stateDialog = null
                enterRawEdit(anchor)
                updateModeUi()
                applyTheme()
            }
            return
        }
        val anchor = captureAnchor()
        editMode = !editMode
        prefs.editMode = editMode
        stateDialog?.dismiss()
        stateDialog = null
        updateModeUi()
        applyTheme()
        restoreAnchor(anchor)
    }

    // ----- Raw Markdown editor (auto-save/session undo) -----------------------------------

    private fun enterRawEdit(anchor: DocumentScrollAnchor?) {
        val doc = currentDocument ?: return
        cancelRawTimers()
        clearRawAnchorPending()
        rawSuppressWatcher = true
        rawEditor.setText(RawEditorText.displayText(doc.source))
        rawSuppressWatcher = false
        applyRawHighlighting()
        rawDirty = false
        rawSaving = false
        rawConflict = false
        rawSessionStart = doc.source
        rawLastSaved = doc.source
        rawSessionChanged = false
        rawAfterSaveAction = null
        documentStore.stopPolling()
        rawEditor.visibility = View.VISIBLE
        documentScroll.visibility = View.GONE
        rawEditor.requestFocus()
        val anchorLine = anchor?.line ?: 0
        rawEditor.post {
            if (!isRawEditActive()) return@post
            val offset = scrollRawEditorToLine(anchorLine)
            if (offset >= 0) attachRawAnchorListener(offset)
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(rawEditor, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun setRawEditorFromDocument(doc: ParsedDocument) {
        cancelRawTimers()
        clearRawAnchorPending()
        rawSuppressWatcher = true
        rawEditor.setText(RawEditorText.displayText(doc.source))
        rawSuppressWatcher = false
        applyRawHighlighting()
        rawDirty = false
        rawSaving = false
        rawConflict = false
        rawSessionStart = doc.source
        rawLastSaved = doc.source
        rawSessionChanged = false
        rawAfterSaveAction = null
        rawEditor.setSelection(0)
        rawEditor.scrollTo(0, 0)
    }

    private fun applyRawHighlighting() {
        if (!::rawEditor.isInitialized || rawEditor.text == null) return
        val editable = rawEditor.text
        if (rawHighlighting) return
        rawHighlighting = true
        try {
            for (span in rawAppliedSpans) editable.removeSpan(span)
            rawAppliedSpans.clear()
            val theme = themeManager.theme()
            val accentRole = themeManager.accentRole()
            for (h in RawMarkdownHighlighter.highlight(editable.toString())) {
                val start = h.start.coerceIn(0, editable.length)
                val end = h.end.coerceIn(start, editable.length)
                if (start >= end) continue
                when (h.kind) {
                    RawHighlightKind.HEADING -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(HeadingStyles.accentRole(h.level.coerceIn(1, 6)))),
                        StyleSpan(Typeface.BOLD),
                    )
                    RawHighlightKind.LIST_MARKER -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.PEACH)),
                    )
                    RawHighlightKind.TASK_CHECKBOX -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(StateStyles.of(TaskStates.kindOf(h.stateChar)).argb(theme)),
                    )
                    RawHighlightKind.QUOTE -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.GREEN)),
                    )
                    RawHighlightKind.CODE_FENCE -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.baseArgb(BaseRole.OVERLAY1)),
                    )
                    RawHighlightKind.CODE_BLOCK -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.TEAL)),
                    )
                    RawHighlightKind.CODE_KEYWORD -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.MAUVE)),
                    )
                    RawHighlightKind.CODE_STRING -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.GREEN)),
                    )
                    RawHighlightKind.CODE_COMMENT -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.baseArgb(BaseRole.OVERLAY0)),
                        StyleSpan(Typeface.ITALIC),
                    )
                    RawHighlightKind.CODE_NUMBER -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.PEACH)),
                    )
                    RawHighlightKind.CODE_LITERAL -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.YELLOW)),
                    )
                    RawHighlightKind.TABLE_PIPE -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.BLUE)),
                    )
                    RawHighlightKind.RULE -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.baseArgb(BaseRole.OVERLAY0)),
                    )
                    RawHighlightKind.COMMENT -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.baseArgb(BaseRole.OVERLAY0)),
                        StyleSpan(Typeface.ITALIC),
                    )
                    RawHighlightKind.INLINE_CODE -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.PEACH)),
                        BackgroundColorSpan(theme.baseArgb(BaseRole.SURFACE0)),
                        TypefaceSpan("monospace"),
                    )
                    RawHighlightKind.LINK -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.BLUE)),
                        UnderlineSpan(),
                    )
                    RawHighlightKind.BOLD -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.PINK)),
                        StyleSpan(Typeface.BOLD),
                    )
                    RawHighlightKind.ITALIC -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.accentArgb(AccentRole.YELLOW)),
                        StyleSpan(Typeface.ITALIC),
                    )
                    RawHighlightKind.STRIKE -> addRawSpan(
                        editable, start, end,
                        ForegroundColorSpan(theme.baseArgb(BaseRole.OVERLAY2)),
                        StrikethroughSpan(),
                    )
                }
            }
            // Keep the editor base text color as the default for uncolored spans.
            rawEditor.setTextColor(theme.baseArgb(BaseRole.TEXT))
        } finally {
            rawHighlighting = false
        }
    }

    private fun addRawSpan(editable: Editable, start: Int, end: Int, vararg spans: Any) {
        for (span in spans) {
            editable.setSpan(span, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            rawAppliedSpans.add(span)
        }
    }

    private fun lineStartOffset(text: String, line: Int): Int {
        var remaining = line.coerceAtLeast(0)
        var offset = 0
        var idx = 0
        while (remaining > 0 && idx < text.length) {
            if (text[idx] == '\n') {
                remaining--
                if (remaining == 0) {
                    offset = idx + 1
                    break
                }
            }
            idx++
        }
        if (remaining > 0) offset = text.length
        return offset.coerceIn(0, text.length)
    }

    private fun scrollRawEditorToLine(line: Int): Int {
        val text = rawEditor.text?.toString() ?: return -1
        val safeOffset = lineStartOffset(text, line)
        rawEditor.setSelection(safeOffset)
        applyRawAnchorScroll(safeOffset)
        return safeOffset
    }

    private fun applyRawAnchorScroll(offset: Int) {
        val length = rawEditor.text?.length ?: return
        val safeOffset = offset.coerceIn(0, length)
        val layout = rawEditor.layout ?: return
        val visLine = layout.getLineForOffset(safeOffset)
        rawEditor.scrollTo(0, layout.getLineTop(visLine).coerceAtLeast(0))
    }

    private fun attachRawAnchorListener(offset: Int) {
        clearRawAnchorPending()
        rawAnchorOffset = offset
        val vto = rawEditor.viewTreeObserver
        val listener = object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                if (rawAnchorOffset < 0 || !isRawEditActive()) {
                    clearRawAnchorPending()
                    return
                }
                rawEditor.post {
                    if (rawAnchorOffset == offset && isRawEditActive()) applyRawAnchorScroll(offset)
                }
            }
        }
        rawAnchorLayoutListener = listener
        vto.addOnGlobalLayoutListener(listener)
    }

    private fun clearRawAnchorPending() {
        rawAnchorOffset = -1
        val listener = rawAnchorLayoutListener ?: return
        rawAnchorLayoutListener = null
        if (::rawEditor.isInitialized && rawEditor.viewTreeObserver.isAlive) {
            rawEditor.viewTreeObserver.removeOnGlobalLayoutListener(listener)
        }
    }

    private fun rawTopSourceLine(): Int {
        val layout = rawEditor.layout ?: return 0
        val text = rawEditor.text?.toString() ?: return 0
        val visLine = layout.getLineForVertical(rawEditor.scrollY.coerceAtLeast(0))
        val offset = layout.getLineStart(visLine).coerceIn(0, text.length)
        return text.substring(0, offset).count { it == '\n' }
    }

    private fun cancelRawTimers() {
        rawIdleRunnable?.let { mainHandler.removeCallbacks(it) }
        rawIdleRunnable = null
        rawMaxRunnable?.let { mainHandler.removeCallbacks(it) }
        rawMaxRunnable = null
        rawMaxScheduled = false
    }

    private fun scheduleRawAutoSave() {
        if (!isRawEditActive() || rawConflict) return
        rawIdleRunnable?.let { mainHandler.removeCallbacks(it) }
        val idle = Runnable {
            if (isRawEditActive() && rawDirty && !rawSaving && !rawConflict) requestRawSave()
        }
        rawIdleRunnable = idle
        mainHandler.postDelayed(idle, RAW_IDLE_MS)
        if (!rawMaxScheduled) {
            rawMaxScheduled = true
            val max = Runnable {
                rawMaxScheduled = false
                if (isRawEditActive() && rawDirty && !rawSaving && !rawConflict) requestRawSave()
            }
            rawMaxRunnable = max
            mainHandler.postDelayed(max, RAW_MAX_MS)
        }
    }

    private fun requestRawSave(then: (() -> Unit)? = null) {
        if (!isRawEditActive()) {
            then?.invoke()
            return
        }
        if (rawSaving) {
            if (then != null) rawAfterSaveAction = then
            return
        }
        if (rawConflict) {
            if (then != null) {
                showRawConflictDialog {
                    rawConflict = false
                    rawDirty = false
                    cancelRawTimers()
                    then()
                }
            }
            return
        }
        if (!rawDirty) {
            then?.invoke()
            return
        }
        cancelRawTimers()
        rawDirty = false
        rawSaving = true
        rawAfterSaveAction = then
        val ok = documentStore.saveRawText(rawEditor.text?.toString().orEmpty()) { result ->
            rawSaving = false
            when (result) {
                is RawSaveResult.Saved -> {
                    rawLastSaved = result.after
                    rawSessionChanged = rawSessionStart?.render() != result.after.render()
                    rawConflict = false
                    val action = rawAfterSaveAction
                    rawAfterSaveAction = null
                    if (action != null) action() else if (rawDirty) scheduleRawAutoSave()
                }
                RawSaveResult.Unchanged -> {
                    val action = rawAfterSaveAction
                    rawAfterSaveAction = null
                    if (action != null) action() else if (rawDirty) scheduleRawAutoSave()
                }
                is RawSaveResult.Conflict -> {
                    rawDirty = true
                    rawConflict = true
                    showBanner(getString(R.string.raw_edit_conflict))
                    val action = rawAfterSaveAction
                    rawAfterSaveAction = null
                    if (action != null) {
                        showRawConflictDialog {
                            rawConflict = false
                            rawDirty = false
                            cancelRawTimers()
                            action()
                        }
                    }
                }
                is RawSaveResult.Error -> {
                    rawDirty = true
                    rawAfterSaveAction = null
                    showBanner(result.message)
                }
            }
        }
        if (!ok) {
            rawSaving = false
            rawDirty = true
            rawAfterSaveAction = null
            showBanner(getString(R.string.edit_unavailable))
        }
    }

    private fun showRawConflictDialog(onDiscard: () -> Unit) {
        val dialog = AlertDialog.Builder(this, R.style.Theme_TodoMd_Dialog)
            .setTitle(R.string.raw_edit_discard_title)
            .setMessage(R.string.raw_edit_discard_message)
            .setPositiveButton(R.string.raw_edit_discard_leave) { _, _ -> onDiscard() }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        styleDialog(dialog)
        dialog.show()
    }

    private data class RawExitInfo(
        val line: Int,
        val before: SourceFile?,
        val after: SourceFile?,
        val changed: Boolean,
    )

    private fun finishRawEditSession(): RawExitInfo {
        val line = rawTopSourceLine()
        val before = rawSessionStart
        val after = rawLastSaved
        val changed = rawSessionChanged && before != null && after != null &&
            before.render() != after.render()
        cancelRawTimers()
        clearRawAnchorPending()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(rawEditor.windowToken, 0)
        rawEditor.clearFocus()
        rawEditor.visibility = View.GONE
        documentScroll.visibility = if (currentDocument != null) View.VISIBLE else View.GONE
        documentStore.startPolling()
        rawDirty = false
        rawSaving = false
        rawConflict = false
        rawSessionStart = null
        rawLastSaved = null
        rawSessionChanged = false
        rawAfterSaveAction = null
        hideBanner()
        return RawExitInfo(line, before, after, changed)
    }

    private fun leaveRawEditThen(onDone: () -> Unit) {
        if (!isRawEditActive()) {
            onDone()
            return
        }
        val completeExit = {
            val info = finishRawEditSession()
            onDone()
            restoreAnchor(DocumentScrollAnchor(info.line, 0)) {
                if (info.changed && info.before != null && info.after != null) {
                    showUndoPill(info.before, info.after, R.string.edited_undo)
                }
            }
        }
        if (rawConflict) {
            showRawConflictDialog {
                rawConflict = false
                rawDirty = false
                cancelRawTimers()
                completeExit()
            }
        } else {
            requestRawSave(completeExit)
        }
    }

    // ----- Multi-select (Todo View/Edit) ---------------------------------------------------

    private fun updateSelectionUi() {
        if (!::selectionBar.isInitialized) return
        if (selectedTaskIds.isEmpty()) {
            selectionBar.visibility = View.GONE
            for (v in listOf<View>(titleView, contentButton, modeButton, settingsButton)) {
                v.visibility = View.VISIBLE
            }
            if (::documentView.isInitialized) documentView.setSelectedTaskIds(emptySet())
            return
        }
        val doc = currentDocument
        if (doc == null || contentMode != ContentMode.TODO) {
            selectedTaskIds.clear()
            updateSelectionUi()
            return
        }
        for (v in listOf<View>(titleView, contentButton, modeButton, settingsButton)) {
            v.visibility = View.GONE
        }
        selectionBar.visibility = View.VISIBLE
        selectionCount.text = getString(R.string.selection_count, selectedTaskIds.size)
        val tasks = selectedTaskIds.mapNotNull { doc.block(it) as? Task }
        val allChecked = tasks.isNotEmpty() && tasks.all { it.isChecked }
        selectionCheck.setImageResource(
            if (allChecked) R.drawable.ic_check_box_blank else R.drawable.ic_check_box,
        )
        selectionCheck.setColorFilter(themeManager.mainAccentArgb())
        selectionCheck.contentDescription = getString(
            if (allChecked) R.string.action_uncheck_selected else R.string.action_check_selected,
        )
        selectionDelete.visibility = if (editMode) View.VISIBLE else View.GONE
        if (::documentView.isInitialized) documentView.setSelectedTaskIds(selectedTaskIds.toSet())
    }

    private fun clearSelection() {
        if (selectedTaskIds.isEmpty()) return
        selectedTaskIds.clear()
        if (::documentView.isInitialized) documentView.setSelectedTaskIds(emptySet())
        updateSelectionUi()
    }

    private fun toggleSelection(taskId: Int) {
        if (!selectedTaskIds.remove(taskId)) selectedTaskIds.add(taskId)
        if (selectedTaskIds.isEmpty()) {
            updateSelectionUi()
        } else {
            updateSelectionUi()
        }
    }

    private fun pruneSelection() {
        if (selectedTaskIds.isEmpty()) return
        val doc = currentDocument
        if (doc == null || contentMode != ContentMode.TODO) {
            selectedTaskIds.clear()
            updateSelectionUi()
            return
        }
        selectedTaskIds.removeAll { doc.block(it) !is Task }
        updateSelectionUi()
    }

    private fun selectedTasks(): List<Task> {
        val doc = currentDocument ?: return emptyList()
        return selectedTaskIds.mapNotNull { doc.block(it) as? Task }.sortedBy { it.startLine }
    }

    private fun checkSelectedTasks() {
        val doc = currentDocument ?: return
        val tasks = selectedTasks()
        if (tasks.isEmpty()) return
        val target = if (tasks.all { it.isChecked }) TaskStates.UNCHECKED_CHAR else doc.dominantCheckedChar
        applyPending(EditEngine.pendingSetTasksState(doc, tasks.map { it.id }, target))
    }

    private fun deleteSelectedTasks() {
        if (!editMode) return
        val doc = currentDocument ?: return
        val tasks = selectedTasks()
        if (tasks.isEmpty()) return
        if (applyPending(EditEngine.pendingDeleteTasks(doc, tasks.map { it.id }))) {
            clearSelection()
        }
    }

    private fun indentSelectedTasks() {
        val doc = currentDocument ?: return
        val tasks = selectedTasks()
        if (tasks.isEmpty()) return
        applyPending(EditEngine.pendingIndentTasks(doc, tasks.map { it.id }))
    }

    private fun outdentSelectedTasks() {
        val doc = currentDocument ?: return
        val tasks = selectedTasks()
        if (tasks.isEmpty()) return
        applyPending(EditEngine.pendingOutdentTasks(doc, tasks.map { it.id }))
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
        cancelInlineEdit()
        clearSelection()
        cancelRawTimers()
        currentDocument = null
        currentSectionIndex = null
        hideUndoPill()
        stateDialog?.dismiss()
        stateDialog = null
        documentView.setDocument(null)
        documentScroll.visibility = View.GONE
        documentPlaceholder.text = getString(R.string.loading_document)
        emptyView.visibility = View.GONE
        documentPlaceholder.visibility = View.VISIBLE
        updateModeUi()
        documentStore.load(uri)
    }

    private fun showEmptyState() {
        cancelInlineEdit()
        clearSelection()
        cancelRawTimers()
        rawDirty = false
        rawConflict = false
        currentDocument = null
        currentSectionIndex = null
        hideUndoPill()
        documentView.setDocument(null)
        documentScroll.visibility = View.GONE
        emptyView.visibility = View.VISIBLE
        documentPlaceholder.visibility = View.GONE
        updateModeUi()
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
        val storedScroll = if (reason == DocumentUpdateReason.LOADED) {
            current?.uri?.let { prefs.fileScrollPosition(it) }
        } else {
            null
        }
        if (reason == DocumentUpdateReason.LOADED ||
            reason == DocumentUpdateReason.EXTERNAL_CHANGE ||
            reason == DocumentUpdateReason.CONFLICT_REFRESH
        ) {
            if (reason == DocumentUpdateReason.LOADED && isRawEditActive()) {
                setRawEditorFromDocument(document)
                documentView.setDocument(document)
                emptyView.visibility = View.GONE
                documentPlaceholder.visibility = View.GONE
                updateModeUi()
                if (storedScroll != null) {
                    rawEditor.post {
                        if (!isRawEditActive()) return@post
                        val offset = scrollRawEditorToLine(storedScroll.line)
                        if (offset >= 0) {
                            attachRawAnchorListener(offset)
                            rawEditor.postOnAnimation { applyRawAnchorScroll(offset) }
                        }
                    }
                }
                return
            }
            hideUndoPill()
            cancelInlineEdit()
            if (selectedTaskIds.isNotEmpty()) {
                selectedTaskIds.clear()
            }
        }
        val maxSection = maxOf(0, document.sections.lastIndex)
        currentSectionIndex = currentSectionIndex?.coerceIn(0, maxSection)
        val name = current?.displayName?.takeIf { it.isNotBlank() } ?: getString(R.string.select_file)
        setTitleText(name)
        emptyView.visibility = View.GONE
        documentPlaceholder.visibility = View.GONE
        documentScroll.visibility = if (isRawEditActive()) View.GONE else View.VISIBLE
        val savedScroll = documentScroll.scrollY
        val keepScroll = documentView.hasDocument() && reason != DocumentUpdateReason.LOADED
        documentView.setDocument(document)
        if (reason == DocumentUpdateReason.EDIT_APPLIED) pruneSelection()
        updateModeUi()
        when {
            reason == DocumentUpdateReason.LOADED && storedScroll != null -> {
                restoreAnchor(DocumentScrollAnchor(storedScroll.line, storedScroll.offsetPx))
            }
            reason == DocumentUpdateReason.LOADED -> {
                documentScroll.post { documentScroll.scrollTo(0, 0) }
            }
            else -> {
                documentScroll.post { documentScroll.scrollTo(0, if (keepScroll) savedScroll else 0) }
            }
        }
    }

    /** Persist the active file's current top source-line scroll anchor before switching/leaving. */
    private fun saveCurrentScrollPosition() {
        val current = recentFiles.state().current() ?: return
        if (currentDocument == null) return
        val position = if (isRawEditActive()) {
            if (!::rawEditor.isInitialized || rawEditor.layout == null) return
            FileScrollPosition(rawTopSourceLine(), 0)
        } else {
            if (!::documentView.isInitialized || !documentView.hasDocument()) return
            val anchor = documentView.captureScrollAnchor(documentScroll.scrollY) ?: return
            FileScrollPosition(anchor.line, anchor.offsetPx)
        }
        prefs.setFileScrollPosition(current.uri, position)
    }

    override fun onEditApplied(before: SourceFile, after: SourceFile, description: String) {
        when {
            description == "Delete" -> showUndoPill(before, after, R.string.deleted_undo)
            description == "Reorder" || description.startsWith("Reorder") || description.startsWith("Move") ->
                showUndoPill(before, after, R.string.moved_undo)
            else -> hideUndoPill()
        }
        if (description == "Add task" || description == "Add heading") {
            val inserted = findInsertedEditableBlock(before, after)
            if (inserted != null) {
                val blockId = inserted.id
                documentContainer.post { startInlineEdit(blockId) }
            }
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

    // ----- Document view interactions ----------------------------------------------------

    override fun onContentTouchDown(): Boolean {
        val hadEditor = inlineEditor != null
        if (hadEditor) commitInlineEdit()
        return hadEditor
    }

    override fun onTaskClick(task: Task) {
        if (inlineEditor != null) commitInlineEdit()
        if (contentMode == ContentMode.TODO && selectedTaskIds.isNotEmpty()) {
            toggleSelection(task.id)
            return
        }
        val document = currentDocument ?: return
        updateSectionForBlock(document, task.id)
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

    override fun onTaskCheckboxClick(task: Task) {
        if (inlineEditor != null) commitInlineEdit()
        val document = currentDocument ?: return
        updateSectionForBlock(document, task.id)
        val group = if (contentMode == ContentMode.TODO && selectedTaskIds.isNotEmpty() && task.id in selectedTaskIds) {
            selectedTaskIds.mapNotNull { document.block(it) as? Task }.map { it.id }
        } else {
            null
        }
        showStatePicker(task, document, group)
    }

    override fun onTaskTextLongPress(task: Task) {
        if (inlineEditor != null) commitInlineEdit()
        if (contentMode != ContentMode.TODO) return
        val doc = currentDocument ?: return
        if (doc.block(task.id) !is Task) return
        selectedTaskIds.add(task.id)
        updateSelectionUi()
    }

    override fun onItemTextClick(item: ListItem) {
        if (contentMode != ContentMode.TODO || !editMode) return
        if (item is Task && selectedTaskIds.isNotEmpty()) {
            toggleSelection(item.id)
            return
        }
        val document = currentDocument ?: return
        updateSectionForBlock(document, item.id)
        startInlineEdit(item.id)
    }

    override fun onHeadingTitleClick(heading: Heading) {
        if (contentMode != ContentMode.TODO || !editMode) return
        clearSelection()
        val document = currentDocument ?: return
        updateSectionForBlock(document, heading.id)
        startInlineEdit(heading.id)
    }

    override fun onHeadingClick(heading: Heading) {
        if (inlineEditor != null) commitInlineEdit()
        val document = currentDocument ?: return
        updateSectionForBlock(document, heading.id)
        applyPending(EditEngine.pendingSetCollapsed(document, heading.id, !heading.collapsed))
    }

    override fun onRowLongPress(row: DocumentRow, x: Float, y: Float) {
        if (inlineEditor != null) commitInlineEdit()
        val document = currentDocument ?: return
        updateSectionForRow(document, row)
        when (row) {
            is TaskRow -> showStatePicker(row.task, document)
            is HeadingRow -> showHeadingLevelPicker(row.heading)
            else -> Unit
        }
    }

    override fun onHandleLongPress(row: DocumentRow, x: Float, y: Float) {
        if (inlineEditor != null) commitInlineEdit()
        val document = currentDocument ?: return
        updateSectionForRow(document, row)
        when (row) {
            is TaskRow -> showTaskMenu(row.task)
            is HeadingRow -> showHeadingMenu(row.heading)
            else -> Unit
        }
    }

    override fun onRowSwipeDelete(row: DocumentRow) {
        if (inlineEditor != null) commitInlineEdit()
        val document = currentDocument ?: return
        updateSectionForRow(document, row)
        when (row) {
            is TaskRow -> applyPending(EditEngine.pendingDeleteBlock(document, row.task.id))
            is HeadingRow -> {
                val count = sectionTaskCount(document, row.heading.id)
                if (count > 0) {
                    showConfirmDialog(
                        getString(R.string.delete_title),
                        getString(R.string.delete_section_confirm_message, taskCountText(count)),
                    ) {
                        applyPending(EditEngine.pendingDeleteBlock(document, row.heading.id))
                    }
                } else {
                    applyPending(EditEngine.pendingDeleteBlock(document, row.heading.id))
                }
            }
            else -> Unit
        }
    }

    override fun onReorderDrop(blockId: Int, position: DropPosition) {
        if (inlineEditor != null) commitInlineEdit()
        val document = currentDocument ?: return
        val block = document.block(blockId)
        if (block is Heading) {
            when (position) {
                is DropPosition.ChildOf ->
                    applyPending(EditEngine.pendingMoveSectionUnder(document, blockId, position.targetId))
                is DropPosition.Before ->
                    applyPending(EditEngine.pendingReorderSection(document, blockId, position.targetId, after = false))
                is DropPosition.After ->
                    applyPending(EditEngine.pendingReorderSection(document, blockId, position.targetId, after = true))
            }
        } else {
            applyPending(EditEngine.pendingReorder(document, blockId, position))
        }
    }

    override fun onGroupReorderDrop(blockIds: List<Int>, position: DropPosition) {
        if (inlineEditor != null) commitInlineEdit()
        val doc = currentDocument ?: return
        val targetId = when (position) {
            is DropPosition.Before -> position.targetId
            is DropPosition.After -> position.targetId
            is DropPosition.ChildOf -> return
        }
        val after = position is DropPosition.After
        val pending = EditEngine.pendingMoveTaskGroup(doc, blockIds, targetId, after)
        applyPending(pending) { newDoc ->
            // Keep the moved tasks selected: remap old ids to their post-move block ids before
            // onDocumentUpdate prunes selection against the re-parsed document.
            val remapped = EditEngine.remapMovedTaskGroupSelection(doc, newDoc, blockIds, position)
            if (remapped.isNotEmpty()) {
                selectedTaskIds.clear()
                selectedTaskIds.addAll(remapped)
            }
        }
    }

    override fun onLinkClick(url: String) {
        if (inlineEditor != null) commitInlineEdit()
        val trimmed = url.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("mailto:")) {
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)))
        } catch (_: Exception) {
            Toast.makeText(this, R.string.link_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyPending(pending: PendingEdit, onApplied: ((ParsedDocument) -> Unit)? = null): Boolean {
        val ok = documentStore.applyPending(pending, onApplied)
        if (!ok) Toast.makeText(this, R.string.edit_unavailable, Toast.LENGTH_SHORT).show()
        return ok
    }

    private fun taskCountText(count: Int): String =
        resources.getQuantityString(R.plurals.task_count, count, count)

    private fun updateSectionForRow(document: ParsedDocument, row: DocumentRow) {
        val block = document.block(row.blockId) ?: return
        currentSectionIndex = sectionIndexForLine(document, block.startLine)
    }

    private fun updateSectionForBlock(document: ParsedDocument, blockId: Int) {
        val block = document.block(blockId) ?: return
        currentSectionIndex = sectionIndexForLine(document, block.startLine)
    }

    private fun sectionIndexForLine(document: ParsedDocument, line: Int): Int {
        val sections = document.sections
        for (i in sections.indices) {
            val section = sections[i]
            if (section.endLine >= section.startLine && line >= section.startLine && line <= section.endLine) return i
        }
        return 0
    }

    private fun sectionIndexForBlock(document: ParsedDocument, blockId: Int): Int {
        val block = document.block(blockId) ?: return 0
        return sectionIndexForLine(document, block.startLine)
    }

    private fun currentSectionIndexOrLast(document: ParsedDocument): Int {
        val max = maxOf(0, document.sections.lastIndex)
        return (currentSectionIndex ?: max).coerceIn(0, max)
    }

    private fun sectionTaskCount(document: ParsedDocument, headingId: Int): Int {
        val heading = document.block(headingId) as? Heading ?: return 0
        val next = document.allBlocks().filterIsInstance<Heading>()
            .filter { it.startLine > heading.startLine && it.level <= heading.level }
            .minByOrNull { it.startLine }
        val end = if (next != null) {
            (next.startLine - 1).coerceAtLeast(heading.startLine)
        } else {
            document.source.lines.lastIndex.coerceAtLeast(heading.startLine)
        }
        return document.allBlocks().filterIsInstance<Task>().count { it.startLine in heading.startLine..end }
    }

    private fun countTasksInBlock(block: Block): Int = when (block) {
        is Task -> 1 + block.children.sumOf { countTasksInBlock(it) }
        is Bullet -> block.children.sumOf { countTasksInBlock(it) }
        else -> 0
    }

    // ----- Edit-mode menus / dialogs / FABs ----------------------------------------------

    private fun showTaskMenu(task: Task) {
        val document = currentDocument ?: return
        updateSectionForBlock(document, task.id)
        showMenuItemMenu(
            previewText(task.text),
            listOf(
                ThemedMenuItem(getString(R.string.menu_set_state), R.drawable.ic_state_unchecked) {
                    currentDocument?.let { showStatePicker(task, it) }
                },
                ThemedMenuItem(getString(R.string.menu_edit_text), R.drawable.ic_pencil) {
                    startInlineEdit(task.id)
                },
                ThemedMenuItem(getString(R.string.menu_add_task_below), R.drawable.ic_add) {
                    addEmptyTask(task.id)
                },
                ThemedMenuItem(getString(R.string.menu_add_heading_below), R.drawable.ic_heading_1) {
                    currentDocument?.let { addEmptyHeading(sectionIndexForBlock(it, task.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_move_up), R.drawable.ic_arrow_up) {
                    currentDocument?.let { applyPending(EditEngine.pendingMoveUp(it, task.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_move_down), R.drawable.ic_arrow_down) {
                    currentDocument?.let { applyPending(EditEngine.pendingMoveDown(it, task.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_indent), R.drawable.ic_indent) {
                    currentDocument?.let { applyPending(EditEngine.pendingIndent(it, task.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_outdent), R.drawable.ic_outdent) {
                    currentDocument?.let { applyPending(EditEngine.pendingOutdent(it, task.id)) }
                },
                ThemedMenuItem(
                    getString(R.string.menu_delete),
                    R.drawable.ic_delete,
                    destructive = true,
                ) {
                    currentDocument?.let { confirmDeleteBlock(it, task.id, isHeading = false) }
                },
            ),
        )
    }

    private fun showBulletMenu(bullet: Bullet) {
        val document = currentDocument ?: return
        updateSectionForBlock(document, bullet.id)
        showMenuItemMenu(
            previewText(bullet.text),
            listOf(
                ThemedMenuItem(getString(R.string.menu_edit_text), R.drawable.ic_pencil) {
                    startInlineEdit(bullet.id)
                },
                ThemedMenuItem(getString(R.string.menu_add_task_below), R.drawable.ic_add) {
                    addEmptyTask(bullet.id)
                },
                ThemedMenuItem(getString(R.string.menu_move_up), R.drawable.ic_arrow_up) {
                    currentDocument?.let { applyPending(EditEngine.pendingMoveUp(it, bullet.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_move_down), R.drawable.ic_arrow_down) {
                    currentDocument?.let { applyPending(EditEngine.pendingMoveDown(it, bullet.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_indent), R.drawable.ic_indent) {
                    currentDocument?.let { applyPending(EditEngine.pendingIndent(it, bullet.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_outdent), R.drawable.ic_outdent) {
                    currentDocument?.let { applyPending(EditEngine.pendingOutdent(it, bullet.id)) }
                },
                ThemedMenuItem(
                    getString(R.string.menu_delete),
                    R.drawable.ic_delete,
                    destructive = true,
                ) {
                    currentDocument?.let { confirmDeleteBlock(it, bullet.id, isHeading = false) }
                },
            ),
        )
    }

    private fun showHeadingMenu(heading: Heading) {
        val document = currentDocument ?: return
        updateSectionForBlock(document, heading.id)
        val collapseIcon = if (heading.collapsed) {
            R.drawable.ic_chevron_right
        } else {
            R.drawable.ic_chevron_down
        }
        showMenuItemMenu(
            previewText(heading.title),
            listOf(
                ThemedMenuItem(getString(R.string.menu_rename_heading), R.drawable.ic_pencil) {
                    startInlineEdit(heading.id)
                },
                ThemedMenuItem(getString(R.string.menu_change_level), R.drawable.ic_heading_1) {
                    showHeadingLevelPicker(heading.level) { level ->
                        currentDocument?.let { applyPending(EditEngine.pendingEditHeading(it, heading.id, level = level)) }
                    }
                },
                ThemedMenuItem(getString(R.string.menu_add_task_below_heading), R.drawable.ic_add) {
                    addEmptyTask(heading.id)
                },
                ThemedMenuItem(getString(R.string.menu_add_heading_after), R.drawable.ic_heading_1) {
                    currentDocument?.let { addEmptyHeading(sectionIndexForBlock(it, heading.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_move_section_up), R.drawable.ic_arrow_up) {
                    currentDocument?.let { applyPending(EditEngine.pendingMoveSectionUp(it, heading.id)) }
                },
                ThemedMenuItem(getString(R.string.menu_move_section_down), R.drawable.ic_arrow_down) {
                    currentDocument?.let { applyPending(EditEngine.pendingMoveSectionDown(it, heading.id)) }
                },
                ThemedMenuItem(
                    getString(if (heading.collapsed) R.string.menu_expand else R.string.menu_collapse),
                    collapseIcon,
                ) {
                    currentDocument?.let {
                        applyPending(EditEngine.pendingSetCollapsed(it, heading.id, !heading.collapsed))
                    }
                },
                ThemedMenuItem(
                    getString(R.string.menu_delete_section),
                    R.drawable.ic_delete,
                    destructive = true,
                ) {
                    currentDocument?.let { confirmDeleteBlock(it, heading.id, isHeading = true) }
                },
            ),
        )
    }

    private fun showHeadingLevelPicker(heading: Heading) {
        showHeadingLevelPicker(heading.level) { level ->
            val doc = currentDocument ?: return@showHeadingLevelPicker
            applyPending(EditEngine.pendingEditHeading(doc, heading.id, level = level))
        }
    }

    private fun showHeadingLevelPickerForNewHeading() {
        showHeadingLevelPicker(1) { level -> addEmptyHeadingAtBottom(level) }
    }

    private fun showHeadingLevelPicker(selectedLevel: Int?, onSelected: (Int) -> Unit) {
        val appTheme = themeManager.theme()
        val accent = themeManager.mainAccentArgb()
        val padH = dp(10)
        val padTop = dp(8)
        val padBottomBase = dp(12)
        val handleHeight = dp(4)
        val handleMarginBottom = dp(8)
        val navInsetEstimate = currentNavigationBarInset()
        val preliminaryBottomPad = padBottomBase + navInsetEstimate
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = UiRoundness.radiusPx(this@MainActivity)
                setColor(appTheme.baseArgb(BaseRole.MANTLE))
            }
            setPadding(padH, padTop, padH, preliminaryBottomPad)
        }
        val handle = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = UiRoundness.radiusPx(this@MainActivity)
                setColor(appTheme.baseArgb(BaseRole.SURFACE2))
            }
        }
        sheet.addView(
            handle,
            LinearLayout.LayoutParams(dp(40), handleHeight).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = handleMarginBottom
            },
        )
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var dialogRef: Dialog? = null
        val currentLevel = selectedLevel
        val surface0 = appTheme.baseArgb(BaseRole.SURFACE0)
        val surface1 = appTheme.baseArgb(BaseRole.SURFACE1)
        for (level in 1..6) {
            val selected = level == currentLevel
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                contentDescription = getString(R.string.heading_option_format, level)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = UiRoundness.radiusPx(this@MainActivity)
                    setColor(appTheme.baseArgb(BaseRole.MANTLE))
                    setStroke(dp(if (selected) 2 else 1), if (selected) accent else appTheme.baseArgb(BaseRole.SURFACE0))
                }
                setPadding(dp(12), dp(8), dp(12), dp(8))
            }
            val hash = TextView(this).apply {
                text = "#".repeat(level)
                textSize = 13f
                typeface = Typeface.MONOSPACE
                setTextColor(appTheme.baseArgb(BaseRole.OVERLAY0))
            }
            row.addView(hash, LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.WRAP_CONTENT))
            val preview = TextView(this).apply {
                text = getString(R.string.heading_option_format, level)
                textSize = (HeadingStyles.textSizeSp(level) - 2f).coerceAtLeast(14f)
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(appTheme.accentArgb(HeadingStyles.accentRole(level)))
            }
            row.addView(
                preview,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
            row.setOnClickListener {
                dialogRef?.dismiss()
                stateDialog = null
                onSelected(level)
            }
            rows.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    topMargin = dp(2)
                    bottomMargin = dp(2)
                },
            )
        }
        val metrics = resources.displayMetrics
        val rowsWidth = (metrics.widthPixels - padH * 2).coerceAtLeast(1)
        rows.measure(
            View.MeasureSpec.makeMeasureSpec(rowsWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val desiredHeight = rows.measuredHeight
        val maxSheetHeight = StatePickerStyles.maxSheetHeightPx(metrics.heightPixels)
        val handleBlock = handleHeight + handleMarginBottom
        fun cappedHeight(bottomPad: Int): Int =
            minOf(desiredHeight, (maxSheetHeight - padTop - bottomPad - handleBlock).coerceAtLeast(0))
        val scroll = ScrollView(this).apply {
            isFillViewport = false
            addView(
                rows,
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
                cappedHeight(preliminaryBottomPad),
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
            val scrollHeight = cappedHeight(bottomPad)
            val lp = scroll.layoutParams as LinearLayout.LayoutParams
            if (lp.height != scrollHeight) {
                lp.height = scrollHeight
                scroll.layoutParams = lp
            }
            insets
        }
        sheet.requestApplyInsets()
    }

    private fun confirmDeleteBlock(document: ParsedDocument, blockId: Int, isHeading: Boolean) {
        val block = document.block(blockId) ?: return
        val count = if (isHeading && block is Heading) sectionTaskCount(document, block.id) else countTasksInBlock(block)
        val message = when {
            isHeading && count > 0 -> getString(R.string.delete_section_confirm_message, taskCountText(count))
            isHeading -> getString(R.string.delete_section_block_message)
            count > 0 -> getString(R.string.delete_confirm_message, taskCountText(count))
            else -> getString(R.string.delete_block_message)
        }
        showConfirmDialog(getString(R.string.delete_title), message) {
            val doc = currentDocument ?: return@showConfirmDialog
            applyPending(EditEngine.pendingDeleteBlock(doc, blockId))
        }
    }

    private fun showConfirmDialog(title: String, message: String, onConfirm: () -> Unit) {
        val dialog = AlertDialog.Builder(this, R.style.Theme_TodoMd_Dialog)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(R.string.menu_delete) { _, _ -> onConfirm() }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        styleDialog(dialog)
        dialog.show()
    }

    private fun previewText(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return getString(R.string.menu_item_title_untitled)
        return if (trimmed.length > 80) trimmed.take(79) + "…" else trimmed
    }

    private fun sanitizeSingleLine(text: String): String =
        text.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')

    private fun styleDialog(dialog: AlertDialog) {
        ThemedDialogs.style(
            this,
            dialog,
            themeManager.theme(),
            themeManager.mainAccentArgb(),
            UiRoundness.radiusPx(this),
        )
    }

    private fun showMenuItemMenu(title: String, items: List<ThemedMenuItem>) {
        ThemedDialogs.showMenu(
            this,
            title,
            items,
            themeManager.theme(),
            themeManager.mainAccentArgb(),
            UiRoundness.radiusPx(this),
        )
    }

    private fun addEmptyTask(anchorId: Int?) {
        val doc = currentDocument ?: return
        applyPending(EditEngine.pendingAddTask(doc, anchorId, ""))
    }

    private fun addEmptyTaskAtBottom() {
        if (inlineEditor != null) commitInlineEdit()
        val doc = currentDocument ?: return
        applyPending(EditEngine.pendingAddTask(doc, null, ""))
    }

    private fun addEmptyHeading(afterSectionIndex: Int?, level: Int = 1) {
        val doc = currentDocument ?: return
        applyPending(EditEngine.pendingAddHeading(doc, afterSectionIndex, level, ""))
    }

    private fun addEmptyHeadingAtBottom(level: Int = 1) {
        if (inlineEditor != null) commitInlineEdit()
        val doc = currentDocument ?: return
        applyPending(EditEngine.pendingAddHeading(doc, null, level, ""))
    }

    private fun findInsertedEditableBlock(before: SourceFile, after: SourceFile): Block? {
        val doc = currentDocument ?: return null
        val b = before.lines
        val a = after.lines
        val min = minOf(b.size, a.size)
        var prefix = 0
        while (prefix < min && b[prefix].text == a[prefix].text) prefix++
        var suffix = 0
        while (suffix < min - prefix && b[b.size - 1 - suffix].text == a[a.size - 1 - suffix].text) suffix++
        val insertedStart = prefix
        val insertedEnd = a.size - 1 - suffix
        if (insertedStart > insertedEnd) return null
        return doc.allBlocks().firstOrNull { block ->
            block.startLine in insertedStart..insertedEnd &&
                (block is Heading || block is Task || block is Bullet)
        }
    }

    private fun blockText(block: Block): String = when (block) {
        is Heading -> block.title
        is ListItem -> block.text
        else -> ""
    }

    private fun startInlineEdit(blockId: Int) {
        if (contentMode != ContentMode.TODO || !editMode) return
        val doc = currentDocument ?: return
        val block = doc.block(blockId) ?: return
        if (block !is Heading && block !is Task) return
        if (inlineEditor != null) commitInlineEdit()
        updateSectionForBlock(doc, blockId)
        val geometry = documentView.inlineEditGeometry(blockId)
        if (geometry == null) {
            if (!documentView.isLaidOut) {
                documentView.post { startInlineEdit(blockId) }
            }
            return
        }
        val initial = blockText(block)
        val edit = EditText(this).apply {
            setText(initial)
            setSelection(initial.length)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, geometry.textSizeSp)
            setTextColor(geometry.textColor)
            setTypeface(typeface, if (geometry.bold) Typeface.BOLD else Typeface.NORMAL)
            background = null
            setPadding(0, 0, 0, 0)
            includeFontPadding = false
            setLineSpacing(0f, geometry.lineSpacingMult)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_DONE
            maxLines = 5
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE ||
                    actionId == EditorInfo.IME_ACTION_GO ||
                    actionId == EditorInfo.IME_ACTION_SEND
                ) {
                    commitInlineEdit()
                    true
                } else {
                    false
                }
            }
            setOnFocusChangeListener { _, hasFocus ->
                if (!hasFocus && inlineEditor === this) {
                    post { if (inlineEditor === this) commitInlineEdit() }
                }
            }
        }
        inlineEditor = edit
        inlineEditBlockId = blockId
        inlineImeSeen = false
        documentView.setEditingBlock(blockId)
        val lp = FrameLayout.LayoutParams(
            geometry.width.coerceAtLeast(dp(80)),
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            leftMargin = geometry.left
            topMargin = geometry.top
        }
        documentContainer.addView(edit, lp)
        documentView.scrollBlockIntoView(blockId)
        documentContainer.postDelayed({
            if (inlineEditor === edit) {
                edit.requestFocus()
                val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT)
                edit.setSelection(edit.text.length)
            }
        }, 150L)
    }

    private fun finishInlineEditor(commit: Boolean) {
        val edit = inlineEditor ?: return
        if (finishingInlineEdit) return
        finishingInlineEdit = true
        val blockId = inlineEditBlockId
        val rawText = edit.text.toString()
        edit.setOnFocusChangeListener(null)
        edit.setOnEditorActionListener(null)
        inlineEditor = null
        inlineEditBlockId = null
        inlineImeSeen = false
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(edit.windowToken, 0)
        documentContainer.removeView(edit)
        documentView.setEditingBlock(null)
        finishingInlineEdit = false
        if (!commit || blockId == null) return
        val doc = currentDocument ?: return
        val block = doc.block(blockId) ?: return
        val safe = sanitizeSingleLine(rawText)
        if (safe == blockText(block)) return
        when (block) {
            is Heading -> applyPending(EditEngine.pendingEditHeading(doc, block.id, title = safe))
            is Task -> applyPending(EditEngine.pendingSetItemText(doc, block.id, safe))
            else -> Unit
        }
    }

    private fun commitInlineEdit() {
        finishInlineEditor(commit = true)
    }

    private fun cancelInlineEdit() {
        finishInlineEditor(commit = false)
    }

    /** Returns true when Back was consumed by an in-app transient state. */
    private fun handleBack(): Boolean {
        if (inlineEditor != null) {
            cancelInlineEdit()
            return true
        }
        if (isRawEditActive()) {
            leaveRawEditThen {
                editMode = false
                prefs.editMode = false
                stateDialog?.dismiss()
                stateDialog = null
                updateModeUi()
                applyTheme()
            }
            return true
        }
        if (selectedTaskIds.isNotEmpty()) {
            clearSelection()
            return true
        }
        return false
    }

    // API < 33 fallback; API 33+ routes Back through OnBackInvokedDispatcher above.
    @SuppressLint("GestureBackNavigation")
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (handleBack()) return
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    private fun showUndoPill(before: SourceFile, after: SourceFile, labelRes: Int) {
        undoRecord = UndoRecord(before, after)
        undoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        if (::undoPill.isInitialized) {
            undoPill.text = getString(labelRes)
            undoPill.visibility = View.VISIBLE
        }
        val runnable = Runnable { hideUndoPill() }
        undoHideRunnable = runnable
        mainHandler.postDelayed(runnable, UNDO_PILL_MS)
    }

    private fun hideUndoPill() {
        undoHideRunnable?.let { mainHandler.removeCallbacks(it) }
        undoHideRunnable = null
        undoRecord = null
        if (::undoPill.isInitialized) undoPill.visibility = View.GONE
    }

    private fun onUndoPillClick() {
        val record = undoRecord ?: return
        hideUndoPill()
        clearSelection()
        if (!documentStore.restoreSnapshot(record.before, record.after)) {
            Toast.makeText(this, R.string.undo_failed, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, R.string.restored, Toast.LENGTH_SHORT).show()
    }

    private fun showStatePicker(task: Task, document: ParsedDocument, groupIds: List<Int>? = null) {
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
                val radius = UiRoundness.radiusPx(this@MainActivity)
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
                cornerRadius = UiRoundness.radiusPx(this@MainActivity)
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
        val groupTasks = groupIds?.mapNotNull { document.block(it) as? Task }
        val selectedKind = if (groupTasks != null) {
            groupTasks.map { it.stateKind }.distinct().singleOrNull()
        } else {
            task.stateKind
        }
        for (kind in StatePickerStyles.states) {
            val style = StateStyles.of(kind)
            val selected = selectedKind == kind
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
                    cornerRadius = UiRoundness.radiusPx(this@MainActivity)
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
                if (groupIds != null) {
                    val tasks = groupIds.mapNotNull { document.block(it) as? Task }
                    for (t in tasks) documentView.showOptimisticState(t.id, newState)
                    if (!documentStore.applyPending(EditEngine.pendingSetTasksState(document, groupIds, newState))) {
                        documentView.clearOptimisticStates()
                        Toast.makeText(this, R.string.edit_unavailable, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    documentView.showOptimisticState(task.id, newState)
                    if (!documentStore.applyPending(EditEngine.pendingSetState(document, task.id, newState))) {
                        documentView.clearOptimisticStates()
                        Toast.makeText(this, R.string.edit_unavailable, Toast.LENGTH_SHORT).show()
                    }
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

    private fun prepareForPicker() {
        if (inlineEditor != null) commitInlineEdit()
        if (isRawEditActive()) requestRawSave()
        clearSelection()
    }

    private fun withRootPickerLocation(intent: Intent) {
        try {
            intent.putExtra(
                DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:"),
            )
        } catch (_: Exception) {
            // Initial location is only a hint; ignore providers that reject it.
        }
    }

    private fun openFilePicker() {
        prepareForPicker()
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            // text/* first; */* fallback covers providers that report .md as octet-stream or other.
            setType("*/*")
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("text/*", "text/markdown", "text/x-markdown", "application/octet-stream", "*/*"),
            )
            withRootPickerLocation(this)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_OPEN_DOCUMENT)
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: getString(R.string.action_open_markdown), Toast.LENGTH_SHORT).show()
        }
    }

    private fun createFilePicker() {
        prepareForPicker()
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            setType("text/markdown")
            putExtra(Intent.EXTRA_TITLE, getString(R.string.default_new_file_name))
            withRootPickerLocation(this)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_CREATE_DOCUMENT)
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: getString(R.string.action_create_markdown), Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if ((requestCode != REQUEST_OPEN_DOCUMENT && requestCode != REQUEST_CREATE_DOCUMENT) ||
            resultCode != RESULT_OK
        ) return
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
        if (inlineEditor != null) commitInlineEdit()
        if (isRawEditActive()) requestRawSave()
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
            override fun getCount(): Int = entries.size + 1
            override fun getItem(position: Int): Any =
                if (position < entries.size) entries[position] else getString(R.string.select_file_action)
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                if (position == entries.size) {
                    val footer = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(dp(18), 0, dp(18), 0)
                        layoutParams = AbsListView.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        )
                    }
                    fun footerButton(textRes: Int, action: () -> Unit): TextView =
                        TextView(this@MainActivity).apply {
                            text = getString(textRes)
                            textSize = 16f
                            setTypeface(typeface, Typeface.BOLD)
                            setTextColor(accent)
                            gravity = Gravity.CENTER
                            minHeight = dp(48)
                            background = titleRippleDrawable(accent)
                            isClickable = true
                            isFocusable = true
                            setOnClickListener {
                                fileSwitcherPopup?.dismiss()
                                action()
                            }
                        }
                    footer.addView(
                        footerButton(R.string.select_file_action) { openFilePicker() },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
                    )
                    footer.addView(
                        footerButton(R.string.create_file_action) { createFilePicker() },
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
                    )
                    return footer
                }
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
        val listView = WrapContentListView(this).apply {
            setAdapter(adapter)
            setDivider(null)
            dividerHeight = 0
            setPadding(0, dp(8), 0, dp(8))
            clipToPadding = false
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
        }
        val popupWidth = resources.displayMetrics.widthPixels
        listView.setBackgroundColor(appTheme.baseArgb(BaseRole.MANTLE))
        // The switcher is an extension of the ribbon: no platform elevation shadow around
        // its top/sides; draw a shadow gradient only below its bottom edge.
        val shadowHeight = dp(10)
        val shadowView = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                shadowHeight,
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    android.graphics.Color.argb(26, 0, 0, 0),
                    android.graphics.Color.TRANSPARENT,
                ),
            )
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val popupContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                listView,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
            addView(shadowView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, shadowHeight))
        }
        val popup = PopupWindow(
            popupContent,
            popupWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true,
        ).apply {
            isOutsideTouchable = true
            elevation = 0f
            setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        }
        listView.setOnItemClickListener { _, _, position, _ ->
            if (position == entries.size) return@setOnItemClickListener
            val entry = entries.getOrNull(position) ?: return@setOnItemClickListener
            popup.dismiss()
            selectRecent(entry)
        }
        listView.setOnItemLongClickListener { _, _, position, _ ->
            if (position == entries.size) return@setOnItemLongClickListener true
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
        // Expand as a full-width rectangle directly down from the ribbon, same color.
        popup.showAtLocation(root, Gravity.TOP or Gravity.START, 0, topBar.bottom)
    }

    private fun selectRecent(entry: RecentFile) {
        if (isRawEditActive()) requestRawSave()
        saveCurrentScrollPosition()
        clearSelection()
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
        val dialog = AlertDialog.Builder(this, R.style.Theme_TodoMd_Dialog)
            .setTitle(R.string.forget_file_title)
            .setMessage(getString(R.string.forget_file_message, entry.displayName))
            .setPositiveButton(R.string.forget) { _, _ ->
                if (recentFiles.forget(entry.uri)) {
                    prefs.setFileScrollPosition(entry.uri, null)
                    Toast.makeText(this, getString(R.string.forgotten_format, entry.displayName), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        styleDialog(dialog)
        dialog.show()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    /** ListView that measures its full (popup-bounded) content height inside a vertical wrap. */
    private class WrapContentListView(context: android.content.Context) : ListView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val maxHeight = (resources.displayMetrics.heightPixels * 0.82f).toInt()
                .coerceAtLeast(1)
            super.onMeasure(
                widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST),
            )
        }
    }

    companion object {
        private const val REQUEST_OPEN_DOCUMENT = 1001
        private const val REQUEST_CREATE_DOCUMENT = 1002
        private const val UNDO_PILL_MS = 5_000L
        private const val RAW_IDLE_MS = 1_500L
        private const val RAW_MAX_MS = 5_000L
    }
}
