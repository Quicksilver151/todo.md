package com.renderinguser.todomd

import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.MarkdownParser
import dev.todomd.core.SourceFile
import dev.todomd.core.Task
import dev.todomd.core.ThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoWidgetLogicTest {
    private val complexText = buildString {
        append("- [ ] root one\n")
        append("# Alpha\n")
        append("- [x] checked alpha\n")
        append("- [ ] open alpha\n")
        append("- [/] custom alpha\n")
        append("## > Hidden\n")
        append("- [x] hidden checked\n")
        append("- [!] hidden custom\n")
        append("### Empty sub\n")
        append("## Alpha\n")
        append("- [x] dup checked\n")
        append("# Alpha\n")
        append("- [ ] second alpha heading\n")
    }

    @Test
    fun snapshotGroupsAllTasksInExactOrderAndRespectsFileCollapse() {
        val doc = MarkdownParser.parse(complexText)
        val snap = TodoWidgetLogic.snapshot(doc)

        assertEquals(3, snap.completedTasks)
        assertEquals(8, snap.totalTasks)
        assertEquals("3/8", snap.progressText)
        assertTrue(snap.hasTasks)
        assertEquals(
            listOf(
                "root one",
                "checked alpha",
                "open alpha",
                "custom alpha",
                "hidden checked",
                "hidden custom",
                "dup checked",
                "second alpha heading",
            ),
            snap.allTasks().map { it.text },
        )
        assertEquals(listOf("root one"), snap.rootTasks.map { it.text })

        // Headings with tasks become categories in order; the empty heading is omitted.
        assertEquals(4, snap.categories.size)
        assertEquals("Alpha", snap.categories[0].title)
        assertEquals("1:Alpha#0", snap.categories[0].key)
        assertEquals(1, snap.categories[0].level)
        assertFalse(snap.categories[0].collapsed)
        assertEquals(
            listOf("checked alpha", "open alpha", "custom alpha"),
            snap.categories[0].tasks.map { it.text },
        )
        assertEquals("Hidden", snap.categories[1].title)
        assertEquals("2:Hidden#0", snap.categories[1].key)
        assertEquals(2, snap.categories[1].level)
        // Document `# >` collapse is mirrored in the widget category.
        assertTrue(snap.categories[1].collapsed)
        assertEquals(
            listOf("hidden checked", "hidden custom"),
            snap.categories[1].tasks.map { it.text },
        )
        assertEquals("Alpha", snap.categories[2].title)
        assertEquals("2:Alpha#0", snap.categories[2].key)
        assertEquals(2, snap.categories[2].level)
        assertFalse(snap.categories[2].collapsed)
        assertEquals(listOf("dup checked"), snap.categories[2].tasks.map { it.text })
        assertEquals("Alpha", snap.categories[3].title)
        assertEquals("1:Alpha#1", snap.categories[3].key)
        assertEquals(1, snap.categories[3].level)
        assertEquals(listOf("second alpha heading"), snap.categories[3].tasks.map { it.text })

        // Checked/custom tasks keep their original state chars and derive their next state.
        val checked = snap.categories[0].tasks[0]
        assertEquals('x', checked.stateChar)
        assertEquals(' ', checked.nextStateChar)
        val custom = snap.categories[0].tasks[2]
        assertEquals('/', custom.stateChar)
        assertEquals('x', custom.nextStateChar)
    }

    @Test
    fun collapsedHeadingHidesItsItemsAndHiddenNestedCategoriesAreOmitted() {
        val text = buildString {
            append("# Visible\n")
            append("- [ ] one\n")
            append("## > Closed\n")
            append("- [ ] closed task\n")
            append("### Nested hidden\n")
            append("- [ ] nested hidden task\n")
            append("## Open\n")
            append("- [ ] open after\n")
        }
        val snap = TodoWidgetLogic.snapshot(MarkdownParser.parse(text))
        assertEquals(4, snap.totalTasks)
        assertEquals(0, snap.completedTasks)
        assertEquals(listOf("Visible", "Closed", "Open"), snap.categories.map { it.title })
        assertFalse(snap.categories[0].collapsed)
        assertTrue(snap.categories[1].collapsed)
        assertEquals(listOf("closed task"), snap.categories[1].tasks.map { it.text })
        assertFalse(snap.categories[2].collapsed)
        assertEquals(listOf("open after"), snap.categories[2].tasks.map { it.text })

        val rows = snap.rows()
        assertEquals(
            listOf(
                WidgetRow.Category::class,
                WidgetRow.Task::class,
                WidgetRow.Category::class,
                WidgetRow.Category::class,
                WidgetRow.Task::class,
            ),
            rows.map { it::class },
        )
        assertEquals(
            listOf("one", "open after"),
            rows.filterIsInstance<WidgetRow.Task>().map { it.item.text },
        )
        val closedHeader = rows.filterIsInstance<WidgetRow.Category>().single { it.title == "Closed" }
        assertTrue(closedHeader.collapsed)
        assertEquals(1, closedHeader.taskCount)
        assertTrue(rows.none { it is WidgetRow.Task && it.item.text == "closed task" })
        assertTrue(rows.none { it is WidgetRow.Task && it.item.text == "nested hidden task" })
    }

    @Test
    fun expandedRowsShowAllTasksInOrderAndCategoriesKeepHeadingLineIdentity() {
        val snap = TodoWidgetLogic.snapshot(MarkdownParser.parse(complexText))
        val rows = snap.rows()
        assertEquals(
            listOf(
                "root one",
                "checked alpha",
                "open alpha",
                "custom alpha",
                "dup checked",
                "second alpha heading",
            ),
            rows.filterIsInstance<WidgetRow.Task>().map { it.item.text },
        )
        assertEquals(4, rows.filterIsInstance<WidgetRow.Category>().size)
        val alphaHeader = rows.filterIsInstance<WidgetRow.Category>().first()
        assertFalse(alphaHeader.collapsed)
        assertEquals(3, alphaHeader.taskCount)
        assertEquals(1, alphaHeader.level)
        val expectedRaw = complexText.lines()[1]
        assertEquals(1, alphaHeader.lineIndex)
        assertEquals(TodoWidgetLogic.rawLineHash(expectedRaw), alphaHeader.expectedLineHash)
    }

    @Test
    fun duplicateCategoryKeysAreUniqueAndStayStableAcrossTaskEdits() {
        val doc = MarkdownParser.parse(complexText)
        val keys = TodoWidgetLogic.snapshot(doc).categories.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertNotEquals(keys[0], keys[3])

        val edited = MarkdownParser.parse(complexText.replace("- [ ] open alpha", "- [x] open alpha"))
        val editedKeys = TodoWidgetLogic.snapshot(edited).categories.map { it.key }
        assertEquals(keys, editedKeys)
    }

    @Test
    fun snapshotDoesNotCapOrReorderManyTasks() {
        val text = buildString {
            append("# Many\n")
            for (i in 0 until 25) {
                val state = if (i % 3 == 0) "x" else " "
                append("- [$state] task ").append(i).append("\n")
            }
        }
        val snap = TodoWidgetLogic.snapshot(MarkdownParser.parse(text))
        assertEquals(25, snap.totalTasks)
        assertEquals(9, snap.completedTasks)
        assertEquals(
            (0 until 25).map { "task $it" },
            snap.categories.single().tasks.map { it.text },
        )
        assertEquals(
            (0 until 25).map { if (it % 3 == 0) 'x' else ' ' },
            snap.categories.single().tasks.map { it.stateChar },
        )
    }

    @Test
    fun snapshotWithoutHeadingsKeepsAllTasksInRootRows() {
        val snap = TodoWidgetLogic.snapshot(MarkdownParser.parse("- [ ] one\n- [x] two\n"))
        assertTrue(snap.categories.isEmpty())
        assertEquals(listOf("one", "two"), snap.rootTasks.map { it.text })
        val rows = snap.rows()
        assertEquals(2, rows.size)
        assertTrue(rows.all { it is WidgetRow.Task })
        assertEquals(listOf("one", "two"), rows.map { (it as WidgetRow.Task).item.text })
        assertEquals(1, snap.completedTasks)
        assertEquals(2, snap.totalTasks)
    }

    @Test
    fun toggleVerificationReplacesOnlyStateCharAndPreservesExactBytes() {
        val source = SourceFile.fromText("\uFEFF# H\r\n- [ ] task\r\n- [/] other")
        val doc = MarkdownParser.parse(source)
        val item = TodoWidgetLogic.snapshot(doc).allTasks().first()
        val updated = TodoWidgetLogic.applyToggle(
            source = source,
            lineIndex = item.lineIndex,
            oldState = item.stateChar,
            newState = 'X',
            expectedLineHash = item.expectedLineHash,
        )
        assertNotNull(updated)
        assertEquals("\uFEFF# H\r\n- [X] task\r\n- [/] other", updated!!.render())
        // Stale raw line hash is refused.
        assertNull(
            TodoWidgetLogic.applyToggle(
                source,
                item.lineIndex,
                item.stateChar,
                'x',
                TodoWidgetLogic.rawLineHash("- [ ] changed"),
            ),
        )
        // Old state mismatch is refused.
        assertNull(
            TodoWidgetLogic.applyToggle(
                source,
                item.lineIndex,
                '/',
                'x',
                item.expectedLineHash,
            ),
        )
        // Invalid new state / invalid transition is refused.
        assertNull(
            TodoWidgetLogic.applyToggle(
                source,
                item.lineIndex,
                item.stateChar,
                '/',
                item.expectedLineHash,
            ),
        )
        assertNull(
            TodoWidgetLogic.applyToggle(
                source,
                item.lineIndex,
                item.stateChar,
                ' ',
                item.expectedLineHash,
            ),
        )
        // Out of range / non-task line refused.
        assertNull(TodoWidgetLogic.applyToggle(source, 99, ' ', 'x', "hash"))
        assertNull(
            TodoWidgetLogic.applyToggle(
                source,
                0,
                ' ',
                'x',
                TodoWidgetLogic.rawLineHash(source.lines[0].text),
            ),
        )
        // Checked -> unchecked toggle rule.
        val checkedSource = SourceFile.fromText("- [x] done\n")
        val checked = MarkdownParser.parse(checkedSource).allBlocks()
            .filterIsInstance<Task>().single()
        val unchecked = TodoWidgetLogic.applyToggle(
            checkedSource,
            checked.startLine,
            'x',
            ' ',
            TodoWidgetLogic.rawLineHash(checkedSource.lines[0].text),
        )
        assertEquals("- [ ] done\n", unchecked!!.render())
        // Custom state -> checked toggle rule (only space <-> checked directly toggles).
        val customSource = SourceFile.fromText("- [/] custom\n")
        val custom = MarkdownParser.parse(customSource).allBlocks()
            .filterIsInstance<Task>().single()
        val customChecked = TodoWidgetLogic.applyToggle(
            customSource,
            custom.startLine,
            '/',
            'x',
            TodoWidgetLogic.rawLineHash(customSource.lines[0].text),
        )
        assertEquals("- [x] custom\n", customChecked!!.render())
    }

    @Test
    fun collapseToggleEditsOnlyHeadingLineAndRejectsStaleState() {
        val source = SourceFile.fromText("# Heading\n- [ ] task\n")
        val hash = TodoWidgetLogic.rawLineHash("# Heading")
        val collapsed = TodoWidgetLogic.applyCollapseToggle(
            source = source,
            lineIndex = 0,
            oldCollapsed = false,
            expectedLineHash = hash,
        )
        assertNotNull(collapsed)
        assertEquals("# > Heading\n- [ ] task\n", collapsed!!.render())

        val collapsedHash = TodoWidgetLogic.rawLineHash("# > Heading")
        val expanded = TodoWidgetLogic.applyCollapseToggle(
            source = collapsed,
            lineIndex = 0,
            oldCollapsed = true,
            expectedLineHash = collapsedHash,
        )
        assertNotNull(expanded)
        assertEquals("# Heading\n- [ ] task\n", expanded!!.render())
        // Snapshot reflects file collapse after toggle.
        val snap = TodoWidgetLogic.snapshot(MarkdownParser.parse(collapsed))
        assertTrue(snap.categories.single().collapsed)
        assertTrue(snap.rows().none { it is WidgetRow.Task })

        // Stale hash, wrong old state and non-heading line are refused.
        assertNull(
            TodoWidgetLogic.applyCollapseToggle(
                collapsed,
                0,
                true,
                TodoWidgetLogic.rawLineHash("# > Changed"),
            ),
        )
        assertNull(
            TodoWidgetLogic.applyCollapseToggle(
                collapsed,
                0,
                false,
                collapsedHash,
            ),
        )
        assertNull(
            TodoWidgetLogic.applyCollapseToggle(
                source,
                1,
                false,
                TodoWidgetLogic.rawLineHash("- [ ] task"),
            ),
        )
        assertNull(TodoWidgetLogic.applyCollapseToggle(source, 99, false, "hash"))
    }

    @Test
    fun nextStateFollowsCheckUncheckToggleRule() {
        assertEquals('x', TodoWidgetLogic.nextState(' ', 'x'))
        assertEquals('X', TodoWidgetLogic.nextState(' ', 'X'))
        assertEquals(' ', TodoWidgetLogic.nextState('x', 'X'))
        assertEquals(' ', TodoWidgetLogic.nextState('X', 'x'))
        assertEquals('x', TodoWidgetLogic.nextState('/', 'x'))
        assertEquals('X', TodoWidgetLogic.nextState('-', 'X'))
    }

    @Test
    fun perWidgetFileOverrideSelectsItsOwnFileOrFallsBackToCurrent() {
        val a = RecentFile("content://docs/a.md", "a.md", "/storage/a.md")
        val b = RecentFile("content://docs/b.md", "b.md", "/storage/b.md")
        val state = RecentFilesState(entries = listOf(a, b), currentUri = a.uri)
        assertEquals(a.uri, TodoWidgetLogic.resolveWidgetFile(null, state)?.uri)
        assertEquals(a.uri, TodoWidgetLogic.resolveWidgetFile("   ", state)?.uri)
        val selectedB = TodoWidgetLogic.resolveWidgetFile(b.uri, state)
        assertEquals(b.uri, selectedB?.uri)
        assertEquals("b.md", selectedB?.displayName)
        assertEquals("/storage/b.md", selectedB?.path)
        // An override no longer in recents still resolves to that URI (unavailable fallback).
        val stale = TodoWidgetLogic.resolveWidgetFile(
            "content://x/raw%3A%2Fstorage%2FDownload%2Fqa.md",
            state,
        )
        assertEquals("content://x/raw%3A%2Fstorage%2FDownload%2Fqa.md", stale?.uri)
        assertEquals("qa.md", stale?.displayName)
    }

    @Test
    fun perWidgetThemeOverrideUsesOwnThemeAndDefaultAccentElseFollowsApp() {
        val mocha = ThemeCatalog.byIdOrDefault("catppuccin-mocha")
        val appAccent = AccentRole.LAVENDER
        val follow = TodoWidgetLogic.resolveWidgetTheme(null, mocha, appAccent)
        assertEquals(mocha, follow.theme)
        assertEquals(appAccent, follow.accentRole)
        assertEquals(follow, TodoWidgetLogic.resolveWidgetTheme("no-such-theme", mocha, appAccent))

        val nordLight = ThemeCatalog.byId("nord-light")!!
        val override = TodoWidgetLogic.resolveWidgetTheme("nord-light", mocha, appAccent)
        assertEquals(nordLight, override.theme)
        assertEquals(nordLight.defaultAccent, override.accentRole)
        assertEquals(true, override.theme.isLight)
        assertEquals(false, follow.theme.isLight)
    }

    @Test
    fun perWidgetBackgroundOverrideIsIndependentFromGlobalAndFallsBack() {
        // No override: legacy global parse semantics apply.
        assertEquals(
            WidgetBackground.parse("#112233", 70),
            TodoWidgetLogic.resolveWidgetBackground(null, null, "#112233", 70),
        )
        // Full override wins over global color/opacity.
        val override = TodoWidgetLogic.resolveWidgetBackground("#abcdef", 25, "#112233", 70)
        assertEquals("#abcdef", override.customHex)
        assertEquals(25, override.opacityPercent)
        // Theme-color override with opacity override stays independent.
        val themeOverride = TodoWidgetLogic.resolveWidgetBackground("theme", 0, "#112233", 70)
        assertTrue(themeOverride.usesThemeColor)
        assertEquals(0, themeOverride.opacityPercent)
        assertTrue(themeOverride.isFullyTransparent)
        // Partial overrides fall back per missing key to the global pref.
        val colorOnly = TodoWidgetLogic.resolveWidgetBackground("#445566", null, "theme", 60)
        assertEquals("#445566", colorOnly.customHex)
        assertEquals(60, colorOnly.opacityPercent)
        val opacityOnly = TodoWidgetLogic.resolveWidgetBackground(null, 15, "#778899", 90)
        assertEquals("#778899", opacityOnly.customHex)
        assertEquals(15, opacityOnly.opacityPercent)
    }

    @Test
    fun widgetBackgroundSupportsAnyColorAndContinuousOpacity() {
        val mocha = ThemeCatalog.byIdOrDefault(null)
        val base = mocha.baseArgb(BaseRole.BASE)
        val default = WidgetBackground.parse(null, null)
        assertEquals(WidgetBackground.DEFAULT, default)
        assertTrue(default.usesThemeColor)
        assertEquals(100, default.opacityPercent)
        assertEquals(0, default.transparencyPercent)
        assertEquals("theme", default.colorPrefValue())
        assertEquals(base, default.fillArgb(mocha))

        // Legacy binary transparent maps to theme color at 0% opacity.
        val legacyTransparent = WidgetBackground.parse(" TRANSPARENT ", null)
        assertTrue(legacyTransparent.usesThemeColor)
        assertEquals(0, legacyTransparent.opacityPercent)
        assertEquals(100, legacyTransparent.transparencyPercent)
        assertTrue(legacyTransparent.isFullyTransparent)
        assertEquals(0, legacyTransparent.fillArgb(mocha))

        // Explicit opacity pref overrides the legacy transparent default.
        val themed = WidgetBackground.parse("transparent", 55)
        assertTrue(themed.usesThemeColor)
        assertEquals(55, themed.opacityPercent)
        val themedAlpha = ((55 * 255) + 50) / 100
        assertEquals((base and 0x00FFFFFF) or (themedAlpha shl 24), themed.fillArgb(mocha))

        // Any custom RGB color, normalized case-insensitively, with continuous opacity.
        val custom = WidgetBackground.parse(" #AaBbCc ", 40)
        assertEquals("#aabbcc", custom.customHex)
        assertFalse(custom.usesThemeColor)
        assertEquals(40, custom.opacityPercent)
        assertEquals(60, custom.transparencyPercent)
        assertEquals("#aabbcc", custom.colorPrefValue())
        val customAlpha = ((40 * 255) + 50) / 100
        assertEquals(
            (parseHex("#aabbcc") and 0x00FFFFFF) or (customAlpha shl 24),
            custom.fillArgb(mocha),
        )
        assertEquals(WidgetBackground("#010203", 100), WidgetBackground(customHex = "#010203"))
        assertEquals("#010203", WidgetBackground.normalizeHex(" #010203 "))

        // Invalid/unknown values fall back safely.
        assertEquals(WidgetBackground(), WidgetBackground.parse("bogus", null))
        assertEquals(WidgetBackground(), WidgetBackground.parse("#12345", 100))
        assertNull(WidgetBackground.normalizeHex("#abc"))
        assertNull(WidgetBackground.normalizeHex("#gggggg"))
        assertNull(WidgetBackground.normalizeHex("aabbcc"))
    }
}
