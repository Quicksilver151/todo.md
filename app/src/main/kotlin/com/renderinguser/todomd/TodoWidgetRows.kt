package com.renderinguser.todomd

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import dev.todomd.core.BaseRole
import dev.todomd.core.TaskStates
import dev.todomd.core.Theme

/**
 * Shared RemoteViews construction for the widget shell and collection rows (PLAN.md §8).
 * Every row (including the header row) lives inside the ListView collection and therefore
 * uses `setPendingIntentTemplate` + per-view `setOnClickFillInIntent` so taps reach
 * [WidgetActionActivity]; direct `setOnClickPendingIntent` on collection item views is
 * ignored by launchers.
 */
internal object TodoWidgetRows {
    const val EXTRA_CLICK_KIND = "click_kind"
    const val CLICK_OPEN_APP = "open_app"
    const val CLICK_TOGGLE_TASK = "toggle_task"
    const val CLICK_TOGGLE_CATEGORY = "toggle_category"
    const val CLICK_REFRESH = "refresh"

    const val EXTRA_WIDGET_ID = "widget_id"

    fun listIntent(context: Context, appWidgetId: Int): Intent =
        Intent(context, TodoWidgetListService::class.java).apply {
            data = Uri.parse("todomd://widget/list/$appWidgetId")
            putExtra(EXTRA_WIDGET_ID, appWidgetId)
        }

    @Suppress("DEPRECATION")
    fun tint(views: RemoteViews, viewId: Int, color: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setColorStateList(viewId, "setImageTintList", ColorStateList.valueOf(color))
        } else {
            // RemoteViews.setColorStateList is API 31+; ImageView.setColorFilter(int) is
            // remotable on older hosts (minSdk 26) and tints the same icon/shape drawables.
            views.setInt(viewId, "setColorFilter", color)
        }
    }

    fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        return PendingIntent.getActivity(
            context,
            1000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Template PendingIntent for the ListView collection. Fill-in intents on row views are
     * merged into this activity intent; Android 12+ requires FLAG_MUTABLE for fill-in intents.
     */
    fun rowTemplatePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, WidgetActionActivity::class.java)
            .setAction(WidgetActionActivity.ACTION_ROW_CLICK)
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        return PendingIntent.getActivity(
            context,
            1002,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutable,
        )
    }

    private fun openAppFillInIntent(): Intent =
        Intent().putExtra(EXTRA_CLICK_KIND, CLICK_OPEN_APP)

    private fun refreshFillInIntent(): Intent =
        Intent().putExtra(EXTRA_CLICK_KIND, CLICK_REFRESH)

    private fun taskToggleFillInIntent(item: WidgetTaskItem, fileUri: String?): Intent =
        Intent().apply {
            putExtra(EXTRA_CLICK_KIND, CLICK_TOGGLE_TASK)
            putExtra(TodoWidgetProvider.EXTRA_LINE_INDEX, item.lineIndex)
            putExtra(TodoWidgetProvider.EXTRA_OLD_STATE, item.stateChar)
            putExtra(TodoWidgetProvider.EXTRA_NEW_STATE, item.nextStateChar)
            putExtra(TodoWidgetProvider.EXTRA_EXPECTED_LINE_HASH, item.expectedLineHash)
            if (fileUri != null) putExtra(TodoWidgetProvider.EXTRA_FILE_URI, fileUri)
        }

    private fun categoryToggleFillInIntent(
        category: WidgetRow.Category,
        fileUri: String?,
    ): Intent = Intent().apply {
        putExtra(EXTRA_CLICK_KIND, CLICK_TOGGLE_CATEGORY)
        putExtra(TodoWidgetProvider.EXTRA_LINE_INDEX, category.lineIndex)
        putExtra(TodoWidgetProvider.EXTRA_OLD_COLLAPSED, category.collapsed)
        putExtra(TodoWidgetProvider.EXTRA_EXPECTED_LINE_HASH, category.expectedLineHash)
        if (fileUri != null) putExtra(TodoWidgetProvider.EXTRA_FILE_URI, fileUri)
    }

    /** Apply background fill visibility/tint (rounded fill only, no outline/border). */
    fun applyBackground(
        views: RemoteViews,
        theme: Theme,
        background: WidgetBackground,
    ) {
        views.setViewVisibility(
            R.id.widget_card_fill,
            if (background.isFullyTransparent) View.GONE else View.VISIBLE,
        )
        tint(views, R.id.widget_card_fill, background.fillArgb(theme))
    }

    /**
     * Header row inside the ListView collection: title/progress/text open the app, refresh
     * sends the refresh click-kind through the collection template (no direct intents).
     */
    fun headerRow(
        context: Context,
        theme: Theme,
        accent: Int,
        subtitle: String,
    ): RemoteViews {
        val header = RemoteViews(context.packageName, R.layout.widget_header)
        header.setTextViewText(R.id.widget_title, context.getString(R.string.app_name))
        header.setTextColor(R.id.widget_title, accent)
        header.setTextViewText(R.id.widget_progress, subtitle)
        header.setTextColor(R.id.widget_progress, theme.baseArgb(BaseRole.SUBTEXT0))
        header.setImageViewResource(R.id.widget_refresh, R.drawable.ic_refresh)
        tint(header, R.id.widget_refresh, accent)
        header.setContentDescription(
            R.id.widget_refresh,
            context.getString(R.string.widget_refresh),
        )
        header.setOnClickFillInIntent(R.id.widget_header_row, openAppFillInIntent())
        header.setOnClickFillInIntent(R.id.widget_title, openAppFillInIntent())
        header.setOnClickFillInIntent(R.id.widget_progress, openAppFillInIntent())
        header.setOnClickFillInIntent(R.id.widget_refresh, refreshFillInIntent())
        return header
    }

    /** One task row: checkbox toggles check/uncheck; text/row press launches the app. */
    fun taskRow(
        context: Context,
        theme: Theme,
        item: WidgetTaskItem,
        fileUri: String?,
    ): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.widget_task_row)
        val style = StateStyles.of(TaskStates.kindOf(item.stateChar))
        row.setImageViewResource(R.id.widget_task_check, style.iconRes)
        tint(row, R.id.widget_task_check, style.argb(theme))
        val checked = TaskStates.isCheckedChar(item.stateChar)
        row.setContentDescription(
            R.id.widget_task_check,
            context.getString(
                if (checked) R.string.widget_untoggle_task else R.string.widget_toggle_task,
                item.text,
            ),
        )
        row.setOnClickFillInIntent(
            R.id.widget_task_check,
            taskToggleFillInIntent(item, fileUri),
        )
        row.setOnClickFillInIntent(R.id.widget_task_row, openAppFillInIntent())
        row.setOnClickFillInIntent(R.id.widget_task_text, openAppFillInIntent())
        val textColor = if (style.strikeText) {
            theme.baseArgb(BaseRole.OVERLAY2)
        } else {
            theme.baseArgb(BaseRole.TEXT)
        }
        row.setTextViewText(
            R.id.widget_task_text,
            item.text.ifBlank { context.getString(R.string.widget_empty_task) },
        )
        row.setTextColor(R.id.widget_task_text, textColor)
        return row
    }

    /** Heading category row with chevron; colored by heading level like the document. */
    fun categoryRow(
        context: Context,
        theme: Theme,
        rowModel: WidgetRow.Category,
        fileUri: String?,
    ): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.widget_heading_row)
        val headingAccent = theme.accentArgb(HeadingStyles.accentRole(rowModel.level))
        row.setImageViewResource(
            R.id.widget_category_chevron,
            if (rowModel.collapsed) R.drawable.ic_chevron_right else R.drawable.ic_chevron_down,
        )
        tint(row, R.id.widget_category_chevron, headingAccent)
        row.setTextViewText(R.id.widget_category_text, rowModel.title)
        row.setTextColor(R.id.widget_category_text, headingAccent)
        row.setContentDescription(
            R.id.widget_category_row,
            context.getString(
                if (rowModel.collapsed) {
                    R.string.widget_category_collapsed
                } else {
                    R.string.widget_category_expanded
                },
                rowModel.title,
            ),
        )
        // Only the heading text toggles collapse; chevron/empty row space opens the app.
        row.setOnClickFillInIntent(R.id.widget_category_row, openAppFillInIntent())
        row.setOnClickFillInIntent(
            R.id.widget_category_text,
            categoryToggleFillInIntent(rowModel, fileUri),
        )
        return row
    }

    /** Fallback message row (no file / unavailable / no tasks); tap opens the app. */
    fun fallbackRow(context: Context, theme: Theme, messageRes: Int): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.widget_fallback_row)
        row.setTextViewText(R.id.widget_fallback_text, context.getString(messageRes))
        row.setTextColor(R.id.widget_fallback_text, theme.baseArgb(BaseRole.SUBTEXT0))
        row.setOnClickFillInIntent(R.id.widget_fallback_text, openAppFillInIntent())
        return row
    }
}
