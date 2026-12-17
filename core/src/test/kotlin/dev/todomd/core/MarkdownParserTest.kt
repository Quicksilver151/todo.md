package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    private fun parse(text: String): ParsedDocument = MarkdownParser.parse(text)
    private fun ParsedDocument.headings(): List<Heading> = allBlocks().filterIsInstance<Heading>()
    private fun ParsedDocument.tasks(): List<Task> = allBlocks().filterIsInstance<Task>()
    private fun ParsedDocument.bullets(): List<Bullet> = allBlocks().filterIsInstance<Bullet>()

    // ----- headings ---------------------------------------------------------------------

    @Test
    fun parsesAtxHeadingsWithRangesAndClosingHashes() {
        val text = listOf(
            "# Title",
            "## Two ##",
            "### > Collapsed",
            "   # Indented",
            "# >heading",
            "# \\> Escaped",
            "#",
            "##  >  Spaced   ###  ",
        ).joinToString("\n")
        val doc = parse(text)
        val h = doc.headings()
        assertEquals(8, h.size)

        assertEquals(1, h[0].level)
        assertEquals("Title", h[0].title)
        assertFalse(h[0].collapsed)
        assertEquals(TextRange(2, 7), h[0].titleRange)
        assertEquals(TextRange(2, 7), h[0].rawTextRange)

        assertEquals(2, h[1].level)
        assertEquals("Two", h[1].title)
        assertEquals(TextRange(3, 6), h[1].titleRange)
        assertEquals(TextRange(3, 9), h[1].rawTextRange)
        assertFalse(h[1].collapsed)

        assertEquals(3, h[2].level)
        assertTrue(h[2].collapsed)
        assertEquals("Collapsed", h[2].title)
        assertEquals(TextRange(6, 15), h[2].titleRange)
        assertEquals(TextRange(6, 15), h[2].rawTextRange)

        assertEquals(1, h[3].level)
        assertEquals("Indented", h[3].title)
        assertEquals(TextRange(5, 13), h[3].titleRange)

        // `>` without following whitespace/EOL is not a collapse flag.
        assertEquals(1, h[4].level)
        assertFalse(h[4].collapsed)
        assertEquals(">heading", h[4].title)
        assertEquals(TextRange(2, 10), h[4].titleRange)

        // Escaped `>` is literal title text.
        assertFalse(h[5].collapsed)
        assertEquals("\\> Escaped", h[5].title)
        assertEquals(TextRange(2, 12), h[5].titleRange)

        // Empty heading.
        assertEquals(1, h[6].level)
        assertEquals("", h[6].title)
        assertEquals(TextRange(1, 1), h[6].titleRange)
        assertEquals(TextRange(1, 1), h[6].rawTextRange)

        // Collapse flag with extra whitespace + closing hashes.
        assertEquals(2, h[7].level)
        assertTrue(h[7].collapsed)
        assertEquals("Spaced", h[7].title)
        assertEquals(TextRange(7, 13), h[7].titleRange)
        assertEquals(TextRange(7, 21), h[7].rawTextRange)

        // Ranges really point into the original line.
        for (heading in h) {
            val line = doc.source.lines[heading.startLine].text
            assertEquals(heading.title, heading.titleRange.substring(line))
            assertEquals(line.substring(heading.rawTextRange.start, heading.rawTextRange.end), heading.rawTextRange.substring(line))
            assertTrue(heading.titleRange.start >= heading.rawTextRange.start)
            assertTrue(heading.titleRange.end <= heading.rawTextRange.end)
        }
    }

    @Test
    fun headingLikeLinesThatAreNotHeadingsAreProse() {
        val doc = parse("#NotHeading\n####### Seven\n    # TooIndented\n#tag")
        assertTrue(doc.headings().isEmpty())
        assertEquals(1, doc.blocks.size)
        val prose = doc.blocks.single() as Prose
        assertEquals(0, prose.startLine)
        assertEquals(3, prose.endLine)
        assertEquals("#NotHeading", prose.lines[0])
        assertEquals("    # TooIndented", prose.lines[2])
    }

    @Test
    fun headingDoesNotAllowHashWithoutSpace() {
        val doc = parse("#\tTabbed title\n##\n")
        val h = doc.headings()
        assertEquals(2, h.size)
        assertEquals("Tabbed title", h[0].title)
        assertEquals(TextRange(2, 14), h[0].titleRange)
        assertEquals("", h[1].title)
        assertEquals(TextRange(2, 2), h[1].titleRange)
    }

    // ----- tasks and bullets ------------------------------------------------------------

    @Test
    fun parsesAllTaskStatesAndMarkers() {
        val lines = listOf(
            "- [ ] one",
            "* [x] two",
            "+ [X] three",
            "1. [/] four",
            "2) [>] five",
            "- [<] six",
            "- [-] seven",
            "- [?] eight",
            "- [!] nine",
            "- [*] ten",
            "- [\"] eleven",
            "- [l] twelve",
            "- [b] thirteen",
            "- [i] fourteen",
            "- [S] fifteen",
            "- [I] sixteen",
            "- [p] seventeen",
            "- [c] eighteen",
            "- [f] nineteen",
            "- [k] twenty",
            "- [w] twentyone",
            "- [u] twentytwo",
            "- [d] twentythree",
        )
        val text = lines.joinToString("\n")
        val doc = parse(text)
        val tasks = doc.tasks()
        assertEquals(23, tasks.size)

        val expectedStates = listOf(
            ' ', 'x', 'X', '/', '>', '<', '-', '?', '!', '*', '"',
            'l', 'b', 'i', 'S', 'I', 'p', 'c', 'f', 'k', 'w', 'u', 'd',
        )
        assertEquals(expectedStates, tasks.map { it.state })
        val expectedKinds = listOf(
            TaskStateKind.UNCHECKED, TaskStateKind.CHECKED, TaskStateKind.CHECKED,
            TaskStateKind.IN_PROGRESS, TaskStateKind.FORWARDED, TaskStateKind.SCHEDULED,
            TaskStateKind.CANCELLED, TaskStateKind.QUESTION, TaskStateKind.IMPORTANT,
            TaskStateKind.STAR, TaskStateKind.QUOTE, TaskStateKind.LOCATION,
            TaskStateKind.BOOKMARK, TaskStateKind.INFO, TaskStateKind.SAVED,
            TaskStateKind.IDEA, TaskStateKind.THUMBS_UP, TaskStateKind.THUMBS_DOWN,
            TaskStateKind.FLAG, TaskStateKind.KEY, TaskStateKind.WIN, TaskStateKind.UP,
            TaskStateKind.DOWN,
        )
        for ((task, kind) in tasks.zip(expectedKinds)) {
            assertEquals(kind, task.stateKind)
            assertEquals(0, task.depth)
            val line = doc.source.lines[task.startLine].text
            assertEquals("[${task.state}]", task.checkboxRange.substring(line))
            assertEquals(task.state.toString(), task.stateRange.substring(line))
            assertEquals(line.substring(task.textRange.start, task.textRange.end), task.textRange.substring(line))
            assertEquals(task.text, task.textRange.substring(line))
        }

        // First line: "- [ ] one"
        val first = tasks[0]
        assertEquals(TextRange(2, 5), first.checkboxRange)
        assertEquals(TextRange(3, 4), first.stateRange)
        assertEquals(TextRange(6, 9), first.textRange)
        assertEquals("one", first.text)
        assertEquals(ListMarker("-", ListMarkerKind.DASH), first.listMarker)
        assertEquals(0, first.markerColumn)
        assertEquals(2, first.contentColumn)
        assertFalse(first.isChecked)

        assertEquals(ListMarker("*", ListMarkerKind.STAR), tasks[1].listMarker)
        assertEquals(ListMarker("+", ListMarkerKind.PLUS), tasks[2].listMarker)
        assertEquals(ListMarker("1.", ListMarkerKind.ORDERED_DOT), tasks[3].listMarker)
        assertEquals(3, tasks[3].contentColumn)
        assertEquals(TextRange(3, 6), tasks[3].checkboxRange)
        assertEquals("four", tasks[3].text)
        assertEquals(ListMarker("2)", ListMarkerKind.ORDERED_PAREN), tasks[4].listMarker)
        assertEquals(3, tasks[4].contentColumn)
        assertEquals("five", tasks[4].text)
        assertTrue(tasks[1].isChecked)
        assertTrue(tasks[2].isChecked)
    }

    @Test
    fun checkboxMustUseAValidStateAndBeFollowedByWhitespaceOrEol() {
        val doc = parse(
            listOf(
                "- [q] not a task",
                "- [ ]no space",
                "- [] empty",
                "- [ ] ",
                "- [x]",
                "-\t[ ] tabbed",
                "- [ ]  spaced   ",
            ).joinToString("\n"),
        )
        assertEquals(4, doc.tasks().size)
        assertEquals(3, doc.bullets().size)

        assertEquals("[q] not a task", doc.bullets()[0].text)
        assertEquals("[ ]no space", doc.bullets()[1].text)
        assertEquals("[] empty", doc.bullets()[2].text)

        val tasks = doc.tasks()
        assertEquals(listOf(" ", "x", " ", " "), tasks.map { it.state.toString() })
        // "- [ ] " -> empty text, textRange at end of line.
        assertEquals("", tasks[0].text)
        assertEquals(TextRange(6, 6), tasks[0].textRange)
        // "- [x]"
        assertEquals("", tasks[1].text)
        assertEquals(TextRange(5, 5), tasks[1].textRange)
        // "-\t[ ] tabbed"
        assertEquals("tabbed", tasks[2].text)
        assertEquals(TextRange(2, 5), tasks[2].checkboxRange)
        assertEquals(TextRange(3, 4), tasks[2].stateRange)
        assertEquals(5, tasks[2].contentColumn)
        assertEquals(0, tasks[2].markerColumn)
        // "- [ ]  spaced   "
        assertEquals("spaced   ", tasks[3].text)
    }

    @Test
    fun plainBulletsWithoutCheckboxes() {
        val doc = parse("- plain\n+ plus\n* star\n7. ordered\n8) paren\n-\n- ")
        val bullets = doc.bullets()
        assertEquals(6, bullets.size)
        assertEquals(listOf("plain", "plus", "star", "ordered", "paren"), bullets.take(5).map { it.text })
        assertEquals(
            listOf(
                ListMarkerKind.DASH, ListMarkerKind.PLUS, ListMarkerKind.STAR,
                ListMarkerKind.ORDERED_DOT, ListMarkerKind.ORDERED_PAREN, ListMarkerKind.DASH,
            ),
            bullets.map { it.listMarker.kind },
        )
        assertEquals("", bullets[5].text)
        // "-" alone is not a list item (no whitespace after marker) -> prose.
        assertTrue(bullets.none { it.text == "-" })
    }

    @Test
    fun nestingByIndentationAndPreOrderIds() {
        val text = listOf(
            "- [ ] parent",
            "  - [ ] child",
            "    continuation line",
            "    - [x] grandchild",
            "  - [?] second child",
            "- [ ] sibling",
        ).joinToString("\n")
        val doc = parse(text)
        assertEquals(2, doc.blocks.size)
        val parent = doc.blocks[0] as Task
        val sibling = doc.blocks[1] as Task
        assertEquals("parent", parent.text)
        assertEquals("sibling", sibling.text)

        val child = parent.children[0] as Task
        val grandchild = child.children[0] as Task
        val secondChild = parent.children[1] as Task
        assertEquals("child", child.text)
        assertEquals("grandchild", grandchild.text)
        assertEquals("second child", secondChild.text)

        assertEquals(listOf(0, 1, 2, 1, 0), listOf(parent.depth, child.depth, grandchild.depth, secondChild.depth, sibling.depth))
        assertEquals(0, parent.id)
        assertEquals(1, child.id)
        assertEquals(2, grandchild.id)
        assertEquals(3, secondChild.id)
        assertEquals(4, sibling.id)
        assertEquals(listOf(0, 1, 2, 3, 4), doc.allBlocks().map { it.id })
        assertEquals(grandchild, doc.block(2))
        assertEquals(listOf(0, 1, 2, 3, 4), doc.allBlocks().map { it.id })
        assertEquals(doc.allBlocks().size, doc.allBlocks().map { it.id }.toSet().size)

        // Continuation belongs to the child (deepest item with markerColumn < indent 4).
        assertEquals(1, child.continuationLines.size)
        assertEquals(2, child.continuationLines[0].line)
        assertEquals("    continuation line", child.continuationLines[0].text)
        assertEquals(4, child.continuationLines[0].indentColumns)
        assertTrue(parent.continuationLines.isEmpty())

        // Subtree line ranges.
        assertEquals(0, parent.startLine)
        assertEquals(4, parent.endLine)
        assertEquals(1, child.startLine)
        assertEquals(3, child.endLine)
        assertEquals(3, grandchild.startLine)
        assertEquals(3, grandchild.endLine)
        assertEquals(4, secondChild.startLine)
        assertEquals(4, secondChild.endLine)
        assertEquals(5, sibling.startLine)
        assertEquals(5, sibling.endLine)
    }

    @Test
    fun tabsCountAsFourColumnsForNestingOnly() {
        val text = "- [ ] a\n\t- [ ] b\n\t\tcontinuation\n- [ ] c"
        val doc = parse(text)
        val a = doc.blocks[0] as Task
        val b = a.children.single() as Task
        assertEquals(4, b.markerColumn)
        assertEquals(1, b.depth)
        assertEquals(1, b.continuationLines.size)
        assertEquals("\t\tcontinuation", b.continuationLines[0].text)
        assertEquals(8, b.continuationLines[0].indentColumns)
        assertEquals(0, (doc.blocks[1] as Task).depth)
        // Raw source unchanged.
        assertEquals(text, doc.source.render())
    }

    @Test
    fun blankLinesInsideListAreTolerated() {
        val text = listOf(
            "- [ ] a",
            "",
            "  continuation after blank",
            "",
            "- [ ] b",
        ).joinToString("\n")
        val doc = parse(text)
        assertEquals(2, doc.blocks.size)
        val a = doc.blocks[0] as Task
        val b = doc.blocks[1] as Task
        assertEquals("a", a.text)
        assertEquals("b", b.text)
        assertEquals(1, a.continuationLines.size)
        assertEquals(2, a.continuationLines[0].line)
        assertEquals(2, a.endLine) // spans the blank line up to the continuation
        assertEquals(4, b.startLine)
        assertEquals(4, b.endLine)
    }

    @Test
    fun continuationJoinsDeepestEligibleItem() {
        // Continuation at indent 2 with a child at markerColumn 2: not deeper than child,
        // so it belongs to the parent (markerColumn 0).
        val text = listOf(
            "- [ ] parent",
            "  - [ ] child",
            "  parent continuation",
            "  another parent line",
        ).joinToString("\n")
        val doc = parse(text)
        val parent = doc.blocks.single() as Task
        val child = parent.children.single() as Task
        assertTrue(child.continuationLines.isEmpty())
        assertEquals(listOf(2, 3), parent.continuationLines.map { it.line })
        assertEquals(3, parent.endLine)
        assertEquals(1, child.endLine)
    }

    @Test
    fun nonIndentedLineEndsListAndStartsProse() {
        val doc = parse("- [ ] a\nplain prose\n- [ ] b")
        assertEquals(3, doc.blocks.size)
        val a = doc.blocks[0] as Task
        val prose = doc.blocks[1] as Prose
        val b = doc.blocks[2] as Task
        assertEquals(0, a.endLine)
        assertEquals(listOf("plain prose"), prose.lines)
        assertEquals(0, b.depth)
        assertTrue(b !in a.children)
    }

    @Test
    fun proseGroupsConsecutiveLinesAndSplitsOnBlankLines() {
        val doc = parse("one\ntwo\n\nthree\n\n\nfour")
        val prose = doc.blocks.filterIsInstance<Prose>()
        assertEquals(3, prose.size)
        assertEquals(listOf("one", "two"), prose[0].lines)
        assertEquals(0, prose[0].startLine)
        assertEquals(1, prose[0].endLine)
        assertEquals(listOf("three"), prose[1].lines)
        assertEquals(3, prose[1].startLine)
        assertEquals(listOf("four"), prose[2].lines)
        assertEquals(6, prose[2].startLine)
    }

    // ----- fences -----------------------------------------------------------------------

    @Test
    fun fencedCodeIsOpaque() {
        val text = listOf(
            "before",
            "```kotlin",
            "# Not a heading",
            "- [ ] not a task inside fence",
            "```",
            "between",
            "~~~md",
            "- [ ] not a task either",
            "### Nope",
            "~~~",
            "after",
        ).joinToString("\n")
        val doc = parse(text)
        assertTrue(doc.headings().isEmpty())
        assertTrue(doc.tasks().isEmpty())
        assertEquals(5, doc.blocks.size)

        assertEquals(listOf("before"), (doc.blocks[0] as Prose).lines)
        val fence1 = doc.blocks[1] as CodeFence
        assertEquals(1, fence1.startLine)
        assertEquals(4, fence1.endLine)
        assertEquals('`', fence1.fenceChar)
        assertEquals(3, fence1.fenceLength)
        assertEquals("kotlin", fence1.info)
        assertTrue(fence1.closed)

        assertEquals(listOf("between"), (doc.blocks[2] as Prose).lines)

        val fence2 = doc.blocks[3] as CodeFence
        assertEquals(6, fence2.startLine)
        assertEquals(9, fence2.endLine)
        assertEquals('~', fence2.fenceChar)
        assertEquals("md", fence2.info)
        assertTrue(fence2.closed)

        assertEquals(listOf("after"), (doc.blocks[4] as Prose).lines)
    }

    @Test
    fun unclosedFenceRunsToEof() {
        val doc = parse("- [ ] task\n```\ncode\n- [ ] inside")
        assertEquals(2, doc.blocks.size)
        assertEquals("task", (doc.blocks[0] as Task).text)
        val fence = doc.blocks[1] as CodeFence
        assertEquals(1, fence.startLine)
        assertEquals(3, fence.endLine)
        assertFalse(fence.closed)
        assertEquals(1, doc.tasks().size)
    }

    @Test
    fun closingFenceMustMatchCharacterAndLength() {
        val text = listOf(
            "````",
            "```",
            "- [ ] still inside",
            "````",
            "- [ ] outside",
        ).joinToString("\n")
        val doc = parse(text)
        val fence = doc.blocks[0] as CodeFence
        assertEquals(0, fence.startLine)
        assertEquals(3, fence.endLine)
        assertEquals(4, fence.fenceLength)
        assertTrue(fence.closed)
        assertEquals("outside", (doc.blocks[1] as Task).text)
    }

    @Test
    fun fenceOpeningRules() {
        // Backtick fence info strings cannot contain backticks -> not a fence.
        val inline = parse("```foo`bar\n- [ ] task")
        assertTrue(inline.blocks.none { it is CodeFence })
        assertEquals(1, inline.tasks().size)

        // Tilde fence info may contain backticks.
        val tilde = parse("~~~ foo`bar\n- [ ] hidden\n~~~")
        val fence = tilde.blocks.single() as CodeFence
        assertEquals("foo`bar", fence.info)
        assertTrue(tilde.tasks().isEmpty())

        // Up to 3 leading spaces are allowed for fences.
        val indented = parse("   ```\n- [ ] hidden\n   ```\n- [ ] shown")
        assertTrue(indented.blocks[0] is CodeFence)
        assertEquals("shown", indented.tasks().single().text)

        // A closing line with extra text does not close the fence.
        val trailing = parse("```\n``` not yet\n- [ ] inside\n```")
        val f = trailing.blocks.single() as CodeFence
        assertTrue(f.closed)
        assertEquals(3, f.endLine)
    }

    // ----- comments ---------------------------------------------------------------------

    @Test
    fun htmlCommentsAreOpaque() {
        val text = listOf(
            "<!--",
            "- [ ] hidden",
            "# Hidden heading",
            "-->",
            "- [ ] visible",
            "<!-- single line -->",
            "- [ ] task <!-- inline comment -->",
            "<!--",
            "- [x] hidden too",
        ).joinToString("\n")
        val doc = parse(text)
        val comments = doc.allBlocks().filterIsInstance<Comment>()
        assertEquals(2, comments.size)
        assertEquals(0, comments[0].startLine)
        assertEquals(3, comments[0].endLine)
        assertEquals(7, comments[1].startLine)
        assertEquals(8, comments[1].endLine)

        assertEquals(listOf("visible", "task <!-- inline comment -->"), doc.tasks().map { it.text })
        assertTrue(doc.headings().isEmpty())
        // The single-line comment line stays a plain prose block.
        assertEquals(listOf("<!-- single line -->"), doc.blocks.filterIsInstance<Prose>().single().lines)
    }

    @Test
    fun closedSingleLineCommentDoesNotSwallowTask() {
        val doc = parse("<!-- note -->\n- [ ] visible")
        assertEquals(2, doc.blocks.size)
        assertTrue(doc.blocks[0] is Prose)
        assertEquals("visible", doc.tasks().single().text)
    }

    // ----- sections & pre-order IDs -----------------------------------------------------

    @Test
    fun sectionsPartitionLinesAtEveryHeading() {
        val text = listOf(
            "preamble line",
            "# One",
            "text one",
            "- [ ] a",
            "## Two",
            "- [ ] b",
            "# Three",
            "tail",
        ).joinToString("\n")
        val doc = parse(text)
        assertEquals(4, doc.sections.size)

        val root = doc.sections[0]
        assertEquals(0, root.index)
        assertEquals(null, root.headingId)
        assertEquals(null, root.headingLevel)
        assertEquals(0, root.startLine)
        assertEquals(0, root.endLine)
        val blocks = doc.blocks
        assertEquals(1, root.blockIds.size)
        assertTrue(doc.block(root.blockIds[0]) is Prose)

        val one = doc.sections[1]
        assertEquals(1, one.index)
        assertEquals((blocks[1] as Heading).id, one.headingId)
        assertEquals(1, one.headingLevel)
        assertEquals(1, one.startLine)
        assertEquals(3, one.endLine)
        assertEquals(2, one.blockIds.size)
        assertEquals(listOf("text one"), (doc.block(one.blockIds[0]) as Prose).lines)
        assertEquals("a", (doc.block(one.blockIds[1]) as Task).text)

        val two = doc.sections[2]
        assertEquals(2, two.index)
        assertEquals(2, two.headingLevel)
        assertEquals(4, two.startLine)
        assertEquals(5, two.endLine)
        assertEquals(1, two.blockIds.size)
        assertEquals("b", (doc.block(two.blockIds.single()) as Task).text)

        val three = doc.sections[3]
        assertEquals(3, three.index)
        assertEquals(1, three.headingLevel)
        assertEquals(6, three.startLine)
        assertEquals(7, three.endLine)
        assertEquals(listOf("tail"), (doc.block(three.blockIds.single()) as Prose).lines)
    }

    @Test
    fun sectionEdgeCases() {
        // Heading on the very first line: root section is empty with endLine -1.
        val leading = parse("# Title\n- [ ] a")
        assertEquals(2, leading.sections.size)
        val root = leading.sections[0]
        assertEquals(null, root.headingId)
        assertEquals(0, root.startLine)
        assertEquals(-1, root.endLine)
        assertTrue(root.blockIds.isEmpty())
        assertEquals(1, leading.sections[1].headingLevel)
        assertEquals(0, leading.sections[1].startLine)
        assertEquals(1, leading.sections[1].endLine)

        // No headings -> a single root section.
        val plain = parse("a\n\nb")
        assertEquals(1, plain.sections.size)
        assertEquals(null, plain.sections[0].headingId)
        assertEquals(0, plain.sections[0].startLine)
        assertEquals(2, plain.sections[0].endLine)
        assertEquals(2, plain.sections[0].blockIds.size)

        // Empty file.
        val empty = parse("")
        assertTrue(empty.blocks.isEmpty())
        assertEquals(1, empty.sections.size)
        assertEquals(0, empty.sections[0].startLine)
        assertEquals(-1, empty.sections[0].endLine)
        assertTrue(empty.sections[0].blockIds.isEmpty())
        assertEquals('x', empty.dominantCheckedChar)

        // Empty heading-only document has one heading section.
        val headingOnly = parse("# Only")
        assertEquals(2, headingOnly.sections.size)
        assertEquals(0, headingOnly.sections[1].startLine)
        assertEquals(0, headingOnly.sections[1].endLine)
        assertTrue(headingOnly.sections[1].blockIds.isEmpty())
    }

    @Test
    fun idsArePreOrderAndLookupWorks() {
        val doc = parse("# H\n- [ ] a\n  - [ ] b\nprose\n- plain\n")
        val all = doc.allBlocks()
        assertEquals((0 until all.size).toList(), all.map { it.id })
        for (block in all) assertEquals(block, doc.block(block.id))
        assertEquals(null, doc.block(999))
    }

    // ----- collapse / visible blocks ----------------------------------------------------

    @Test
    fun collapseHidesUntilNextHeadingOfSameOrHigherLevel() {
        val base = listOf(
            "# A",
            "- [ ] a1",
            "## B",
            "- [ ] b1",
            "### C",
            "- [ ] c1",
            "# D",
            "- [ ] d1",
            "## E",
            "- [ ] e1",
        )
        val allIds = parse(base.joinToString("\n")).allBlocks().map { it.id }
        assertEquals((0 until 10).toList(), allIds)

        // Collapse B (level 2): hides its content, the deeper H3 and its task, until H1 D.
        val collapseB = base.toMutableList().also { it[2] = "## > B" }.joinToString("\n")
        val docB = parse(collapseB)
        assertEquals(listOf(0, 1, 2, 6, 7, 8, 9), docB.visibleBlocks().map { it.id })
        // Hidden blocks still exist in the model.
        assertEquals(10, docB.allBlocks().size)
        assertEquals(5, docB.tasks().size)
        assertTrue(docB.isHidden(docB.block(3)!!))
        assertFalse(docB.isHidden(docB.block(2)!!))

        // Collapse A (level 1): hides everything until H1 D, including B and C.
        val collapseA = base.toMutableList().also { it[0] = "# > A" }.joinToString("\n")
        val docA = parse(collapseA)
        assertEquals(listOf(0, 6, 7, 8, 9), docA.visibleBlocks().map { it.id })

        // Collapse both: B is already hidden inside A.
        val both = base.toMutableList().also {
            it[0] = "# > A"
            it[2] = "## > B"
        }.joinToString("\n")
        assertEquals(listOf(0, 6, 7, 8, 9), parse(both).visibleBlocks().map { it.id })

        // Collapse E at EOF: hides only its trailing task.
        val collapseE = base.toMutableList().also { it[8] = "## > E" }.joinToString("\n")
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7, 8), parse(collapseE).visibleBlocks().map { it.id })
    }

    @Test
    fun nestedCollapseBoundaries() {
        val text = listOf(
            "# Top",
            "## Sub",
            "- [ ] under sub",
            "## > Collapsed sub",
            "- [ ] hidden 1",
            "### deeper",
            "- [ ] hidden 2",
            "## Next sub",
            "- [ ] visible again",
            "# Next top",
        ).joinToString("\n")
        val doc = parse(text)
        val visible = doc.visibleBlocks()
        assertTrue(visible.any { it is Heading && it.title == "Collapsed sub" })
        assertTrue(visible.any { it is Heading && it.title == "Next sub" })
        val visibleTexts = visible.filterIsInstance<Task>().map { it.text }
        assertEquals(listOf("under sub", "visible again"), visibleTexts)
    }

    @Test
    fun collapsedHeadingAtEofHidesRest() {
        val doc = parse("# A\n- [ ] a\n# > B\n- [ ] b\n- [ ] c")
        val visible = doc.visibleBlocks()
        assertEquals(3, visible.size)
        assertEquals("a", visible.filterIsInstance<Task>().single().text)
        assertEquals(listOf("a", "b", "c"), doc.tasks().map { it.text })
    }

    // ----- dominant checked casing ------------------------------------------------------

    @Test
    fun dominantCheckedCharFromParsedTasks() {
        assertEquals('X', parse("- [X] a\n- [X] b\n- [x] c").dominantCheckedChar)
        assertEquals('x', parse("- [x] a\n- [X] b").dominantCheckedChar) // tie -> x
        assertEquals('x', parse("- [ ] a\n- [/] b").dominantCheckedChar)
        // Checked tasks inside fences/comments do not count.
        assertEquals('x', parse("```\n- [X] fake\n- [X] fake\n```\n- [x] real").dominantCheckedChar)
        assertEquals('x', parse("<!--\n- [X] fake\n-->\n- [ ] real").dominantCheckedChar)
    }

    // ----- round-trip corpus ------------------------------------------------------------

    @Test
    fun corpusRoundTripsByteIdentically() {
        val fixtures = listOf(
            "",
            "\n",
            "# Title ##\r\n\r\nSome prose with trailing spaces   \r\n\tindented text\r\n",
            "\uFEFF# BOM title\n- [ ] a\n  - [x] b\n    continuation\n",
            "mixed\r\nline\nendings\r\nno final newline",
            "# > Collapsed heading\r\n- [ ] hidden\r\n# Next\r\n",
            "```kotlin\n- [X] not a task\n# not heading\n```\n> quote\n- [ ] task\n",
            "<!-- multi\nline\ncomment -->\n- [/] pending\n- [<] scheduled\n",
            "- [ ] parent\n\n  - [x] child\n    continuation line\n\n- [ ] sibling\n",
            "1. first\n2) second\n   lazy continuation\n- [\"quoted\"] ünïcödé 🌍\n",
            "- [ ]\r\n- [x] \r\n- [ ] \n-\t[?] tab\n\n\n\nprose\n",
            "Setext heading\n==============\n---\n***\n",
        )
        for (text in fixtures) {
            val source = SourceFile.fromText(text)
            val doc = MarkdownParser.parse(source)
            assertEquals(text, source.render())
            assertEquals(text, doc.source.render())
            assertTrue(text.toByteArray(Charsets.UTF_8).contentEquals(doc.source.toBytes()))

            // Every block's ranges point at existing lines and slices are consistent.
            val lines = doc.source.lines
            for (block in doc.allBlocks()) {
                assertTrue("startLine out of range", block.startLine in lines.indices || lines.isEmpty())
                if (!lines.isEmpty()) {
                    assertTrue(block.endLine in block.startLine until lines.size)
                }
                when (block) {
                    is Task -> {
                        val line = lines[block.startLine].text
                        assertEquals("[${block.state}]", block.checkboxRange.substring(line))
                        assertEquals(block.text, block.textRange.substring(line))
                    }
                    is Bullet -> {
                        val line = lines[block.startLine].text
                        assertEquals(block.text, block.textRange.substring(line))
                    }
                    is Heading -> {
                        val line = lines[block.startLine].text
                        assertEquals(block.title, block.titleRange.substring(line))
                    }
                    else -> {}
                }
            }
        }
    }

    @Test
    fun messyCorpusMixedLineEndingsKeepExactIdsAndContent() {
        val text = buildString {
            append("\uFEFF")
            append("# Groceries ##\r\n")
            append("\r\n")
            append("intro line with emoji 🛒\n")
            append("- [ ] milk\n")
            append("\t- [/] oat milk\n")
            append("\t  continuation of oat milk\r\n")
            append("- [X] eggs\n")
            append("- [?] bread <!-- inline note -->\n")
            append("\n")
            append("## > Collapsed section\n")
            append("- [-] hidden cancelled\n")
            append("```\n")
            append("- [ ] fence task\n")
            append("```\n")
            append("<!--\n")
            append("- [ ] comment task\n")
            append("-->\n")
            append("1. [*] numbered star\n")
            append("2) [<] numbered scheduled\n")
            append("last line no newline")
        }
        val doc = parse(text)
        assertEquals(text, doc.source.render())
        assertEquals('X', doc.dominantCheckedChar)
        // All tasks in the model include the ones hidden by the collapsed section; fence and
        // comment tasks are ignored.
        assertEquals(
            listOf(
                "milk", "oat milk", "eggs", "bread <!-- inline note -->",
                "hidden cancelled", "numbered star", "numbered scheduled",
            ),
            doc.tasks().map { it.text },
        )
        val milk = doc.tasks()[0]
        assertEquals("oat milk", (milk.children.single() as Task).text)
        assertEquals("bread <!-- inline note -->", doc.tasks()[3].text)
        // Collapsed section hides the cancelled task and the ordered tasks until EOF.
        assertEquals(
            listOf("milk", "oat milk", "eggs", "bread <!-- inline note -->"),
            doc.visibleBlocks().filterIsInstance<Task>().map { it.text },
        )
        val collapsed = doc.headings().single { it.title == "Collapsed section" }
        assertTrue(collapsed.collapsed)
        val numbered = doc.blocks.filterIsInstance<Task>().filter { it.text.startsWith("numbered") }
        assertEquals(listOf("numbered star", "numbered scheduled"), numbered.map { it.text })
        assertTrue(doc.isHidden(numbered[0]))
    }
}
