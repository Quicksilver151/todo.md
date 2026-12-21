package dev.todomd.core

/** Destination for drag-and-drop reordering. */
sealed interface DropPosition {
    data class Before(val targetId: Int) : DropPosition
    data class After(val targetId: Int) : DropPosition
    data class ChildOf(val targetId: Int) : DropPosition
}

/**
 * Pure, surgical edit operations over a [ParsedDocument] snapshot (PLAN.md §5).
 *
 * Every operation returns an [EditResult]; on success the new source differs from the old one
 * only in the lines/characters belonging to the edit (see [EditResult.Success]). Callers
 * persist `result.after.render()`; see [PendingEdit] for the conflict-safe write contract.
 */
object EditEngine {
    const val INDENT_STEP = 2

    // ----- task state -------------------------------------------------------------------

    fun setState(doc: ParsedDocument, taskId: Int, newState: Char): EditResult {
        val block = doc.block(taskId) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "No block with id $taskId")
        val task = block as? Task ?: return failure(EditFailure.WRONG_BLOCK_TYPE, "Block $taskId is not a task")
        if (!TaskStates.isStateChar(newState)) {
            return failure(EditFailure.INVALID_STATE, "Not a task state character: '$newState'")
        }
        if (task.state == newState) return noChange()
        val lines = doc.source.lines
        val raw = lines[task.startLine]
        val pos = task.stateRange.start
        val newText = raw.text.substring(0, pos) + newState + raw.text.substring(task.stateRange.end)
        val newLines = lines.toMutableList()
        newLines[task.startLine] = RawLine(newText, raw.eol)
        return successFromLines(
            doc.source,
            newLines,
            touchedLines = listOf(task.startLine),
            touchedRanges = listOf(TextRange(pos, task.stateRange.end)),
        )
    }

    fun toggle(doc: ParsedDocument, taskId: Int): EditResult {
        val block = doc.block(taskId) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "No block with id $taskId")
        val task = block as? Task ?: return failure(EditFailure.WRONG_BLOCK_TYPE, "Block $taskId is not a task")
        val newState = when {
            task.state == TaskStates.UNCHECKED_CHAR -> doc.dominantCheckedChar
            task.isChecked -> TaskStates.UNCHECKED_CHAR
            else -> doc.dominantCheckedChar
        }
        return setState(doc, taskId, newState)
    }

    // ----- item text --------------------------------------------------------------------

    fun setItemText(doc: ParsedDocument, itemId: Int, text: String): EditResult {
        val block = doc.block(itemId) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "No block with id $itemId")
        val item = block as? ListItem ?: return failure(EditFailure.WRONG_BLOCK_TYPE, "Block $itemId is not a list item")
        if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
            return failure(EditFailure.INVALID_TEXT, "Item text cannot contain line breaks")
        }
        val lines = doc.source.lines
        val raw = lines[item.startLine]
        val range = item.textRange
        val oldText = raw.text.substring(range.start, range.end)
        if (oldText == text) return noChange()
        val change = minimalChange(oldText, text)
        val oldStart = range.start + change.range.start
        val oldEnd = range.start + change.range.end
        // An empty task like "- [x]" has no whitespace after "]": inserting text needs the separator.
        val separator = if (oldText.isEmpty() && change.range.isEmpty && change.replacement.isNotEmpty() &&
            range.start == raw.text.length && range.start > 0 && !isSpTab(raw.text[range.start - 1])
        ) {
            " "
        } else {
            ""
        }
        val newText = raw.text.substring(0, oldStart) + separator + change.replacement + raw.text.substring(oldEnd)
        val newLines = lines.toMutableList()
        newLines[item.startLine] = RawLine(newText, raw.eol)
        return successFromLines(
            doc.source,
            newLines,
            touchedLines = listOf(item.startLine),
            touchedRanges = listOf(TextRange(oldStart, oldEnd)),
        )
    }

    // ----- headings ---------------------------------------------------------------------

    fun setCollapsed(doc: ParsedDocument, headingId: Int, collapsed: Boolean): EditResult {
        val block = doc.block(headingId) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "No block with id $headingId")
        val heading = block as? Heading ?: return failure(EditFailure.WRONG_BLOCK_TYPE, "Block $headingId is not a heading")
        if (heading.collapsed == collapsed) return noChange()
        val lines = doc.source.lines
        val raw = lines[heading.startLine]
        val text = raw.text
        val hashStart = text.indexOf('#')
        val hashEnd = hashStart + heading.level
        val newText: String
        val changedRange: TextRange
        if (collapsed) {
            val insertPos = heading.rawTextRange.start
            // "#" with no whitespace after the hashes needs one space before ">"; when the heading
            // also has no title, insert just " >" so un-collapsing restores the exact line.
            val prefix = if (insertPos == hashEnd) " >" else "> "
            newText = text.substring(0, insertPos) + prefix + text.substring(insertPos)
            changedRange = TextRange(insertPos, insertPos)
        } else {
            var gt = -1
            for (i in hashEnd until heading.rawTextRange.start) {
                if (text[i] == '>') {
                    gt = i
                    break
                }
            }
            if (gt < 0) return failure(EditFailure.NO_CHANGE, "Collapse flag not found")
            var removeStart = gt
            var removeEnd = gt + 1
            if (removeEnd < text.length && (text[removeEnd] == ' ' || text[removeEnd] == '\t')) {
                removeEnd++ // remove ">" plus one following space
            } else if (gt > hashEnd && (text[gt - 1] == ' ' || text[gt - 1] == '\t')) {
                // Flag directly at EOL (e.g. "# >"): also remove the space that separated it.
                removeStart = gt - 1
            }
            newText = text.removeRange(removeStart, removeEnd)
            changedRange = TextRange(removeStart, removeEnd)
        }
        val newLines = lines.toMutableList()
        newLines[heading.startLine] = RawLine(newText, raw.eol)
        return successFromLines(
            doc.source,
            newLines,
            touchedLines = listOf(heading.startLine),
            touchedRanges = listOf(changedRange),
        )
    }

    /**
     * Rewrite the heading's hashes (when [level] is given) and/or title (when [title] is
     * given) on that line only. Collapse state and the closing-hash suffix style are kept.
     */
    fun editHeading(
        doc: ParsedDocument,
        headingId: Int,
        level: Int? = null,
        title: String? = null,
    ): EditResult {
        val block = doc.block(headingId) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "No block with id $headingId")
        val heading = block as? Heading ?: return failure(EditFailure.WRONG_BLOCK_TYPE, "Block $headingId is not a heading")
        val newLevel = level ?: heading.level
        val newTitle = title ?: heading.title
        if (newLevel !in 1..6) return failure(EditFailure.INVALID_LEVEL, "Heading level must be 1..6")
        if (newTitle.indexOf('\n') >= 0 || newTitle.indexOf('\r') >= 0) {
            return failure(EditFailure.INVALID_TEXT, "Heading title cannot contain line breaks")
        }
        if (newLevel == heading.level && newTitle == heading.title) return noChange()

        val lines = doc.source.lines
        val raw = lines[heading.startLine]
        val text = raw.text
        val hashStart = text.indexOf('#')
        val indent = text.substring(0, hashStart)
        val suffix = text.substring(heading.titleRange.end, heading.rawTextRange.end)
        val collapsePrefix = if (heading.collapsed) "> " else ""
        val newText = indent + "#".repeat(newLevel) + " " + collapsePrefix + newTitle + suffix
        val change = minimalChange(text, newText)
        val newLines = lines.toMutableList()
        newLines[heading.startLine] = RawLine(newText, raw.eol)
        return successFromLines(
            doc.source,
            newLines,
            touchedLines = listOf(heading.startLine),
            touchedRanges = listOf(change.range),
        )
    }

    fun changeHeadingLevel(doc: ParsedDocument, headingId: Int, newLevel: Int): EditResult =
        editHeading(doc, headingId, level = newLevel, title = null)

    // ----- add / delete -----------------------------------------------------------------

    /**
     * Insert one task line.
     * - [anchorId] null: append `- [s] text` at the end of the document.
     * - anchor is a list item: insert as its next sibling directly after its subtree, copying
     *   its indentation and marker style (ordered markers increment).
     * - anchor is a heading: insert a top-level `- [s] text` at the end of that heading's
     *   section content.
     */
    fun addTask(doc: ParsedDocument, anchorId: Int?, text: String, state: Char = ' '): EditResult {
        if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
            return failure(EditFailure.INVALID_TEXT, "Task text cannot contain line breaks")
        }
        if (!TaskStates.isStateChar(state)) {
            return failure(EditFailure.INVALID_STATE, "Not a task state character: '$state'")
        }
        val src = doc.source
        val lines = src.lines
        val indent: String
        val markerRaw: String
        val insertIndex: Int
        if (anchorId == null) {
            indent = ""
            markerRaw = "-"
            insertIndex = lines.size
        } else {
            val anchor = doc.block(anchorId) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "No block with id $anchorId")
            when (anchor) {
                is ListItem -> {
                    indent = anchor.indent
                    markerRaw = nextMarker(anchor.listMarker).raw
                    insertIndex = anchor.endLine + 1
                }
                is Heading -> {
                    val section = doc.sections.firstOrNull { it.headingId == anchor.id }
                        ?: return failure(EditFailure.INVALID_SECTION, "No section for heading $anchorId")
                    val last = lastNonBlankLine(lines, section.startLine, section.endLine)
                    insertIndex = (if (last >= 0) last + 1 else section.startLine).coerceIn(0, lines.size)
                    indent = ""
                    markerRaw = "-"
                }
                else -> return failure(EditFailure.INVALID_ANCHOR, "Cannot add a task under this block")
            }
        }
        val line = formatTaskLine(indent, markerRaw, state, text)
        val insertion = insertTextLines(src, insertIndex, listOf(line))
        return successFromLines(src, insertion.lines, insertion.touchedLines)
    }

    /**
     * Insert a new heading line after the content of [afterSectionIndex] (or at the end of the
     * document when null), adding blank lines around it when adjacent lines are non-blank.
     */
    fun addHeading(
        doc: ParsedDocument,
        afterSectionIndex: Int?,
        level: Int,
        title: String,
        collapsed: Boolean = false,
    ): EditResult {
        if (level !in 1..6) return failure(EditFailure.INVALID_LEVEL, "Heading level must be 1..6")
        if (title.indexOf('\n') >= 0 || title.indexOf('\r') >= 0) {
            return failure(EditFailure.INVALID_TEXT, "Heading title cannot contain line breaks")
        }
        val src = doc.source
        val lines = src.lines
        val insertionIndex: Int
        if (afterSectionIndex == null) {
            insertionIndex = lines.size
        } else {
            val section = doc.sections.getOrNull(afterSectionIndex)
                ?: return failure(EditFailure.INVALID_SECTION, "No section with index $afterSectionIndex")
            val last = lastNonBlankLine(lines, section.startLine, section.endLine)
            insertionIndex = (if (last >= 0) last + 1 else section.startLine).coerceIn(0, lines.size)
        }
        val beforeBlank = insertionIndex > 0 && !isBlankText(lines[insertionIndex - 1].text)
        val afterBlank = insertionIndex < lines.size && !isBlankText(lines[insertionIndex].text)
        val headingLine = formatHeadingLine(level, title, collapsed)
        val texts = ArrayList<String>(3)
        if (beforeBlank) texts.add("")
        texts.add(headingLine)
        if (afterBlank) texts.add("")
        val insertion = insertTextLines(src, insertionIndex, texts)
        return successFromLines(src, insertion.lines, insertion.touchedLines)
    }

    /**
     * Delete a block's line range. Tasks and bullets remove their whole subtree; a heading
     * removes its whole section (heading line through the line before the next heading/EOF);
     * prose, code fences and comments are protected and refused.
     */
    fun deleteBlock(doc: ParsedDocument, blockId: Int): EditResult {
        val block = doc.block(blockId) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "No block with id $blockId")
        val start: Int
        val end: Int
        when (block) {
            is Task, is Bullet -> {
                start = block.startLine
                end = block.endLine
            }
            is Heading -> {
                start = block.startLine
                end = headingSectionEndLine(doc, block, doc.source.lines)
            }
            is Prose, is CodeFence, is IndentedCode, is Comment, is BlockQuote, is Table, is ThematicBreak ->
                return failure(EditFailure.PROTECTED_BLOCK, "This block cannot be deleted")
        }
        val lines = doc.source.lines
        val newLines = ArrayList<RawLine>(lines.size - (end - start + 1))
        newLines.addAll(lines.subList(0, start))
        newLines.addAll(lines.subList(end + 1, lines.size))
        return successFromLines(doc.source, newLines, touchedLines = (start..end).toList())
    }

    // ----- move / indent / reorder ------------------------------------------------------

    fun moveUp(doc: ParsedDocument, itemId: Int): EditResult {
        val item = doc.block(itemId) as? ListItem
            ?: return wrongItem(doc, itemId)
        val siblings = siblingContext(doc, itemId)
        val prev = siblings?.prev ?: return failure(EditFailure.NO_SIBLING, "No previous sibling")
        val lines = doc.source.lines
        val bStart = prev.startLine
        val bEnd = prev.endLine
        val aStart = item.startLine
        val aEnd = item.endLine
        if (bEnd >= aStart) return failure(EditFailure.NO_SIBLING, "Not an adjacent sibling")
        val newLines = ArrayList<RawLine>(lines.size)
        newLines.addAll(lines.subList(0, bStart))
        newLines.addAll(lines.subList(aStart, aEnd + 1)) // item subtree
        newLines.addAll(lines.subList(bEnd + 1, aStart)) // gap between the siblings
        newLines.addAll(lines.subList(bStart, bEnd + 1)) // previous subtree
        newLines.addAll(lines.subList(aEnd + 1, lines.size))
        return successFromLines(doc.source, newLines, touchedLines = (bStart..aEnd).toList())
    }

    fun moveDown(doc: ParsedDocument, itemId: Int): EditResult {
        val item = doc.block(itemId) as? ListItem
            ?: return wrongItem(doc, itemId)
        val siblings = siblingContext(doc, itemId)
        val next = siblings?.next ?: return failure(EditFailure.NO_SIBLING, "No next sibling")
        val lines = doc.source.lines
        val aStart = item.startLine
        val aEnd = item.endLine
        val cStart = next.startLine
        val cEnd = next.endLine
        if (aEnd >= cStart) return failure(EditFailure.NO_SIBLING, "Not an adjacent sibling")
        val newLines = ArrayList<RawLine>(lines.size)
        newLines.addAll(lines.subList(0, aStart))
        newLines.addAll(lines.subList(cStart, cEnd + 1)) // next subtree
        newLines.addAll(lines.subList(aEnd + 1, cStart)) // gap between the siblings
        newLines.addAll(lines.subList(aStart, aEnd + 1)) // item subtree
        newLines.addAll(lines.subList(cEnd + 1, lines.size))
        return successFromLines(doc.source, newLines, touchedLines = (aStart..cEnd).toList())
    }

    // ----- multi-select group operations (PLAN.md §5/§7.3/§7.4) -------------------------

    private fun resolveTasks(doc: ParsedDocument, taskIds: List<Int>): List<Task>? {
        val out = ArrayList<Task>()
        val seen = HashSet<Int>()
        for (id in taskIds) {
            if (!seen.add(id)) continue
            val block = doc.block(id) ?: return null
            val task = block as? Task ?: return null
            out.add(task)
        }
        out.sortBy { it.startLine }
        return out
    }

    /** Remove selected tasks whose selected ancestor already covers their subtree. */
    private fun topLevelSelected(tasks: List<Task>): List<Task> {
        val out = ArrayList<Task>()
        for (task in tasks.sortedBy { it.startLine }) {
            val covered = out.any { task.startLine in it.startLine..it.endLine }
            if (!covered) out.add(task)
        }
        return out
    }

    /** Apply [newState] to every selected task in one atomic edit (multi-select state picker). */
    fun setTasksState(doc: ParsedDocument, taskIds: List<Int>, newState: Char): EditResult {
        if (!TaskStates.isStateChar(newState)) return failure(EditFailure.INVALID_STATE, "Not a task state character: '$newState'")
        val tasks = resolveTasks(doc, taskIds) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "Selected task not found")
        if (tasks.isEmpty()) return failure(EditFailure.NO_CHANGE, "No tasks selected")
        val lines = doc.source.lines.toMutableList()
        val touchedLines = ArrayList<Int>()
        val touchedRanges = ArrayList<TextRange>()
        for (task in tasks) {
            if (task.state == newState) continue
            val raw = lines[task.startLine]
            val pos = task.stateRange.start
            val newText = raw.text.substring(0, pos) + newState + raw.text.substring(task.stateRange.end)
            lines[task.startLine] = RawLine(newText, raw.eol)
            touchedLines.add(task.startLine)
            touchedRanges.add(TextRange(pos, task.stateRange.end))
        }
        if (touchedLines.isEmpty()) return noChange()
        return successFromLines(doc.source, lines, touchedLines = touchedLines, touchedRanges = touchedRanges)
    }

    /** Delete every selected task subtree atomically (multi-select Delete). */
    fun deleteTasks(doc: ParsedDocument, taskIds: List<Int>): EditResult {
        val tasks = resolveTasks(doc, taskIds) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "Selected task not found")
        val top = topLevelSelected(tasks)
        if (top.isEmpty()) return failure(EditFailure.NO_CHANGE, "No tasks selected")
        val lines = doc.source.lines
        val removed = BooleanArray(lines.size)
        for (task in top) for (ln in task.startLine..task.endLine) if (ln in lines.indices) removed[ln] = true
        val newLines = ArrayList<RawLine>(lines.size)
        for (i in lines.indices) if (!removed[i]) newLines.add(lines[i])
        val touched = (lines.indices).filter { removed[it] }
        return successFromLines(doc.source, newLines, touchedLines = touched)
    }

    /** Indent every valid selected top-level task subtree by one indent step atomically. */
    fun indentTasks(doc: ParsedDocument, taskIds: List<Int>): EditResult {
        val tasks = resolveTasks(doc, taskIds) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "Selected task not found")
        val top = topLevelSelected(tasks)
        val valid = top.filter { siblingContext(doc, it.id)?.prev != null }
        if (valid.isEmpty()) return failure(EditFailure.NO_SIBLING, "No selected task can be indented")
        val lines = doc.source.lines.toMutableList()
        val touched = ArrayList<Int>()
        for (task in valid) {
            for (ln in task.startLine..task.endLine) {
                val raw = lines[ln]
                if (!isBlankText(raw.text)) {
                    lines[ln] = RawLine(" ".repeat(INDENT_STEP) + raw.text, raw.eol)
                    touched.add(ln)
                }
            }
        }
        return successFromLines(doc.source, lines, touchedLines = touched.distinct().sorted())
    }

    /** Outdent every selected top-level task subtree by up to one indent step atomically. */
    fun outdentTasks(doc: ParsedDocument, taskIds: List<Int>): EditResult {
        val tasks = resolveTasks(doc, taskIds) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "Selected task not found")
        val top = topLevelSelected(tasks).filter { it.markerColumn > 0 }
        if (top.isEmpty()) return failure(EditFailure.INVALID_INDENT, "Already at column 0")
        val lines = doc.source.lines.toMutableList()
        val touched = ArrayList<Int>()
        for (task in top) {
            for (ln in task.startLine..task.endLine) {
                val raw = lines[ln]
                if (isBlankText(raw.text)) continue
                val shifted = removeIndentColumns(raw.text, INDENT_STEP)
                if (shifted != raw.text) {
                    lines[ln] = RawLine(shifted, raw.eol)
                    touched.add(ln)
                }
            }
        }
        if (touched.isEmpty()) return failure(EditFailure.INVALID_INDENT, "Already at column 0")
        return successFromLines(doc.source, lines, touchedLines = touched.distinct().sorted())
    }

    /**
     * Move all selected task blocks together as one contiguous block in original document
     * order before/after an unselected task or heading. Selected blocks keep exact raw lines
     * and relative indentation; a selected ancestor covers its subtree once.
     */
    fun moveTaskGroup(doc: ParsedDocument, taskIds: List<Int>, position: DropPosition): EditResult {
        val targetId = when (position) {
            is DropPosition.Before -> position.targetId
            is DropPosition.After -> position.targetId
            is DropPosition.ChildOf -> return failure(EditFailure.INVALID_DROP_TARGET, "Multi-select move cannot nest")
        }
        val target = doc.block(targetId)
            ?: return failure(EditFailure.INVALID_DROP_TARGET, "Drop target not found")
        if (target !is Task && target !is Heading) {
            return failure(EditFailure.INVALID_DROP_TARGET, "Drop target must be a task or heading")
        }
        val tasks = resolveTasks(doc, taskIds) ?: return failure(EditFailure.BLOCK_NOT_FOUND, "Selected task not found")
        val top = topLevelSelected(tasks)
        if (top.isEmpty()) return failure(EditFailure.NO_CHANGE, "No tasks selected")
        if (targetId in taskIds || top.any { target.startLine in it.startLine..it.endLine || targetId == it.id }) {
            return failure(EditFailure.INVALID_DROP_TARGET, "Cannot drop selection onto itself")
        }
        val ranges = top.map { it.startLine..it.endLine }.sortedBy { it.first }
        val removedLines = BooleanArray(doc.source.lines.size)
        for (r in ranges) for (i in r) removedLines[i] = true
        val moved = ArrayList<RawLine>()
        for (r in ranges) for (i in r) moved.add(doc.source.lines[i])
        val rawInsert = when (position) {
            is DropPosition.Before -> target.startLine
            is DropPosition.After -> target.endLine + 1
            else -> return failure(EditFailure.INVALID_DROP_TARGET, "Multi-select move cannot nest")
        }
        if (rawInsert in doc.source.lines.indices && removedLines[rawInsert]) {
            return failure(EditFailure.INVALID_DROP_TARGET, "Drop target is inside the selection")
        }
        var removedBefore = 0
        for (i in 0 until rawInsert.coerceAtMost(removedLines.size)) if (removedLines[i]) removedBefore++
        val insertion = (rawInsert - removedBefore).coerceIn(0, doc.source.lines.size - moved.size)
        val remaining = ArrayList<RawLine>(doc.source.lines.size - moved.size)
        for (i in doc.source.lines.indices) if (!removedLines[i]) remaining.add(doc.source.lines[i])
        val originalEndedWithNewline = doc.source.lines.lastOrNull()?.eol?.isNotEmpty() == true
        val newLines = spliceMovedLines(remaining, insertion, moved, originalEndedWithNewline, doc.source.dominantEol)
        if (newLines == doc.source.lines) return failure(EditFailure.NO_CHANGE, "Already in position")
        val touchedStart = minOf(ranges.first().first, target.startLine)
        val touchedEnd = maxOf(ranges.last().last, target.endLine)
        return successFromLines(doc.source, newLines, touchedLines = (touchedStart..touchedEnd).toList())
    }

    /**
     * Remap selected task ids to their new block ids after [moveTaskGroup] reordered them from
     * [oldDoc] into [newDoc]. Returns the selected tasks (including selected descendants carried
     * inside a selected ancestor subtree) at their post-move start lines; empty when the move
     * plan cannot be mapped (selection will then be pruned).
     */
    fun remapMovedTaskGroupSelection(
        oldDoc: ParsedDocument,
        newDoc: ParsedDocument,
        taskIds: List<Int>,
        position: DropPosition,
    ): Set<Int> {
        val targetId = when (position) {
            is DropPosition.Before -> position.targetId
            is DropPosition.After -> position.targetId
            is DropPosition.ChildOf -> return emptySet()
        }
        val target = oldDoc.block(targetId) ?: return emptySet()
        if (target !is Task && target !is Heading) return emptySet()
        val selected = resolveTasks(oldDoc, taskIds) ?: return emptySet()
        val top = topLevelSelected(selected)
        if (top.isEmpty()) return emptySet()
        val ranges = top.map { it.startLine..it.endLine }.sortedBy { it.first }
        val lineCount = oldDoc.source.lines.size
        val removed = BooleanArray(lineCount)
        for (r in ranges) for (i in r) if (i in 0 until lineCount) removed[i] = true
        val rawInsert = when (position) {
            is DropPosition.Before -> target.startLine
            is DropPosition.After -> target.endLine + 1
            else -> return emptySet()
        }
        var removedBefore = 0
        for (i in 0 until rawInsert.coerceAtMost(removed.size)) if (removed[i]) removedBefore++
        val movedLines = ranges.sumOf { it.last - it.first + 1 }
        val insertion = (rawInsert - removedBefore).coerceIn(0, (lineCount - movedLines).coerceAtLeast(0))
        val newStarts = IntArray(ranges.size)
        var cursor = insertion
        for (i in ranges.indices) {
            newStarts[i] = cursor
            cursor += ranges[i].last - ranges[i].first + 1
        }
        val tasksByStart = HashMap<Int, Int>()
        for (block in newDoc.allBlocks()) {
            if (block is Task) tasksByStart[block.startLine] = block.id
        }
        val out = LinkedHashSet<Int>()
        for (task in selected) {
            val rangeIndex = ranges.indexOfFirst { task.startLine in it }
            if (rangeIndex < 0) continue
            val offset = task.startLine - ranges[rangeIndex].first
            val newStart = newStarts[rangeIndex] + offset
            tasksByStart[newStart]?.let { out.add(it) }
        }
        return out
    }

    fun pendingSetTasksState(doc: ParsedDocument, taskIds: List<Int>, newState: Char): PendingEdit =
        PendingEdit(doc, "Set state", taskIds.map { doc.anchorOf(it) }, taskIds.toList()) { d, ids ->
            val resolved = ids.filterNotNull()
            if (resolved.size != taskIds.size) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            else setTasksState(d, resolved, newState)
        }

    fun pendingDeleteTasks(doc: ParsedDocument, taskIds: List<Int>): PendingEdit =
        PendingEdit(doc, "Delete", taskIds.map { doc.anchorOf(it) }, taskIds.toList()) { d, ids ->
            val resolved = ids.filterNotNull()
            if (resolved.size != taskIds.size) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            else deleteTasks(d, resolved)
        }

    fun pendingIndentTasks(doc: ParsedDocument, taskIds: List<Int>): PendingEdit =
        PendingEdit(doc, "Indent", taskIds.map { doc.anchorOf(it) }, taskIds.toList()) { d, ids ->
            val resolved = ids.filterNotNull()
            if (resolved.size != taskIds.size) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            else indentTasks(d, resolved)
        }

    fun pendingOutdentTasks(doc: ParsedDocument, taskIds: List<Int>): PendingEdit =
        PendingEdit(doc, "Outdent", taskIds.map { doc.anchorOf(it) }, taskIds.toList()) { d, ids ->
            val resolved = ids.filterNotNull()
            if (resolved.size != taskIds.size) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            else outdentTasks(d, resolved)
        }

    fun pendingMoveTaskGroup(
        doc: ParsedDocument,
        taskIds: List<Int>,
        targetId: Int,
        after: Boolean,
    ): PendingEdit {
        val anchors = taskIds.map { doc.anchorOf(it) } + doc.anchorOf(targetId)
        val ids = taskIds + targetId
        return PendingEdit(doc, "Reorder", anchors, ids) { d, resolved ->
            if (resolved.any { it == null }) {
                failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            } else {
                val target = resolved.last()!!
                val selected = resolved.dropLast(1).filterNotNull()
                moveTaskGroup(d, selected, if (after) DropPosition.After(target) else DropPosition.Before(target))
            }
        }
    }

    /**
     * Move a heading's whole cascading section before its previous sibling heading section.
     * Only sibling headings of the same level may swap; nested subheadings/content move with
     * their parent and every content line plus blank-line separator is preserved.
     */
    fun moveSectionUp(doc: ParsedDocument, headingId: Int): EditResult {
        val heading = doc.block(headingId) as? Heading
            ?: return failure(EditFailure.INVALID_SECTION, "No section for heading $headingId")
        val siblings = siblingHeadings(doc, heading)
        val idx = siblings.indexOfFirst { it.id == headingId }
        if (idx <= 0) return failure(EditFailure.NO_SIBLING, "No previous sibling heading section")
        return reorderSection(doc, headingId, siblings[idx - 1].id, after = false)
    }

    /** Move a heading's whole cascading section after its next sibling heading section. */
    fun moveSectionDown(doc: ParsedDocument, headingId: Int): EditResult {
        val heading = doc.block(headingId) as? Heading
            ?: return failure(EditFailure.INVALID_SECTION, "No section for heading $headingId")
        val siblings = siblingHeadings(doc, heading)
        val idx = siblings.indexOfFirst { it.id == headingId }
        if (idx < 0 || idx + 1 >= siblings.size) {
            return failure(EditFailure.NO_SIBLING, "No next sibling heading section")
        }
        return reorderSection(doc, headingId, siblings[idx + 1].id, after = true)
    }

    /**
     * Move a heading's cascading section (heading + nested subheadings/content until the next
     * heading of same or higher level) before/after any same-level heading (including under a
     * different higher-level parent).
     */
    fun reorderSection(
        doc: ParsedDocument,
        headingId: Int,
        targetHeadingId: Int,
        after: Boolean,
    ): EditResult = moveHeadingSection(
        doc,
        headingId,
        targetHeadingId,
        if (after) DropPosition.After(targetHeadingId) else DropPosition.Before(targetHeadingId),
    )

    /** Move a heading's cascading section under [parentHeadingId] (level lower number). */
    fun moveSectionUnder(doc: ParsedDocument, headingId: Int, parentHeadingId: Int): EditResult =
        moveHeadingSection(doc, headingId, parentHeadingId, DropPosition.ChildOf(parentHeadingId))

    private fun moveHeadingSection(
        doc: ParsedDocument,
        headingId: Int,
        targetHeadingId: Int,
        position: DropPosition,
    ): EditResult {
        val heading = doc.block(headingId) as? Heading
            ?: return failure(EditFailure.INVALID_SECTION, "No section for heading $headingId")
        val target = doc.block(targetHeadingId) as? Heading
            ?: return failure(EditFailure.INVALID_DROP_TARGET, "Drop target must be a heading")
        if (heading.id == target.id) return failure(EditFailure.NO_CHANGE, "Already in position")
        val lines = doc.source.lines
        val draggedEndLine = headingSectionEndLine(doc, heading, lines)
        if (target.startLine in heading.startLine..draggedEndLine) {
            return failure(EditFailure.INVALID_DROP_TARGET, "Cannot drop a heading into its own subtree")
        }
        if (position is DropPosition.ChildOf && target.level >= heading.level) {
            return failure(EditFailure.CROSS_SECTION, "Parent heading must be a higher level")
        }
        val samePosition = when (position) {
            is DropPosition.Before -> target.startLine == draggedEndLine + 1
            is DropPosition.After -> headingSectionEndLine(doc, target, lines) + 1 == heading.startLine
            is DropPosition.ChildOf -> false
        }
        if (samePosition) return failure(EditFailure.NO_CHANGE, "Already in position")
        val draggedContentEnd = lastNonBlankLine(lines, heading.startLine, draggedEndLine)
            .let { if (it < heading.startLine) heading.startLine else it }
        var removeEnd = draggedContentEnd
        while (removeEnd + 1 <= draggedEndLine && removeEnd + 1 < lines.size && isBlankText(lines[removeEnd + 1].text)) {
            removeEnd++
        }
        val removedCount = removeEnd - heading.startLine + 1
        val moved = lines.subList(heading.startLine, draggedContentEnd + 1).toList()
        val remaining = ArrayList<RawLine>(lines.size - removedCount)
        remaining.addAll(lines.subList(0, heading.startLine))
        remaining.addAll(lines.subList(removeEnd + 1, lines.size))
        val useBlankSeparators = lines.any { isBlankText(it.text) }
        val draggedAtEof = lines.subList(removeEnd + 1, lines.size).all { isBlankText(it.text) }
        if (draggedAtEof) {
            while (remaining.isNotEmpty() && isBlankText(remaining.last().text)) {
                remaining.removeAt(remaining.size - 1)
            }
        }
        fun insertionBeforeLine(line: Int): Int =
            if (line > removeEnd) line - removedCount else line
        fun insertionAfterContentEnd(contentEnd: Int): Int = when {
            contentEnd < heading.startLine -> contentEnd + 1
            contentEnd > removeEnd -> contentEnd - removedCount + 1
            // Target is an ancestor whose last content was inside the dragged section:
            // after removal the section ends at the removal boundary.
            else -> heading.startLine
        }
        val insertionIndex: Int = when (position) {
            is DropPosition.Before -> insertionBeforeLine(target.startLine)
            is DropPosition.After -> {
                val tEnd = headingSectionEndLine(doc, target, lines)
                val tContentEnd = lastNonBlankLine(lines, target.startLine, tEnd)
                    .let { if (it < target.startLine) target.startLine else it }
                insertionAfterContentEnd(tContentEnd)
            }
            is DropPosition.ChildOf -> {
                val tEnd = headingSectionEndLine(doc, target, lines)
                val tContentEnd = lastNonBlankLine(lines, target.startLine, tEnd)
                    .let { if (it < target.startLine) target.startLine else it }
                insertionAfterContentEnd(tContentEnd)
            }
        }.coerceIn(0, remaining.size)
        val dominant = doc.source.dominantEol
        val inserted = ArrayList<RawLine>(moved.size + 2)
        val beforeLine = remaining.getOrNull(insertionIndex - 1)
        if (useBlankSeparators && beforeLine != null && !isBlankText(beforeLine.text)) {
            inserted.add(RawLine("", dominant))
        }
        inserted.addAll(moved)
        val afterLine = remaining.getOrNull(insertionIndex)
        if (useBlankSeparators && afterLine != null && !isBlankText(afterLine.text)) {
            inserted.add(RawLine("", dominant))
        }
        val newLines = ArrayList<RawLine>(remaining.size + inserted.size)
        newLines.addAll(remaining.subList(0, insertionIndex))
        newLines.addAll(inserted)
        newLines.addAll(remaining.subList(insertionIndex, remaining.size))
        normalizeMovedEol(newLines, dominant, lines.lastOrNull()?.eol ?: "")
        if (newLines == lines) return failure(EditFailure.NO_CHANGE, "Already in position")
        val touchedStart = minOf(heading.startLine, target.startLine)
        val touchedEnd = maxOf(draggedEndLine, headingSectionEndLine(doc, target, lines))
        return successFromLines(doc.source, newLines, touchedLines = (touchedStart..touchedEnd).toList())
    }

    /** End line of a heading's cascading section (next heading of same or higher level - 1). */
    private fun headingSectionEndLine(doc: ParsedDocument, heading: Heading, lines: List<RawLine>): Int {
        val next = doc.allBlocks().filterIsInstance<Heading>()
            .filter { it.startLine > heading.startLine && it.level <= heading.level }
            .minByOrNull { it.startLine }
        return if (next != null) (next.startLine - 1).coerceAtLeast(heading.startLine) else lines.lastIndex
    }

    /** Same-level sibling headings under the same parent heading (line-order). */
    private fun siblingHeadings(doc: ParsedDocument, heading: Heading): List<Heading> {
        val headings = doc.allBlocks().filterIsInstance<Heading>().sortedBy { it.startLine }
        var parentStart = -1
        var parentEnd = doc.source.lines.size
        for (h in headings) {
            if (h.startLine < heading.startLine && h.level < heading.level) parentStart = h.startLine
            if (h.startLine > heading.startLine && h.level < heading.level) {
                parentEnd = h.startLine
                break
            }
        }
        return headings.filter {
            it.level == heading.level && it.startLine > parentStart && it.startLine < parentEnd
        }
    }

    private fun normalizeMovedEol(lines: MutableList<RawLine>, dominantEol: String, finalEol: String) {
        if (lines.isEmpty()) return
        for (i in 0 until lines.lastIndex) {
            val line = lines[i]
            if (line.eol.isEmpty()) lines[i] = line.copy(eol = dominantEol)
        }
        val last = lines.last()
        if (last.eol != finalEol) lines[lines.lastIndex] = last.copy(eol = if (finalEol.isEmpty()) "" else finalEol)
    }

    /**
     * Shift every non-blank line of the item's subtree right by [INDENT_STEP] spaces, making
     * the item a child of its previous sibling.
     */
    fun indent(doc: ParsedDocument, itemId: Int): EditResult {
        val item = doc.block(itemId) as? ListItem
            ?: return wrongItem(doc, itemId)
        val prev = siblingContext(doc, itemId)?.prev
            ?: return failure(EditFailure.NO_SIBLING, "No previous sibling to indent under")
        val lines = doc.source.lines
        val newLines = lines.toMutableList()
        val touched = ArrayList<Int>()
        for (ln in item.startLine..item.endLine) {
            val raw = lines[ln]
            if (!isBlankText(raw.text)) {
                newLines[ln] = RawLine(" ".repeat(INDENT_STEP) + raw.text, raw.eol)
                touched.add(ln)
            }
        }
        return successFromLines(doc.source, newLines, touchedLines = touched)
    }

    /**
     * Shift every non-blank line of the item's subtree left by up to [INDENT_STEP] columns,
     * stopping at column 0 on each line.
     */
    fun outdent(doc: ParsedDocument, itemId: Int): EditResult {
        val item = doc.block(itemId) as? ListItem
            ?: return wrongItem(doc, itemId)
        if (item.markerColumn == 0) return failure(EditFailure.INVALID_INDENT, "Already at column 0")
        val lines = doc.source.lines
        val newLines = lines.toMutableList()
        val touched = ArrayList<Int>()
        for (ln in item.startLine..item.endLine) {
            val raw = lines[ln]
            if (isBlankText(raw.text)) continue
            val shifted = removeIndentColumns(raw.text, INDENT_STEP)
            if (shifted != raw.text) {
                newLines[ln] = RawLine(shifted, raw.eol)
                touched.add(ln)
            }
        }
        if (touched.isEmpty()) return failure(EditFailure.INVALID_INDENT, "Already at column 0")
        return successFromLines(doc.source, newLines, touchedLines = touched)
    }

    /**
     * Move [itemId] (with its whole subtree) before/after a target sibling or as the last
     * child of [DropPosition.ChildOf] target. The subtree adopts the destination indentation;
     * moving across heading sections or into its own subtree is refused.
     */
    fun reorder(doc: ParsedDocument, itemId: Int, position: DropPosition): EditResult {
        val item = doc.block(itemId) as? ListItem
            ?: return wrongItem(doc, itemId)
        val targetId = when (position) {
            is DropPosition.Before -> position.targetId
            is DropPosition.After -> position.targetId
            is DropPosition.ChildOf -> position.targetId
        }
        val targetBlock = doc.block(targetId)
            ?: return failure(EditFailure.INVALID_DROP_TARGET, "Drop target not found")
        if (targetId == itemId || targetBlock.startLine in item.startLine..item.endLine) {
            return failure(EditFailure.INVALID_DROP_TARGET, "Cannot drop an item into its own subtree")
        }
        val target = targetBlock as? ListItem
        if (position is DropPosition.ChildOf && target == null) {
            return failure(EditFailure.INVALID_DROP_TARGET, "Child drop target must be a list item")
        }
        val desiredMarkerColumn = when (position) {
            is DropPosition.ChildOf -> (targetBlock as ListItem).markerColumn + INDENT_STEP
            else -> (targetBlock as? ListItem)?.markerColumn ?: 0
        }
        val context = siblingContext(doc, itemId)
        val topIndex = if (item.depth == 0) doc.blocks.indexOfFirst { it.id == itemId } else -1
        val samePosition = when (position) {
            is DropPosition.ChildOf ->
                target?.children?.lastOrNull()?.id == itemId
            is DropPosition.Before ->
                desiredMarkerColumn == item.markerColumn && (
                    (target != null && context?.next?.id == targetId) ||
                        (topIndex >= 0 && doc.blocks.getOrNull(topIndex + 1)?.id == targetId)
                    )
            is DropPosition.After ->
                desiredMarkerColumn == item.markerColumn && (
                    (target != null && context?.prev?.id == targetId) ||
                        (topIndex > 0 && doc.blocks[topIndex - 1].id == targetId)
                    )
        }
        if (samePosition) return failure(EditFailure.NO_CHANGE, "Already in position")

        val delta = desiredMarkerColumn - item.markerColumn
        val lines = doc.source.lines
        val moved = (item.startLine..item.endLine).map { ln ->
            val raw = lines[ln]
            if (isBlankText(raw.text)) raw else RawLine(adjustIndentColumns(raw.text, delta), raw.eol)
        }
        val rawInsertIndex = when (position) {
            is DropPosition.Before -> targetBlock.startLine
            is DropPosition.After -> targetBlock.endLine + 1
            is DropPosition.ChildOf -> targetBlock.endLine + 1
        }
        val remaining = ArrayList<RawLine>(lines.size - moved.size)
        remaining.addAll(lines.subList(0, item.startLine))
        remaining.addAll(lines.subList(item.endLine + 1, lines.size))
        val insertionIndex = if (item.endLine < rawInsertIndex) rawInsertIndex - moved.size else rawInsertIndex
        if (insertionIndex !in 0..remaining.size) {
            return failure(EditFailure.INVALID_DROP_TARGET, "Drop position is out of range")
        }
        val originalEndedWithNewline = lines.lastOrNull()?.eol?.isNotEmpty() == true
        val newLines = spliceMovedLines(remaining, insertionIndex, moved, originalEndedWithNewline, doc.source.dominantEol)
        if (newLines == lines) return failure(EditFailure.NO_CHANGE, "Already in position")
        val touched = (minOf(item.startLine, targetBlock.startLine)..maxOf(item.endLine, targetBlock.endLine)).toList()
        return successFromLines(doc.source, newLines, touchedLines = touched)
    }

    // ----- pending (conflict-safe) wrappers ---------------------------------------------

    fun pendingSetState(doc: ParsedDocument, taskId: Int, newState: Char): PendingEdit =
        PendingEdit(doc, "Set state", listOf(doc.anchorOf(taskId)), listOf(taskId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else setState(d, id, newState)
        }

    fun pendingToggle(doc: ParsedDocument, taskId: Int): PendingEdit =
        PendingEdit(doc, "Toggle task", listOf(doc.anchorOf(taskId)), listOf(taskId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else toggle(d, id)
        }

    fun pendingSetItemText(doc: ParsedDocument, itemId: Int, text: String): PendingEdit =
        PendingEdit(doc, "Edit text", listOf(doc.anchorOf(itemId)), listOf(itemId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else setItemText(d, id, text)
        }

    fun pendingSetCollapsed(doc: ParsedDocument, headingId: Int, collapsed: Boolean): PendingEdit =
        PendingEdit(doc, "Collapse heading", listOf(doc.anchorOf(headingId)), listOf(headingId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else setCollapsed(d, id, collapsed)
        }

    fun pendingEditHeading(
        doc: ParsedDocument,
        headingId: Int,
        level: Int? = null,
        title: String? = null,
    ): PendingEdit =
        PendingEdit(doc, "Edit heading", listOf(doc.anchorOf(headingId)), listOf(headingId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else editHeading(d, id, level, title)
        }

    fun pendingDeleteBlock(doc: ParsedDocument, blockId: Int): PendingEdit =
        PendingEdit(doc, "Delete", listOf(doc.anchorOf(blockId)), listOf(blockId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else deleteBlock(d, id)
        }

    fun pendingMoveUp(doc: ParsedDocument, itemId: Int): PendingEdit =
        PendingEdit(doc, "Move up", listOf(doc.anchorOf(itemId)), listOf(itemId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else moveUp(d, id)
        }

    fun pendingMoveDown(doc: ParsedDocument, itemId: Int): PendingEdit =
        PendingEdit(doc, "Move down", listOf(doc.anchorOf(itemId)), listOf(itemId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else moveDown(d, id)
        }

    fun pendingMoveSectionUp(doc: ParsedDocument, headingId: Int): PendingEdit =
        PendingEdit(doc, "Move section", listOf(doc.anchorOf(headingId)), listOf(headingId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else moveSectionUp(d, id)
        }

    fun pendingMoveSectionDown(doc: ParsedDocument, headingId: Int): PendingEdit =
        PendingEdit(doc, "Move section", listOf(doc.anchorOf(headingId)), listOf(headingId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else moveSectionDown(d, id)
        }

    fun pendingReorderSection(
        doc: ParsedDocument,
        headingId: Int,
        targetHeadingId: Int,
        after: Boolean,
    ): PendingEdit =
        PendingEdit(
            doc,
            "Reorder section",
            listOf(doc.anchorOf(headingId), doc.anchorOf(targetHeadingId)),
            listOf(headingId, targetHeadingId),
        ) { d, ids ->
            val id = ids[0]
            val target = ids[1]
            if (id == null || target == null) {
                failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            } else {
                reorderSection(d, id, target, after)
            }
        }

    fun pendingMoveSectionUnder(doc: ParsedDocument, headingId: Int, parentHeadingId: Int): PendingEdit =
        PendingEdit(
            doc,
            "Reorder section",
            listOf(doc.anchorOf(headingId), doc.anchorOf(parentHeadingId)),
            listOf(headingId, parentHeadingId),
        ) { d, ids ->
            val id = ids[0]
            val parent = ids[1]
            if (id == null || parent == null) {
                failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            } else {
                moveSectionUnder(d, id, parent)
            }
        }

    fun pendingIndent(doc: ParsedDocument, itemId: Int): PendingEdit =
        PendingEdit(doc, "Indent", listOf(doc.anchorOf(itemId)), listOf(itemId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else indent(d, id)
        }

    fun pendingOutdent(doc: ParsedDocument, itemId: Int): PendingEdit =
        PendingEdit(doc, "Outdent", listOf(doc.anchorOf(itemId)), listOf(itemId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else outdent(d, id)
        }

    fun pendingAddTask(doc: ParsedDocument, anchorId: Int?, text: String, state: Char = ' '): PendingEdit {
        if (anchorId == null) {
            return PendingEdit(doc, "Add task", emptyList(), emptyList()) { d, _ -> addTask(d, null, text, state) }
        }
        return PendingEdit(doc, "Add task", listOf(doc.anchorOf(anchorId)), listOf(anchorId)) { d, ids ->
            val id = ids[0]
            if (id == null) failure(EditFailure.BLOCK_NOT_FOUND, "Block not found") else addTask(d, id, text, state)
        }
    }

    fun pendingAddHeading(
        doc: ParsedDocument,
        afterSectionIndex: Int?,
        level: Int,
        title: String,
        collapsed: Boolean = false,
    ): PendingEdit {
        val headingId = afterSectionIndex?.let { doc.sections.getOrNull(it)?.headingId }
        if (headingId == null) {
            // Root section or append-at-end: no stable block anchor -> stale if the file changed.
            return PendingEdit(doc, "Add heading", listOf(null), emptyList()) { d, _ ->
                addHeading(d, afterSectionIndex, level, title, collapsed)
            }
        }
        return PendingEdit(
            doc,
            "Add heading",
            listOf(doc.anchorOf(headingId)),
            listOf(headingId),
        ) { d, ids ->
            val id = ids[0]
            if (id == null) {
                failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            } else {
                val sectionIndex = d.sections.indexOfFirst { it.headingId == id }
                if (sectionIndex < 0) {
                    failure(EditFailure.INVALID_SECTION, "Section not found")
                } else {
                    addHeading(d, sectionIndex, level, title, collapsed)
                }
            }
        }
    }

    fun pendingReorder(doc: ParsedDocument, itemId: Int, position: DropPosition): PendingEdit {
        val targetId = when (position) {
            is DropPosition.Before -> position.targetId
            is DropPosition.After -> position.targetId
            is DropPosition.ChildOf -> position.targetId
        }
        return PendingEdit(
            doc,
            "Reorder",
            listOf(doc.anchorOf(itemId), doc.anchorOf(targetId)),
            listOf(itemId, targetId),
        ) { d, ids ->
            val item = ids[0]
            val target = ids[1]
            if (item == null || target == null) {
                failure(EditFailure.BLOCK_NOT_FOUND, "Block not found")
            } else {
                val rebound = when (position) {
                    is DropPosition.Before -> DropPosition.Before(target)
                    is DropPosition.After -> DropPosition.After(target)
                    is DropPosition.ChildOf -> DropPosition.ChildOf(target)
                }
                reorder(d, item, rebound)
            }
        }
    }

    // ----- internals --------------------------------------------------------------------

    private fun failure(reason: EditFailure, message: String): EditResult.Failure =
        EditResult.Failure(reason, message)

    private fun noChange(): EditResult.Failure = failure(EditFailure.NO_CHANGE, "No change")

    private fun wrongItem(doc: ParsedDocument, id: Int): EditResult.Failure {
        val block = doc.block(id)
        return if (block == null) {
            failure(EditFailure.BLOCK_NOT_FOUND, "No block with id $id")
        } else {
            failure(EditFailure.WRONG_BLOCK_TYPE, "Block $id is not a list item")
        }
    }

    private fun successFromLines(
        before: SourceFile,
        newLines: List<RawLine>,
        touchedLines: List<Int>,
        touchedRanges: List<TextRange> = emptyList(),
    ): EditResult {
        val after = SourceFile(before.bom, newLines)
        if (after.lines == before.lines) return noChange()
        return EditResult.Success(
            before = before,
            after = after,
            document = MarkdownParser.parse(after),
            touchedLines = touchedLines.distinct().sorted(),
            touchedRanges = touchedRanges,
        )
    }

    private data class MinimalChange(val range: TextRange, val replacement: String)

    private fun minimalChange(oldText: String, newText: String): MinimalChange {
        val minLen = minOf(oldText.length, newText.length)
        var prefix = 0
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
        var suffix = 0
        while (suffix < minLen - prefix &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }
        return MinimalChange(
            TextRange(prefix, oldText.length - suffix),
            newText.substring(prefix, newText.length - suffix),
        )
    }

    private fun isSpTab(c: Char): Boolean = c == ' ' || c == '\t'

    private fun isBlankText(text: String): Boolean {
        for (c in text) if (!isSpTab(c)) return false
        return true
    }

    private fun lastNonBlankLine(lines: List<RawLine>, from: Int, toInclusive: Int): Int {
        if (lines.isEmpty()) return -1
        var i = minOf(toInclusive, lines.size - 1)
        val min = maxOf(from, 0)
        while (i >= min) {
            if (!isBlankText(lines[i].text)) return i
            i--
        }
        return -1
    }

    private fun formatTaskLine(indent: String, markerRaw: String, state: Char, text: String): String {
        val head = indent + markerRaw + " [" + state + "]"
        return if (text.isEmpty()) head else "$head $text"
    }

    private fun formatHeadingLine(level: Int, title: String, collapsed: Boolean): String {
        val hashes = "#".repeat(level)
        return when {
            collapsed && title.isEmpty() -> "$hashes >"
            collapsed -> "$hashes > $title"
            title.isEmpty() -> hashes
            else -> "$hashes $title"
        }
    }

    private fun nextMarker(marker: ListMarker): ListMarker {
        return when (marker.kind) {
            ListMarkerKind.DASH, ListMarkerKind.PLUS, ListMarkerKind.STAR -> marker
            ListMarkerKind.ORDERED_DOT, ListMarkerKind.ORDERED_PAREN -> {
                val number = marker.raw.dropLast(1).toIntOrNull()
                if (number == null) {
                    marker
                } else {
                    ListMarker((number + 1).toString() + marker.raw.last(), marker.kind)
                }
            }
        }
    }

    private fun adjustIndentColumns(text: String, delta: Int): String {
        if (delta == 0) return text
        return if (delta > 0) " ".repeat(delta) + text else removeIndentColumns(text, -delta)
    }

    /** Remove up to [columns] columns of leading whitespace (tabs count 4; a partial tab becomes spaces). */
    private fun removeIndentColumns(text: String, columns: Int): String {
        var remaining = columns
        var i = 0
        while (i < text.length && remaining > 0) {
            when (text[i]) {
                ' ' -> {
                    remaining--
                    i++
                }
                '\t' -> {
                    if (remaining >= 4) {
                        remaining -= 4
                        i++
                    } else {
                        val keep = 4 - remaining
                        return " ".repeat(keep) + text.substring(i + 1)
                    }
                }
                else -> break
            }
        }
        return text.substring(i)
    }

    private data class Insertion(val lines: List<RawLine>, val touchedLines: List<Int>)

    private fun insertTextLines(source: SourceFile, index: Int, texts: List<String>): Insertion {
        require(index in 0..source.lines.size) { "insertion index out of range" }
        if (texts.isEmpty()) return Insertion(source.lines, emptyList())
        val dominant = source.dominantEol
        val lines = source.lines
        val out = ArrayList<RawLine>(lines.size + texts.size)
        val touched = ArrayList<Int>()
        if (index == lines.size) {
            out.addAll(lines)
            val noTrailingNewlineBefore = lines.isEmpty() || lines.last().eol.isEmpty()
            if (lines.isNotEmpty() && lines.last().eol.isEmpty()) {
                out[out.size - 1] = lines.last().copy(eol = dominant)
                touched.add(lines.size - 1)
            }
            for ((i, text) in texts.withIndex()) {
                val last = i == texts.lastIndex
                val eol = if (last && noTrailingNewlineBefore) "" else dominant
                out.add(RawLine(text, eol))
            }
            touched.add(index)
        } else {
            out.addAll(lines.subList(0, index))
            for (text in texts) out.add(RawLine(text, dominant))
            out.addAll(lines.subList(index, lines.size))
            touched.add(index)
        }
        return Insertion(out, touched)
    }

    private fun spliceMovedLines(
        remaining: List<RawLine>,
        insertionIndex: Int,
        movedIn: List<RawLine>,
        originalEndedWithNewline: Boolean,
        dominant: String,
    ): List<RawLine> {
        val out = ArrayList<RawLine>(remaining.size + movedIn.size)
        out.addAll(remaining)
        val moved = movedIn.toMutableList()
        if (moved.isEmpty()) return out
        if (insertionIndex < out.size) {
            // Now followed by another line: the last moved line needs a terminator.
            if (moved.last().eol.isEmpty()) moved[moved.size - 1] = moved.last().copy(eol = dominant)
        } else {
            // Appended at EOF: preserve the original final-newline state.
            if (originalEndedWithNewline) {
                if (moved.last().eol.isEmpty()) moved[moved.size - 1] = moved.last().copy(eol = dominant)
            } else {
                if (moved.last().eol.isNotEmpty()) moved[moved.size - 1] = moved.last().copy(eol = "")
            }
        }
        if (insertionIndex > 0 && out[insertionIndex - 1].eol.isEmpty()) {
            out[insertionIndex - 1] = out[insertionIndex - 1].copy(eol = dominant)
        }
        out.addAll(insertionIndex, moved)
        // Keep the original final-newline state of the document.
        if (out.isNotEmpty()) {
            val last = out.last()
            if (originalEndedWithNewline && last.eol.isEmpty()) {
                out[out.size - 1] = last.copy(eol = dominant)
            } else if (!originalEndedWithNewline && last.eol.isNotEmpty()) {
                out[out.size - 1] = last.copy(eol = "")
            }
        }
        return out
    }

    private data class SiblingContext(val prev: ListItem?, val next: ListItem?)

    private fun siblingContext(doc: ParsedDocument, itemId: Int): SiblingContext? {
        val allItems = doc.allBlocks().filterIsInstance<ListItem>()
        for (parent in allItems) {
            val idx = parent.children.indexOfFirst { it.id == itemId }
            if (idx >= 0) {
                return SiblingContext(parent.children.getOrNull(idx - 1), parent.children.getOrNull(idx + 1))
            }
        }
        val idx = doc.blocks.indexOfFirst { it.id == itemId }
        if (idx < 0) return null
        return SiblingContext(
            prev = doc.blocks.getOrNull(idx - 1) as? ListItem,
            next = doc.blocks.getOrNull(idx + 1) as? ListItem,
        )
    }

    private fun sectionIndexForLine(doc: ParsedDocument, line: Int): Int =
        doc.sections.indexOfFirst { line >= it.startLine && line <= it.endLine }
}
