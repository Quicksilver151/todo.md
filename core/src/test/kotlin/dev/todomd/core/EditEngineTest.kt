package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditEngineTest {
    private fun parse(text: String): ParsedDocument = MarkdownParser.parse(text)

    private fun EditResult.ok(): EditResult.Success =
        this as? EditResult.Success ?: throw AssertionError("Expected success but was $this")

    private fun EditResult.err(): EditResult.Failure =
        this as? EditResult.Failure ?: throw AssertionError("Expected failure but was $this")

    private fun ParsedDocument.task(text: String): Task =
        allBlocks().filterIsInstance<Task>().first { it.text == text }

    private fun ParsedDocument.tasks(): List<Task> = allBlocks().filterIsInstance<Task>()

    private fun ParsedDocument.heading(title: String): Heading =
        allBlocks().filterIsInstance<Heading>().first { it.title == title }

    private fun ParsedDocument.headings(): List<Heading> = allBlocks().filterIsInstance<Heading>()

    private fun ParsedDocument.bullet(text: String): Bullet =
        allBlocks().filterIsInstance<Bullet>().first { it.text == text }

    private fun EditEngineTest.assertEqualText(expected: String, actual: String) =
        assertEquals(expected.replace("\n", "\\n"), actual.replace("\n", "\\n"))

    // ----- setState / toggle ------------------------------------------------------------

    @Test
    fun setStateReplacesOnlyTheStateCharacter() {
        val text = "# H\r\n- [ ] alpha\r\n- [x] beta\r\n  - [?] gamma\r\nend\r\n"
        val doc = parse(text)
        val alpha = doc.task("alpha")

        val r1 = EditEngine.setState(doc, alpha.id, 'X').ok()
        assertEquals("# H\r\n- [X] alpha\r\n- [x] beta\r\n  - [?] gamma\r\nend\r\n", r1.after.render())
        assertEquals(listOf(1), r1.touchedLines)
        assertEquals(listOf(TextRange(3, 4)), r1.touchedRanges)
        assertEquals('X', r1.document.task("alpha").state)
        // Original snapshot untouched.
        assertEquals(text, doc.source.render())

        val beta = doc.task("beta")
        val r2 = EditEngine.setState(doc, beta.id, ' ').ok()
        assertEquals("# H\r\n- [ ] alpha\r\n- [ ] beta\r\n  - [?] gamma\r\nend\r\n", r2.after.render())
        assertEquals(listOf(TextRange(3, 4)), r2.touchedRanges)

        val gamma = doc.task("gamma")
        val r3 = EditEngine.setState(doc, gamma.id, '/').ok()
        assertEquals("# H\r\n- [ ] alpha\r\n- [x] beta\r\n  - [/] gamma\r\nend\r\n", r3.after.render())
        assertEquals(listOf(TextRange(5, 6)), r3.touchedRanges)
        // CRLF preserved everywhere.
        assertTrue(r3.after.lines.all { it.eol == "\r\n" })
    }

    @Test
    fun setStateValidationAndErrors() {
        val doc = parse("# H\n- [ ] alpha\n")
        val alpha = doc.task("alpha")
        assertEquals(EditFailure.INVALID_STATE, EditEngine.setState(doc, alpha.id, 'q').err().reason)
        assertEquals(EditFailure.INVALID_STATE, EditEngine.setState(doc, alpha.id, '\n').err().reason)
        assertEquals(EditFailure.NO_CHANGE, EditEngine.setState(doc, alpha.id, ' ').err().reason)
        assertEquals(EditFailure.WRONG_BLOCK_TYPE, EditEngine.setState(doc, doc.blocks[0].id, 'x').err().reason)
        assertEquals(EditFailure.BLOCK_NOT_FOUND, EditEngine.setState(doc, 999, 'x').err().reason)
    }

    @Test
    fun setStateAcceptsAll23Spellings() {
        val doc = parse("- [ ] task")
        val id = doc.task("task").id
        for (kind in TaskStates.all) {
            for (c in kind.chars) {
                val out = EditEngine.setState(doc, id, c)
                if (c == ' ') {
                    assertEquals(EditFailure.NO_CHANGE, out.err().reason)
                } else {
                    assertEquals("- [$c] task", out.ok().after.render())
                }
            }
        }
    }

    @Test
    fun toggleRules() {
        val text = "# T\n- [ ] a\n- [x] b\n- [X] c\n- [/] d\n- [-] e\n"
        val doc = parse(text)
        // Lowercase and uppercase x counts tie -> dominant is x.
        assertEquals('x', doc.dominantCheckedChar)
        assertEquals("- [x] a", toggleLine(doc, "a"))
        assertEquals("- [ ] b", toggleLine(doc, "b"))
        assertEquals("- [ ] c", toggleLine(doc, "c"))
        assertEquals("- [x] d", toggleLine(doc, "d")) // custom state -> checked
        assertEquals("- [x] e", toggleLine(doc, "e")) // cancelled -> checked

        val upper = parse("- [X] one\n- [X] two\n- [ ] three\n")
        assertEquals('X', upper.dominantCheckedChar)
        assertEquals("- [X] three", toggleLine(upper, "three"))

        val none = parse("- [ ] one\n- [/] two\n")
        assertEquals('x', none.dominantCheckedChar)
        assertEquals("- [x] one", toggleLine(none, "one"))
    }

    private fun toggleLine(doc: ParsedDocument, text: String): String {
        val task = doc.task(text)
        val r = EditEngine.toggle(doc, task.id).ok()
        return r.document.task(text).let { t ->
            r.after.lines[t.startLine].text
        }.also {
            assertEquals(listOf(task.startLine), r.touchedLines)
            assertEquals(listOf(task.stateRange), r.touchedRanges)
        }
    }

    @Test
    fun toggleTwiceIsIdentityForUncheckedAndChecked() {
        val docs = listOf(
            parse("- [ ] a\n- [x] b\n- [x] c\n"),
            parse("# H\r\n- [ ] a\r\n  - [x] b\r\n- [x] c\r\n"),
            parse("- [ ] a\n- [X] b\n- [X] c\n"),
            parse("- [ ] a\n- [ ] b\n- [ ] c\n"),
        )
        for (doc in docs) {
            val original = doc.source.render()
            val standard = doc.allBlocks().filterIsInstance<Task>().filter { it.state == ' ' || it.isChecked }
            for (task in standard) {
                val text = task.text
                val once = EditEngine.toggle(doc, task.id).ok()
                val again = EditEngine.toggle(once.document, once.document.task(text).id).ok()
                assertFalse(once.after.render() == original)
                assertEqualText(original, again.after.render())
            }
        }
    }

    // ----- setItemText ------------------------------------------------------------------

    @Test
    fun setItemTextReplacesOnlyChangedTextRange() {
        val doc = parse("- [ ] hello world\n- [x] keep  \n- plain bullet here\n  - [?] nested\n")
        val r = EditEngine.setItemText(doc, doc.task("hello world").id, "hello there").ok()
        assertEquals("- [ ] hello there\n- [x] keep  \n- plain bullet here\n  - [?] nested\n", r.after.render())
        assertEquals(listOf(0), r.touchedLines)
        assertEquals(listOf(TextRange(12, 17)), r.touchedRanges) // "world" -> "there"

        val r2 = EditEngine.setItemText(doc, doc.task("keep  ").id, "keep").ok()
        assertEquals("- [ ] hello world\n- [x] keep\n- plain bullet here\n  - [?] nested\n", r2.after.render())
        assertEquals(listOf(1), r2.touchedLines)
        assertEquals(listOf(TextRange(10, 12)), r2.touchedRanges) // trailing spaces removed

        val r3 = EditEngine.setItemText(doc, doc.task("hello world").id, "hello wonderful world").ok()
        assertEquals("- [ ] hello wonderful world", r3.after.lines[0].text)
        assertEquals("- [ ] hello world", doc.source.lines[0].text)
        assertEquals(listOf(TextRange(14, 14)), r3.touchedRanges) // pure insertion inside the text

        val bullet = doc.bullet("plain bullet here")
        val r4 = EditEngine.setItemText(doc, bullet.id, "plain bullet there").ok()
        assertEquals("- [ ] hello world\n- [x] keep  \n- plain bullet there\n  - [?] nested\n", r4.after.render())
        assertEquals(listOf(2), r4.touchedLines)
        assertEquals(listOf(TextRange(15, 15)), r4.touchedRanges) // inserts "t" inside "here" -> "there"

        val r5 = EditEngine.setItemText(doc, doc.task("nested").id, "nest").ok()
        assertEquals("  - [?] nest", r5.after.lines[3].text)
        assertEquals(listOf(TextRange(12, 14)), r5.touchedRanges) // "ed" removed
    }

    @Test
    fun setItemTextCanClearTextAndKeepsSeparators() {
        val doc = parse("- [ ] hello world")
        val r = EditEngine.setItemText(doc, doc.task("hello world").id, "").ok()
        assertEquals("- [ ] ", r.after.render())
        assertEquals(listOf(TextRange(6, 17)), r.touchedRanges)

        val emptyDoc = parse("- [ ]")
        val r2 = EditEngine.setItemText(emptyDoc, emptyDoc.task("").id, "new").ok()
        assertEquals("- [ ] new", r2.after.render())
        assertEquals(listOf(TextRange(5, 5)), r2.touchedRanges)
    }

    @Test
    fun setItemTextValidation() {
        val doc = parse("# H\n- [ ] a\n- plain\n")
        val task = doc.task("a")
        assertEquals(EditFailure.INVALID_TEXT, EditEngine.setItemText(doc, task.id, "x\ny").err().reason)
        assertEquals(EditFailure.INVALID_TEXT, EditEngine.setItemText(doc, task.id, "x\ry").err().reason)
        assertEquals(EditFailure.NO_CHANGE, EditEngine.setItemText(doc, task.id, "a").err().reason)
        assertEquals(EditFailure.WRONG_BLOCK_TYPE, EditEngine.setItemText(doc, doc.blocks[0].id, "x").err().reason)
        assertEquals(EditFailure.BLOCK_NOT_FOUND, EditEngine.setItemText(doc, 999, "x").err().reason)
    }

    // ----- addTask ----------------------------------------------------------------------

    @Test
    fun addTaskAppendsAtDocumentEnd() {
        val doc = parse("# H\n- [ ] a\n")
        val r = EditEngine.addTask(doc, null, "b").ok()
        assertEquals("# H\n- [ ] a\n- [ ] b\n", r.after.render())
        assertTrue(r.touchedLines.contains(2))

        // Preserves absence of final newline.
        val noNewline = parse("# H\n- [ ] a")
        val r2 = EditEngine.addTask(noNewline, null, "b", 'X').ok()
        assertEquals("# H\n- [ ] a\n- [X] b", r2.after.render())

        // Empty document.
        val empty = parse("")
        val r3 = EditEngine.addTask(empty, null, "first", '/').ok()
        assertEquals("- [/] first", r3.after.render())

        // CRLF document uses dominant CRLF.
        val crlf = parse("# H\r\n- [ ] a\r\n")
        val r4 = EditEngine.addTask(crlf, null, "b").ok()
        assertEquals("# H\r\n- [ ] a\r\n- [ ] b\r\n", r4.after.render())
    }

    @Test
    fun addTaskAsNextSiblingCopiesIndentAndMarker() {
        val doc = parse("- [ ] a\n- [ ] b\n")
        val r = EditEngine.addTask(doc, doc.task("a").id, "x").ok()
        assertEquals("- [ ] a\n- [ ] x\n- [ ] b\n", r.after.render())
        // Sibling not child.
        assertEquals(0, r.document.task("x").depth)
        assertEquals(listOf("a", "x", "b"), r.document.blocks.filterIsInstance<Task>().map { it.text })

        // Ordered marker increments; original bytes unchanged.
        val ordered = parse("1. [ ] one\n2. [x] two\n")
        val r2 = EditEngine.addTask(ordered, ordered.task("one").id, "between", 'x').ok()
        assertEquals("1. [ ] one\n2. [x] between\n2. [x] two\n", r2.after.render())
        assertEquals(ListMarkerKind.ORDERED_DOT, r2.document.task("between").listMarker.kind)

        val paren = parse("3) [ ] three\n")
        val r3 = EditEngine.addTask(paren, paren.task("three").id, "four").ok()
        assertEquals("3) [ ] three\n4) [ ] four\n", r3.after.render())

        val star = parse("* [?] star\n")
        val r4 = EditEngine.addTask(star, star.task("star").id, "next").ok()
        assertEquals("* [?] star\n* [ ] next\n", r4.after.render())
    }

    @Test
    fun addTaskAfterAnchorSubtreeBecomesSibling() {
        val doc = parse("- [ ] parent\n  - [ ] child\n- [ ] sib\n")
        // Parent's subtree includes the child; new task goes after it, as parent's next sibling.
        val r = EditEngine.addTask(doc, doc.task("parent").id, "after subtree").ok()
        assertEquals("- [ ] parent\n  - [ ] child\n- [ ] after subtree\n- [ ] sib\n", r.after.render())
        assertEquals(0, r.document.task("after subtree").depth)

        // Nested anchor: new line uses child's indent, parsed as parent's next child.
        val r2 = EditEngine.addTask(doc, doc.task("child").id, "new sibling").ok()
        assertEquals("- [ ] parent\n  - [ ] child\n  - [ ] new sibling\n- [ ] sib\n", r2.after.render())
        val parent = r2.document.task("parent")
        assertEquals(listOf("child", "new sibling"), parent.children.filterIsInstance<Task>().map { it.text })
        assertEquals(1, r2.document.task("new sibling").depth)
    }

    @Test
    fun addTaskUnderHeadingGoesToEndOfSectionContent() {
        val doc = parse("# H\n- [ ] a\n\n# Next\n- [ ] b\n")
        val r = EditEngine.addTask(doc, doc.heading("H").id, "new").ok()
        assertEquals("# H\n- [ ] a\n- [ ] new\n\n# Next\n- [ ] b\n", r.after.render())
        assertEquals(listOf("a", "new"), r.document.sections[1].blockIds.map { (r.document.block(it) as Task).text })

        // Heading with no content yet.
        val emptySection = parse("# Empty\n# Next\n")
        val r2 = EditEngine.addTask(emptySection, emptySection.heading("Empty").id, "t").ok()
        assertEquals("# Empty\n- [ ] t\n# Next\n", r2.after.render())
    }

    @Test
    fun addTaskValidation() {
        val doc = parse("# H\nplain prose\n- [ ] a\n")
        val prose = doc.blocks.filterIsInstance<Prose>().single()
        val task = doc.task("a")
        assertEquals(EditFailure.INVALID_TEXT, EditEngine.addTask(doc, task.id, "a\nb").err().reason)
        assertEquals(EditFailure.INVALID_STATE, EditEngine.addTask(doc, task.id, "a", 'q').err().reason)
        assertEquals(EditFailure.INVALID_ANCHOR, EditEngine.addTask(doc, prose.id, "a").err().reason)
        assertEquals(EditFailure.BLOCK_NOT_FOUND, EditEngine.addTask(doc, 999, "a").err().reason)
    }

    // ----- addHeading -------------------------------------------------------------------

    @Test
    fun addHeadingAppendsWithBlankLineConvention() {
        val doc = parse("# A\n- [ ] a\n")
        val r = EditEngine.addHeading(doc, null, 2, "B").ok()
        assertEquals("# A\n- [ ] a\n\n## B\n", r.after.render())

        // Preserve no trailing newline.
        val noNewline = parse("# A\n- [ ] a")
        val r2 = EditEngine.addHeading(noNewline, null, 1, "B").ok()
        assertEquals("# A\n- [ ] a\n\n# B", r2.after.render())

        // Empty document.
        val empty = parse("")
        val r3 = EditEngine.addHeading(empty, null, 3, "First", collapsed = true).ok()
        assertEquals("### > First", r3.after.render())
        assertEquals(3, r3.document.headings().single().level)
        assertTrue(r3.document.headings().single().collapsed)
    }

    @Test
    fun addHeadingAfterSection() {
        // Preamble root section (section 0), before the first heading.
        val doc = parse("intro\n# A\n- [ ] a\n")
        val r = EditEngine.addHeading(doc, 0, 1, "New").ok()
        assertEquals("intro\n\n# New\n\n# A\n- [ ] a\n", r.after.render())
        assertEquals(listOf(null, "New", "A"), r.document.sections.map { s -> (s.headingId?.let { (r.document.block(it) as Heading).title }) })

        // Between two sections that are separated by a blank line.
        val doc2 = parse("# A\n- [ ] a\n\n# B\n- [ ] b\n")
        val r2 = EditEngine.addHeading(doc2, 1, 2, "Sub").ok()
        assertEquals("# A\n- [ ] a\n\n## Sub\n\n# B\n- [ ] b\n", r2.after.render())

        // After a heading whose section has no content yet.
        val doc3 = parse("# A\n# B\n")
        val r3 = EditEngine.addHeading(doc3, 1, 2, "Sub").ok()
        assertEquals("# A\n\n## Sub\n\n# B\n", r3.after.render())

        // Existing blank lines next to the insertion point are not duplicated.
        val doc4 = parse("# A\n- [ ] a\n\n\n# B\n")
        val r4 = EditEngine.addHeading(doc4, 1, 2, "Sub").ok()
        assertEquals("# A\n- [ ] a\n\n## Sub\n\n\n# B\n", r4.after.render())

        // Empty title forms.
        val doc5 = parse("# A\n")
        val r5 = EditEngine.addHeading(doc5, null, 2, "", collapsed = false).ok()
        assertEquals("# A\n\n##\n", r5.after.render())
        assertEquals("", (r5.document.blocks.last() as Heading).title)
        val r6 = EditEngine.addHeading(doc5, null, 2, "", collapsed = true).ok()
        assertEquals("# A\n\n## >\n", r6.after.render())
        assertTrue((r6.document.blocks.last() as Heading).collapsed)
    }

    @Test
    fun addHeadingValidation() {
        val doc = parse("# A\n")
        assertEquals(EditFailure.INVALID_LEVEL, EditEngine.addHeading(doc, null, 0, "x").err().reason)
        assertEquals(EditFailure.INVALID_LEVEL, EditEngine.addHeading(doc, null, 7, "x").err().reason)
        assertEquals(EditFailure.INVALID_TEXT, EditEngine.addHeading(doc, null, 1, "a\nb").err().reason)
        assertEquals(EditFailure.INVALID_TEXT, EditEngine.addHeading(doc, null, 1, "a\rb").err().reason)
        assertEquals(EditFailure.INVALID_SECTION, EditEngine.addHeading(doc, 9, 1, "x").err().reason)
        assertEquals(EditFailure.INVALID_SECTION, EditEngine.addHeading(doc, -1, 1, "x").err().reason)
    }

    // ----- deleteBlock ------------------------------------------------------------------

    @Test
    fun deleteTaskRemovesWholeSubtreeOnly() {
        val doc = parse("before\n- [ ] parent\n  - [ ] child\n    cont\n- [ ] sib\nafter\n")
        val parent = doc.task("parent")
        assertEquals(3, parent.endLine)
        val r = EditEngine.deleteBlock(doc, parent.id).ok()
        assertEquals("before\n- [ ] sib\nafter\n", r.after.render())
        assertEquals(listOf(1, 2, 3), r.touchedLines)
        assertTrue(r.touchedRanges.isEmpty())
        assertEquals(listOf("sib"), r.document.tasks().map { it.text })

        // Deleting a nested child keeps the parent and siblings.
        val doc2 = parse("- [ ] parent\n  - [ ] child\n- [ ] sib\n")
        val r2 = EditEngine.deleteBlock(doc2, doc2.task("child").id).ok()
        assertEquals("- [ ] parent\n- [ ] sib\n", r2.after.render())
    }

    @Test
    fun deleteHeadingRemovesItsCascadingSection() {
        // Higher-level heading deletion cascades through nested subheadings until the next
        // heading of the same or higher level.
        val doc = parse("preamble\n# A\n- [ ] a\n## B\n- [ ] b\n# C\n- [ ] c\n")
        val r = EditEngine.deleteBlock(doc, doc.heading("A").id).ok()
        assertEquals("preamble\n# C\n- [ ] c\n", r.after.render())
        // Deleting the nested subheading only removes that subsection.
        val rSub = EditEngine.deleteBlock(doc, doc.heading("B").id).ok()
        assertEquals("preamble\n# A\n- [ ] a\n# C\n- [ ] c\n", rSub.after.render())

        val doc2 = parse("# A\n- [ ] a\n# B\n- [ ] b")
        val r2 = EditEngine.deleteBlock(doc2, doc2.heading("B").id).ok()
        assertEquals("# A\n- [ ] a\n", r2.after.render())

        // Only heading followed by EOF.
        val doc3 = parse("keep\n# Only")
        val r3 = EditEngine.deleteBlock(doc3, doc3.heading("Only").id).ok()
        assertEquals("keep\n", r3.after.render())
    }

    @Test
    fun deleteProtectedBlocksAndMissingIdsAreRefused() {
        val doc = parse("prose line\n```\ncode\n```\n<!--\nc\n-->\n- [ ] a\n")
        val prose = doc.blocks.filterIsInstance<Prose>().single()
        val fence = doc.blocks.filterIsInstance<CodeFence>().single()
        val comment = doc.blocks.filterIsInstance<Comment>().single()
        assertEquals(EditFailure.PROTECTED_BLOCK, EditEngine.deleteBlock(doc, prose.id).err().reason)
        assertEquals(EditFailure.PROTECTED_BLOCK, EditEngine.deleteBlock(doc, fence.id).err().reason)
        assertEquals(EditFailure.PROTECTED_BLOCK, EditEngine.deleteBlock(doc, comment.id).err().reason)
        assertEquals(EditFailure.BLOCK_NOT_FOUND, EditEngine.deleteBlock(doc, 999).err().reason)
    }

    // ----- moveUp / moveDown ------------------------------------------------------------

    @Test
    fun moveUpSwapsSiblingSubtreesKeepingGap() {
        val doc = parse("- [ ] A\n  - [ ] A1\n- [ ] B\n\n- [ ] C\n  continuation C\n")
        val r = EditEngine.moveUp(doc, doc.task("C").id).ok()
        assertEquals(
            "- [ ] A\n  - [ ] A1\n- [ ] C\n  continuation C\n\n- [ ] B\n",
            r.after.render(),
        )
        assertEquals(listOf(2, 3, 4, 5), r.touchedLines)
        // Subtrees byte-identical.
        assertEquals("- [ ] C", r.after.lines[2].text)
        assertEquals("  continuation C", r.after.lines[3].text)
        assertEquals("- [ ] B", r.after.lines[5].text)

        // Moving back down restores the original bytes exactly.
        val r2 = EditEngine.moveDown(r.document, r.document.task("C").id).ok()
        assertEquals(doc.source.render(), r2.after.render())
    }

    @Test
    fun moveDownSwapsWithNextSiblingIncludingChildren() {
        val doc = parse("- [ ] A\n  - [ ] A1\n- [ ] B\n- [ ] C\n")
        val r = EditEngine.moveDown(doc, doc.task("A").id).ok()
        assertEquals("- [ ] B\n- [ ] A\n  - [ ] A1\n- [ ] C\n", r.after.render())
        assertEquals(0, r.document.task("A").depth)
        assertEquals("A1", (r.document.task("A").children.single() as Task).text)
        val back = EditEngine.moveUp(r.document, r.document.task("A").id).ok()
        assertEquals(doc.source.render(), back.after.render())
    }

    @Test
    fun moveAmongNestedSiblingsOnly() {
        val doc = parse("- [ ] P\n  - [ ] c1\n  - [ ] c2\n- [ ] Q\n")
        val r = EditEngine.moveDown(doc, doc.task("c1").id).ok()
        assertEquals("- [ ] P\n  - [ ] c2\n  - [ ] c1\n- [ ] Q\n", r.after.render())
        assertEquals(1, r.document.task("c1").depth)
        // c1 cannot move past the end of its sibling list.
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveDown(r.document, r.document.task("c1").id).err().reason)
        // First child cannot move up.
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveUp(r.document, r.document.task("c2").id).err().reason)
        // Top-level first/last limits.
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveUp(r.document, r.document.task("P").id).err().reason)
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveDown(r.document, r.document.task("Q").id).err().reason)
        // Moving across a prose block is not allowed.
        val split = parse("- [ ] a\nprose\n- [ ] b\n")
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveDown(split, split.task("a").id).err().reason)
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveUp(split, split.task("b").id).err().reason)
        // Wrong type / missing.
        assertEquals(EditFailure.WRONG_BLOCK_TYPE, EditEngine.moveUp(split, split.blocks.filterIsInstance<Prose>().single().id).err().reason)
        assertEquals(EditFailure.BLOCK_NOT_FOUND, EditEngine.moveUp(split, 999).err().reason)
    }

    // ----- indent / outdent -------------------------------------------------------------

    @Test
    fun indentShiftsWholeSubtreeAndOutdentRestores() {
        val text = "- [ ] A\n- [ ] B\n  continuation B\n  - [ ] B1\n- [ ] C\n"
        val doc = parse(text)
        val r = EditEngine.indent(doc, doc.task("B").id).ok()
        assertEquals(
            "- [ ] A\n  - [ ] B\n    continuation B\n    - [ ] B1\n- [ ] C\n",
            r.after.render(),
        )
        val b = r.document.task("B")
        assertEquals(1, b.depth)
        assertEquals(1, b.continuationLines.size)
        assertEquals(2, (b.children.single() as Task).depth)
        assertEquals(listOf(1, 2, 3), r.touchedLines)

        val back = EditEngine.outdent(r.document, r.document.task("B").id).ok()
        assertEquals(text, back.after.render())
        assertEquals(0, back.document.task("B").depth)
    }

    @Test
    fun indentAndOutdentRules() {
        val doc = parse("- [ ] A\n- [ ] B\n")
        // First item has no previous sibling to indent under.
        assertEquals(EditFailure.NO_SIBLING, EditEngine.indent(doc, doc.task("A").id).err().reason)
        // Top-level item cannot outdent.
        assertEquals(EditFailure.INVALID_INDENT, EditEngine.outdent(doc, doc.task("A").id).err().reason)
        // Indent then outdent B restores bytes.
        val indented = EditEngine.indent(doc, doc.task("B").id).ok()
        assertEquals("- [ ] A\n  - [ ] B\n", indented.after.render())
        assertEquals("- [ ] A\n- [ ] B\n", EditEngine.outdent(indented.document, indented.document.task("B").id).ok().after.render())
        // Wrong type/missing.
        val withProse = parse("- [ ] A\nprose\n- [ ] B\n")
        assertEquals(EditFailure.NO_SIBLING, EditEngine.indent(withProse, withProse.task("B").id).err().reason)
    }

    @Test
    fun outdentHandlesTabsAndPartialColumns() {
        // Tab indent (4 columns) outdented by 2 becomes two spaces.
        val tabbed = parse("- [ ] A\n\t- [ ] B\n")
        val b = tabbed.task("B")
        assertEquals(4, b.markerColumn)
        val r = EditEngine.outdent(tabbed, b.id).ok()
        assertEquals("- [ ] A\n  - [ ] B\n", r.after.render())

        // One-space indent can only be removed up to column 0.
        val odd = parse(" - [ ] A\n - [ ] B\n")
        val r2 = EditEngine.outdent(odd, odd.task("A").id).ok()
        assertEquals("- [ ] A\n - [ ] B\n", r2.after.render())

        // Space + tab (5 columns) -> 3 columns after removing 2.
        val mixed = parse("- [ ] A\n \t- [ ] B\n")
        val r3 = EditEngine.outdent(mixed, mixed.task("B").id).ok()
        assertEquals("- [ ] A\n   - [ ] B\n", r3.after.render())
    }

    // ----- reorder ----------------------------------------------------------------------

    @Test
    fun reorderBeforeAndAfterAcrossSiblings() {
        val text = "# H\n- [ ] A\n  - [ ] A1\n- [ ] B\n- [ ] C\n# Other\n- [ ] D\n"
        val doc = parse(text)

        // C before A.
        val r1 = EditEngine.reorder(doc, doc.task("C").id, DropPosition.Before(doc.task("A").id)).ok()
        assertEquals("# H\n- [ ] C\n- [ ] A\n  - [ ] A1\n- [ ] B\n# Other\n- [ ] D\n", r1.after.render())
        assertEquals("A1", (r1.document.task("A").children.single() as Task).text)
        assertTrue(r1.document.task("A1").depth == 1)

        // A (with child) after C.
        val r2 = EditEngine.reorder(doc, doc.task("A").id, DropPosition.After(doc.task("C").id)).ok()
        assertEquals("# H\n- [ ] B\n- [ ] C\n- [ ] A\n  - [ ] A1\n# Other\n- [ ] D\n", r2.after.render())
        assertEquals("A1", (r2.document.task("A").children.single() as Task).text)

        // C after A is a normal change (C is after A already? C currently after B, so moving after A reorders).
        val r3 = EditEngine.reorder(doc, doc.task("C").id, DropPosition.After(doc.task("A").id)).ok()
        assertEquals("# H\n- [ ] A\n  - [ ] A1\n- [ ] C\n- [ ] B\n# Other\n- [ ] D\n", r3.after.render())
    }

    @Test
    fun reorderChildOfAdoptsIndentation() {
        val doc = parse("# H\n- [ ] A\n  - [ ] A1\n- [ ] B\n- [ ] C\n")
        val r = EditEngine.reorder(doc, doc.task("B").id, DropPosition.ChildOf(doc.task("A").id)).ok()
        assertEquals("# H\n- [ ] A\n  - [ ] A1\n  - [ ] B\n- [ ] C\n", r.after.render())
        assertEquals(listOf("A1", "B"), r.document.task("A").children.filterIsInstance<Task>().map { it.text })
        assertEquals(1, r.document.task("B").depth)

        // Moving a parent with children under another parent shifts the whole subtree.
        val doc2 = parse("# H\n- [ ] A\n  - [ ] A1\n- [ ] C\n")
        val r2 = EditEngine.reorder(doc2, doc2.task("A").id, DropPosition.ChildOf(doc2.task("C").id)).ok()
        assertEquals("# H\n- [ ] C\n  - [ ] A\n    - [ ] A1\n", r2.after.render())
        assertEquals(1, r2.document.task("A").depth)
        assertEquals(2, r2.document.task("A1").depth)
    }

    @Test
    fun reorderItemsAcrossHeadingSectionsKeepsBytesAndHierarchy() {
        val text = "# A\n- [ ] a1\n- [ ] a2\n# B\n- [ ] b1\n"
        val doc = parse(text)
        val r = EditEngine.reorder(doc, doc.task("a2").id, DropPosition.After(doc.task("b1").id)).ok()
        assertEquals("# A\n- [ ] a1\n# B\n- [ ] b1\n- [ ] a2\n", r.after.render())
        val back = EditEngine.reorder(r.document, r.document.task("a2").id, DropPosition.After(r.document.task("a1").id)).ok()
        assertEquals(text, back.after.render())
        // Nest under an item in another section.
        val nested = EditEngine.reorder(doc, doc.task("a1").id, DropPosition.ChildOf(doc.task("b1").id)).ok()
        assertEquals("# A\n- [ ] a2\n# B\n- [ ] b1\n  - [ ] a1\n", nested.after.render())
    }

    @Test
    fun reorderItemBetweenHeadingsAndBeforeAfterBlocks() {
        // Exact owner example: item under H4 can move between H3 and H4 (or anywhere).
        val text = "# h1\n# h2\n## h3\n## h4\n- [ ] item\n"
        val doc = parse(text)
        val item = doc.task("item")
        val h4 = doc.heading("h4")
        val h3 = doc.heading("h3")
        val beforeH4 = EditEngine.reorder(doc, item.id, DropPosition.Before(h4.id)).ok()
        assertEquals("# h1\n# h2\n## h3\n- [ ] item\n## h4\n", beforeH4.after.render())
        val afterH3 = EditEngine.reorder(doc, item.id, DropPosition.After(h3.id)).ok()
        assertEquals("# h1\n# h2\n## h3\n- [ ] item\n## h4\n", afterH3.after.render())
        val beforeH1 = EditEngine.reorder(doc, item.id, DropPosition.Before(doc.heading("h1").id)).ok()
        assertEquals("- [ ] item\n# h1\n# h2\n## h3\n## h4\n", beforeH1.after.render())
        // Prose/code blocks are valid placement anchors too.
        val mixed = parse("intro\n- [ ] i\n\n```\ncode\n```\n")
        val prose = mixed.blocks.filterIsInstance<Prose>().single()
        val fence = mixed.blocks.filterIsInstance<CodeFence>().single()
        val itemMixed = mixed.task("i")
        assertEquals("intro\n\n```\ncode\n```\n- [ ] i\n", EditEngine.reorder(mixed, itemMixed.id, DropPosition.After(fence.id)).ok().after.render())
        assertEquals("- [ ] i\nintro\n\n```\ncode\n```\n", EditEngine.reorder(mixed, itemMixed.id, DropPosition.Before(prose.id)).ok().after.render())
    }

    @Test
    fun reorderForbidsInvalidDrops() {
        val doc = parse("# H\n- [ ] A\n  - [ ] A1\n- [ ] B\n# Other\n- [ ] D\n")
        val a = doc.task("A")
        val a1 = doc.task("A1")
        val b = doc.task("B")
        val d = doc.task("D")
        // Into own subtree / self.
        assertEquals(EditFailure.INVALID_DROP_TARGET, EditEngine.reorder(doc, a.id, DropPosition.Before(a1.id)).err().reason)
        assertEquals(EditFailure.INVALID_DROP_TARGET, EditEngine.reorder(doc, a.id, DropPosition.ChildOf(a.id)).err().reason)
        // Missing target; ChildOf non-list is still refused.
        assertEquals(EditFailure.INVALID_DROP_TARGET, EditEngine.reorder(doc, a.id, DropPosition.After(999)).err().reason)
        val heading = doc.heading("H")
        assertEquals(EditFailure.INVALID_DROP_TARGET, EditEngine.reorder(doc, a.id, DropPosition.ChildOf(heading.id)).err().reason)
        // Wrong item type.
        assertEquals(EditFailure.WRONG_BLOCK_TYPE, EditEngine.reorder(doc, heading.id, DropPosition.After(b.id)).err().reason)
        // No-op positions.
        assertEquals(EditFailure.NO_CHANGE, EditEngine.reorder(doc, a.id, DropPosition.Before(b.id)).err().reason)
        assertEquals(EditFailure.NO_CHANGE, EditEngine.reorder(doc, b.id, DropPosition.After(a.id)).err().reason)
    }

    @Test
    fun reorderNoOpForLastChild() {
        val doc = parse("- [ ] P\n  - [ ] c1\n  - [ ] c2\n- [ ] Q\n")
        assertEquals(EditFailure.NO_CHANGE, EditEngine.reorder(doc, doc.task("c2").id, DropPosition.ChildOf(doc.task("P").id)).err().reason)
        // c1 to last child is a real move.
        val r = EditEngine.reorder(doc, doc.task("c1").id, DropPosition.ChildOf(doc.task("P").id)).ok()
        assertEquals("- [ ] P\n  - [ ] c2\n  - [ ] c1\n- [ ] Q\n", r.after.render())
    }

    @Test
    fun reorderPreservesNoFinalNewline() {
        val doc = parse("# H\n- [ ] A\n- [ ] B")
        val r = EditEngine.reorder(doc, doc.task("A").id, DropPosition.After(doc.task("B").id)).ok()
        assertEquals("# H\n- [ ] B\n- [ ] A", r.after.render())
        val r2 = EditEngine.reorder(doc, doc.task("B").id, DropPosition.Before(doc.task("A").id)).ok()
        assertEquals("# H\n- [ ] B\n- [ ] A", r2.after.render())

        val withNewline = parse("# H\n- [ ] A\n- [ ] B\n")
        val r3 = EditEngine.reorder(withNewline, withNewline.task("A").id, DropPosition.After(withNewline.task("B").id)).ok()
        assertEquals("# H\n- [ ] B\n- [ ] A\n", r3.after.render())
    }

    @Test
    fun reorderRoundTripRestoresBytes() {
        val original = "# H\n- [ ] A\n  - [ ] A1\n- [ ] B\n"
        val doc = parse(original)
        val moved = EditEngine.reorder(doc, doc.task("A").id, DropPosition.After(doc.task("B").id)).ok()
        assertEquals("# H\n- [ ] B\n- [ ] A\n  - [ ] A1\n", moved.after.render())
        val back = EditEngine.reorder(moved.document, moved.document.task("A").id, DropPosition.Before(moved.document.task("B").id)).ok()
        assertEquals(original, back.after.render())
    }

    // ----- setCollapsed / editHeading ---------------------------------------------------

    @Test
    fun setCollapsedEditsOnlyTheHeadingLine() {
        val text = "# Title\n- [ ] a\n## Sub\n- [ ] b\n# Other\n- [ ] c\n"
        val doc = parse(text)
        val title = doc.heading("Title")
        val r = EditEngine.setCollapsed(doc, title.id, true).ok()
        assertEquals("# > Title\n- [ ] a\n## Sub\n- [ ] b\n# Other\n- [ ] c\n", r.after.render())
        assertEquals(listOf(0), r.touchedLines)
        assertEquals(listOf(TextRange(2, 2)), r.touchedRanges)
        val collapsed = r.document.heading("Title")
        assertTrue(collapsed.collapsed)
        // Hides tasks a and b and the H2 heading until H1 Other.
        assertEquals(listOf("c"), r.document.visibleBlocks().filterIsInstance<Task>().map { it.text })

        val back = EditEngine.setCollapsed(r.document, collapsed.id, false).ok()
        assertEquals(text, back.after.render())
        assertEquals(listOf(TextRange(2, 4)), back.touchedRanges)
        assertFalse(back.document.heading("Title").collapsed)

        assertEquals(EditFailure.NO_CHANGE, EditEngine.setCollapsed(doc, title.id, false).err().reason)
        assertEquals(EditFailure.WRONG_BLOCK_TYPE, EditEngine.setCollapsed(doc, doc.task("a").id, true).err().reason)
        assertEquals(EditFailure.BLOCK_NOT_FOUND, EditEngine.setCollapsed(doc, 999, true).err().reason)
    }

    @Test
    fun setCollapsedHandlesEdgeHeadings() {
        // Empty heading with no whitespace: needs " >" inserted.
        val doc = parse("#\n- [ ] a\n")
        val r = EditEngine.setCollapsed(doc, doc.heading("").id, true).ok()
        assertEquals("# >\n- [ ] a\n", r.after.render())
        assertTrue(r.document.headings().single().collapsed)
        val back = EditEngine.setCollapsed(r.document, r.document.headings().single().id, false).ok()
        assertEquals("#\n- [ ] a\n", back.after.render())
        assertEquals(listOf(TextRange(1, 3)), back.touchedRanges)

        // A collapsed empty heading at EOL ("# >") loses the separating space on un-collapse.
        val flagAtEol = parse("# >\n")
        val rr = EditEngine.setCollapsed(flagAtEol, flagAtEol.headings().single().id, false).ok()
        assertEquals("#\n", rr.after.render())
        assertFalse(rr.document.headings().single().collapsed)

        // Multiple spaces after hashes.
        val spaced = parse("##  Spaced   ###  \n")
        val rs = EditEngine.setCollapsed(spaced, spaced.headings().single().id, true).ok()
        assertEquals("##  > Spaced   ###  \n", rs.after.render())
        assertEquals(listOf(TextRange(4, 4)), rs.touchedRanges)
        val h = rs.document.headings().single()
        assertTrue(h.collapsed)
        assertEquals("Spaced", h.title)
        assertTrue(rs.after.lines[0].text.endsWith("   ###  "))

        // Heading with tab after hashes.
        val tabbed = parse("#\tTabbed\n")
        val rt = EditEngine.setCollapsed(tabbed, tabbed.headings().single().id, true).ok()
        assertEquals("#\t> Tabbed\n", rt.after.render())
        assertEquals("Tabbed", rt.document.headings().single().title)

        // Indented heading keeps its indentation.
        val indented = parse("   # Indented\n")
        val ri = EditEngine.setCollapsed(indented, indented.headings().single().id, true).ok()
        assertEquals("   # > Indented\n", ri.after.render())
        assertEquals(TextRange(5, 5), ri.touchedRanges.single())
    }

    @Test
    fun editHeadingRewritesHashesAndTitlePreservingStyle() {
        val doc = parse("## > Old title ##  \n- [ ] a\n   # Indented\n#\n")
        val old = doc.heading("Old title")

        val r = EditEngine.editHeading(doc, old.id, level = 3, title = "New").ok()
        assertEquals("### > New ##  \n- [ ] a\n   # Indented\n#\n", r.after.render())
        val h = r.document.headings().first()
        assertEquals(3, h.level)
        assertTrue(h.collapsed)
        assertEquals("New", h.title)
        assertEquals(0, h.startLine)
        // The line was rebuilt keeping suffix/flag; only that line changed.
        assertEquals(listOf(0), r.touchedLines)

        // Title-only edit.
        val rt = EditEngine.editHeading(doc, old.id, title = "Other").ok()
        assertEquals("## > Other ##  \n- [ ] a\n   # Indented\n#\n", rt.after.render())
        // Level-only edit via wrapper.
        val rl = EditEngine.changeHeadingLevel(doc, old.id, 4).ok()
        assertEquals("#### > Old title ##  \n- [ ] a\n   # Indented\n#\n", rl.after.render())

        // Indentation preserved.
        val ind = doc.heading("Indented")
        val ri = EditEngine.editHeading(doc, ind.id, title = "Still indented").ok()
        assertEquals("   # Still indented", ri.after.lines[2].text)

        // Empty heading gains a title (both collapsed and expanded forms).
        val collapsedEmpty = parse("# >\n")
        val rce = EditEngine.editHeading(collapsedEmpty, collapsedEmpty.headings().single().id, title = "T").ok()
        assertEquals("# > T\n", rce.after.render())
        val empty = parse("#\n")
        val re = EditEngine.editHeading(empty, empty.headings().single().id, title = "T").ok()
        assertEquals("# T\n", re.after.render())
    }

    @Test
    fun editHeadingValidation() {
        val doc = parse("# Title\n- [ ] a\n")
        val h = doc.heading("Title")
        assertEquals(EditFailure.NO_CHANGE, EditEngine.editHeading(doc, h.id).err().reason)
        assertEquals(EditFailure.NO_CHANGE, EditEngine.editHeading(doc, h.id, level = 1, title = "Title").err().reason)
        assertEquals(EditFailure.INVALID_LEVEL, EditEngine.changeHeadingLevel(doc, h.id, 0).err().reason)
        assertEquals(EditFailure.INVALID_LEVEL, EditEngine.changeHeadingLevel(doc, h.id, 7).err().reason)
        assertEquals(EditFailure.INVALID_TEXT, EditEngine.editHeading(doc, h.id, title = "a\nb").err().reason)
        assertEquals(EditFailure.INVALID_TEXT, EditEngine.editHeading(doc, h.id, title = "a\rb").err().reason)
        assertEquals(EditFailure.WRONG_BLOCK_TYPE, EditEngine.editHeading(doc, doc.task("a").id, title = "x").err().reason)
        assertEquals(EditFailure.BLOCK_NOT_FOUND, EditEngine.editHeading(doc, 999, title = "x").err().reason)
    }

    // ----- moveSectionUp / moveSectionDown ----------------------------------------------

    private fun ParsedDocument.sectionTasks(): List<String> =
        allBlocks().filterIsInstance<Task>().map { it.text }

    @Test
    fun moveSectionSwapsWholeSiblingSectionsPreservingContent() {
        val text = "# A\n- [ ] a1\n\n# B\n- [ ] b1\n\n# C\n- [ ] c1\n"
        val doc = parse(text)
        val b = doc.heading("B")

        val up = EditEngine.moveSectionUp(doc, b.id).ok()
        assertEquals("# B\n- [ ] b1\n\n# A\n- [ ] a1\n\n# C\n- [ ] c1\n", up.after.render())
        assertEquals(listOf("B", "A", "C"), up.document.allBlocks().filterIsInstance<Heading>().map { it.title })
        assertEquals(listOf("b1", "a1", "c1"), up.document.sectionTasks())

        val down = EditEngine.moveSectionDown(up.document, up.document.heading("B").id).ok()
        assertEquals(text, down.after.render())

        val downB = EditEngine.moveSectionDown(doc, b.id).ok()
        assertEquals("# A\n- [ ] a1\n\n# C\n- [ ] c1\n\n# B\n- [ ] b1\n", downB.after.render())
        assertEquals(listOf("a1", "c1", "b1"), downB.document.sectionTasks())
    }

    @Test
    fun moveSectionRulesAndNoFinalNewline() {
        val doc = parse("preamble\n\n# A\n- [ ] a\n\n# B\n- [ ] b")
        val a = doc.heading("A")
        val b = doc.heading("B")
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveSectionUp(doc, a.id).err().reason)
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveSectionDown(doc, b.id).err().reason)
        assertEquals(EditFailure.INVALID_SECTION, EditEngine.moveSectionUp(doc, 999).err().reason)
        val swapped = EditEngine.moveSectionDown(doc, a.id).ok()
        assertEquals("preamble\n\n# B\n- [ ] b\n\n# A\n- [ ] a", swapped.after.render())
        val back = EditEngine.moveSectionUp(swapped.document, swapped.document.heading("A").id).ok()
        assertEquals(doc.source.render(), back.after.render())

        val nested = parse("# A\n## A1\n## A2\n")
        val a1 = nested.heading("A1")
        val a2 = nested.heading("A2")
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveSectionUp(nested, a1.id).err().reason)
        assertEquals(EditFailure.NO_SIBLING, EditEngine.moveSectionDown(nested, a2.id).err().reason)
        val swapSub = EditEngine.moveSectionDown(nested, a1.id).ok()
        assertEquals("# A\n## A2\n## A1\n", swapSub.after.render())
        assertEquals(a2.title, swapSub.document.allBlocks().filterIsInstance<Heading>()[1].title)
    }

    @Test
    fun pendingMoveSectionReappliesAfterUnrelatedChange() {
        val batch = parse("# A\n- [ ] a\n# B\n- [ ] b\n")
        val pending = EditEngine.pendingMoveSectionDown(batch, batch.heading("A").id)
        val fresh = parse("# New\n# A\n- [ ] a\n# B\n- [ ] b\n")
        val result = pending.applyToFresh(fresh.source).ok()
        assertEquals("# New\n# B\n- [ ] b\n# A\n- [ ] a\n", result.after.render())
    }

    @Test
    fun moveSectionCarriesNestedSubheadingsAndContent() {
        val text = "# A\n- [ ] a\n## A1\n- [ ] a1\n\n# B\n- [ ] b\n\n# C\n- [ ] c\n"
        val doc = parse(text)
        val moved = EditEngine.moveSectionDown(doc, doc.heading("A").id).ok()
        assertEquals("# B\n- [ ] b\n\n# A\n- [ ] a\n## A1\n- [ ] a1\n\n# C\n- [ ] c\n", moved.after.render())
        val back = EditEngine.moveSectionUp(moved.document, moved.document.heading("A").id).ok()
        assertEquals(text, back.after.render())
        // Cross-parent same-level heading reorder is allowed and adopts the target parent.
        val cross = parse("# A\n## A1\n# B\n## B1\n")
        val crossMoved = EditEngine.reorderSection(cross, cross.heading("A1").id, cross.heading("B1").id, after = true).ok()
        assertEquals("# A\n# B\n## B1\n## A1\n", crossMoved.after.render())
        // Dropping an H2 onto a higher-level H1 parent puts it at the end of that section.
        val under = parse("# A\n## A1\n- [ ] a1\n# B\n- [ ] b1\n")
        val underMoved = EditEngine.moveSectionUnder(under, under.heading("A1").id, under.heading("B").id).ok()
        assertEquals("# A\n# B\n- [ ] b1\n## A1\n- [ ] a1\n", underMoved.after.render())
        // Dropping onto own subtree or a deeper-level heading is refused.
        val nested = parse("# A\n## A1\n### A1a\n")
        assertEquals(
            EditFailure.INVALID_DROP_TARGET,
            EditEngine.moveSectionUnder(nested, nested.heading("A").id, nested.heading("A1a").id).err().reason,
        )
        // Non-adjacent sibling reorder preserves gaps and nested content.
        val reordered = EditEngine.reorderSection(doc, doc.heading("A").id, doc.heading("C").id, after = true).ok()
        assertEquals("# B\n- [ ] b\n\n# C\n- [ ] c\n\n# A\n- [ ] a\n## A1\n- [ ] a1\n", reordered.after.render())
    }

    @Test
    fun reorderInPlaceReturnsNoChangePreservingBlankLinesAndIndent() {
        val text = "# H\n\n- [ ] a\n  - [ ] a1\n- [ ] b\n\n# K\n- [ ] k\n"
        val doc = parse(text)
        val a = doc.task("a")
        val b = doc.task("b")
        val k = doc.task("k")
        // Dropping at the equivalent adjacent boundary is a byte-preserving no-op.
        assertEquals(EditFailure.NO_CHANGE, EditEngine.reorder(doc, a.id, DropPosition.Before(b.id)).err().reason)
        assertEquals(EditFailure.NO_CHANGE, EditEngine.reorder(doc, b.id, DropPosition.After(a.id)).err().reason)
        // First item after a heading with a blank separator: After(heading) must not move the blank line.
        assertEquals(EditFailure.NO_CHANGE, EditEngine.reorder(doc, a.id, DropPosition.After(doc.heading("H").id)).err().reason)
        // First/last block before/after a non-list block.
        assertEquals(EditFailure.NO_CHANGE, EditEngine.reorder(doc, k.id, DropPosition.After(doc.heading("K").id)).err().reason)
        // A genuine move still succeeds and changes bytes only where expected.
        val moved = EditEngine.reorder(doc, k.id, DropPosition.Before(a.id)).ok()
        assertEquals("# H\n\n- [ ] k\n- [ ] a\n  - [ ] a1\n- [ ] b\n\n# K\n", moved.after.render())
        // Nested child returned to its sibling slot is also NO_CHANGE.
        val nested = parse("- [ ] p\n  - [ ] c1\n  - [ ] c2\n")
        assertEquals(
            EditFailure.NO_CHANGE,
            EditEngine.reorder(nested, nested.task("c1").id, DropPosition.Before(nested.task("c2").id)).err().reason,
        )
        assertEquals(
            EditFailure.NO_CHANGE,
            EditEngine.reorder(nested, nested.task("c2").id, DropPosition.After(nested.task("c1").id)).err().reason,
        )
    }

    @Test
    fun moveSectionUnderAncestorHeadingAppendsAtSectionEnd() {
        val text = "# H1\n## H2a\n### H3\n## H2b\n### H3b\n"
        val doc = parse(text)
        val moved = EditEngine.moveSectionUnder(doc, doc.heading("H3").id, doc.heading("H1").id).ok()
        assertEquals("# H1\n## H2a\n## H2b\n### H3b\n### H3\n", moved.after.render())
        // Before H2a places H3 right under H1 (before H2a's subsection).
        val beforeH2a = EditEngine.reorderSection(doc, doc.heading("H3").id, doc.heading("H2a").id, after = false).ok()
        assertEquals("# H1\n### H3\n## H2a\n## H2b\n### H3b\n", beforeH2a.after.render())
        // Already the last subsection under its immediate parent -> NO_CHANGE.
        assertEquals(
            EditFailure.NO_CHANGE,
            EditEngine.moveSectionUnder(doc, doc.heading("H3").id, doc.heading("H2a").id).err().reason,
        )
    }

    @Test
    fun headingReorderInPlaceReturnsNoChange() {
        val text = "# A\n- [ ] a\n## A1\n- [ ] a1\n\n# B\n- [ ] b\n\n# C\n- [ ] c\n"
        val doc = parse(text)
        val a = doc.heading("A")
        val b = doc.heading("B")
        val c = doc.heading("C")
        assertEquals(
            EditFailure.NO_CHANGE,
            EditEngine.reorderSection(doc, a.id, b.id, after = false).err().reason,
        )
        assertEquals(
            EditFailure.NO_CHANGE,
            EditEngine.reorderSection(doc, b.id, a.id, after = true).err().reason,
        )
        assertEquals(
            EditFailure.NO_CHANGE,
            EditEngine.reorderSection(doc, b.id, c.id, after = false).err().reason,
        )
        val moved = EditEngine.reorderSection(doc, c.id, a.id, after = false).ok()
        assertEquals("# C\n- [ ] c\n\n# A\n- [ ] a\n## A1\n- [ ] a1\n\n# B\n- [ ] b\n", moved.after.render())
    }
}
