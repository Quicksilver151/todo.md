package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceholderTest {
    @Test
    fun placeholderIsWired() {
        assertEquals("core module ready", Placeholder.READY)
    }
}
