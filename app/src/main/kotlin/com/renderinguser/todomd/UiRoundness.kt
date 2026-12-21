package com.renderinguser.todomd

import android.content.Context

/** Global app UI rectangle corner roundness setting (default 8dp, 0 = square, 0..24dp). */
object UiRoundness {
    const val MIN_DP = 0
    const val MAX_DP = 24
    const val DEFAULT_DP = 8

    fun radiusDp(context: Context): Int =
        AppPreferences(context).cornerRadiusDp.coerceIn(MIN_DP, MAX_DP)

    fun radiusPx(context: Context): Float =
        radiusDp(context) * context.resources.displayMetrics.density
}
