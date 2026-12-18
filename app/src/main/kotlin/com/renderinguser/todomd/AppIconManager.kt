package com.renderinguser.todomd

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Persists the chosen launcher icon variant (`app_icon_id`, default `default`) and switches
 * launcher `<activity-alias>` entries accordingly. Never touches document data or widgets.
 *
 * Aliases live in the manifest under the names in [IconCatalog]; the default alias is enabled
 * out of the box and the other five are `android:enabled="false"`.
 */
class AppIconManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    /** Stored icon id, falling back to the default variant for missing or unknown values. */
    fun storedId(): String = IconCatalog.resolveId(prefs.getString(KEY_APP_ICON_ID, null))

    fun currentVariant(): AppIconVariant = IconCatalog.variant(storedId())

    /**
     * Persist [id] (unknown ids are ignored and return false) and enable only its launcher
     * alias. The choice is committed synchronously before touching PackageManager so it
     * survives any process restart.
     */
    fun setIcon(id: String): Boolean {
        val variant = IconCatalog.byId(id) ?: return false
        prefs.edit().putString(KEY_APP_ICON_ID, variant.id).commit()
        applyAliases(variant)
        return true
    }

    /**
     * On app start: if PackageManager alias state disagrees with the stored id (for example
     * an interrupted switch or a restored backup), re-apply it. No-op in the normal case.
     */
    fun reconcile() {
        val target = currentVariant()
        val plan = IconCatalog.switchPlan(target.id, enabledAliases())
        if (plan.needsChange) applyAliases(target)
    }

    private fun enabledAliases(): Set<String> {
        val pm = appContext.packageManager
        val enabled = HashSet<String>()
        for (variant in IconCatalog.variants) {
            val component = ComponentName(appContext.packageName, variant.aliasClassName)
            val setting = pm.getComponentEnabledSetting(component)
            val isEnabled = when (setting) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> variant.isDefault
                else -> variant.isDefault
            }
            if (isEnabled) enabled.add(variant.aliasClassName)
        }
        return enabled
    }

    private fun applyAliases(target: AppIconVariant) {
        val pm = appContext.packageManager
        val flags = PackageManager.DONT_KILL_APP
        // Enable the chosen launcher entry first, then disable every other alias, so there is
        // never a moment without a launcher entrypoint. Launchers refresh asynchronously.
        pm.setComponentEnabledSetting(
            ComponentName(appContext.packageName, target.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            flags,
        )
        for (other in IconCatalog.variants) {
            if (other.id == target.id) continue
            pm.setComponentEnabledSetting(
                ComponentName(appContext.packageName, other.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                flags,
            )
        }
    }

    companion object {
        const val PREFERENCES_NAME = "com.renderinguser.todomd.prefs"
        const val KEY_APP_ICON_ID = "app_icon_id"
    }
}
