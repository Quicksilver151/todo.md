package com.renderinguser.tomd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconCatalogTest {
    private val expectedIds = listOf("default", "check", "star", "question", "in-progress", "important")

    @Test
    fun catalogHasSixUniqueVariantsWithExpectedIdsAndNames() {
        assertEquals(6, IconCatalog.variants.size)
        assertEquals(expectedIds, IconCatalog.variants.map { it.id })
        assertEquals(expectedIds.toSet().size, IconCatalog.variants.size)
        val expectedNames = mapOf(
            "default" to "todo.md",
            "check" to "Check",
            "star" to "Star",
            "question" to "Question",
            "in-progress" to "In progress",
            "important" to "Important",
        )
        for (variant in IconCatalog.variants) {
            assertEquals(expectedNames[variant.id], variant.displayName)
            assertTrue(variant.displayName.isNotBlank())
            assertTrue("${variant.id} iconRes", variant.iconRes != 0)
        }
        // Unique icons and aliases.
        assertEquals(6, IconCatalog.variants.map { it.iconRes }.toSet().size)
        assertEquals(6, IconCatalog.variants.map { it.aliasClassName }.toSet().size)
    }

    @Test
    fun defaultVariantIsTheOldAppTodoMdMark() {
        assertEquals("default", IconCatalog.DEFAULT_ID)
        assertEquals("default", IconCatalog.default.id)
        assertEquals("todo.md", IconCatalog.default.displayName)
        assertTrue(IconCatalog.default.isDefault)
        assertEquals(R.mipmap.ic_launcher_default, IconCatalog.default.iconRes)
        assertEquals("com.renderinguser.tomd.IconDefault", IconCatalog.default.aliasClassName)
        assertEquals(1, IconCatalog.variants.count { it.isDefault })
        for (variant in IconCatalog.variants) {
            if (variant.id != "default") assertFalse("${variant.id} must not be default", variant.isDefault)
        }
    }

    @Test
    fun idToAliasAndIconMapping() {
        val expected = mapOf(
            "default" to Pair("com.renderinguser.tomd.IconDefault", R.mipmap.ic_launcher_default),
            "check" to Pair("com.renderinguser.tomd.IconCheck", R.mipmap.ic_launcher_check),
            "star" to Pair("com.renderinguser.tomd.IconStar", R.mipmap.ic_launcher_star),
            "question" to Pair("com.renderinguser.tomd.IconQuestion", R.mipmap.ic_launcher_question),
            "in-progress" to Pair("com.renderinguser.tomd.IconInProgress", R.mipmap.ic_launcher_in_progress),
            "important" to Pair("com.renderinguser.tomd.IconImportant", R.mipmap.ic_launcher_important),
        )
        for ((id, pair) in expected) {
            val variant = IconCatalog.byId(id)!!
            assertEquals(pair.first, variant.aliasClassName)
            assertEquals(pair.second, variant.iconRes)
            assertEquals(variant, IconCatalog.variant(id))
            assertEquals(id, IconCatalog.resolveId(id))
        }
        for (variant in IconCatalog.variants) {
            assertTrue(variant.aliasClassName.startsWith("com.renderinguser.tomd.Icon"))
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
            aliasToEnable = "com.renderinguser.tomd.IconDefault",
            aliasesToDisable = IconCatalog.variants.filter { it.id != "default" }.map { it.aliasClassName },
            needsChange = true,
        ), IconCatalog.switchPlan("nope", setOf("com.renderinguser.tomd.IconStar")))
    }

    @Test
    fun switchPlanIsNoOpWhenStoredAliasIsAlreadyTheOnlyEnabledOne() {
        val enabled = setOf("com.renderinguser.tomd.IconDefault")
        val plan = IconCatalog.switchPlan("default", enabled)
        assertEquals("default", plan.targetVariantId)
        assertEquals("com.renderinguser.tomd.IconDefault", plan.aliasToEnable)
        assertFalse(plan.needsChange)
        assertEquals(5, plan.aliasesToDisable.size)
        assertFalse("com.renderinguser.tomd.IconDefault" in plan.aliasesToDisable)
        assertTrue("com.renderinguser.tomd.IconCheck" in plan.aliasesToDisable)
        assertTrue("com.renderinguser.tomd.IconImportant" in plan.aliasesToDisable)

        // Same for a non-default variant that is the only enabled alias.
        val checkPlan = IconCatalog.switchPlan("check", setOf("com.renderinguser.tomd.IconCheck"))
        assertEquals("check", checkPlan.targetVariantId)
        assertEquals("com.renderinguser.tomd.IconCheck", checkPlan.aliasToEnable)
        assertFalse(checkPlan.needsChange)
        assertFalse("com.renderinguser.tomd.IconCheck" in checkPlan.aliasesToDisable)
        assertTrue("com.renderinguser.tomd.IconDefault" in checkPlan.aliasesToDisable)
    }

    @Test
    fun switchPlanEnablesTargetAndDisablesEveryOtherAlias() {
        // Switching from default to check.
        val plan = IconCatalog.switchPlan("check", setOf("com.renderinguser.tomd.IconDefault"))
        assertTrue(plan.needsChange)
        assertEquals("check", plan.targetVariantId)
        assertEquals("com.renderinguser.tomd.IconCheck", plan.aliasToEnable)
        assertEquals(
            IconCatalog.variants.filter { it.id != "check" }.map { it.aliasClassName },
            plan.aliasesToDisable,
        )

        // Interrupted/duplicated state: two aliases enabled -> heal to target only.
        val heal = IconCatalog.switchPlan(
            "star",
            setOf("com.renderinguser.tomd.IconCheck", "com.renderinguser.tomd.IconStar", "com.renderinguser.tomd.IconQuestion"),
        )
        assertTrue(heal.needsChange)
        assertEquals("com.renderinguser.tomd.IconStar", heal.aliasToEnable)
        assertTrue("com.renderinguser.tomd.IconCheck" in heal.aliasesToDisable)
        assertTrue("com.renderinguser.tomd.IconQuestion" in heal.aliasesToDisable)
        assertFalse("com.renderinguser.tomd.IconStar" in heal.aliasesToDisable)

        // Missing target: target enabled, others still listed for disabling.
        val missing = IconCatalog.switchPlan(null, emptySet())
        assertTrue(missing.needsChange)
        assertEquals("default", missing.targetVariantId)
        assertEquals("com.renderinguser.tomd.IconDefault", missing.aliasToEnable)
        assertEquals(5, missing.aliasesToDisable.size)

        // Non-default stored id with only the default alias enabled -> real switch.
        val fromDefault = IconCatalog.switchPlan("in-progress", setOf("com.renderinguser.tomd.IconDefault"))
        assertTrue(fromDefault.needsChange)
        assertEquals("in-progress", fromDefault.targetVariantId)
        assertEquals("com.renderinguser.tomd.IconInProgress", fromDefault.aliasToEnable)
        assertTrue("com.renderinguser.tomd.IconDefault" in fromDefault.aliasesToDisable)
        assertFalse("com.renderinguser.tomd.IconInProgress" in fromDefault.aliasesToDisable)
    }

    @Test
    fun everyVariantCanBeTheOnlyEnabledAlias() {
        for (variant in IconCatalog.variants) {
            val plan = IconCatalog.switchPlan(variant.id, setOf("com.renderinguser.tomd.IconDefault", variant.aliasClassName))
            // Default enabled alongside a non-default target is the only case needing change.
            if (variant.id == "default") {
                assertFalse(plan.needsChange)
            } else {
                assertTrue(plan.needsChange)
            }
            assertEquals(variant.aliasClassName, plan.aliasToEnable)
            assertEquals(5, plan.aliasesToDisable.size)
            assertEquals("com.renderinguser.tomd.IconDefault", IconCatalog.default.aliasClassName)
        }
    }
}
