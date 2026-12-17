package dev.todomd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskStatesTest {
    @Test
    fun hasAll22MarkviewStates() {
        assertEquals(22, TaskStates.all.size)
        assertEquals(22, TaskStateKind.entries.size)
        assertEquals(
            listOf(
                TaskStateKind.UNCHECKED, TaskStateKind.CHECKED, TaskStateKind.IN_PROGRESS,
                TaskStateKind.FORWARDED, TaskStateKind.SCHEDULED, TaskStateKind.CANCELLED,
                TaskStateKind.QUESTION, TaskStateKind.IMPORTANT, TaskStateKind.STAR,
                TaskStateKind.QUOTE, TaskStateKind.LOCATION, TaskStateKind.BOOKMARK,
                TaskStateKind.INFO, TaskStateKind.SAVED, TaskStateKind.IDEA,
                TaskStateKind.THUMBS_UP, TaskStateKind.THUMBS_DOWN, TaskStateKind.FLAG,
                TaskStateKind.KEY, TaskStateKind.WIN, TaskStateKind.UP, TaskStateKind.DOWN,
            ),
            TaskStates.all,
        )
    }

    @Test
    fun acceptsExactlyThe23Spellings() {
        val chars = TaskStates.all.flatMap { it.chars.toList() }
        assertEquals(23, chars.size)
        assertEquals(chars.size, chars.toSet().size)
        for (c in chars) {
            assertTrue("expected '$c' to be accepted", TaskStates.isStateChar(c))
            assertTrue(TaskStates.kindOf(c).chars.contains(c))
        }
        for (c in listOf('q', 'a', 'O', 'o', '0', '1', 'Z', 'A', 'e', 'm', 'n', '\t', '\n')) {
            assertFalse("did not expect '$c' to be a state", TaskStates.isStateChar(c))
        }
        // Every kind has a non-blank display name and canonical char.
        for (kind in TaskStates.all) {
            assertTrue(kind.displayName.isNotBlank())
            assertTrue(TaskStates.isStateChar(kind.canonicalChar))
            assertTrue(kind.canonicalChar in kind)
        }
    }

    @Test
    fun resolvesBothCheckedSpellings() {
        assertEquals(TaskStateKind.CHECKED, TaskStates.kindOf('x'))
        assertEquals(TaskStateKind.CHECKED, TaskStates.kindOf('X'))
        assertEquals('x', TaskStateKind.CHECKED.canonicalChar)
        assertTrue(TaskStates.isCheckedChar('x'))
        assertTrue(TaskStates.isCheckedChar('X'))
        assertFalse(TaskStates.isCheckedChar(' '))
        assertFalse(TaskStates.isCheckedChar('/'))
    }

    @Test
    fun mapsAllPunctuationAndLetterStates() {
        val expected = mapOf(
            ' ' to TaskStateKind.UNCHECKED,
            '/' to TaskStateKind.IN_PROGRESS,
            '>' to TaskStateKind.FORWARDED,
            '<' to TaskStateKind.SCHEDULED,
            '-' to TaskStateKind.CANCELLED,
            '?' to TaskStateKind.QUESTION,
            '!' to TaskStateKind.IMPORTANT,
            '*' to TaskStateKind.STAR,
            '"' to TaskStateKind.QUOTE,
            'l' to TaskStateKind.LOCATION,
            'b' to TaskStateKind.BOOKMARK,
            'i' to TaskStateKind.INFO,
            'S' to TaskStateKind.SAVED,
            'I' to TaskStateKind.IDEA,
            'p' to TaskStateKind.THUMBS_UP,
            'c' to TaskStateKind.THUMBS_DOWN,
            'f' to TaskStateKind.FLAG,
            'k' to TaskStateKind.KEY,
            'w' to TaskStateKind.WIN,
            'u' to TaskStateKind.UP,
            'd' to TaskStateKind.DOWN,
        )
        for ((c, kind) in expected) assertEquals(kind, TaskStates.kindOf(c))
    }

    @Test
    fun dominantCheckedCharRules() {
        assertEquals('x', TaskStates.dominantCheckedChar(0, 0))
        assertEquals('x', TaskStates.dominantCheckedChar(3, 3)) // tie -> default x
        assertEquals('x', TaskStates.dominantCheckedChar(4, 1))
        assertEquals('X', TaskStates.dominantCheckedChar(1, 4))
        assertEquals('x', TaskStates.DEFAULT_CHECKED_CHAR)
    }
}
