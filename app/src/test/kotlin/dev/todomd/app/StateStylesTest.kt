package dev.todomd.app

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
            TaskStateKind.IN_PROGRESS to (AccentRole.YELLOW to null),
            TaskStateKind.FORWARDED to (AccentRole.BLUE to null),
            TaskStateKind.SCHEDULED to (AccentRole.SAPPHIRE to null),
            TaskStateKind.CANCELLED to (AccentRole.RED to null),
            TaskStateKind.QUESTION to (AccentRole.YELLOW to null),
            TaskStateKind.IMPORTANT to (AccentRole.PEACH to null),
            TaskStateKind.STAR to (AccentRole.YELLOW to null),
            TaskStateKind.QUOTE to (AccentRole.MAUVE to null),
            TaskStateKind.LOCATION to (AccentRole.SAPPHIRE to null),
            TaskStateKind.BOOKMARK to (AccentRole.SAPPHIRE to null),
            TaskStateKind.INFO to (AccentRole.GREEN to null),
            TaskStateKind.SAVED to (AccentRole.GREEN to null),
            TaskStateKind.IDEA to (AccentRole.YELLOW to null),
            TaskStateKind.THUMBS_UP to (AccentRole.GREEN to null),
            TaskStateKind.THUMBS_DOWN to (null to BaseRole.OVERLAY2),
            TaskStateKind.FLAG to (null to BaseRole.OVERLAY2),
            TaskStateKind.KEY to (AccentRole.YELLOW to null),
            TaskStateKind.WIN to (AccentRole.SAPPHIRE to null),
            TaskStateKind.UP to (AccentRole.GREEN to null),
            TaskStateKind.DOWN to (null to BaseRole.OVERLAY2),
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
        assertEquals(0xFFF38BA8.toInt(), StateStyles.of(TaskStateKind.CANCELLED).argb(mocha))
        assertEquals(0xFFFAB387.toInt(), StateStyles.of(TaskStateKind.IMPORTANT).argb(mocha))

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
                AccentRole.PINK, AccentRole.PEACH, AccentRole.YELLOW,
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
        assertEquals(AccentRole.PINK, HeadingStyles.accentRole(0))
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
}
