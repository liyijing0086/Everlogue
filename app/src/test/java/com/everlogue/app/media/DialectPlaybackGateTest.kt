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

    @Test fun switchingPhraseInvalidatesThePreviousAttempt() {
        val gate = DialectPlaybackGate()
        val first = gate.begin("trip-a", "stop-hefang", "phrase_01")
        gate.cancel() // selectPhrase() cancels before starting the other phrase.
        val second = gate.begin("trip-a", "stop-hefang", "phrase_02")
        assertFalse(gate.complete(first))
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_02"))
        assertTrue(gate.complete(second))
        assertTrue(gate.canSubmit("trip-a", "stop-hefang", "phrase_02"))
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
    }

    @Test fun aLateCompletionForAnotherPhraseCannotUnlockTheCurrentOne() {
        val gate = DialectPlaybackGate()
        val old = gate.begin("trip-a", "stop-hefang", "phrase_01")
        gate.cancel()
        val current = gate.begin("trip-a", "stop-hefang", "phrase_02")
        assertFalse(gate.complete(old))
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_02"))
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
        assertTrue(gate.complete(current))
        assertTrue(gate.canSubmit("trip-a", "stop-hefang", "phrase_02"))
    }

    @Test fun selectingAnotherPhraseAfterReadyDropsTheReadyState() {
        val gate = DialectPlaybackGate()
        val first = gate.begin("trip-a", "stop-hefang", "phrase_01")
        assertTrue(gate.complete(first))
        assertTrue(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
        gate.cancel() // selectPhrase() invalidates the previous completion before showing another phrase.
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_01"))
        assertFalse(gate.canSubmit("trip-a", "stop-hefang", "phrase_02"))
    }
}
