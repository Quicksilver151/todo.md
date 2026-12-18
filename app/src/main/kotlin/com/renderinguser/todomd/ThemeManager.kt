package com.renderinguser.todomd

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.View
import android.view.WindowInsetsController
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.Theme
import dev.todomd.core.ThemeCatalog

/**
 * Resolves the active theme and main accent role from preferences (defaults: Catppuccin Mocha
 * with its lavender accent) and applies them to the window/system bars.
 */
class ThemeManager(
    private val prefs: AppPreferences,
    private val appContext: Context? = null,
) {
    fun theme(): Theme = ThemeCatalog.byIdOrDefault(prefs.themeId)

    fun accentRole(): AccentRole {
        val raw = prefs.accentRole ?: return theme().defaultAccent
        return AccentRole.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: theme().defaultAccent
    }

    fun mainAccentArgb(): Int = theme().mainAccentArgb(accentRole())

    fun setTheme(themeId: String): Boolean {
        val theme = ThemeCatalog.byId(themeId) ?: return false
        prefs.themeId = theme.id
        notifyWidgets()
        return true
    }

    fun setAccentRole(role: AccentRole?) {
        prefs.accentRole = role?.name?.lowercase()
        notifyWidgets()
    }

    fun resetAccentToThemeDefault() {
        prefs.accentRole = null
        notifyWidgets()
    }

    private fun notifyWidgets() {
        appContext?.let { WidgetRefresh.requestRefresh(it, fullUpdate = true) }
    }

    /** Color the status/navigation bars and pick light or dark system-bar icons. */
    @Suppress("DEPRECATION")
    fun applyToWindow(activity: Activity) {
        val theme = theme()
        val window = activity.window
        window.statusBarColor = theme.baseArgb(BaseRole.MANTLE)
        window.navigationBarColor = theme.baseArgb(BaseRole.BASE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller = window.insetsController ?: return
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            controller.setSystemBarsAppearance(if (theme.isLight) mask else 0, mask)
        } else {
            val decor = window.decorView
            val lightMask = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            val flags = decor.systemUiVisibility
            decor.systemUiVisibility = if (theme.isLight) flags or lightMask else flags and lightMask.inv()
        }
    }
}
