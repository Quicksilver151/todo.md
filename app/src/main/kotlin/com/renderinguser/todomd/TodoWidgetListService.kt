package com.renderinguser.todomd

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import dev.todomd.core.MarkdownParser
import dev.todomd.core.SourceFile
import dev.todomd.core.Theme
import dev.todomd.core.ThemeCatalog
import java.io.FileNotFoundException

/**
 * On-demand framework collection service backing the scrollable widget list (PLAN.md §8).
 * The adapter intent carries the appWidgetId, so each widget instance resolves its own
 * selected file (or follows the app's current file when no per-widget override is stored).
 * No background work: the host binds it only while drawing and rows refresh in place via
 * `notifyAppWidgetViewDataChanged`.
 */
class TodoWidgetListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widgetId = intent.getIntExtra(
            TodoWidgetRows.EXTRA_WIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ).let { extra ->
            if (extra != AppWidgetManager.INVALID_APPWIDGET_ID) {
                extra
            } else {
                intent.data?.lastPathSegment?.toIntOrNull()
                    ?: AppWidgetManager.INVALID_APPWIDGET_ID
            }
        }
        return TodoWidgetListFactory(applicationContext, widgetId)
    }
}

/**
 * Renders header row + root tasks/category/task/fallback rows for one widget instance in
 * exact document order. Rows respect document `# >` collapse state and include checked tasks.
 */
class TodoWidgetListFactory(
    private val context: Context,
    private val widgetId: Int,
) : RemoteViewsService.RemoteViewsFactory {
    private var rows: List<WidgetRow> = emptyList()
    private var fallbackMessageRes: Int? = null
    private var headerSubtitle: String = ""
    private var fileUri: String? = null
    private var theme: Theme = ThemeCatalog.byIdOrDefault(null)
    private var accent: Int = theme.mainAccentArgb(theme.defaultAccent)

    override fun onCreate() {
        // Work happens in onDataSetChanged when the host asks for fresh rows.
    }

    override fun onDataSetChanged() {
        val prefs = AppPreferences(context)
        val themeManager = ThemeManager(prefs)
        val resolved = TodoWidgetLogic.resolveWidgetTheme(
            if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                prefs.widgetThemeId(widgetId)
            } else {
                null
            },
            themeManager.theme(),
            themeManager.accentRole(),
        )
        theme = resolved.theme
        accent = resolved.theme.mainAccentArgb(resolved.accentRole)
        val storedUri = if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            prefs.widgetFileUri(widgetId)
        } else {
            null
        }
        val target = TodoWidgetLogic.resolveWidgetFile(
            storedUri,
            RecentFilesStore(context).state(),
        )
        fallbackMessageRes = null
        headerSubtitle = ""
        fileUri = target?.uri
        rows = try {
            if (target == null) {
                fallbackMessageRes = R.string.widget_open_file
                emptyList()
            } else {
                val uri = Uri.parse(target.uri)
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw FileNotFoundException()
                val document = MarkdownParser.parse(SourceFile.fromBytes(bytes))
                val snapshot = TodoWidgetLogic.snapshot(document)
                headerSubtitle = listOfNotNull(
                    target.displayName.takeIf { it.isNotBlank() },
                    snapshot.progressText,
                ).joinToString(" · ")
                if (!snapshot.hasTasks) {
                    fallbackMessageRes = R.string.widget_all_clear
                    emptyList()
                } else {
                    snapshot.rows()
                }
            }
        } catch (_: Exception) {
            headerSubtitle = target?.displayName ?: ""
            fallbackMessageRes = R.string.widget_file_unavailable
            emptyList()
        }
    }

    override fun getCount(): Int = 1 + (if (fallbackMessageRes != null) 1 else rows.size)

    override fun getViewAt(position: Int): RemoteViews? {
        if (position == 0) {
            return TodoWidgetRows.headerRow(context, theme, accent, headerSubtitle)
        }
        fallbackMessageRes?.let { messageRes ->
            return if (position == 1) {
                TodoWidgetRows.fallbackRow(context, theme, messageRes)
            } else {
                null
            }
        }
        return when (val row = rows.getOrNull(position - 1)) {
            is WidgetRow.Task -> TodoWidgetRows.taskRow(context, theme, row.item, fileUri)
            is WidgetRow.Category -> TodoWidgetRows.categoryRow(context, theme, row, fileUri)
            null -> null
        }
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 4

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = false

    override fun onDestroy() {
        rows = emptyList()
        fallbackMessageRes = null
    }
}
