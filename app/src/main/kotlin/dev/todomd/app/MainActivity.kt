package dev.todomd.app

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView
import dev.todomd.core.Placeholder

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = TextView(this).apply {
            text = "todo.md\n${Placeholder.READY}"
            gravity = Gravity.CENTER
            setTextColor(0xFFCDD6F4.toInt())
            textSize = 18f
        }
        setContentView(label)
    }
}
