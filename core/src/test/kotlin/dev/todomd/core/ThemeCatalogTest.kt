package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ThemeCatalogTest {
    private val hexRegex = Regex("^#[0-9a-f]{6}$")

    @Test
    fun catalogHasAllTwentyTwoThemes() {
        assertEquals(22, ThemeCatalog.all.size)
        val expectedIds = listOf(
            "catppuccin-mocha", "catppuccin-macchiato", "catppuccin-frappe", "catppuccin-latte",
            "nord", "nord-light", "gruvbox-dark", "gruvbox-light",
            "material-dark", "material-light", "github-dark", "github-light",
            "tokyo-night", "tokyo-night-day", "one-dark", "one-light",
            "rose-pine", "rose-pine-dawn", "ayu-dark", "dracula",
            "solarized-dark", "solarized-light",
        )
        assertEquals(expectedIds, ThemeCatalog.all.map { it.id })
        assertEquals(22, ThemeCatalog.all.map { it.id }.toSet().size)
        assertEquals(22, ThemeCatalog.all.map { it.displayName }.toSet().size)
        for (theme in ThemeCatalog.all) {
            assertTrue(theme.id.matches(Regex("^[a-z0-9-]+$")))
            assertTrue(theme.displayName.isNotBlank())
            assertEquals(theme, ThemeCatalog.byId(theme.id))
        }
        assertTrue(ThemeCatalog.byId("Catppuccin Mocha") == null)
    }

    @Test
    fun everyThemeDefinesAllRolesWithValidHex() {
        for (theme in ThemeCatalog.all) {
            assertEquals("base roles of ${theme.id}", BaseRole.entries.toSet(), theme.allBaseColors.keys)
            assertEquals("accent roles of ${theme.id}", AccentRole.entries.toSet(), theme.allAccentColors.keys)
            assertEquals(12, theme.allBaseColors.size)
            assertEquals(14, theme.allAccentColors.size)
            for (role in BaseRole.entries) {
                val hex = theme.baseHex(role)
                assertTrue("${theme.id} base $role = '$hex'", hexRegex.matches(hex))
                assertEquals(theme.allBaseColors.getValue(role), hex)
            }
            for (role in AccentRole.entries) {
                val hex = theme.accentHex(role)
                assertTrue("${theme.id} accent $role = '$hex'", hexRegex.matches(hex))
                assertEquals(theme.allAccentColors.getValue(role), hex)
            }
            // Default accent is one of the 14 roles.
            assertNotNull(theme.accentHex(theme.defaultAccent))
        }
    }

    @Test
    fun defaultIsCatppuccinMochaWithLavenderAccent() {
        assertSame(ThemeCatalog.MOCHA, ThemeCatalog.default)
        assertEquals("catppuccin-mocha", ThemeCatalog.default.id)
        assertEquals("Catppuccin Mocha", ThemeCatalog.default.displayName)
        assertFalse(ThemeCatalog.default.isLight)
        assertEquals(AccentRole.LAVENDER, ThemeCatalog.default.defaultAccent)
        assertEquals(AccentRole.LAVENDER, ThemeCatalog.defaultAccentRole)
        assertEquals("#b4befe", ThemeCatalog.default.accentHex(AccentRole.LAVENDER))
        assertSame(ThemeCatalog.MOCHA, ThemeCatalog.byIdOrDefault(null))
        assertSame(ThemeCatalog.MOCHA, ThemeCatalog.byIdOrDefault("does-not-exist"))
        assertSame(ThemeCatalog.DRACULA, ThemeCatalog.byIdOrDefault("dracula"))
    }

    @Test
    fun mochaBaseAndAccentHexesMatchPlan() {
        val mocha = ThemeCatalog.MOCHA
        val expectedBase = mapOf(
            BaseRole.BASE to "#1e1e2e",
            BaseRole.MANTLE to "#181825",
            BaseRole.CRUST to "#11111b",
            BaseRole.SURFACE0 to "#313244",
            BaseRole.SURFACE1 to "#45475a",
            BaseRole.SURFACE2 to "#585b70",
            BaseRole.OVERLAY0 to "#6c7086",
            BaseRole.OVERLAY1 to "#7f849c",
            BaseRole.OVERLAY2 to "#9399b2",
            BaseRole.SUBTEXT0 to "#a6adc8",
            BaseRole.SUBTEXT1 to "#bac2de",
            BaseRole.TEXT to "#cdd6f4",
        )
        val expectedAccents = mapOf(
            AccentRole.ROSEWATER to "#f5e0dc",
            AccentRole.FLAMINGO to "#f2cdcd",
            AccentRole.PINK to "#f5c2e7",
            AccentRole.MAUVE to "#cba6f7",
            AccentRole.RED to "#f38ba8",
            AccentRole.MAROON to "#eba0ac",
            AccentRole.PEACH to "#fab387",
            AccentRole.YELLOW to "#f9e2af",
            AccentRole.GREEN to "#a6e3a1",
            AccentRole.TEAL to "#94e2d5",
            AccentRole.SKY to "#89dceb",
            AccentRole.SAPPHIRE to "#74c7ec",
            AccentRole.BLUE to "#89b4fa",
            AccentRole.LAVENDER to "#b4befe",
        )
        for ((role, hex) in expectedBase) assertEquals("Mocha $role", hex, mocha.baseHex(role))
        for ((role, hex) in expectedAccents) assertEquals("Mocha $role", hex, mocha.accentHex(role))
        assertEquals(BaseRole.entries.size, expectedBase.size)
        assertEquals(AccentRole.entries.size, expectedAccents.size)
    }

    @Test
    fun accentChoicesCarryAcrossAllThemesByRoleKey() {
        // Every theme defines the same role keys, so a chosen role resolves in every theme.
        val choices = listOf(AccentRole.LAVENDER, AccentRole.BLUE, AccentRole.PINK, AccentRole.GREEN)
        for (role in choices) {
            for (theme in ThemeCatalog.all) {
                assertTrue(hexRegex.matches(theme.accentHex(role)))
            }
        }
        // Every accent role has a display name for the picker.
        for (role in AccentRole.entries) {
            assertTrue(role.displayName.isNotBlank())
            assertEquals(1, AccentRole.entries.count { it.displayName == role.displayName })
        }
    }

    @Test
    fun lightFlagAndDefaultAccents() {
        val light = ThemeCatalog.all.filter { it.isLight }.map { it.id }.toSet()
        assertEquals(
            setOf(
                "catppuccin-latte", "nord-light", "gruvbox-light", "material-light",
                "github-light", "tokyo-night-day", "one-light", "rose-pine-dawn",
                "solarized-light",
            ),
            light,
        )

        val expectedDefaults = mapOf(
            "catppuccin-mocha" to AccentRole.LAVENDER,
            "catppuccin-macchiato" to AccentRole.LAVENDER,
            "catppuccin-frappe" to AccentRole.LAVENDER,
            "catppuccin-latte" to AccentRole.LAVENDER,
            "nord" to AccentRole.SKY,
            "nord-light" to AccentRole.SKY,
            "gruvbox-dark" to AccentRole.PEACH,
            "gruvbox-light" to AccentRole.TEAL,
            "material-dark" to AccentRole.BLUE,
            "material-light" to AccentRole.BLUE,
            "github-dark" to AccentRole.BLUE,
            "github-light" to AccentRole.BLUE,
            "dracula" to AccentRole.MAUVE,
            "tokyo-night" to AccentRole.BLUE,
            "tokyo-night-day" to AccentRole.BLUE,
            "one-dark" to AccentRole.BLUE,
            "one-light" to AccentRole.BLUE,
            "rose-pine" to AccentRole.MAUVE,
            "rose-pine-dawn" to AccentRole.MAUVE,
            "ayu-dark" to AccentRole.BLUE,
            "solarized-dark" to AccentRole.BLUE,
            "solarized-light" to AccentRole.BLUE,
        )
        for ((id, expected) in expectedDefaults) {
            assertEquals(id, expected, ThemeCatalog.byId(id)!!.defaultAccent)
        }
        assertEquals(ThemeCatalog.all.size, expectedDefaults.size)
    }

    @Test
    fun textReadableAgainstBaseInEveryTheme() {
        for (theme in ThemeCatalog.all) {
            val ratio = contrast(theme.baseHex(BaseRole.TEXT), theme.baseHex(BaseRole.BASE))
            assertTrue("${theme.id} text/base contrast ${"%.2f".format(ratio)} < 4.5", ratio >= 4.5)
            assertTrue(theme.baseHex(BaseRole.TEXT) != theme.baseHex(BaseRole.BASE))
        }
    }

    @Test
    fun solarizedThemesShareAccentPalette() {
        for (role in AccentRole.entries) {
            assertEquals(
                ThemeCatalog.SOLARIZED_DARK.accentHex(role),
                ThemeCatalog.SOLARIZED_LIGHT.accentHex(role),
            )
        }
        // Their base/text roles differ (dark vs light).
        assertTrue(ThemeCatalog.SOLARIZED_DARK.baseHex(BaseRole.BASE) != ThemeCatalog.SOLARIZED_LIGHT.baseHex(BaseRole.BASE))
    }

    private fun contrast(hexA: String, hexB: String): Double {
        val a = luminance(hexA)
        val b = luminance(hexB)
        val lighter = max(a, b)
        val darker = min(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun luminance(hex: String): Double {
        val r = hex.substring(1, 3).toInt(16) / 255.0
        val g = hex.substring(3, 5).toInt(16) / 255.0
        val b = hex.substring(5, 7).toInt(16) / 255.0
        fun channel(c: Double): Double = if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
    }

    @Test
    fun familiesCoverEveryThemeOnceInDarkToLightVariantOrder() {
        val families = ThemeCatalog.families
        assertEquals(11, families.size)
        assertEquals(11, families.map { it.id }.toSet().size)
        assertEquals(11, families.map { it.displayName }.toSet().size)
        val flattened = families.flatMap { it.themes }
        assertEquals(ThemeCatalog.all.size, flattened.size)
        assertEquals(ThemeCatalog.all.toSet(), flattened.toSet())
        // Catppuccin has all four variants in one row from darkest to lightest.
        val catppuccin = families.first { it.id == "catppuccin" }
        assertEquals(
            listOf("catppuccin-mocha", "catppuccin-macchiato", "catppuccin-frappe", "catppuccin-latte"),
            catppuccin.themes.map { it.id },
        )
        assertEquals(
            listOf("Mocha", "Macchiato", "Frappé", "Latte"),
            catppuccin.themes.map { catppuccin.shortName(it) },
        )
        // Within every family all dark variants precede all light variants (darkest left).
        for (family in families) {
            val seenLight = family.themes.any { it.isLight }
            if (seenLight) {
                val firstLight = family.themes.indexOfFirst { it.isLight }
                assertTrue(
                    "${family.id} has a dark theme after a light theme",
                    family.themes.drop(firstLight).all { it.isLight },
                )
            }
        }
        assertEquals("Dark", families.first { it.id == "nord" }.shortName(ThemeCatalog.NORD))
        assertEquals("Light", families.first { it.id == "nord" }.shortName(ThemeCatalog.NORD_LIGHT))
        assertEquals("Dark", families.first { it.id == "ayu" }.shortName(ThemeCatalog.AYU_DARK))
        assertEquals("Day", families.first { it.id == "tokyo-night" }.shortName(ThemeCatalog.TOKYO_NIGHT_DAY))
        assertEquals("Dawn", families.first { it.id == "rose-pine" }.shortName(ThemeCatalog.ROSE_PINE_DAWN))
    }
}
