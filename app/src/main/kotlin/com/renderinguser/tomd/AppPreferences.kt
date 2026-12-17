package com.renderinguser.tomd

import android.content.Context
import android.content.SharedPreferences

/** SharedPreferences wrapper for app-wide settings and document state. */
class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    var themeId: String?
        get() = prefs.getString(KEY_THEME_ID, null)
        set(value) { prefs.edit().putString(KEY_THEME_ID, value).apply() }

    /** Lowercase accent role key (e.g. "lavender"); null means the theme's default accent. */
    var accentRole: String?
        get() = prefs.getString(KEY_ACCENT_ROLE, null)
        set(value) { prefs.edit().putString(KEY_ACCENT_ROLE, value).apply() }

    /** false = view mode (default), true = edit mode. */
    var editMode: Boolean
        get() = prefs.getBoolean(KEY_EDIT_MODE, false)
        set(value) { prefs.edit().putBoolean(KEY_EDIT_MODE, value).apply() }

    /** Serialized [RecentFilesState] (encoded by [RecentFilesLogic.encode]). */
    var recentFilesEncoded: String?
        get() = prefs.getString(KEY_RECENT_FILES, null)
        set(value) { prefs.edit().putString(KEY_RECENT_FILES, value).apply() }

    companion object {
        const val PREFERENCES_NAME = "com.renderinguser.tomd.prefs"
        const val KEY_THEME_ID = "theme_id"
        const val KEY_ACCENT_ROLE = "accent_role"
        const val KEY_EDIT_MODE = "edit_mode"
        const val KEY_RECENT_FILES = "recent_files"
    }
}
