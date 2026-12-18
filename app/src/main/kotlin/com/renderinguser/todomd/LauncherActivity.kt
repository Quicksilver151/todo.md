package com.renderinguser.todomd

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * No-display launcher trampoline targeted by every icon `<activity-alias>` (PLAN.md §7.7).
 * Starts MainActivity in its own default task and finishes immediately, so the app's task
 * is rooted in MainActivity rather than in the launcher alias; enabling/disabling aliases
 * in Settings can then switch the launcher icon without stopping or closing the task.
 */
class LauncherActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        finish()
    }
}
