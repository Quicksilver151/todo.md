package com.renderinguser.todomd

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64

/** Content mode chosen by the ribbon content toggle (PLAN.md §4.6/§7.1). */
enum class ContentMode(val prefValue: String) {
    TODO("todo"),
    MARKDOWN("markdown");

    companion object {
        fun fromPref(value: String?): ContentMode =
            entries.firstOrNull { it.prefValue == value } ?: TODO
    }
}

/** SharedPreferences wrapper for app-wide settings and document state. */
class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    var wasReset: Boolean = false
        private set

    init {
        if (needsSchemaReset(prefs.getInt(KEY_PREFS_SCHEMA, -1))) {
            // v0.2.0: no migration from old view_mode/card semantics; reset all app prefs.
            prefs.edit().clear().putInt(KEY_PREFS_SCHEMA, PREFS_SCHEMA).apply()
            wasReset = true
        }
    }

    var themeId: String?
        get() = prefs.getString(KEY_THEME_ID, null)
        set(value) { prefs.edit().putString(KEY_THEME_ID, value).apply() }

    /** Lowercase accent role key (e.g. "lavender"); null means the theme's default accent. */
    var accentRole: String?
        get() = prefs.getString(KEY_ACCENT_ROLE, null)
        set(value) { prefs.edit().putString(KEY_ACCENT_ROLE, value).apply() }

    /** false = View mode (default), true = Edit mode. */
    var editMode: Boolean
        get() = prefs.getBoolean(KEY_EDIT_MODE, false)
        set(value) { prefs.edit().putBoolean(KEY_EDIT_MODE, value).apply() }

    /** Independent content mode toggle: Todo (default) or Full Markdown. */
    var contentMode: ContentMode
        get() = ContentMode.fromPref(prefs.getString(KEY_CONTENT_MODE, null))
        set(value) { prefs.edit().putString(KEY_CONTENT_MODE, value.prefValue).apply() }

    /** Global app UI rectangle corner roundness in dp (default 8, 0 = square, 0..24). */
    var cornerRadiusDp: Int
        get() = prefs.getInt(KEY_CORNER_RADIUS_DP, UiRoundness.DEFAULT_DP).coerceIn(0, 24)
        set(value) { prefs.edit().putInt(KEY_CORNER_RADIUS_DP, value.coerceIn(0, 24)).apply() }

    /** Serialized [RecentFilesState] (encoded by [RecentFilesLogic.encode]). */
    var recentFilesEncoded: String?
        get() = prefs.getString(KEY_RECENT_FILES, null)
        set(value) { prefs.edit().putString(KEY_RECENT_FILES, value).apply() }

    /** Last saved scroll anchor for the file identified by its recent URI key. */
    fun fileScrollPosition(uriKey: String): FileScrollPosition? =
        FileScrollPositionCodec.decode(prefs.getString(scrollPositionKey(uriKey), null))

    fun setFileScrollPosition(uriKey: String, position: FileScrollPosition?) {
        val key = scrollPositionKey(uriKey)
        val editor = prefs.edit()
        if (position == null) editor.remove(key)
        else editor.putString(key, FileScrollPositionCodec.encode(position))
        editor.apply()
    }

    private fun scrollPositionKey(uriKey: String): String {
        val encoded = Base64.encodeToString(
            uriKey.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
        return "scroll_position_$encoded"
    }

    /**
     * Widget background color preference (PLAN.md §8): `theme` (default), legacy
     * `transparent`, or a normalized `#rrggbb` custom solid color.
     */
    var widgetBackground: String?
        get() = prefs.getString(KEY_WIDGET_BACKGROUND, null)
        set(value) { prefs.edit().putString(KEY_WIDGET_BACKGROUND, value).apply() }

    /**
     * Widget background opacity 0..100 (100 opaque, 0 fully transparent); null when unset
     * so legacy `widget_background="transparent"` can resolve to opacity 0.
     */
    var widgetBackgroundOpacity: Int?
        get() = if (prefs.contains(KEY_WIDGET_BACKGROUND_OPACITY)) {
            prefs.getInt(KEY_WIDGET_BACKGROUND_OPACITY, 100).coerceIn(0, 100)
        } else {
            null
        }
        set(value) {
            val editor = prefs.edit()
            if (value == null) {
                editor.remove(KEY_WIDGET_BACKGROUND_OPACITY)
            } else {
                editor.putInt(KEY_WIDGET_BACKGROUND_OPACITY, value.coerceIn(0, 100))
            }
            editor.apply()
        }

    /** Optional per-widget file URI override; null means follow the app's current file. */
    fun widgetFileUri(appWidgetId: Int): String? =
        prefs.getString(widgetFileKey(appWidgetId), null)

    fun setWidgetFileUri(appWidgetId: Int, uri: String?) {
        val editor = prefs.edit()
        if (uri == null) {
            editor.remove(widgetFileKey(appWidgetId))
        } else {
            editor.putString(widgetFileKey(appWidgetId), uri)
        }
        editor.apply()
    }

    /** Optional per-widget theme id override; null means follow the app theme. */
    fun widgetThemeId(appWidgetId: Int): String? =
        prefs.getString(widgetThemeKey(appWidgetId), null)

    fun setWidgetThemeId(appWidgetId: Int, themeId: String?) {
        val editor = prefs.edit()
        if (themeId == null) {
            editor.remove(widgetThemeKey(appWidgetId))
        } else {
            editor.putString(widgetThemeKey(appWidgetId), themeId)
        }
        editor.apply()
    }

    /** Optional per-widget background color override; null falls back to the global pref. */
    fun widgetBackgroundColor(appWidgetId: Int): String? =
        prefs.getString(widgetBackgroundColorKey(appWidgetId), null)

    /** Optional per-widget background opacity override; null falls back to global pref. */
    fun widgetBackgroundOpacity(appWidgetId: Int): Int? =
        if (prefs.contains(widgetBackgroundOpacityKey(appWidgetId))) {
            prefs.getInt(widgetBackgroundOpacityKey(appWidgetId), 100).coerceIn(0, 100)
        } else {
            null
        }

    /** Persist an independent background override for one widget instance. */
    fun setWidgetBackground(appWidgetId: Int, background: WidgetBackground) {
        prefs.edit()
            .putString(widgetBackgroundColorKey(appWidgetId), background.colorPrefValue())
            .putInt(
                widgetBackgroundOpacityKey(appWidgetId),
                background.opacityPercent.coerceIn(0, 100),
            )
            .apply()
    }

    private fun widgetFileKey(appWidgetId: Int): String = "widget_file_$appWidgetId"

    private fun widgetThemeKey(appWidgetId: Int): String = "widget_theme_$appWidgetId"

    private fun widgetBackgroundColorKey(appWidgetId: Int): String =
        "widget_background_$appWidgetId"

    private fun widgetBackgroundOpacityKey(appWidgetId: Int): String =
        "widget_background_opacity_$appWidgetId"

    companion object {
        const val PREFERENCES_NAME = "com.renderinguser.todomd.prefs"
        const val KEY_THEME_ID = "theme_id"
        const val KEY_ACCENT_ROLE = "accent_role"
        const val KEY_PREFS_SCHEMA = "prefs_schema"
        const val PREFS_SCHEMA = 2

        /** True when stored prefs were written by an incompatible schema and must be reset. */
        fun needsSchemaReset(storedSchema: Int): Boolean = storedSchema != PREFS_SCHEMA
        const val KEY_EDIT_MODE = "edit_mode"
        const val KEY_CONTENT_MODE = "content_mode"
        const val KEY_CORNER_RADIUS_DP = "corner_radius_dp"
        const val KEY_RECENT_FILES = "recent_files"
        const val KEY_WIDGET_BACKGROUND = "widget_background"
        const val KEY_WIDGET_BACKGROUND_OPACITY = "widget_background_opacity"
    }
}
