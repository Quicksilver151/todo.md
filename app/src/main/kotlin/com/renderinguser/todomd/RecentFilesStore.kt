package com.renderinguser.todomd

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * SharedPreferences-backed recent-files history. Persisting/forgetting entries also releases
 * persisted URI permissions for entries that leave the list (never the current file).
 */
class RecentFilesStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = AppPreferences(appContext)

    fun state(): RecentFilesState = RecentFilesLogic.decode(prefs.recentFilesEncoded)

    fun open(uri: String, displayName: String, path: String = ""): RecentFilesState {
        val update = RecentFilesLogic.open(state(), uri, displayName, path)
        prefs.recentFilesEncoded = RecentFilesLogic.encode(update.state)
        release(update.releasedPermissionsFor)
        return update.state
    }

    fun select(uri: String): RecentFilesState? {
        val selected = RecentFilesLogic.select(state(), uri) ?: return null
        prefs.recentFilesEncoded = RecentFilesLogic.encode(selected)
        return selected
    }

    fun forget(uri: String): Boolean {
        val update = RecentFilesLogic.forget(state(), uri) ?: return false
        prefs.recentFilesEncoded = RecentFilesLogic.encode(update.state)
        release(update.releasedPermissionsFor)
        return true
    }

    private fun release(uris: List<String>) {
        for (raw in uris) {
            try {
                appContext.contentResolver.releasePersistableUriPermission(
                    Uri.parse(raw),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
            } catch (_: IllegalArgumentException) {
            }
        }
    }
}
