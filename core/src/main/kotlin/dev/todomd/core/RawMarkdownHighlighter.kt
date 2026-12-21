package dev.todomd.core

enum class RawHighlightKind {
    HEADING,
    LIST_MARKER,
    TASK_CHECKBOX,
    QUOTE,
    CODE_FENCE,
    CODE_BLOCK,
    CODE_KEYWORD,
    CODE_STRING,
    CODE_COMMENT,
    CODE_NUMBER,
    CODE_LITERAL,
    TABLE_PIPE,
    RULE,
    COMMENT,
    INLINE_CODE,
    LINK,
    BOLD,
    ITALIC,
    STRIKE,
}

/** One colored/styled range in the raw Markdown editor text (PLAN.md §7.2). */
data class RawHighlightSpan(
    val start: Int,
    val end: Int,
    val kind: RawHighlightKind,
    val level: Int = 0,
    val stateChar: Char = ' ',
)

/**
 * Pure, lossless-ish syntax highlighter for the raw Markdown source editor: identifies
 * headings, list/task markers (with state char), quotes, comments, code fences and fenced
 * code tokens, table pipes, rules, inline code/links/bold/italic/strike spans. Returns
 * character ranges only; the app maps them to theme colors/spans.
 */
object RawMarkdownHighlighter {
    private val headingRe = Regex("^( {0,3})(#{1,6})(?:\\s+.*|$)")
    private val fenceRe = Regex("^( {0,3})(`{3,}|~{3,})(.*)$")
    private val taskRe = Regex("^(\\s*)([-*+]|\\d+[.)])(\\s+)(\\[[^\\]\\r\\n]\\])(.*)$")
    private val bulletRe = Regex("^(\\s*)([-*+]|\\d+[.)])(\\s+)(.*)$")
    private val quoteRe = Regex("^(\\s{0,3}>\\s?)(.*)$")
    private val ruleRe = Regex("^\\s{0,3}(?:(?:-\\s*){3,}|(?:\\*\\s*){3,}|(?:_\\s*){3,})$")
    private val linkRe = Regex("\\[([^\\]\\r\\n]+)\\]\\(([^)\\r\\n]+)\\)")
    private val autoLinkRe = Regex("<((?:https?://|mailto:)[^>\\r\\n]+)>")
    private val codeSpanRe = Regex("`([^`\\r\\n]+)`")
    private val strikeRe = Regex("~~([^~\\r\\n]+)~~")
    private val boldRe = Regex("(\\*\\*|__)(.+?)\\1")
    private val italicRe = Regex("(?<!\\*)\\*(?!\\*)([^*\\r\\n]+)\\*(?!\\*)|(?<!_)_(?!_)([^_\\r\\n]+)_(?!_)")

    fun highlight(text: String): List<RawHighlightSpan> {
        if (text.isEmpty()) return emptyList()
        val out = ArrayList<RawHighlightSpan>()
        val lines = text.split('\n')
        var offset = 0
        var inFence = false
        var fenceChar = '`'
        var fenceLen = 0
        var lang: String? = null
        var inComment = false
        for (line in lines) {
            val lineEnd = offset + line.length
            if (inComment) {
                val close = line.indexOf("-->")
                if (close >= 0) {
                    out.add(RawHighlightSpan(offset, offset + close + 3, RawHighlightKind.COMMENT))
                    inComment = false
                    highlightInline(line, close + 3, offset, out)
                } else {
                    out.add(RawHighlightSpan(offset, lineEnd, RawHighlightKind.COMMENT))
                }
                offset = lineEnd + 1
                continue
            }
            val trimmed = line.trimStart()
            if (!inFence && trimmed.startsWith("<!--")) {
                val close = line.indexOf("-->", line.indexOf("<!--") + 4)
                if (close >= 0) {
                    out.add(RawHighlightSpan(offset + line.indexOf("<!--"), offset + close + 3, RawHighlightKind.COMMENT))
                } else {
                    out.add(RawHighlightSpan(offset + line.indexOf("<!--"), lineEnd, RawHighlightKind.COMMENT))
                    inComment = true
                }
                offset = lineEnd + 1
                continue
            }
            val fence = fenceRe.matchEntire(line)
            if (fence != null) {
                val marker = fence.groupValues[2]
                if (!inFence) {
                    inFence = true
                    fenceChar = marker.first()
                    fenceLen = marker.length
                    lang = SyntaxHighlighter.languageFor(fence.groupValues[3])
                    out.add(RawHighlightSpan(offset, lineEnd, RawHighlightKind.CODE_FENCE))
                } else if (marker.first() == fenceChar && marker.length >= fenceLen &&
                    fence.groupValues[3].isBlank()
                ) {
                    out.add(RawHighlightSpan(offset, lineEnd, RawHighlightKind.CODE_FENCE))
                    inFence = false
                    lang = null
                } else {
                    addCodeLine(line, offset, lang, out)
                }
                offset = lineEnd + 1
                continue
            }
            if (inFence) {
                addCodeLine(line, offset, lang, out)
                offset = lineEnd + 1
                continue
            }
            if (ruleRe.matches(line)) {
                out.add(RawHighlightSpan(offset, lineEnd, RawHighlightKind.RULE))
                offset = lineEnd + 1
                continue
            }
            val heading = headingRe.matchEntire(line)
            if (heading != null) {
                out.add(
                    RawHighlightSpan(
                        offset,
                        lineEnd,
                        RawHighlightKind.HEADING,
                        level = heading.groupValues[2].length,
                    ),
                )
                highlightInline(line, 0, offset, out)
                offset = lineEnd + 1
                continue
            }
            val quote = quoteRe.matchEntire(line)
            if (quote != null) {
                val prefixLen = quote.groupValues[1].length
                out.add(RawHighlightSpan(offset, offset + prefixLen, RawHighlightKind.QUOTE))
                highlightInline(line, prefixLen, offset, out)
                offset = lineEnd + 1
                continue
            }
            val task = taskRe.matchEntire(line)
            if (task != null) {
                val indent = task.groupValues[1].length
                val marker = task.groupValues[2]
                val markerStart = indent
                val markerEnd = markerStart + marker.length
                out.add(RawHighlightSpan(offset + markerStart, offset + markerEnd, RawHighlightKind.LIST_MARKER))
                val box = task.groupValues[4]
                val boxStart = markerEnd + task.groupValues[3].length
                val state = box.getOrNull(1) ?: ' '
                out.add(
                    RawHighlightSpan(
                        offset + boxStart,
                        offset + boxStart + box.length,
                        RawHighlightKind.TASK_CHECKBOX,
                        stateChar = state,
                    ),
                )
                highlightInline(line, boxStart + box.length, offset, out)
                offset = lineEnd + 1
                continue
            }
            val bullet = bulletRe.matchEntire(line)
            if (bullet != null) {
                val indent = bullet.groupValues[1].length
                val marker = bullet.groupValues[2]
                out.add(RawHighlightSpan(offset + indent, offset + indent + marker.length, RawHighlightKind.LIST_MARKER))
                highlightInline(line, indent + marker.length + bullet.groupValues[3].length, offset, out)
                offset = lineEnd + 1
                continue
            }
            // Table pipes: highlight the pipe characters on any table-ish line.
            if (line.contains('|')) {
                for (i in line.indices) {
                    if (line[i] == '|' && (i == 0 || line[i - 1] != '\\')) {
                        out.add(RawHighlightSpan(offset + i, offset + i + 1, RawHighlightKind.TABLE_PIPE))
                    }
                }
            }
            highlightInline(line, 0, offset, out)
            offset = lineEnd + 1
        }
        return out
    }

    private fun addCodeLine(line: String, offset: Int, lang: String?, out: MutableList<RawHighlightSpan>) {
        if (line.isEmpty()) return
        out.add(RawHighlightSpan(offset, offset + line.length, RawHighlightKind.CODE_BLOCK))
        if (lang == null) return
        for (span in SyntaxHighlighter.highlight(line, lang)) {
            if (span.start >= span.end || span.start < 0 || span.end > line.length) continue
            val kind = when (span.kind) {
                HighlightKind.KEYWORD -> RawHighlightKind.CODE_KEYWORD
                HighlightKind.STRING -> RawHighlightKind.CODE_STRING
                HighlightKind.COMMENT -> RawHighlightKind.CODE_COMMENT
                HighlightKind.NUMBER -> RawHighlightKind.CODE_NUMBER
                HighlightKind.LITERAL -> RawHighlightKind.CODE_LITERAL
            }
            out.add(RawHighlightSpan(offset + span.start, offset + span.end, kind))
        }
    }

    private fun highlightInline(line: String, from: Int, offset: Int, out: MutableList<RawHighlightSpan>) {
        if (from >= line.length) return
        for (m in codeSpanRe.findAll(line, from)) {
            out.add(RawHighlightSpan(offset + m.range.first, offset + m.range.last + 1, RawHighlightKind.INLINE_CODE))
        }
        for (m in linkRe.findAll(line, from)) {
            out.add(RawHighlightSpan(offset + m.range.first, offset + m.range.last + 1, RawHighlightKind.LINK))
        }
        for (m in autoLinkRe.findAll(line, from)) {
            out.add(RawHighlightSpan(offset + m.range.first, offset + m.range.last + 1, RawHighlightKind.LINK))
        }
        for (m in strikeRe.findAll(line, from)) {
            out.add(RawHighlightSpan(offset + m.range.first, offset + m.range.last + 1, RawHighlightKind.STRIKE))
        }
        for (m in boldRe.findAll(line, from)) {
            out.add(RawHighlightSpan(offset + m.range.first, offset + m.range.last + 1, RawHighlightKind.BOLD))
        }
        for (m in italicRe.findAll(line, from)) {
            out.add(RawHighlightSpan(offset + m.range.first, offset + m.range.last + 1, RawHighlightKind.ITALIC))
        }
    }
}
