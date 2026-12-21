package com.renderinguser.todomd

/** Persisted per-file scroll anchor (source line + within-row pixel offset). */
data class FileScrollPosition(val line: Int, val offsetPx: Int)

/** Lossless simple text codec for the per-file scroll position SharedPreferences value. */
object FileScrollPositionCodec {
    fun encode(position: FileScrollPosition): String =
        "v1:${position.line.coerceAtLeast(0)}:${position.offsetPx.coerceAtLeast(0)}"

    fun decode(raw: String?): FileScrollPosition? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(':')
        if (parts.size != 3 || parts[0] != "v1") return null
        val line = parts[1].toIntOrNull() ?: return null
        val offset = parts[2].toIntOrNull() ?: return null
        if (line < 0 || offset < 0) return null
        return FileScrollPosition(line, offset)
    }
}
