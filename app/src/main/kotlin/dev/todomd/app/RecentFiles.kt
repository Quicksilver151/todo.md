package dev.todomd.app

import java.util.Base64

/** One entry in the recent-files history: persisted URI string plus display name. */
data class RecentFile(val uri: String, val displayName: String)

/** Recent files, most-recent-first, with the currently open file marked by [currentUri]. */
data class RecentFilesState(
    val entries: List<RecentFile> = emptyList(),
    val currentUri: String? = null,
) {
    init {
        require(entries.size <= RecentFilesLogic.MAX_ENTRIES) { "Too many recent files" }
    }

    fun current(): RecentFile? = entries.firstOrNull { it.uri == currentUri }
}

/** Result of a history mutation plus any entries whose persisted URI permission can be released. */
data class RecentFilesUpdate(
    val state: RecentFilesState,
    val releasedPermissionsFor: List<String>,
)

/**
 * Pure recent-files history rules (PLAN.md §6.1):
 * - most-recent-first, max 10 entries, duplicates moved to the top instead of repeated;
 * - opening/selecting makes the file current;
 * - forgetting a non-current entry removes it and releases its permission; the current entry
 *   cannot be forgotten;
 * - evicting the oldest entry when the list exceeds 10 releases its permission too.
 */
object RecentFilesLogic {
    const val MAX_ENTRIES = 10
    private const val VERSION = "v1"

    fun open(state: RecentFilesState, uri: String, displayName: String): RecentFilesUpdate {
        val existing = state.entries.firstOrNull { it.uri == uri }
        val resolvedName = displayName.ifBlank { existing?.displayName ?: uri }
        val entry = RecentFile(uri, resolvedName)
        val combined = listOf(entry) + state.entries.filter { it.uri != uri }
        val kept = combined.take(MAX_ENTRIES)
        val evicted = combined.drop(MAX_ENTRIES)
        return RecentFilesUpdate(
            state = RecentFilesState(entries = kept, currentUri = uri),
            releasedPermissionsFor = evicted.map { it.uri }.filter { it != uri },
        )
    }

    /** Make an existing entry current and move it to the top; returns null for unknown URIs. */
    fun select(state: RecentFilesState, uri: String): RecentFilesState? {
        val entry = state.entries.firstOrNull { it.uri == uri } ?: return null
        val rest = state.entries.filter { it.uri != uri }
        return RecentFilesState(entries = listOf(entry) + rest, currentUri = uri)
    }

    /**
     * Forget a non-current entry. Returns null when the URI is current or not present (the
     * current file must stay accessible, so its permission is never released here).
     */
    fun forget(state: RecentFilesState, uri: String): RecentFilesUpdate? {
        if (uri == state.currentUri) return null
        if (state.entries.none { it.uri == uri }) return null
        val remaining = state.entries.filter { it.uri != uri }
        return RecentFilesUpdate(
            state = state.copy(entries = remaining),
            releasedPermissionsFor = listOf(uri),
        )
    }

    // ----- serialization (simple versioned text + URL-safe Base64 fields) ---------------

    fun encode(state: RecentFilesState): String = buildString {
        append(VERSION).append('\n')
        append(encodeField(state.currentUri ?: "")).append('\n')
        for (entry in state.entries) {
            append(encodeField(entry.uri)).append('\t').append(encodeField(entry.displayName)).append('\n')
        }
    }

    /** Decode a stored state; malformed/unknown input yields a clean empty state. */
    fun decode(raw: String?): RecentFilesState {
        if (raw.isNullOrEmpty()) return RecentFilesState()
        val lines = raw.split('\n')
        if (lines.size < 2 || lines[0] != VERSION) return RecentFilesState()
        val current: String? = if (lines[1].isEmpty()) null else decodeField(lines[1]) ?: return RecentFilesState()
        val entries = ArrayList<RecentFile>()
        val seen = HashSet<String>()
        for (line in lines.drop(2)) {
            if (line.isEmpty()) continue
            val parts = line.split('\t')
            if (parts.size != 2) continue
            val uri = decodeField(parts[0]) ?: continue
            val name = decodeField(parts[1]) ?: continue
            if (!seen.add(uri)) continue
            entries.add(RecentFile(uri, name))
            if (entries.size == MAX_ENTRIES) break
        }
        val validCurrent = current?.takeIf { c -> entries.any { it.uri == c } }
        return RecentFilesState(entries, validCurrent)
    }

    private fun encodeField(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decodeField(value: String): String? = try {
        String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        null
    }
}
