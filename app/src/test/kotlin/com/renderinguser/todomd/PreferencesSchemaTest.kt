package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferencesSchemaTest {
    @Test
    fun schemaMismatchRequiresReset() {
        assertTrue(AppPreferences.needsSchemaReset(-1))
        assertTrue(AppPreferences.needsSchemaReset(1))
        assertFalse(AppPreferences.needsSchemaReset(AppPreferences.PREFS_SCHEMA))
    }

    @Test
    fun defaultCornerRoundnessIs8dp() {
        assertEquals(8, UiRoundness.DEFAULT_DP)
    }
}
