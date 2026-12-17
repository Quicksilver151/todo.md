package com.renderinguser.tomd

import dev.todomd.core.AccentRole
import dev.todomd.core.ListMarker
import dev.todomd.core.ListMarkerKind
import dev.todomd.core.TaskStateKind

/** Heading colors (H1 pink … H6 mauve), type scale and icons from PLAN.md §4.5. */
object HeadingStyles {
    fun accentRole(level: Int): AccentRole = when (level.coerceIn(1, 6)) {
        1 -> AccentRole.RED
        2 -> AccentRole.PEACH
        3 -> AccentRole.YELLOW
        4 -> AccentRole.GREEN
        5 -> AccentRole.SAPPHIRE
        else -> AccentRole.MAUVE
    }

    /** H1 ~24sp down to H6 ~16sp. */
    fun textSizeSp(level: Int): Float = when (level.coerceIn(1, 6)) {
        1 -> 24f
        2 -> 21f
        3 -> 19f
        4 -> 18f
        5 -> 17f
        else -> 16f
    }

    fun iconRes(level: Int): Int = when (level.coerceIn(1, 6)) {
        1 -> R.drawable.ic_heading_1
        2 -> R.drawable.ic_heading_2
        3 -> R.drawable.ic_heading_3
        4 -> R.drawable.ic_heading_4
        5 -> R.drawable.ic_heading_5
        else -> R.drawable.ic_heading_6
    }

    fun chevronRes(collapsed: Boolean): Int =
        if (collapsed) R.drawable.ic_chevron_right else R.drawable.ic_chevron_down
}

/** Bullet marker styles and colors from PLAN.md §4.5. */
object BulletStyles {
    /** Minus bullet peach, plus bullet green, star bullet sky, ordered markers blue. */
    fun accentRole(kind: ListMarkerKind): AccentRole = when (kind) {
        ListMarkerKind.DASH -> AccentRole.PEACH
        ListMarkerKind.PLUS -> AccentRole.GREEN
        ListMarkerKind.STAR -> AccentRole.SKY
        ListMarkerKind.ORDERED_DOT, ListMarkerKind.ORDERED_PAREN -> AccentRole.BLUE
    }

    /** Vector marker for unordered bullets; ordered markers are drawn as their ordinal text. */
    fun markerIconRes(kind: ListMarkerKind): Int? = when (kind) {
        ListMarkerKind.DASH -> R.drawable.ic_bullet_dot
        ListMarkerKind.PLUS -> R.drawable.ic_bullet_plus
        ListMarkerKind.STAR -> R.drawable.ic_bullet_star
        ListMarkerKind.ORDERED_DOT, ListMarkerKind.ORDERED_PAREN -> null
    }

    /** Ordinal text ("1.", "2)") for ordered markers, null for unordered bullets. */
    fun orderedLabel(marker: ListMarker): String? = when (marker.kind) {
        ListMarkerKind.ORDERED_DOT, ListMarkerKind.ORDERED_PAREN -> marker.raw
        else -> null
    }
}

/** Bottom-sheet state picker layout/label rules (5-column grid, symbol-only labels). */
object StatePickerStyles {
    const val COLUMNS = 5

    /** Single representative symbol/letter shown under a state tile; blank for unchecked. */
    fun symbolLabel(kind: TaskStateKind): String =
        if (kind == TaskStateKind.UNCHECKED) "" else kind.canonicalChar.toString()
}
