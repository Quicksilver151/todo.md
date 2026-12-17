package dev.todomd.app

import android.app.Activity
import android.view.View
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.Theme
import dev.todomd.core.ThemeCatalog

/**
 * Resolves the active theme and main accent role from preferences (defaults: Catppuccin Mocha
 * with its lavender accent) and applies them to the window/system bars.
 */
class ThemeManager(private val prefs: AppPreferences) {
    fun theme(): Theme = ThemeCatalog.byIdOrDefault(prefs.themeId)

    fun accentRole(): AccentRole {
        val raw = prefs.accentRole ?: return theme().defaultAccent
        return AccentRole.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: theme().defaultAccent
    }

    fun mainAccentArgb(): Int = theme().mainAccentArgb(accentRole())

    fun setTheme(themeId: String): Boolean {
        val theme = ThemeCatalog.byId(themeId) ?: return false
        prefs.themeId = theme.id
        return true
    }

    fun setAccentRole(role: AccentRole?) {
        prefs.accentRole = role?.name?.lowercase()
    }

    fun resetAccentToThemeDefault() {
        prefs.accentRole = null
    }

    /** Color the status/navigation bars and pick light or dark system-bar icons. */
    fun applyToWindow(activity: Activity) {
        val theme = theme()
        val window = activity.window
        window.statusBarColor = theme.baseArgb(BaseRole.MANTLE)
        window.navigationBarColor = theme.baseArgb(BaseRole.BASE)
        val decor = window.decorView
        val lightMask = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val flags = decor.systemUiVisibility
        decor.systemUiVisibility = if (theme.isLight) flags or lightMask else flags and lightMask.inv()
    }
}
