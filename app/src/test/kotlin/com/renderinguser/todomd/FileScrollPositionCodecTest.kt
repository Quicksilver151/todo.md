package com.renderinguser.todomd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileScrollPositionCodecTest {
    @Test
    fun roundTripPreservesLineAndOffset() {
        val position = FileScrollPosition(line = 42, offsetPx = 137)
        val encoded = FileScrollPositionCodec.encode(position)
        assertEquals(position, FileScrollPositionCodec.decode(encoded))
        assertEquals(FileScrollPosition(0, 0), FileScrollPositionCodec.decode(FileScrollPositionCodec.encode(FileScrollPosition(0, 0))))
    }

    @Test
    fun invalidValuesDecodeToNull() {
        assertNull(FileScrollPositionCodec.decode(null))
        assertNull(FileScrollPositionCodec.decode(""))
        assertNull(FileScrollPositionCodec.decode("garbage"))
        assertNull(FileScrollPositionCodec.decode("v1:-1:10"))
        assertNull(FileScrollPositionCodec.decode("v1:10:-5"))
        assertNull(FileScrollPositionCodec.decode("v2:1:2"))
        assertNull(FileScrollPositionCodec.decode("v1:a:b"))
    }

    @Test
    fun negativeValuesClampOnEncode() {
        assertEquals("v1:0:0", FileScrollPositionCodec.encode(FileScrollPosition(-5, -9)))
    }
}
