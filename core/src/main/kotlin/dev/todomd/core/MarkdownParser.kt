package dev.todomd.core

/**
 * Line-based parser for the todo.md Markdown dialect described in `PLAN.md` §4.
 *
 * It never mutates or normalizes the source: it only references line indices, raw ranges and
 * line text from [SourceFile].
 */
object MarkdownParser {
    fun parse(text: String): ParsedDocument = parse(SourceFile.fromText(text))

    fun parse(source: SourceFile): ParsedDocument {
        val rawTop = ArrayList<RawBlock>()
        val stack = ArrayDeque<RawItem>()
        var prose: RawProse? = null
        fun flushProse() {
            prose?.let { rawTop.add(it) }
            prose = null
        }

        var fence: FenceOpen? = null
        var fenceStart = -1
        var fenceInfo = ""
        val lines = source.lines
        val lineCount = lines.size
        var i = 0

        while (i < lineCount) {
            val text = lines[i].text

            // 1. Inside a fenced code block: everything is opaque until the closing fence.
            val openFence = fence
            if (openFence != null) {
                if (isClosingFence(text, openFence.char, openFence.length)) {
                    rawTop.add(RawFence(fenceStart, i, openFence.char, openFence.length, fenceInfo, true))
                    fence = null
                }
                i++
                continue
            }

            // 2. Opening fence.
            val parsedFence = parseFenceOpen(text)
            if (parsedFence != null) {
                flushProse()
                stack.clear()
                fence = parsedFence
                fenceStart = i
                fenceInfo = parsedFence.info
                i++
                continue
            }

            // 3. Multi-line HTML comment start (single-line comments are left to normal parsing).
            val commentStart = text.indexOf("<!--")
            if (commentStart >= 0 && text.indexOf("-->", commentStart + 4) < 0) {
                flushProse()
                stack.clear()
                var j = i + 1
                while (j < lineCount && !lines[j].text.contains("-->")) j++
                val end = if (j < lineCount) j else lineCount - 1
                rawTop.add(RawComment(i, end))
                i = end + 1
                continue
            }

            // 3b. Blockquote / callout (consecutive `>` lines).
            val quoteStart = parseQuotePrefix(text)
            if (quoteStart >= 0) {
                flushProse()
                stack.clear()
                val quoteLines = ArrayList<String>()
                var j = i
                while (j < lineCount) {
                    val pref = parseQuotePrefix(lines[j].text)
                    if (pref >= 0) {
                        quoteLines.add(lines[j].text.substring(pref))
                        j++
                    } else {
                        break
                    }
                }
                rawTop.add(buildRawQuote(i, j - 1, quoteLines))
                i = j
                continue
            }

            // 3c. GFM pipe table (header + delimiter row).
            val table = parseTable(lines, i)
            if (table != null) {
                flushProse()
                stack.clear()
                rawTop.add(table)
                i = table.endLine + 1
                continue
            }

            // 3c2. Indented code block (after a blank line/start, outside list items).
            if (stack.isEmpty() && leadingWhitespaceColumns(text) >= 4 &&
                (i == 0 || isBlankLine(lines[i - 1].text))
            ) {
                flushProse()
                var j = i
                var lastNonBlank = i
                while (j < lineCount) {
                    val lt = lines[j].text
                    if (isBlankLine(lt)) { j++; continue }
                    if (leadingWhitespaceColumns(lt) >= 4) { lastNonBlank = j; j++; continue }
                    break
                }
                val codeLines = ArrayList<String>()
                for (k in i..lastNonBlank) {
                    val raw = lines[k].text
                    var p = 0
                    var cols = 0
                    while (p < raw.length && cols < 4 && (raw[p] == ' ' || raw[p] == '	')) {
                        cols += if (raw[p] == '	') 4 - (cols % 4) else 1
                        p++
                    }
                    codeLines.add(raw.substring(p))
                }
                rawTop.add(RawIndentedCode(i, lastNonBlank, codeLines.toList()))
                i = lastNonBlank + 1
                continue
            }

            // 3d. Thematic break.
            if (isThematicBreak(text)) {
                flushProse()
                stack.clear()
                rawTop.add(RawRule(i))
                i++
                continue
            }

            // 4. Blank line: ends a prose paragraph, tolerated inside lists.
            if (isBlankLine(text)) {
                flushProse()
                i++
                continue
            }

            // 5. ATX heading.
            val heading = parseHeading(text, i)
            if (heading != null) {
                flushProse()
                stack.clear()
                rawTop.add(heading)
                i++
                continue
            }

            // 6. List item (task or bullet).
            val item = parseListItem(text, i)
            if (item != null) {
                flushProse()
                while (stack.isNotEmpty() && stack.last().markerColumn >= item.markerColumn) {
                    stack.removeLast()
                }
                item.depth = stack.size
                if (stack.isNotEmpty()) stack.last().children.add(item) else rawTop.add(item)
                stack.addLast(item)
                i++
                continue
            }

            // 7. Continuation line of an active list item.
            if (stack.isNotEmpty()) {
                val indentColumns = leadingWhitespaceColumns(text)
                if (indentColumns > 0) {
                    var owner: RawItem? = null
                    for (k in stack.indices.reversed()) {
                        if (indentColumns > stack[k].markerColumn) {
                            owner = stack[k]
                            break
                        }
                    }
                    if (owner != null) {
                        owner.continuationLines.add(Continuation(i, text, indentColumns))
                        i++
                        continue
                    }
                }
            }

            // 8. Prose (consecutive non-blank plain lines form one block).
            stack.clear()
            val currentProse = prose
            if (currentProse == null) {
                prose = RawProse(i, i, mutableListOf(text))
            } else {
                currentProse.endLine = i
                currentProse.lines.add(text)
            }
            i++
        }

        flushProse()
        val unclosedFence = fence
        if (unclosedFence != null) {
            rawTop.add(RawFence(fenceStart, lineCount - 1, unclosedFence.char, unclosedFence.length, fenceInfo, false))
        }

        // Freeze the raw tree into immutable blocks, assigning pre-order IDs.
        var nextId = 0
        var lowerChecked = 0
        var upperChecked = 0

        fun freezeItem(raw: RawItem): ListItem {
            val id = nextId++
            val frozenChildren = raw.children.map { freezeItem(it) }
            val endLine = maxOf(
                raw.line,
                frozenChildren.maxOfOrNull { it.endLine } ?: raw.line,
                raw.continuationLines.maxOfOrNull { it.line } ?: raw.line,
            )
            val state = raw.state
            if (state != null) {
                when (state) {
                    'x' -> lowerChecked++
                    'X' -> upperChecked++
                }
                return Task(
                    id = id,
                    startLine = raw.line,
                    endLine = endLine,
                    depth = raw.depth,
                    state = state,
                    listMarker = raw.listMarker,
                    indent = raw.indent,
                    markerColumn = raw.markerColumn,
                    contentColumn = raw.contentColumn,
                    checkboxRange = raw.checkboxRange!!,
                    stateRange = raw.stateRange!!,
                    textRange = raw.textRange,
                    text = raw.text,
                    children = frozenChildren,
                    continuationLines = raw.continuationLines.toList(),
                )
            }
            return Bullet(
                id = id,
                startLine = raw.line,
                endLine = endLine,
                depth = raw.depth,
                listMarker = raw.listMarker,
                indent = raw.indent,
                markerColumn = raw.markerColumn,
                contentColumn = raw.contentColumn,
                textRange = raw.textRange,
                text = raw.text,
                children = frozenChildren,
                continuationLines = raw.continuationLines.toList(),
            )
        }

        val blocks: List<Block> = rawTop.map { raw ->
            when (raw) {
                is RawItem -> freezeItem(raw)
                is RawHeading -> Heading(
                    id = nextId++,
                    startLine = raw.line,
                    level = raw.level,
                    collapsed = raw.collapsed,
                    titleRange = raw.titleRange,
                    rawTextRange = raw.rawTextRange,
                    title = raw.title,
                )
                is RawProse -> Prose(nextId++, raw.startLine, raw.endLine, raw.lines.toList())
                is RawFence -> CodeFence(
                    nextId++,
                    raw.startLine,
                    raw.endLine,
                    raw.fenceChar,
                    raw.fenceLength,
                    raw.info,
                    raw.closed,
                )
                is RawComment -> Comment(nextId++, raw.startLine, raw.endLine)
                is RawQuote -> BlockQuote(
                    nextId++,
                    raw.startLine,
                    raw.endLine,
                    raw.lines,
                    raw.calloutType,
                    raw.calloutTitle,
                    raw.foldMarker,
                )
                is RawTable -> Table(
                    nextId++,
                    raw.startLine,
                    raw.endLine,
                    raw.header,
                    raw.alignments,
                    raw.rows,
                )
                is RawRule -> ThematicBreak(nextId++, raw.line)
                is RawIndentedCode -> IndentedCode(nextId++, raw.startLine, raw.endLine, raw.lines)
            }
        }

        // Sections: root preamble is section 0, every heading starts a new section that runs
        // until the next heading of any level (or EOF).
        val sections = ArrayList<Section>()
        var sectionIndex = 0
        var sectionHeadingId: Int? = null
        var sectionHeadingLevel: Int? = null
        var sectionStartLine = 0
        var sectionBlocks = ArrayList<Int>()
        var startedHeadingSection = false

        for (block in blocks) {
            if (block is Heading) {
                if (!startedHeadingSection) {
                    val rootEnd = if (block.startLine == 0) -1 else block.startLine - 1
                    sections.add(Section(0, null, null, 0, rootEnd, sectionBlocks.toList()))
                    sectionBlocks = ArrayList()
                    sectionIndex = 1
                    startedHeadingSection = true
                } else {
                    sections.add(
                        Section(
                            sectionIndex,
                            sectionHeadingId,
                            sectionHeadingLevel,
                            sectionStartLine,
                            block.startLine - 1,
                            sectionBlocks.toList(),
                        ),
                    )
                    sectionBlocks = ArrayList()
                    sectionIndex++
                }
                sectionHeadingId = block.id
                sectionHeadingLevel = block.level
                sectionStartLine = block.startLine
            } else {
                sectionBlocks.add(block.id)
            }
        }
        val lastLine = lineCount - 1
        if (!startedHeadingSection) {
            sections.add(Section(0, null, null, 0, lastLine, sectionBlocks.toList()))
        } else {
            sections.add(
                Section(
                    sectionIndex,
                    sectionHeadingId,
                    sectionHeadingLevel,
                    sectionStartLine,
                    lastLine,
                    sectionBlocks.toList(),
                ),
            )
        }

        return ParsedDocument(
            source = source,
            blocks = blocks,
            sections = sections,
            dominantCheckedChar = TaskStates.dominantCheckedChar(lowerChecked, upperChecked),
        )
    }

    // ----- headings ---------------------------------------------------------------------

    private fun parseHeading(text: String, line: Int): RawHeading? {
        var p = 0
        while (p < text.length && p < 4 && text[p] == ' ') p++
        if (p > 3) return null
        val hashStart = p
        while (p < text.length && text[p] == '#') p++
        val level = p - hashStart
        if (level !in 1..6) return null
        if (p < text.length && text[p] != ' ' && text[p] != '\t') return null
        while (p < text.length && (text[p] == ' ' || text[p] == '\t')) p++

        var collapsed = false
        if (p < text.length && text[p] == '>' &&
            (p + 1 == text.length || text[p + 1] == ' ' || text[p + 1] == '\t')
        ) {
            collapsed = true
            p++
            while (p < text.length && (text[p] == ' ' || text[p] == '\t')) p++
        }

        val rawStart = p
        val len = text.length
        var e = len
        while (e > rawStart && (text[e - 1] == ' ' || text[e - 1] == '\t')) e--
        var h = e
        while (h > rawStart && text[h - 1] == '#') h--

        val titleEnd: Int
        if (h < e && (h == rawStart || text[h - 1] == ' ' || text[h - 1] == '\t')) {
            // Trailing closing-hash sequence: strip it (and the spaces before it) from the title.
            var t = h
            while (t > rawStart && (text[t - 1] == ' ' || text[t - 1] == '\t')) t--
            titleEnd = t
        } else {
            titleEnd = e
        }

        val titleRange = TextRange(rawStart, maxOf(rawStart, titleEnd))
        return RawHeading(
            line = line,
            level = level,
            collapsed = collapsed,
            titleRange = titleRange,
            rawTextRange = TextRange(rawStart, len),
            title = text.substring(titleRange.start, titleRange.end),
        )
    }

    // ----- fences and comments ----------------------------------------------------------

    private data class FenceOpen(val char: Char, val length: Int, val info: String)

    private fun parseFenceOpen(text: String): FenceOpen? {
        var p = 0
        while (p < text.length && p < 3 && text[p] == ' ') p++
        if (p >= text.length) return null
        val ch = text[p]
        if (ch != '`' && ch != '~') return null
        var q = p
        while (q < text.length && text[q] == ch) q++
        val length = q - p
        if (length < 3) return null
        val rest = text.substring(q)
        if (ch == '`' && rest.indexOf('`') >= 0) return null
        return FenceOpen(ch, length, rest.trim())
    }

    private fun isClosingFence(text: String, ch: Char, minLength: Int): Boolean {
        var p = 0
        while (p < text.length && p < 3 && text[p] == ' ') p++
        if (p >= text.length || text[p] != ch) return false
        var q = p
        while (q < text.length && text[q] == ch) q++
        if (q - p < minLength) return false
        for (k in q until text.length) {
            if (text[k] != ' ' && text[k] != '\t') return false
        }
        return true
    }

    // ----- list items -------------------------------------------------------------------

    private fun parseListItem(text: String, line: Int): RawItem? {
        var p = 0
        while (p < text.length && (text[p] == ' ' || text[p] == '\t')) p++
        if (p >= text.length) return null
        val indent = text.substring(0, p)
        val markerColumn = columnAt(text, p)
        val markerStart = p

        val marker: ListMarker
        val c = text[p]
        if (c == '-' || c == '+' || c == '*') {
            marker = ListMarker(
                c.toString(),
                when (c) {
                    '-' -> ListMarkerKind.DASH
                    '+' -> ListMarkerKind.PLUS
                    else -> ListMarkerKind.STAR
                },
            )
            p++
        } else if (c.isDigit()) {
            var q = p
            while (q < text.length && text[q].isDigit()) q++
            if (q >= text.length || (text[q] != '.' && text[q] != ')')) return null
            marker = ListMarker(
                text.substring(markerStart, q + 1),
                if (text[q] == '.') ListMarkerKind.ORDERED_DOT else ListMarkerKind.ORDERED_PAREN,
            )
            p = q + 1
        } else {
            return null
        }

        // A list marker must be followed by horizontal whitespace.
        if (p >= text.length || (text[p] != ' ' && text[p] != '\t')) return null
        while (p < text.length && (text[p] == ' ' || text[p] == '\t')) p++

        val contentStart = p
        val contentColumn = columnAt(text, contentStart)
        val len = text.length

        var state: Char? = null
        var checkboxRange: TextRange? = null
        var stateRange: TextRange? = null
        var textStart = contentStart

        if (contentStart + 3 <= len &&
            text[contentStart] == '[' &&
            text[contentStart + 2] == ']' &&
            TaskStates.isStateChar(text[contentStart + 1]) &&
            (contentStart + 3 == len || text[contentStart + 3] == ' ' || text[contentStart + 3] == '\t')
        ) {
            state = text[contentStart + 1]
            checkboxRange = TextRange(contentStart, contentStart + 3)
            stateRange = TextRange(contentStart + 1, contentStart + 2)
            var t = contentStart + 3
            while (t < len && (text[t] == ' ' || text[t] == '\t')) t++
            textStart = t
        }

        val textRange = TextRange(textStart, len)
        return RawItem(
            line = line,
            listMarker = marker,
            indent = indent,
            markerColumn = markerColumn,
            contentColumn = contentColumn,
            state = state,
            checkboxRange = checkboxRange,
            stateRange = stateRange,
            textRange = textRange,
            text = text.substring(textStart, len),
        )
    }

    private fun parseQuotePrefix(text: String): Int {
        var p = 0
        while (p < text.length && p < 4 && text[p] == ' ') p++
        if (p > 3 || p >= text.length || text[p] != '>') return -1
        p++
        if (p < text.length && (text[p] == ' ' || text[p] == '\t')) p++
        return p
    }

    private fun buildRawQuote(startLine: Int, endLine: Int, lines: List<String>): RawQuote {
        val first = lines.firstOrNull()?.trim()?.takeIf { it.startsWith("[!") }
        var type: String? = null
        var title: String? = null
        var fold: Char? = null
        if (first != null) {
            val close = first.indexOf(']')
            if (close > 2) {
                val rawType = first.substring(2, close).trim()
                if (rawType.matches(Regex("[A-Za-z0-9_-]+"))) {
                    type = rawType.lowercase()
                    var rest = first.substring(close + 1).trim()
                    if (rest.startsWith("+") || rest.startsWith("-")) {
                        fold = rest[0]
                        rest = rest.substring(1).trim()
                    }
                    title = rest.ifEmpty {
                        type.replaceFirstChar { it.uppercase() }
                    }
                }
            }
        }
        return RawQuote(startLine, endLine, lines.toList(), type, title, fold)
    }

    private fun isThematicBreak(text: String): Boolean {
        var p = 0
        while (p < text.length && p < 4 && text[p] == ' ') p++
        if (p > 3) return false
        val rest = text.substring(p)
        if (rest.length < 3) return false
        val ch = rest.firstOrNull { it != ' ' && it != '\t' } ?: return false
        if (ch != '-' && ch != '*' && ch != '_') return false
        var count = 0
        for (c in rest) {
            when {
                c == ch -> count++
                c == ' ' || c == '\t' -> Unit
                else -> return false
            }
        }
        return count >= 3
    }

    private fun parseTable(lines: List<RawLine>, start: Int): RawTable? {
        if (start + 1 >= lines.size) return null
        val headerLine = lines[start].text
        val delimLine = lines[start + 1].text
        if (!headerLine.contains('|') || !delimLine.contains('-')) return null
        val aligns = parseDelimiterRow(delimLine) ?: return null
        val header = splitTableRow(headerLine)
        if (header.isEmpty() || header.size != aligns.size) return null
        val rows = ArrayList<List<String>>()
        var j = start + 2
        while (j < lines.size) {
            val t = lines[j].text
            if (t.isBlank() || !t.contains('|')) break
            rows.add(splitTableRow(t))
            j++
        }
        return RawTable(start, j - 1, header, aligns, rows)
    }

    private fun parseDelimiterRow(text: String): List<String>? {
        val trimmed = text.trim().trim('|').trim()
        if (trimmed.isEmpty()) return null
        val cells = trimmed.split('|').map { it.trim() }
        val out = ArrayList<String>(cells.size)
        for (cell in cells) {
            if (!cell.matches(Regex("^:?-{1,}:?$"))) return null
            out.add(
                when {
                    cell.startsWith(":") && cell.endsWith(":") -> "center"
                    cell.endsWith(":") -> "right"
                    cell.startsWith(":") -> "left"
                    else -> "none"
                },
            )
        }
        return out
    }

    private fun splitTableRow(text: String): List<String> {
        var s = text.trim()
        if (s.startsWith("|")) s = s.substring(1)
        if (s.endsWith("|")) s = s.dropLast(1)
        val cells = ArrayList<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length && s[i + 1] == '|') {
                cur.append('|'); i += 2; continue
            }
            if (c == '|') { cells.add(cur.toString().trim()); cur.setLength(0) } else cur.append(c)
            i++
        }
        cells.add(cur.toString().trim())
        return cells
    }

    private fun columnAt(text: String, index: Int): Int {
        var col = 0
        for (i in 0 until index) col += if (text[i] == '\t') 4 else 1
        return col
    }

    private fun leadingWhitespaceColumns(text: String): Int {
        var col = 0
        var i = 0
        while (i < text.length && (text[i] == ' ' || text[i] == '\t')) {
            col += if (text[i] == '\t') 4 else 1
            i++
        }
        return col
    }

    private fun isBlankLine(text: String): Boolean {
        for (c in text) if (c != ' ' && c != '\t') return false
        return true
    }

    // ----- raw builder types ------------------------------------------------------------

    private sealed interface RawBlock

    private class RawProse(val startLine: Int, var endLine: Int, val lines: MutableList<String>) : RawBlock

    private class RawFence(
        val startLine: Int,
        val endLine: Int,
        val fenceChar: Char,
        val fenceLength: Int,
        val info: String,
        val closed: Boolean,
    ) : RawBlock

    private class RawComment(val startLine: Int, val endLine: Int) : RawBlock

    private class RawQuote(
        val startLine: Int,
        val endLine: Int,
        val lines: List<String>,
        val calloutType: String?,
        val calloutTitle: String?,
        val foldMarker: Char?,
    ) : RawBlock

    private class RawTable(
        val startLine: Int,
        val endLine: Int,
        val header: List<String>,
        val alignments: List<String>,
        val rows: List<List<String>>,
    ) : RawBlock

    private class RawRule(val line: Int) : RawBlock

    private class RawIndentedCode(
        val startLine: Int,
        val endLine: Int,
        val lines: List<String>,
    ) : RawBlock

    private class RawHeading(
        val line: Int,
        val level: Int,
        val collapsed: Boolean,
        val titleRange: TextRange,
        val rawTextRange: TextRange,
        val title: String,
    ) : RawBlock

    private class RawItem(
        val line: Int,
        val listMarker: ListMarker,
        val indent: String,
        val markerColumn: Int,
        val contentColumn: Int,
        val state: Char?,
        val checkboxRange: TextRange?,
        val stateRange: TextRange?,
        val textRange: TextRange,
        val text: String,
    ) : RawBlock {
        /** Nesting depth, assigned after the ancestor stack has been popped. */
        var depth: Int = 0
        val children = ArrayList<RawItem>()
        val continuationLines = ArrayList<Continuation>()
    }
}
