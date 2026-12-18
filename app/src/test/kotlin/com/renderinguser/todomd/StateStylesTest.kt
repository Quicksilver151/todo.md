package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.todomd.core.AccentRole
import dev.todomd.core.BaseRole
import dev.todomd.core.ListMarker
import dev.todomd.core.ListMarkerKind
import dev.todomd.core.TaskStateKind
import dev.todomd.core.ThemeCatalog

class StateStylesTest {
    @Test
    fun everyStateHasAUniqueIconAndOneColorRole() {
        assertEquals(TaskStateKind.entries.size, StateStyles.all.size)
        assertEquals(22, StateStyles.all.size)
        val icons = HashSet<Int>()
        for (kind in TaskStateKind.entries) {
            val style = StateStyles.of(kind)
            assertEquals(kind, style.kind)
            assertTrue("${kind.name} has no icon", style.iconRes != 0)
            assertTrue("${kind.name} icon is not unique", icons.add(style.iconRes))
            assertTrue(
                "${kind.name} needs exactly one color role",
                (style.accentRole == null) != (style.baseRole == null),
            )
        }
    }

    @Test
    fun stateColorRolesMatchPlan() {
        val expected = mapOf(
            TaskStateKind.UNCHECKED to (null to BaseRole.OVERLAY2),
            TaskStateKind.CHECKED to (AccentRole.GREEN to null),
            TaskStateKind.IN_PROGRESS to (AccentRole.TEAL to null),
            TaskStateKind.FORWARDED to (AccentRole.BLUE to null),
            TaskStateKind.SCHEDULED to (AccentRole.BLUE to null),
            TaskStateKind.CANCELLED to (null to BaseRole.OVERLAY2),
            TaskStateKind.QUESTION to (AccentRole.PEACH to null),
            TaskStateKind.IMPORTANT to (AccentRole.PEACH to null),
            TaskStateKind.STAR to (AccentRole.YELLOW to null),
            TaskStateKind.QUOTE to (AccentRole.MAUVE to null),
            TaskStateKind.LOCATION to (AccentRole.GREEN to null),
            TaskStateKind.BOOKMARK to (AccentRole.MAUVE to null),
            TaskStateKind.INFO to (AccentRole.BLUE to null),
            TaskStateKind.SAVED to (AccentRole.GREEN to null),
            TaskStateKind.IDEA to (AccentRole.YELLOW to null),
            TaskStateKind.THUMBS_UP to (AccentRole.GREEN to null),
            TaskStateKind.THUMBS_DOWN to (AccentRole.RED to null),
            TaskStateKind.FLAG to (AccentRole.PEACH to null),
            TaskStateKind.KEY to (AccentRole.YELLOW to null),
            TaskStateKind.WIN to (AccentRole.PINK to null),
            TaskStateKind.UP to (AccentRole.GREEN to null),
            TaskStateKind.DOWN to (AccentRole.RED to null),
        )
        for ((kind, roles) in expected) {
            val style = StateStyles.of(kind)
            assertEquals("${kind.name} accent", roles.first, style.accentRole)
            assertEquals("${kind.name} base", roles.second, style.baseRole)
        }
    }

    @Test
    fun onlyCheckedAndCancelledStrikeText() {
        val struck = TaskStateKind.entries.filter { StateStyles.of(it).strikeText }
        assertEquals(listOf(TaskStateKind.CHECKED, TaskStateKind.CANCELLED), struck)
    }

    @Test
    fun stateColorsResolveThroughActiveTheme() {
        val mocha = ThemeCatalog.MOCHA
        assertEquals(0xFFA6E3A1.toInt(), StateStyles.of(TaskStateKind.CHECKED).argb(mocha))
        assertEquals(0xFF9399B2.toInt(), StateStyles.of(TaskStateKind.UNCHECKED).argb(mocha))
        assertEquals(0xFF9399B2.toInt(), StateStyles.of(TaskStateKind.CANCELLED).argb(mocha))
        assertEquals(0xFFFAB387.toInt(), StateStyles.of(TaskStateKind.IMPORTANT).argb(mocha))
        assertEquals(0xFFF38BA8.toInt(), StateStyles.of(TaskStateKind.THUMBS_DOWN).argb(mocha))
        assertEquals(0xFF94E2D5.toInt(), StateStyles.of(TaskStateKind.IN_PROGRESS).argb(mocha))

        // The same state recolors under a different theme (Dracula green).
        val dracula = ThemeCatalog.DRACULA
        assertEquals(parseHex(dracula.accentHex(AccentRole.GREEN)), StateStyles.of(TaskStateKind.CHECKED).argb(dracula))
    }

    @Test
    fun hexParsingProducesOpaqueArgb() {
        assertEquals(0xFF1E1E2E.toInt(), parseHex("#1e1e2e"))
        assertEquals(0xFF000000.toInt(), parseHex("#000000"))
        assertEquals(0xFFFFFFFF.toInt(), parseHex("#ffffff"))
        assertEquals(0xFFB4BEFE.toInt(), ThemeCatalog.MOCHA.mainAccentArgb(ThemeCatalog.MOCHA.defaultAccent))
        try {
            parseHex("1e1e2e")
            throw AssertionError("expected invalid color to fail")
        } catch (_: IllegalArgumentException) {
        }
        try {
            parseHex("#GGGGGG")
            throw AssertionError("expected invalid color to fail")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun headingRolesSizesAndIcons() {
        assertEquals(
            listOf(
                AccentRole.RED, AccentRole.PEACH, AccentRole.YELLOW,
                AccentRole.GREEN, AccentRole.SAPPHIRE, AccentRole.MAUVE,
            ),
            (1..6).map { HeadingStyles.accentRole(it) },
        )
        val sizes = (1..6).map { HeadingStyles.textSizeSp(it) }
        assertEquals(24f, sizes.first())
        assertEquals(16f, sizes.last())
        for (i in 0 until sizes.size - 1) assertTrue("sizes must descend", sizes[i] > sizes[i + 1])
        val icons = (1..6).map { HeadingStyles.iconRes(it) }
        assertTrue(icons.all { it != 0 })
        assertEquals(6, icons.toSet().size)
        // Levels clamp to 1..6.
        assertEquals(AccentRole.RED, HeadingStyles.accentRole(0))
        assertEquals(AccentRole.MAUVE, HeadingStyles.accentRole(99))
        assertEquals(R.drawable.ic_chevron_down, HeadingStyles.chevronRes(false))
        assertEquals(R.drawable.ic_chevron_right, HeadingStyles.chevronRes(true))
    }

    @Test
    fun bulletMarkerRolesAndIcons() {
        for (kind in ListMarkerKind.entries) {
            if (kind == ListMarkerKind.ORDERED_DOT || kind == ListMarkerKind.ORDERED_PAREN) {
                assertEquals(AccentRole.BLUE, BulletStyles.accentRole(kind))
                assertNull(BulletStyles.markerIconRes(kind))
            } else {
                assertNotNull(BulletStyles.markerIconRes(kind))
            }
        }
        assertEquals(AccentRole.PEACH, BulletStyles.accentRole(ListMarkerKind.DASH))
        assertEquals(AccentRole.GREEN, BulletStyles.accentRole(ListMarkerKind.PLUS))
        assertEquals(AccentRole.SKY, BulletStyles.accentRole(ListMarkerKind.STAR))
        val dashIcon = BulletStyles.markerIconRes(ListMarkerKind.DASH)!!
        val plusIcon = BulletStyles.markerIconRes(ListMarkerKind.PLUS)!!
        val starIcon = BulletStyles.markerIconRes(ListMarkerKind.STAR)!!
        assertEquals(3, setOf(dashIcon, plusIcon, starIcon).size)

        assertNull(BulletStyles.orderedLabel(ListMarker("-", ListMarkerKind.DASH)))
        assertEquals("1.", BulletStyles.orderedLabel(ListMarker("1.", ListMarkerKind.ORDERED_DOT)))
        assertEquals("12)", BulletStyles.orderedLabel(ListMarker("12)", ListMarkerKind.ORDERED_PAREN)))
        assertFalse(BulletStyles.orderedLabel(ListMarker("*", ListMarkerKind.STAR)) != null)
    }

    @Test
    fun statePickerUsesFiveColumnsAndSymbolOnlyLabels() {
        assertEquals(5, StatePickerStyles.COLUMNS)
        assertEquals("", StatePickerStyles.symbolLabel(TaskStateKind.UNCHECKED))
        assertEquals("x", StatePickerStyles.symbolLabel(TaskStateKind.CHECKED))
        assertEquals("/", StatePickerStyles.symbolLabel(TaskStateKind.IN_PROGRESS))
        assertEquals(">", StatePickerStyles.symbolLabel(TaskStateKind.FORWARDED))
        assertEquals("<", StatePickerStyles.symbolLabel(TaskStateKind.SCHEDULED))
        assertEquals("-", StatePickerStyles.symbolLabel(TaskStateKind.CANCELLED))
        assertEquals("!", StatePickerStyles.symbolLabel(TaskStateKind.IMPORTANT))
        assertEquals("?", StatePickerStyles.symbolLabel(TaskStateKind.QUESTION))
        assertEquals("b", StatePickerStyles.symbolLabel(TaskStateKind.BOOKMARK))
        assertEquals("f", StatePickerStyles.symbolLabel(TaskStateKind.FLAG))
        assertEquals("l", StatePickerStyles.symbolLabel(TaskStateKind.LOCATION))
        assertEquals("p", StatePickerStyles.symbolLabel(TaskStateKind.THUMBS_UP))
        assertEquals("c", StatePickerStyles.symbolLabel(TaskStateKind.THUMBS_DOWN))
        assertEquals("u", StatePickerStyles.symbolLabel(TaskStateKind.UP))
        assertEquals("d", StatePickerStyles.symbolLabel(TaskStateKind.DOWN))
        assertEquals("w", StatePickerStyles.symbolLabel(TaskStateKind.WIN))
        val labels = TaskStateKind.entries.map { StatePickerStyles.symbolLabel(it) }
        assertEquals(22, labels.size)
        assertEquals(21, labels.filter { it.isNotEmpty() }.toSet().size)
        // Reference-app display names (accessibility descriptions only).
        assertEquals("Todo", TaskStateKind.UNCHECKED.displayName)
        assertEquals("Done", TaskStateKind.CHECKED.displayName)
        assertEquals("Paper Plane", TaskStateKind.FORWARDED.displayName)
        assertEquals("Business", TaskStateKind.SCHEDULED.displayName)
        assertEquals("Fire / Urgent", TaskStateKind.FLAG.displayName)
        assertEquals("Location", TaskStateKind.LOCATION.displayName)
        assertEquals("Pro", TaskStateKind.THUMBS_UP.displayName)
        assertEquals("Con", TaskStateKind.THUMBS_DOWN.displayName)
        assertEquals("Up stocks", TaskStateKind.UP.displayName)
        assertEquals("Down stocks", TaskStateKind.DOWN.displayName)
        assertEquals("Birthday cake", TaskStateKind.WIN.displayName)
    }

    @Test
    fun statePickerIsPerfectGroupedGridWithoutCheckStates() {
        val picker = StatePickerStyles.states
        assertEquals(20, picker.size)
        assertEquals(0, picker.size % StatePickerStyles.COLUMNS)
        assertEquals(4, picker.size / StatePickerStyles.COLUMNS)
        assertFalse(TaskStateKind.UNCHECKED in picker)
        assertFalse(TaskStateKind.CHECKED in picker)
        assertEquals(
            TaskStateKind.entries.toSet() - setOf(TaskStateKind.UNCHECKED, TaskStateKind.CHECKED),
            picker.toSet(),
        )
        val rows = picker.chunked(StatePickerStyles.COLUMNS)
        assertEquals(4, rows.size)
        // Row 1 — circular badges only.
        assertEquals(
            listOf(
                TaskStateKind.IN_PROGRESS,
                TaskStateKind.CANCELLED,
                TaskStateKind.INFO,
                TaskStateKind.QUESTION,
                TaskStateKind.LOCATION,
            ),
            rows[0],
        )
        // Rows 2–3 right 2×2 block (cols 4–5) — positive/negative pairs:
        // negatives column 4 (index 3), positives column 5 (index 4, positive on right).
        assertEquals(TaskStateKind.THUMBS_DOWN, rows[1][3])
        assertEquals(TaskStateKind.THUMBS_UP, rows[1][4])
        assertEquals(TaskStateKind.DOWN, rows[2][3])
        assertEquals(TaskStateKind.UP, rows[2][4])
        // Remaining 11 cells — miscellaneous (rows 2–3 cols 1–3 plus row 4).
        val misc = rows[1].dropLast(2) + rows[2].dropLast(2) + rows[3]
        assertEquals(11, misc.size)
        // Bookmarks together at bottom right: regular b immediately left of check-bookmark S.
        assertEquals(TaskStateKind.BOOKMARK, rows[3][3])
        assertEquals(TaskStateKind.SAVED, rows[3][4])
        assertEquals(TaskStateKind.IMPORTANT, rows[3][2])
        // Requested misc placement: f row 2 col 3, I row 3 col 1.
        assertEquals(TaskStateKind.FLAG, rows[1][2])
        assertEquals(TaskStateKind.IDEA, rows[2][0])
        assertEquals(
            setOf(
                TaskStateKind.FORWARDED,
                TaskStateKind.SCHEDULED,
                TaskStateKind.BOOKMARK,
                TaskStateKind.FLAG,
                TaskStateKind.STAR,
                TaskStateKind.KEY,
                TaskStateKind.WIN,
                TaskStateKind.QUOTE,
                TaskStateKind.SAVED,
                TaskStateKind.IDEA,
                TaskStateKind.IMPORTANT,
            ),
            misc.toSet(),
        )
        // Every picker state has a non-empty symbol label.
        assertTrue(picker.all { StatePickerStyles.symbolLabel(it).isNotEmpty() })
    }

    @Test
    fun statePickerUsesDarkCompactPaletteAndHalfScreenCap() {
        assertEquals(BaseRole.MANTLE, StatePickerStyles.sheetBackgroundRole())
        assertEquals(BaseRole.SURFACE0, StatePickerStyles.tileBackgroundRole(selected = false))
        assertEquals(BaseRole.SURFACE1, StatePickerStyles.tileBackgroundRole(selected = true))
        assertEquals(BaseRole.SURFACE2, StatePickerStyles.handleRole())
        assertTrue(StatePickerStyles.MAX_HEIGHT_FRACTION <= 0.5f)
        assertEquals(0, StatePickerStyles.maxSheetHeightPx(1))
        assertEquals(500, StatePickerStyles.maxSheetHeightPx(1000))
        assertEquals(0, StatePickerStyles.maxSheetHeightPx(-10))
        assertTrue(StatePickerStyles.TILE_SIZE_DP <= 48)
        assertEquals(12, StatePickerStyles.TILE_RADIUS_DP)
        assertTrue(StatePickerStyles.CELL_MARGIN_H_DP <= 4)
        assertTrue(StatePickerStyles.CELL_MARGIN_V_DP <= 4)
        assertTrue(StatePickerStyles.SYMBOL_TEXT_SP <= 12f)
    }
}
