package com.renderinguser.todomd

import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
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

/** Bottom-sheet state picker layout/color/label rules (compact dark 5-column grid). */
object StatePickerStyles {
    const val COLUMNS = 5

    /** The sheet never takes more than half the screen height. */
    const val MAX_HEIGHT_FRACTION = 0.5f

    const val SHEET_RADIUS_DP = 16
    const val SHEET_PADDING_H_DP = 10
    const val SHEET_PADDING_TOP_DP = 8
    const val SHEET_PADDING_BOTTOM_DP = 12
    const val HANDLE_WIDTH_DP = 40
    const val HANDLE_HEIGHT_DP = 4
    const val HANDLE_RADIUS_DP = 2
    const val HANDLE_MARGIN_BOTTOM_DP = 8
    const val TILE_SIZE_DP = 44
    const val TILE_RADIUS_DP = 12
    const val TILE_PADDING_DP = 9
    const val SELECTED_STROKE_DP = 2
    const val SYMBOL_TEXT_SP = 11f
    const val SYMBOL_MIN_HEIGHT_DP = 14
    const val SYMBOL_TOP_MARGIN_DP = 2
    const val CELL_MARGIN_H_DP = 3
    const val CELL_MARGIN_V_DP = 2

    /**
     * The 20 variant states shown in the picker, row-major in a perfect 5×4 grid.
     * UNCHECKED and CHECKED are omitted because tapping a task row toggles them.
     * Regions: row 1 circular badges; rows 2–3 **right** 2×2 block (cols 4–5)
     * positive/negative pairs (negatives col 4, positives col 5 — positive on the right);
     * remaining 11 cells (rows 2–3 cols 1–3 plus row 4) miscellaneous, with regular
     * bookmark `b` immediately left of check-bookmark `S` at bottom right (row 4 cols 4–5).
     */
    val states: List<TaskStateKind> = listOf(
        // Row 1 — circular badges
        TaskStateKind.IN_PROGRESS,
        TaskStateKind.CANCELLED,
        TaskStateKind.INFO,
        TaskStateKind.QUESTION,
        TaskStateKind.LOCATION,
        // Row 2 — misc cols 1–3, then Con/Pro pair cols 4–5 (positive on the right)
        TaskStateKind.FORWARDED,
        TaskStateKind.SCHEDULED,
        TaskStateKind.FLAG,
        TaskStateKind.THUMBS_DOWN,
        TaskStateKind.THUMBS_UP,
        // Row 3 — misc cols 1–3, then Down/Up pair cols 4–5 (positive on the right)
        TaskStateKind.IDEA,
        TaskStateKind.STAR,
        TaskStateKind.KEY,
        TaskStateKind.DOWN,
        TaskStateKind.UP,
        // Row 4 — misc cols 1–3, then regular bookmark left of check-bookmark at bottom right
        TaskStateKind.WIN,
        TaskStateKind.QUOTE,
        TaskStateKind.IMPORTANT,
        TaskStateKind.BOOKMARK,
        TaskStateKind.SAVED,
    )

    /** Reference status-picker palette: dark mantle sheet, surface0 tiles, surface2 handle. */
    fun sheetBackgroundRole(): BaseRole = BaseRole.MANTLE

    fun tileBackgroundRole(selected: Boolean): BaseRole =
        if (selected) BaseRole.SURFACE1 else BaseRole.SURFACE0

    fun handleRole(): BaseRole = BaseRole.SURFACE2

    /** Hard height cap for the picker sheet: at most half the screen height. */
    fun maxSheetHeightPx(screenHeightPx: Int): Int =
        (screenHeightPx.coerceAtLeast(0) * MAX_HEIGHT_FRACTION).toInt()

    /** Single representative symbol/letter shown under a state tile; blank for unchecked. */
    fun symbolLabel(kind: TaskStateKind): String =
        if (kind == TaskStateKind.UNCHECKED) "" else kind.canonicalChar.toString()
}
