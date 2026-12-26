package com.eggfine.maskgo

import com.eggfine.maskgo.hook.ReadBoundary
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.FutureTask

class ReadBoundaryTest {
    @Test fun nestedReadsAreScopedToTheOriginalCall() {
        val gate = ReadBoundary()
        val zone = ReadBoundary()
        assertFalse(gate.active)
        val result = gate.original {
            assertTrue(gate.active)
            assertFalse(zone.active)
            assertTrue(gate.original { gate.active })
            assertTrue(gate.active)
            val worker = FutureTask { gate.active }
            Thread(worker).start()
            assertFalse(worker.get())
            "original"
        }
        assertEquals("original", result)
        assertFalse(gate.active)
    }

    @Test fun exceptionDoesNotLeakIntoFollowingCalls() {
        val gate = ReadBoundary()
        val failure = IllegalArgumentException("expected")
        var calls = 0
        val actual = runCatching { gate.original<Unit> { calls++; throw failure } }.exceptionOrNull()
        assertSame(failure, actual)
        assertEquals(1, calls)
        assertFalse(gate.active)
    }
}
