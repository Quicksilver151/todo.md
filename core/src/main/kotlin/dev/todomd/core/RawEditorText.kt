package dev.todomd.core

/**
 * Lossless conversion between a [SourceFile] and the plain multi-line text shown in the raw
 * Markdown editor (PLAN.md §4.6/§6.3/§7.2). The editor displays LF-separated line texts; on
 * write, BOM and untouched prefix/suffix line endings are preserved, inserted/changed lines
 * use the document's dominant terminator, and the original final-newline state is retained.
 */
object RawEditorText {
    fun displayText(source: SourceFile): String =
        source.lines.joinToString("\n") { it.text }

    fun apply(source: SourceFile, editedText: String): SourceFile {
        val originalDisplay = displayText(source)
        if (editedText == originalDisplay) return source
        val editedLines = if (editedText.isEmpty()) emptyList() else editedText.split('\n')
        val originalTexts = source.lines.map { it.text }
        var prefix = 0
        while (prefix < originalTexts.size && prefix < editedLines.size &&
            originalTexts[prefix] == editedLines[prefix]
        ) prefix++
        var suffix = 0
        while (suffix < originalTexts.size - prefix && suffix < editedLines.size - prefix &&
            originalTexts[originalTexts.size - 1 - suffix] == editedLines[editedLines.size - 1 - suffix]
        ) suffix++
        val dominant = source.dominantEol
        val endedWithNewline = source.lines.lastOrNull()?.eol?.isNotEmpty() == true
        val originalFinalEol = source.lines.lastOrNull()?.eol.orEmpty()
        val out = ArrayList<RawLine>(editedLines.size)
        for (i in editedLines.indices) {
            val text = editedLines[i]
            val eol = when {
                i < prefix -> source.lines[i].eol
                i >= editedLines.size - suffix -> {
                    val origIndex = originalTexts.size - (editedLines.size - i)
                    source.lines.getOrNull(origIndex)?.eol ?: dominant
                }
                i == editedLines.lastIndex && !endedWithNewline -> ""
                else -> dominant
            }
            out.add(RawLine(text, eol))
        }
        // Only the final line may lack a terminator.
        for (i in 0 until out.lastIndex) {
            if (out[i].eol.isEmpty()) out[i] = out[i].copy(eol = dominant)
        }
        val last = out.lastOrNull()
        if (last != null) {
            val wantedFinalEol = if (!endedWithNewline) {
                ""
            } else if (last.eol.isNotEmpty()) {
                last.eol
            } else if (originalFinalEol.isNotEmpty()) {
                originalFinalEol
            } else {
                dominant
            }
            if (last.eol != wantedFinalEol) out[out.lastIndex] = last.copy(eol = wantedFinalEol)
        }
        return SourceFile(source.bom, out)
    }
}
