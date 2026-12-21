package com.renderinguser.todomd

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
}
