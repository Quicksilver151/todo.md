package com.renderinguser.todomd

import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.EditEngine
import dev.todomd.core.EditResult
import dev.todomd.core.Heading
import dev.todomd.core.MarkdownParser
import dev.todomd.core.ParsedDocument
import dev.todomd.core.RawLine
import dev.todomd.core.SourceFile
import dev.todomd.core.Task
import dev.todomd.core.TaskStates
import dev.todomd.core.Theme
import dev.todomd.core.ThemeCatalog

/** One task row rendered in the home-screen widget (all states, including checked). */
data class WidgetTaskItem(
    val lineIndex: Int,
    val text: String,
    val stateChar: Char,
    val rawLine: String,
    val expectedLineHash: String,
    val nextStateChar: Char,
)

/**
 * A heading category with its direct tasks in exact document order. [collapsed] mirrors the
 * document heading's `# >` collapse flag; [lineIndex]/[expectedLineHash] identify the
 * heading line for the stale-safe collapse toggle broadcast.
 */
data class WidgetCategory(
    val key: String,
    val title: String,
    val level: Int,
    val lineIndex: Int,
    val expectedLineHash: String,
    val collapsed: Boolean,
    val tasks: List<WidgetTaskItem>,
)

/** Pure row model produced from a snapshot (document collapse state included). */
sealed interface WidgetRow {
    data class Category(
        val key: String,
        val title: String,
        val level: Int,
        val lineIndex: Int,
        val expectedLineHash: String,
        val collapsed: Boolean,
        val taskCount: Int,
    ) : WidgetRow

    data class Task(val item: WidgetTaskItem) : WidgetRow
}

/** Data snapshot the widget renders from one document read (PLAN.md §8). */
data class WidgetSnapshot(
    val completedTasks: Int,
    val totalTasks: Int,
    val rootTasks: List<WidgetTaskItem>,
    val categories: List<WidgetCategory>,
) {
    val progressText: String get() = "$completedTasks/$totalTasks"

    val hasTasks: Boolean get() = totalTasks > 0

    /** All tasks represented in visible categories/root, in exact document order. */
    fun allTasks(): List<WidgetTaskItem> = rootTasks + categories.flatMap { it.tasks }

    /**
     * Flatten the document into widget rows. Root tasks come first, then each category
     * header followed by its tasks only when the document heading is expanded; collapsed
     * (`# >`) categories show only their header and never reorder tasks.
     */
    fun rows(): List<WidgetRow> {
        val out = ArrayList<WidgetRow>(totalTasks + categories.size)
        for (item in rootTasks) out.add(WidgetRow.Task(item))
        for (category in categories) {
            out.add(
                WidgetRow.Category(
                    key = category.key,
                    title = category.title,
                    level = category.level,
                    lineIndex = category.lineIndex,
                    expectedLineHash = category.expectedLineHash,
                    collapsed = category.collapsed,
                    taskCount = category.tasks.size,
                ),
            )
            if (!category.collapsed) {
                for (item in category.tasks) out.add(WidgetRow.Task(item))
            }
        }
        return out
    }
}

/**
 * Pure widget logic (PLAN.md §8): group all tasks (checked and unchecked, no filtering,
 * reordering, or cap) under visible heading categories in exact document order respecting
 * the document's `# >` collapsed headings, compute completed/total progress, and
 * verify/apply stale-safe checkbox and heading-collapse edits.
 */
object TodoWidgetLogic {
    /** Stable SHA-256 hex hash of a raw line's text (no EOL), used to verify widget edits. */
    fun rawLineHash(rawLine: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(rawLine.toByteArray(Charsets.UTF_8))
        val out = StringBuilder(digest.size * 2)
        for (byte in digest) {
            val value = byte.toInt() and 0xff
            out.append(HEX[value ushr 4]).append(HEX[value and 0x0f])
        }
        return out.toString()
    }

    /** Toggle rule: space ↔ checked; any other custom state → checked. */
    fun nextState(oldState: Char, dominantCheckedChar: Char): Char = when {
        oldState == TaskStates.UNCHECKED_CHAR -> dominantCheckedChar
        TaskStates.isCheckedChar(oldState) -> TaskStates.UNCHECKED_CHAR
        else -> dominantCheckedChar
    }

    /**
     * Build the widget snapshot. All parsed tasks are included in pre-order/document line
     * order regardless of checked state or collapse, while [WidgetCategory.collapsed] and
     * the omission of headings hidden under a collapsed ancestor mirror the document's
     * `# >` collapse semantics (like [ParsedDocument.visibleBlocks]). Heading rows with
     * direct tasks become categories keyed by level + title + duplicate occurrence; tasks
     * before the first heading form [WidgetSnapshot.rootTasks].
     */
    fun snapshot(document: ParsedDocument): WidgetSnapshot {
        val visibleIds = document.visibleBlocks().map { it.id }.toSet()
        var completed = 0
        var total = 0
        val rootTasks = ArrayList<WidgetTaskItem>()
        val categories = ArrayList<WidgetCategory>()
        val occurrences = HashMap<String, Int>()

        var currentKey: String? = null
        var currentTitle: String? = null
        var currentLevel = 1
        var currentLineIndex = -1
        var currentLineHash = ""
        var currentCollapsed = false
        var currentVisible = true
        var currentTasks = ArrayList<WidgetTaskItem>()

        fun flushCategory() {
            val key = currentKey
            val title = currentTitle
            if (key != null && title != null && currentTasks.isNotEmpty() && currentVisible) {
                categories.add(
                    WidgetCategory(
                        key = key,
                        title = title,
                        level = currentLevel,
                        lineIndex = currentLineIndex,
                        expectedLineHash = currentLineHash,
                        collapsed = currentCollapsed,
                        tasks = currentTasks.toList(),
                    ),
                )
            }
            currentTasks = ArrayList()
        }

        for (block in document.allBlocks()) {
            when (block) {
                is Heading -> {
                    flushCategory()
                    val title = block.title.trim().ifEmpty {
                        "#".repeat(block.level.coerceIn(1, 6))
                    }
                    val base = "${block.level}:$title"
                    val occurrence = occurrences.getOrDefault(base, 0)
                    occurrences[base] = occurrence + 1
                    val raw = document.source.lines.getOrNull(block.startLine)?.text ?: ""
                    currentKey = "$base#$occurrence"
                    currentTitle = title
                    currentLevel = block.level.coerceIn(1, 6)
                    currentLineIndex = block.startLine
                    currentLineHash = rawLineHash(raw)
                    currentCollapsed = block.collapsed
                    currentVisible = block.id in visibleIds
                }
                is Task -> {
                    total++
                    if (TaskStates.isCheckedChar(block.state)) completed++
                    val raw = document.source.lines.getOrNull(block.startLine)?.text ?: ""
                    val item = WidgetTaskItem(
                        lineIndex = block.startLine,
                        text = block.text,
                        stateChar = block.state,
                        rawLine = raw,
                        expectedLineHash = rawLineHash(raw),
                        nextStateChar = nextState(block.state, document.dominantCheckedChar),
                    )
                    if (currentTitle == null) {
                        rootTasks.add(item)
                    } else {
                        currentTasks.add(item)
                    }
                }
                else -> Unit
            }
        }
        flushCategory()
        return WidgetSnapshot(
            completedTasks = completed,
            totalTasks = total,
            rootTasks = rootTasks,
            categories = categories,
        )
    }

    /**
     * Verify a widget toggle broadcast against freshly read [source] and return a new source
     * with only the target task's state character replaced, or null when the line index,
     * expected raw-line hash, old state, or toggle transition no longer matches.
     */
    fun applyToggle(
        source: SourceFile,
        lineIndex: Int,
        oldState: Char,
        newState: Char,
        expectedLineHash: String,
    ): SourceFile? {
        val raw = source.lines.getOrNull(lineIndex) ?: return null
        if (rawLineHash(raw.text) != expectedLineHash) return null
        if (oldState == '\u0000' || newState == '\u0000') return null
        if (!TaskStates.isStateChar(oldState) || !TaskStates.isStateChar(newState)) return null
        val document = MarkdownParser.parse(source)
        val task = document.allBlocks().filterIsInstance<Task>()
            .firstOrNull { it.startLine == lineIndex } ?: return null
        if (task.state != oldState) return null
        val validToggle = if (TaskStates.isCheckedChar(oldState)) {
            newState == TaskStates.UNCHECKED_CHAR
        } else {
            TaskStates.isCheckedChar(newState)
        }
        if (!validToggle || task.stateRange.start !in raw.text.indices) return null
        val pos = task.stateRange.start
        val newText = raw.text.substring(0, pos) + newState + raw.text.substring(pos + 1)
        val newLines = source.lines.toMutableList()
        newLines[lineIndex] = RawLine(newText, raw.eol)
        return SourceFile(source.bom, newLines)
    }

    /**
     * Verify a category collapse-toggle broadcast against freshly read [source] and return a
     * new source with only that heading line's `# >` flag toggled, or null when the line
     * index/hash/old collapsed state no longer matches. Uses the core surgical edit engine.
     */
    fun applyCollapseToggle(
        source: SourceFile,
        lineIndex: Int,
        oldCollapsed: Boolean,
        expectedLineHash: String,
    ): SourceFile? {
        val raw = source.lines.getOrNull(lineIndex) ?: return null
        if (rawLineHash(raw.text) != expectedLineHash) return null
        val document = MarkdownParser.parse(source)
        val heading = document.allBlocks().filterIsInstance<Heading>()
            .firstOrNull { it.startLine == lineIndex } ?: return null
        if (heading.collapsed != oldCollapsed) return null
        val result = EditEngine.setCollapsed(document, heading.id, !oldCollapsed)
        return (result as? EditResult.Success)?.takeIf { it.changed }?.after
    }

    /**
     * Resolve which file a widget instance should display: its stored per-widget override
     * when present (matched against recent entries for name/path), otherwise the app's
     * current file. A stale override not in recents still resolves to that URI so the
     * factory can surface "File unavailable" instead of silently switching files.
     */
    fun resolveWidgetFile(storedUri: String?, state: RecentFilesState): RecentFile? {
        if (storedUri.isNullOrBlank()) return state.current()
        return state.entries.firstOrNull { it.uri == storedUri }
            ?: RecentFile(storedUri, displayNameFromUri(storedUri))
    }

    /**
     * Resolve effective theme+accent for a widget instance: a valid per-widget theme id
     * override uses that theme and its default accent; otherwise the app's active theme and
     * accent role are used.
     */
    fun resolveWidgetTheme(
        storedThemeId: String?,
        appTheme: Theme,
        appAccentRole: AccentRole,
    ): ResolvedWidgetTheme {
        val override = storedThemeId?.let { ThemeCatalog.byId(it) }
        return if (override != null) {
            ResolvedWidgetTheme(override, override.defaultAccent)
        } else {
            ResolvedWidgetTheme(appTheme, appAccentRole)
        }
    }

    /**
     * Resolve a widget instance's effective background: its per-widget override keys when
     * present, otherwise the global Settings default. Partial overrides fall back per key
     * (color or opacity) to the corresponding global value.
     */
    fun resolveWidgetBackground(
        widgetColor: String?,
        widgetOpacity: Int?,
        globalColor: String?,
        globalOpacity: Int?,
    ): WidgetBackground {
        if (widgetColor == null && widgetOpacity == null) {
            return WidgetBackground.parse(globalColor, globalOpacity)
        }
        return WidgetBackground.parse(
            widgetColor ?: globalColor,
            widgetOpacity ?: globalOpacity,
        )
    }

    private fun displayNameFromUri(uri: String): String {
        val segment = uri.substringAfterLast('/')
        val decoded = try {
            java.net.URLDecoder.decode(segment, "UTF-8")
        } catch (_: Exception) {
            segment
        }
        return decoded.substringAfterLast('/').ifBlank { "File" }
    }

    private const val HEX = "0123456789abcdef"
}

/** Effective theme + accent role for a widget instance (PLAN.md §8). */
data class ResolvedWidgetTheme(
    val theme: Theme,
    val accentRole: AccentRole,
)

/**
 * Persisted widget background (PLAN.md §8): optional custom RGB color (`#rrggbb`, null means
 * the active theme BASE color) plus continuous opacity 0–100% (100 = opaque, 0 = fully
 * transparent). The rounded card has no outline/border; fill is hidden at 0% opacity.
 * Legacy pref `transparent` maps to theme color with opacity 0; legacy custom color defaults
 * to full opacity.
 */
data class WidgetBackground(
    val customHex: String? = null,
    val opacityPercent: Int = 100,
) {
    init {
        require(opacityPercent in 0..100) { "opacityPercent must be 0..100" }
        require(customHex == null || HEX.matches(customHex)) {
            "customHex must be a normalized #rrggbb color"
        }
    }

    val usesThemeColor: Boolean get() = customHex == null
    val isFullyTransparent: Boolean get() = opacityPercent == 0
    val transparencyPercent: Int get() = 100 - opacityPercent

    /** Persisted color preference value: `theme` or normalized `#rrggbb`. */
    fun colorPrefValue(): String = customHex ?: PREF_THEME

    /** Effective ARGB fill color with continuous alpha; 0 when fully transparent. */
    fun fillArgb(theme: Theme): Int {
        val opacity = opacityPercent.coerceIn(0, 100)
        if (opacity == 0) return 0
        val rgb = customHex?.let { parseHex(it) } ?: theme.baseArgb(BaseRole.BASE)
        val alpha = ((opacity * 255) + 50) / 100
        return (rgb and 0x00FFFFFF) or (alpha shl 24)
    }

    companion object {
        const val PREF_THEME = "theme"
        const val PREF_TRANSPARENT = "transparent"
        private val HEX = Regex("^#[0-9a-f]{6}$")
        private val INPUT_HEX = Regex("^#[0-9a-fA-F]{6}$")

        val DEFAULT = WidgetBackground()

        /** Parse `#RRGGBB` (trimmed, case-insensitive) into normalized lowercase hex. */
        fun normalizeHex(input: String): String? {
            val trimmed = input.trim()
            if (!trimmed.matches(INPUT_HEX)) return null
            return trimmed.lowercase()
        }

        /**
         * Resolve stored color + opacity prefs. Missing/unknown color falls back to theme;
         * legacy `transparent` maps to theme with opacity 0 unless an explicit opacity pref
         * exists; legacy custom color defaults to full opacity.
         */
        fun parse(rawColor: String?, rawOpacity: Int?): WidgetBackground {
            val color = rawColor?.trim()?.lowercase()
            val opacity = rawOpacity?.coerceIn(0, 100)
            if (color.isNullOrEmpty() || color == PREF_THEME) {
                return WidgetBackground(customHex = null, opacityPercent = opacity ?: 100)
            }
            if (color == PREF_TRANSPARENT) {
                return WidgetBackground(customHex = null, opacityPercent = opacity ?: 0)
            }
            val normalized = normalizeHex(color)
            if (normalized != null) {
                return WidgetBackground(customHex = normalized, opacityPercent = opacity ?: 100)
            }
            return WidgetBackground(customHex = null, opacityPercent = opacity ?: 100)
        }
    }
}
