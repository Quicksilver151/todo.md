package dev.todomd.core

/**
 * The 22 checkbox states supported by markview.nvim (plus both checked spellings `x`/`X`).
 *
 * The order follows markview's `markdown_inline.checkboxes` config / `extras/checkboxes.lua`
 * state table. [chars] lists every accepted spelling of the state.
 */
enum class TaskStateKind(val displayName: String, val chars: String) {
    UNCHECKED("Unchecked", " "),
    CHECKED("Checked", "xX"),
    IN_PROGRESS("In progress", "/"),
    FORWARDED("Forwarded", ">"),
    SCHEDULED("Scheduled", "<"),
    CANCELLED("Cancelled", "-"),
    QUESTION("Question", "?"),
    IMPORTANT("Important", "!"),
    STAR("Star", "*"),
    QUOTE("Quote", "\""),
    LOCATION("Location", "l"),
    BOOKMARK("Bookmark", "b"),
    INFO("Info", "i"),
    SAVED("Saved", "S"),
    IDEA("Idea", "I"),
    THUMBS_UP("Thumbs up", "p"),
    THUMBS_DOWN("Thumbs down", "c"),
    FLAG("Flag", "f"),
    KEY("Key", "k"),
    WIN("Win", "w"),
    UP("Up", "u"),
    DOWN("Down", "d");

    /** Representative character used when writing this state (checked uses `x`). */
    val canonicalChar: Char get() = if (this == CHECKED) 'x' else chars[0]

    operator fun contains(c: Char): Boolean = chars.indexOf(c) >= 0
}

object TaskStates {
    const val DEFAULT_CHECKED_CHAR = 'x'
    const val UNCHECKED_CHAR = ' '

    /** All 22 states in markview order. */
    val all: List<TaskStateKind> = TaskStateKind.entries

    private val byChar: Map<Char, TaskStateKind> =
        buildMap {
            for (state in TaskStateKind.entries) {
                for (c in state.chars) put(c, state)
            }
        }

    fun isStateChar(c: Char): Boolean = byChar.containsKey(c)

    fun kindOf(c: Char): TaskStateKind =
        byChar[c] ?: throw IllegalArgumentException("Not a task state character: '$c'")

    fun isCheckedChar(c: Char): Boolean = c == 'x' || c == 'X'

    /**
     * Choose the checked spelling for a newly checked task: the document's dominant checked
     * casing, defaulting to `x` on a tie or when the document has no checked tasks.
     */
    fun dominantCheckedChar(lowerCount: Int, upperCount: Int): Char =
        if (upperCount > lowerCount) 'X' else DEFAULT_CHECKED_CHAR
}
