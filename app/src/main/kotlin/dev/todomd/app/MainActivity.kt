package dev.todomd.app

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView
import dev.todomd.core.BaseRole
import dev.todomd.core.Placeholder
import dev.todomd.core.ThemeCatalog

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Self-heal launcher alias state against the stored app_icon_id preference.
        AppIconManager(this).reconcile()
        val theme = ThemeCatalog.default
        val label = TextView(this).apply {
            text = "todo.md\n${Placeholder.READY}"
            gravity = Gravity.CENTER
            setTextColor(theme.baseArgb(BaseRole.TEXT))
            setBackgroundColor(theme.baseArgb(BaseRole.BASE))
            textSize = 18f
        }
        setContentView(label)
    }
}
