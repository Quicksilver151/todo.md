package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconCatalogTest {
    private val expectedIds = listOf(
        "default", "default-light", "check", "check-light", "star", "star-light",
        "question", "question-light", "in-progress", "in-progress-light",
        "important", "important-light",
    )

    @Test
    fun catalogHasTwelveUniqueDarkAndLightVariantsWithExpectedIdsAndNames() {
        assertEquals(12, IconCatalog.variants.size)
        assertEquals(expectedIds, IconCatalog.variants.map { it.id })
        assertEquals(expectedIds.toSet().size, IconCatalog.variants.size)
        val expectedNames = mapOf(
            "default" to "todo.md",
            "default-light" to "todo.md Light",
            "check" to "Check",
            "check-light" to "Check Light",
            "star" to "Star",
            "star-light" to "Star Light",
            "question" to "Question",
            "question-light" to "Question Light",
            "in-progress" to "In progress",
            "in-progress-light" to "In progress Light",
            "important" to "Important",
            "important-light" to "Important Light",
        )
        for (variant in IconCatalog.variants) {
            assertEquals(expectedNames[variant.id], variant.displayName)
            assertTrue(variant.displayName.isNotBlank())
            assertTrue("${variant.id} iconRes", variant.iconRes != 0)
        }
        // Unique icons and aliases.
        assertEquals(12, IconCatalog.variants.map { it.iconRes }.toSet().size)
        assertEquals(12, IconCatalog.variants.map { it.aliasClassName }.toSet().size)
        // Six dark/light pairs (interleaved, dark first in each pair).
        for (i in 0 until 12 step 2) {
            val dark = IconCatalog.variants[i]
            val light = IconCatalog.variants[i + 1]
            assertFalse(dark.id.endsWith("-light"))
            assertEquals(dark.id + "-light", light.id)
            assertEquals(dark.displayName + " Light", light.displayName)
            assertFalse(dark.isLight)
            assertTrue(light.isLight)
            assertTrue(dark.foregroundRes != 0)
            assertTrue(light.foregroundRes != 0)
            assertTrue(dark.foregroundRes != light.foregroundRes)
            assertEquals(R.color.mantle, dark.backgroundRes)
            assertEquals(R.color.mantle_light, light.backgroundRes)
        }
    }

    @Test
    fun defaultVariantIsTheOldAppTodoMdMark() {
        assertEquals("default", IconCatalog.DEFAULT_ID)
        assertEquals("default", IconCatalog.default.id)
        assertEquals("todo.md", IconCatalog.default.displayName)
        assertTrue(IconCatalog.default.isDefault)
        assertEquals(R.mipmap.ic_launcher_default, IconCatalog.default.iconRes)
        assertEquals("com.renderinguser.todomd.IconDefault", IconCatalog.default.aliasClassName)
        assertEquals(1, IconCatalog.variants.count { it.isDefault })
        for (variant in IconCatalog.variants) {
            if (variant.id != "default") assertFalse("${variant.id} must not be default", variant.isDefault)
        }
    }

    @Test
    fun idToAliasAndIconMapping() {
        val expected = mapOf(
            "default" to Pair("com.renderinguser.todomd.IconDefault", R.mipmap.ic_launcher_default),
            "default-light" to Pair("com.renderinguser.todomd.IconDefaultLight", R.mipmap.ic_launcher_default_light),
            "check" to Pair("com.renderinguser.todomd.IconCheck", R.mipmap.ic_launcher_check),
            "check-light" to Pair("com.renderinguser.todomd.IconCheckLight", R.mipmap.ic_launcher_check_light),
            "star" to Pair("com.renderinguser.todomd.IconStar", R.mipmap.ic_launcher_star),
            "star-light" to Pair("com.renderinguser.todomd.IconStarLight", R.mipmap.ic_launcher_star_light),
            "question" to Pair("com.renderinguser.todomd.IconQuestion", R.mipmap.ic_launcher_question),
            "question-light" to Pair("com.renderinguser.todomd.IconQuestionLight", R.mipmap.ic_launcher_question_light),
            "in-progress" to Pair("com.renderinguser.todomd.IconInProgress", R.mipmap.ic_launcher_in_progress),
            "in-progress-light" to Pair("com.renderinguser.todomd.IconInProgressLight", R.mipmap.ic_launcher_in_progress_light),
            "important" to Pair("com.renderinguser.todomd.IconImportant", R.mipmap.ic_launcher_important),
            "important-light" to Pair("com.renderinguser.todomd.IconImportantLight", R.mipmap.ic_launcher_important_light),
        )
        for ((id, pair) in expected) {
            val variant = IconCatalog.byId(id)!!
            assertEquals(pair.first, variant.aliasClassName)
            assertEquals(pair.second, variant.iconRes)
            assertEquals(variant, IconCatalog.variant(id))
            assertEquals(id, IconCatalog.resolveId(id))
        }
        for (variant in IconCatalog.variants) {
            assertTrue(variant.aliasClassName.startsWith("com.renderinguser.todomd.Icon"))
        }
    }

    @Test
    fun unknownOrMissingIdsFallBackToDefault() {
        assertNull(IconCatalog.byId(null))
        assertNull(IconCatalog.byId("nope"))
        assertNull(IconCatalog.byId("DEFAULT"))
        assertEquals(IconCatalog.default, IconCatalog.variant(null))
        assertEquals(IconCatalog.default, IconCatalog.variant("nope"))
        assertEquals("default", IconCatalog.resolveId(null))
        assertEquals("default", IconCatalog.resolveId(""))
        assertEquals("default", IconCatalog.resolveId("legacy-id"))
        assertEquals(AliasSwitchPlan(
            targetVariantId = "default",
            aliasToEnable = "com.renderinguser.todomd.IconDefault",
            aliasesToDisable = IconCatalog.variants.filter { it.id != "default" }.map { it.aliasClassName },
            needsChange = true,
        ), IconCatalog.switchPlan("nope", setOf("com.renderinguser.todomd.IconStar")))
    }

    @Test
    fun switchPlanIsNoOpWhenStoredAliasIsAlreadyTheOnlyEnabledOne() {
        val enabled = setOf("com.renderinguser.todomd.IconDefault")
        val plan = IconCatalog.switchPlan("default", enabled)
        assertEquals("default", plan.targetVariantId)
        assertEquals("com.renderinguser.todomd.IconDefault", plan.aliasToEnable)
        assertFalse(plan.needsChange)
        assertEquals(11, plan.aliasesToDisable.size)
        assertFalse("com.renderinguser.todomd.IconDefault" in plan.aliasesToDisable)
        assertTrue("com.renderinguser.todomd.IconCheck" in plan.aliasesToDisable)
        assertTrue("com.renderinguser.todomd.IconImportant" in plan.aliasesToDisable)

        // Same for a non-default variant that is the only enabled alias.
        val checkPlan = IconCatalog.switchPlan("check", setOf("com.renderinguser.todomd.IconCheck"))
        assertEquals("check", checkPlan.targetVariantId)
        assertEquals("com.renderinguser.todomd.IconCheck", checkPlan.aliasToEnable)
        assertFalse(checkPlan.needsChange)
        assertFalse("com.renderinguser.todomd.IconCheck" in checkPlan.aliasesToDisable)
        assertTrue("com.renderinguser.todomd.IconDefault" in checkPlan.aliasesToDisable)
    }

    @Test
    fun switchPlanEnablesTargetAndDisablesEveryOtherAlias() {
        // Switching from default to check.
        val plan = IconCatalog.switchPlan("check", setOf("com.renderinguser.todomd.IconDefault"))
        assertTrue(plan.needsChange)
        assertEquals("check", plan.targetVariantId)
        assertEquals("com.renderinguser.todomd.IconCheck", plan.aliasToEnable)
        assertEquals(
            IconCatalog.variants.filter { it.id != "check" }.map { it.aliasClassName },
            plan.aliasesToDisable,
        )

        // Interrupted/duplicated state: two aliases enabled -> heal to target only.
        val heal = IconCatalog.switchPlan(
            "star",
            setOf("com.renderinguser.todomd.IconCheck", "com.renderinguser.todomd.IconStar", "com.renderinguser.todomd.IconQuestion"),
        )
        assertTrue(heal.needsChange)
        assertEquals("com.renderinguser.todomd.IconStar", heal.aliasToEnable)
        assertTrue("com.renderinguser.todomd.IconCheck" in heal.aliasesToDisable)
        assertTrue("com.renderinguser.todomd.IconQuestion" in heal.aliasesToDisable)
        assertFalse("com.renderinguser.todomd.IconStar" in heal.aliasesToDisable)

        // Missing target: target enabled, others still listed for disabling.
        val missing = IconCatalog.switchPlan(null, emptySet())
        assertTrue(missing.needsChange)
        assertEquals("default", missing.targetVariantId)
        assertEquals("com.renderinguser.todomd.IconDefault", missing.aliasToEnable)
        assertEquals(11, missing.aliasesToDisable.size)

        // Non-default stored id with only the default alias enabled -> real switch.
        val fromDefault = IconCatalog.switchPlan("in-progress", setOf("com.renderinguser.todomd.IconDefault"))
        assertTrue(fromDefault.needsChange)
        assertEquals("in-progress", fromDefault.targetVariantId)
        assertEquals("com.renderinguser.todomd.IconInProgress", fromDefault.aliasToEnable)
        assertTrue("com.renderinguser.todomd.IconDefault" in fromDefault.aliasesToDisable)
        assertFalse("com.renderinguser.todomd.IconInProgress" in fromDefault.aliasesToDisable)
    }

    @Test
    fun everyVariantCanBeTheOnlyEnabledAlias() {
        for (variant in IconCatalog.variants) {
            val plan = IconCatalog.switchPlan(variant.id, setOf("com.renderinguser.todomd.IconDefault", variant.aliasClassName))
            // Default enabled alongside a non-default target is the only case needing change.
            if (variant.id == "default") {
                assertFalse(plan.needsChange)
            } else {
                assertTrue(plan.needsChange)
            }
            assertEquals(variant.aliasClassName, plan.aliasToEnable)
            assertEquals(11, plan.aliasesToDisable.size)
            assertEquals("com.renderinguser.todomd.IconDefault", IconCatalog.default.aliasClassName)
        }
    }
}
