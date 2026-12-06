package com.everlogue.app.media

import org.junit.Assert.*
import org.junit.Test

class DialectPlaybackGateTest {
    @Test fun onlyTheCurrentCompletedRequestCanSubmit() {
        val gate = DialectPlaybackGate()
        val first = gate.begin("trip-a", "stop-hefang", "phrase_01")
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
        gate.cancel() // Leaving the page or pausing playback.
        assertFalse(gate.complete(first))
        val second = gate.begin("trip-a", "stop-hefang", "phrase_01")
        assertNotEquals(first.requestId, second.requestId)
        assertFalse(gate.complete(first))
        assertTrue(gate.fail(second))
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
        val retry = gate.begin("trip-a", "stop-hefang", "phrase_01")
        assertFalse(gate.complete(second))
        assertTrue(gate.complete(retry))
        assertFalse(gate.canSubmit("trip-b", "stop-hefang", "phrase_01"))
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "another-phrase"))
        assertTrue(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
        gate.cancel()
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
    }
}
