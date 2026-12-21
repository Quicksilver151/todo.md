package com.renderinguser.todomd

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.Theme

/** One row in a [ThemedDialogs.showMenu] dialog. */
data class ThemedMenuItem(
    val label: String,
    val iconRes: Int? = null,
    val selected: Boolean = false,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/** Shared dynamic theming for runtime AlertDialogs and icon menu dialogs (PLAN.md §7.1/§7.4). */
object ThemedDialogs {
    fun style(
        activity: Activity,
        dialog: AlertDialog,
        theme: Theme,
        accent: Int,
        cornerRadiusPx: Float,
        onShow: (() -> Unit)? = null,
    ) {
        dialog.setOnShowListener {
            applyVisuals(activity, dialog, theme, accent, cornerRadiusPx)
            onShow?.invoke()
        }
    }

    fun showMenu(
        activity: Activity,
        title: String,
        items: List<ThemedMenuItem>,
        theme: Theme,
        accent: Int,
        cornerRadiusPx: Float,
    ) {
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = items.size
            override fun getItem(position: Int): Any = items[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val item = items[position]
                val density = activity.resources.displayMetrics.density
                fun dp(value: Int): Int = (value * density + 0.5f).toInt()
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(18), dp(10), dp(18), dp(10))
                    minimumHeight = dp(48)
                    layoutParams = AbsListView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    background = rippleDrawable(accent, cornerRadiusPx)
                }
                val destructiveColor = theme.accentArgb(AccentRole.RED)
                val contentColor = when {
                    item.destructive -> destructiveColor
                    item.selected -> accent
                    else -> theme.baseArgb(BaseRole.TEXT)
                }
                val iconColor = when {
                    item.destructive -> destructiveColor
                    item.selected -> accent
                    else -> theme.baseArgb(BaseRole.SUBTEXT0)
                }
                if (item.iconRes != null) {
                    val icon = ImageView(activity).apply {
                        setImageResource(item.iconRes)
                        setColorFilter(iconColor)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
                    row.addView(
                        icon,
                        LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                            rightMargin = dp(14)
                        },
                    )
                }
                val label = TextView(activity).apply {
                    text = item.label
                    textSize = 15f
                    setTextColor(contentColor)
                    if (item.selected) setTypeface(typeface, Typeface.BOLD)
                }
                row.addView(
                    label,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
                )
                if (item.selected) {
                    val check = ImageView(activity).apply {
                        setImageResource(R.drawable.ic_check_box)
                        setColorFilter(accent)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }
                    row.addView(
                        check,
                        LinearLayout.LayoutParams(dp(22), dp(22)).apply {
                            leftMargin = dp(12)
                        },
                    )
                }
                return row
            }
        }
        val dialog = AlertDialog.Builder(activity, R.style.Theme_TodoMd_Dialog)
            .setTitle(title)
            .setAdapter(adapter) { d, which ->
                d.dismiss()
                items.getOrNull(which)?.onClick?.invoke()
            }
            .create()
        style(activity, dialog, theme, accent, cornerRadiusPx)
        dialog.show()
    }

    private fun applyVisuals(
        activity: Activity,
        dialog: AlertDialog,
        theme: Theme,
        accent: Int,
        cornerRadiusPx: Float,
    ) {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density + 0.5f).toInt()
        val background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(theme.baseArgb(BaseRole.MANTLE))
            setStroke(dp(1), theme.baseArgb(BaseRole.SURFACE0))
        }
        dialog.window?.setBackgroundDrawable(background)
        val title = theme.baseArgb(BaseRole.TEXT)
        val alertTitleId = activity.resources.getIdentifier("alertTitle", "id", "android")
        if (alertTitleId != 0) {
            dialog.findViewById<TextView>(alertTitleId)?.setTextColor(title)
        }
        dialog.findViewById<TextView>(android.R.id.message)?.setTextColor(title)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(accent)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(accent)
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(accent)
        dialog.listView?.let { list ->
            list.setBackgroundColor(Color.TRANSPARENT)
            list.divider = null
            list.dividerHeight = 0
            list.setPadding(0, dp(4), 0, dp(4))
            list.clipToPadding = false
            list.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
    }

    private fun rippleDrawable(accent: Int, cornerRadiusPx: Float): RippleDrawable {
        val rippleColor = ColorStateList.valueOf(
            Color.argb(
                0x33,
                Color.red(accent),
                Color.green(accent),
                Color.blue(accent),
            ),
        )
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(Color.WHITE)
        }
        return RippleDrawable(rippleColor, ColorDrawable(Color.TRANSPARENT), mask)
    }
}
