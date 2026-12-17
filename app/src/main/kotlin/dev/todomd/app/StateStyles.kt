package dev.todomd.app

import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.TaskStateKind
import dev.todomd.core.Theme

/**
 * Visual mapping for one markview checkbox state: its vector icon, the theme role that tints
 * it, and whether the task text is struck through (checked and cancelled, per the reference
 * app styling in PLAN.md §4.5).
 */
data class StateStyle(
    val kind: TaskStateKind,
    val iconRes: Int,
    val accentRole: AccentRole? = null,
    val baseRole: BaseRole? = null,
    val strikeText: Boolean = false,
) {
    init {
        require((accentRole == null) != (baseRole == null)) {
            "StateStyle needs exactly one of accentRole/baseRole"
        }
    }

    fun argb(theme: Theme): Int =
        accentRole?.let { theme.accentArgb(it) } ?: theme.baseArgb(baseRole!!)
}

/** The single source of truth for state → icon + color role mapping (PLAN.md §4.4). */
object StateStyles {
    val all: Map<TaskStateKind, StateStyle> = listOf(
        StateStyle(TaskStateKind.UNCHECKED, R.drawable.ic_state_unchecked, baseRole = BaseRole.OVERLAY2),
        StateStyle(TaskStateKind.CHECKED, R.drawable.ic_state_checked, accentRole = AccentRole.GREEN, strikeText = true),
        StateStyle(TaskStateKind.IN_PROGRESS, R.drawable.ic_state_in_progress, accentRole = AccentRole.YELLOW),
        StateStyle(TaskStateKind.FORWARDED, R.drawable.ic_state_forwarded, accentRole = AccentRole.BLUE),
        StateStyle(TaskStateKind.SCHEDULED, R.drawable.ic_state_scheduled, accentRole = AccentRole.SAPPHIRE),
        StateStyle(TaskStateKind.CANCELLED, R.drawable.ic_state_cancelled, accentRole = AccentRole.RED, strikeText = true),
        StateStyle(TaskStateKind.QUESTION, R.drawable.ic_state_question, accentRole = AccentRole.YELLOW),
        StateStyle(TaskStateKind.IMPORTANT, R.drawable.ic_state_important, accentRole = AccentRole.PEACH),
        StateStyle(TaskStateKind.STAR, R.drawable.ic_state_star, accentRole = AccentRole.YELLOW),
        StateStyle(TaskStateKind.QUOTE, R.drawable.ic_state_quote, accentRole = AccentRole.MAUVE),
        StateStyle(TaskStateKind.LOCATION, R.drawable.ic_state_location, accentRole = AccentRole.SAPPHIRE),
        StateStyle(TaskStateKind.BOOKMARK, R.drawable.ic_state_bookmark, accentRole = AccentRole.SAPPHIRE),
        StateStyle(TaskStateKind.INFO, R.drawable.ic_state_info, accentRole = AccentRole.GREEN),
        StateStyle(TaskStateKind.SAVED, R.drawable.ic_state_saved, accentRole = AccentRole.GREEN),
        StateStyle(TaskStateKind.IDEA, R.drawable.ic_state_idea, accentRole = AccentRole.YELLOW),
        StateStyle(TaskStateKind.THUMBS_UP, R.drawable.ic_state_thumbs_up, accentRole = AccentRole.GREEN),
        StateStyle(TaskStateKind.THUMBS_DOWN, R.drawable.ic_state_thumbs_down, baseRole = BaseRole.OVERLAY2),
        StateStyle(TaskStateKind.FLAG, R.drawable.ic_state_flag, baseRole = BaseRole.OVERLAY2),
        StateStyle(TaskStateKind.KEY, R.drawable.ic_state_key, accentRole = AccentRole.YELLOW),
        StateStyle(TaskStateKind.WIN, R.drawable.ic_state_win, accentRole = AccentRole.SAPPHIRE),
        StateStyle(TaskStateKind.UP, R.drawable.ic_state_up, accentRole = AccentRole.GREEN),
        StateStyle(TaskStateKind.DOWN, R.drawable.ic_state_down, baseRole = BaseRole.OVERLAY2),
    ).associateBy { it.kind }

    init {
        require(all.size == TaskStateKind.entries.size) {
            "Every TaskStateKind must have a visual style"
        }
    }

    fun of(kind: TaskStateKind): StateStyle = all.getValue(kind)
}
