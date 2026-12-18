package com.renderinguser.todomd

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import dev.todomd.core.SourceFile
import dev.todomd.core.Theme
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Home-screen todo.md widget provider (PLAN.md §8): themed rounded card shell plus a
 * scrollable collection list whose first row is the header and whose remaining rows are
 * visible tasks grouped under headings mirroring the document's `# >` collapse state.
 *
 * Interaction/write updates (checkbox, heading collapse, refresh button, app writes/file
 * switches) only call `notifyAppWidgetViewDataChanged` so the existing ListView/scroll
 * state is preserved; full `updateAppWidget` runs only for initial/system updates and
 * theme/accent/background shell changes. Each widget gets its own adapter intent carrying
 * its appWidgetId so it independently resolves its selected file (or follows the app's
 * current file when no override is stored).
 */
class TodoWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            ACTION_TOGGLE -> enqueueAsync { handleToggle(appContext, intent) }
            ACTION_TOGGLE_CATEGORY -> enqueueAsync { handleCollapseToggle(appContext, intent) }
            ACTION_REFRESH -> enqueueAsync { refreshAllWidgetsNow(appContext, fullUpdate = false) }
            ACTION_APPWIDGET_UPDATE,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> enqueueAsync { refreshAllWidgetsNow(appContext, fullUpdate = true) }
            else -> super.onReceive(context, intent)
        }
    }

    /** Run [block] on the widget worker with a BroadcastReceiver `goAsync()` finish guard. */
    private fun enqueueAsync(block: () -> Unit) {
        val pending = goAsync()
        enqueue {
            try {
                block()
            } finally {
                pending.finish()
            }
        }
    }

    private fun handleToggle(context: Context, intent: Intent) {
        val lineIndex = intent.getIntExtra(EXTRA_LINE_INDEX, -1)
        val oldState = intent.getCharExtra(EXTRA_OLD_STATE, '\u0000')
        val newState = intent.getCharExtra(EXTRA_NEW_STATE, '\u0000')
        val expectedHash = intent.getStringExtra(EXTRA_EXPECTED_LINE_HASH) ?: ""
        val uriString = intent.getStringExtra(EXTRA_FILE_URI)
            ?: RecentFilesStore(context).state().current()?.uri
        if (uriString != null && lineIndex >= 0) {
            try {
                val uri = Uri.parse(uriString)
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw FileNotFoundException()
                val source = SourceFile.fromBytes(bytes)
                val updated = TodoWidgetLogic.applyToggle(
                    source = source,
                    lineIndex = lineIndex,
                    oldState = oldState,
                    newState = newState,
                    expectedLineHash = expectedHash,
                )
                if (updated != null) {
                    val out = context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Could not open document for writing")
                    out.use { it.write(updated.toBytes()) }
                }
            } catch (_: Exception) {
                // Conflict/permission failures leave the file untouched; refresh renders fresh state.
            }
        }
        refreshAllWidgetsNow(context, fullUpdate = false)
    }

    /** Toggle the heading line's collapse flag in that widget's file; never reorders tasks. */
    private fun handleCollapseToggle(context: Context, intent: Intent) {
        val lineIndex = intent.getIntExtra(EXTRA_LINE_INDEX, -1)
        val oldCollapsed = intent.getBooleanExtra(EXTRA_OLD_COLLAPSED, false)
        val expectedHash = intent.getStringExtra(EXTRA_EXPECTED_LINE_HASH) ?: ""
        val uriString = intent.getStringExtra(EXTRA_FILE_URI)
            ?: RecentFilesStore(context).state().current()?.uri
        if (uriString != null && lineIndex >= 0) {
            try {
                val uri = Uri.parse(uriString)
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw FileNotFoundException()
                val source = SourceFile.fromBytes(bytes)
                val updated = TodoWidgetLogic.applyCollapseToggle(
                    source = source,
                    lineIndex = lineIndex,
                    oldCollapsed = oldCollapsed,
                    expectedLineHash = expectedHash,
                )
                if (updated != null) {
                    val out = context.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Could not open document for writing")
                    out.use { it.write(updated.toBytes()) }
                }
            } catch (_: Exception) {
                // Conflict/permission failures leave the file untouched; refresh renders fresh state.
            }
        }
        refreshAllWidgetsNow(context, fullUpdate = false)
    }

    private fun refreshAllWidgetsNow(context: Context, fullUpdate: Boolean) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, TodoWidgetProvider::class.java))
        if (ids.isEmpty()) return
        if (fullUpdate) {
            val prefs = AppPreferences(context)
            val themeManager = ThemeManager(prefs)
            val appTheme = themeManager.theme()
            val appAccentRole = themeManager.accentRole()
            val globalColor = prefs.widgetBackground
            val globalOpacity = prefs.widgetBackgroundOpacity
            for (id in ids) {
                val resolved = TodoWidgetLogic.resolveWidgetTheme(
                    prefs.widgetThemeId(id),
                    appTheme,
                    appAccentRole,
                )
                val background = TodoWidgetLogic.resolveWidgetBackground(
                    prefs.widgetBackgroundColor(id),
                    prefs.widgetBackgroundOpacity(id),
                    globalColor,
                    globalOpacity,
                )
                manager.updateAppWidget(
                    id,
                    buildFullWidgetViews(context, id, resolved.theme, background),
                )
            }
        }
        // Interaction/row updates never call updateAppWidget/partiallyUpdateAppWidget: on
        // One UI any RemoteViews update re-inflates the collection and resets scroll; notifying
        // the adapter updates rows (and the header row/progress) in place.
        manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
    }

    private fun buildFullWidgetViews(
        context: Context,
        appWidgetId: Int,
        theme: Theme,
        background: WidgetBackground,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_todo)
        TodoWidgetRows.applyBackground(views, theme, background)
        val openApp = TodoWidgetRows.openAppPendingIntent(context)
        views.setOnClickPendingIntent(R.id.widget_root, openApp)
        views.setRemoteAdapter(
            R.id.widget_list,
            TodoWidgetRows.listIntent(context, appWidgetId),
        )
        views.setPendingIntentTemplate(
            R.id.widget_list,
            TodoWidgetRows.rowTemplatePendingIntent(context),
        )
        return views
    }

    companion object {
        const val ACTION_TOGGLE = "com.renderinguser.todomd.widget.ACTION_TOGGLE"
        const val ACTION_TOGGLE_CATEGORY =
            "com.renderinguser.todomd.widget.ACTION_TOGGLE_CATEGORY"
        const val ACTION_REFRESH = "com.renderinguser.todomd.widget.ACTION_REFRESH"
        const val EXTRA_LINE_INDEX = "line_index"
        const val EXTRA_OLD_STATE = "old_state"
        const val EXTRA_NEW_STATE = "new_state"
        const val EXTRA_OLD_COLLAPSED = "old_collapsed"
        const val EXTRA_EXPECTED_LINE_HASH = "expected_line_hash"
        const val EXTRA_FILE_URI = "file_uri"
        private const val ACTION_APPWIDGET_UPDATE = "android.appwidget.action.APPWIDGET_UPDATE"

        private val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "todo-md-widget").apply { isDaemon = true }
        }

        private fun enqueue(task: () -> Unit) {
            executor.execute(task)
        }

        /**
         * Refresh every widget. Interaction/file-write refreshes only notify the collection
         * adapter (in-place); set [fullUpdate] only when the card shell/theme/background
         * changed and a RemoteViews update is required.
         */
        fun requestRefresh(context: Context, fullUpdate: Boolean = false) {
            val appContext = context.applicationContext
            enqueue { TodoWidgetProvider().refreshAllWidgetsNow(appContext, fullUpdate) }
        }
    }
}
