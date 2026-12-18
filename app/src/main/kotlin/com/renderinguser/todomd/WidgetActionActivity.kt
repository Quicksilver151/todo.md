package com.renderinguser.todomd

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * No-display trampoline targeted by the widget collection's pending-intent template
 * (PLAN.md §8). ListView item clicks are delivered here via fill-in intents:
 * - checkbox rows forward an explicit toggle broadcast to [TodoWidgetProvider];
 * - category rows forward a heading-line collapse toggle broadcast to [TodoWidgetProvider];
 * - task text/row or fallback row taps launch [MainActivity].
 * Finishes immediately so no visible UI or task entry is created.
 */
class WidgetActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.getStringExtra(TodoWidgetRows.EXTRA_CLICK_KIND)) {
            TodoWidgetRows.CLICK_TOGGLE_TASK -> {
                val broadcast = Intent(this, TodoWidgetProvider::class.java)
                    .setAction(TodoWidgetProvider.ACTION_TOGGLE)
                    .putExtra(
                        TodoWidgetProvider.EXTRA_LINE_INDEX,
                        intent.getIntExtra(TodoWidgetProvider.EXTRA_LINE_INDEX, -1),
                    )
                    .putExtra(
                        TodoWidgetProvider.EXTRA_OLD_STATE,
                        intent.getCharExtra(TodoWidgetProvider.EXTRA_OLD_STATE, '\u0000'),
                    )
                    .putExtra(
                        TodoWidgetProvider.EXTRA_NEW_STATE,
                        intent.getCharExtra(TodoWidgetProvider.EXTRA_NEW_STATE, '\u0000'),
                    )
                    .putExtra(
                        TodoWidgetProvider.EXTRA_EXPECTED_LINE_HASH,
                        intent.getStringExtra(TodoWidgetProvider.EXTRA_EXPECTED_LINE_HASH) ?: "",
                    )
                    .putExtra(
                        TodoWidgetProvider.EXTRA_FILE_URI,
                        intent.getStringExtra(TodoWidgetProvider.EXTRA_FILE_URI) ?: "",
                    )
                sendBroadcast(broadcast)
            }
            TodoWidgetRows.CLICK_TOGGLE_CATEGORY -> {
                val lineIndex = intent.getIntExtra(TodoWidgetProvider.EXTRA_LINE_INDEX, -1)
                if (lineIndex >= 0) {
                    val broadcast = Intent(this, TodoWidgetProvider::class.java)
                        .setAction(TodoWidgetProvider.ACTION_TOGGLE_CATEGORY)
                        .putExtra(TodoWidgetProvider.EXTRA_LINE_INDEX, lineIndex)
                        .putExtra(
                            TodoWidgetProvider.EXTRA_OLD_COLLAPSED,
                            intent.getBooleanExtra(TodoWidgetProvider.EXTRA_OLD_COLLAPSED, false),
                        )
                        .putExtra(
                            TodoWidgetProvider.EXTRA_EXPECTED_LINE_HASH,
                            intent.getStringExtra(TodoWidgetProvider.EXTRA_EXPECTED_LINE_HASH) ?: "",
                        )
                        .putExtra(
                            TodoWidgetProvider.EXTRA_FILE_URI,
                            intent.getStringExtra(TodoWidgetProvider.EXTRA_FILE_URI) ?: "",
                        )
                    sendBroadcast(broadcast)
                }
            }
            TodoWidgetRows.CLICK_REFRESH -> {
                val broadcast = Intent(this, TodoWidgetProvider::class.java)
                    .setAction(TodoWidgetProvider.ACTION_REFRESH)
                sendBroadcast(broadcast)
            }
            else -> {
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP,
                        )
                    },
                )
            }
        }
        finish()
    }

    companion object {
        const val ACTION_ROW_CLICK = "com.renderinguser.todomd.widget.ACTION_ROW_CLICK"
    }
}
