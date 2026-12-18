package com.renderinguser.todomd

import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.Theme

/** Convert a theme role to an opaque ARGB color for drawing. */
fun Theme.baseArgb(role: BaseRole): Int = parseHex(baseHex(role))

fun Theme.accentArgb(role: AccentRole): Int = parseHex(accentHex(role))

/** Primary chrome color: the user-selected accent role of the active theme. */
fun Theme.mainAccentArgb(accentRole: AccentRole): Int = accentArgb(accentRole)

internal fun parseHex(hex: String): Int {
    require(hex.length == 7 && hex[0] == '#') { "Invalid color '$hex'" }
    return OPAQUE or hex.substring(1).toInt(16)
}

private const val OPAQUE: Int = -0x1000000 // 0xFF000000
