package com.everlogue.app.a3

import org.junit.Assert.*
import org.junit.Test

class A3ContractsTest {
    @Test fun outlineCarriesOnlyOpaqueReferences() {
        val input = org.json.JSONObject().put("candidateRef", "a").put("tripId", "b").put("facts", "fake")
        val request = outlineBody(input)
        assertEquals("a", request.getString("candidateRef"))
        assertEquals("b", request.getString("tripId"))
        assertEquals(2, request.length())
    }
    @Test fun jointInputUsesHangzhouClockAndNoVersions() {
        val time = departureTime("2026-12-23 09:00")
        assertEquals("2026-12-23T09:00:00+08:00", time)
        val data = t1Body("romance", "scholar", "duanqiao", "qingbo_gate", 60, time, "水， 诗,")
        assertEquals(2, data.getJSONArray("preferences").length())
        assertFalse(data.has("base"))
        assertTrue(runCatching { departureTime("2026-02-30 12:00") }.isFailure)
    }
    @Test fun jointPreviewRejectsDemoAndOverBudget() {
        val data = org.json.JSONObject("""{"source":"T1","totalMinutes":27,"placeIdsInOrder":["p1"]}""")
        validatePreview(data, 30)
        assertTrue(runCatching { validatePreview(data, 20) }.isFailure)
        assertTrue(runCatching { validatePreview(data.put("source", "DEMO"), 30) }.isFailure)
    }
    @Test fun wavEnvelopeHasCorrectSizes() {
        val header = wavHeader(16000, 32000)
        assertEquals(44, header.size)
        assertEquals("RIFF", header.copyOfRange(0, 4).decodeToString())
        assertEquals("WAVE", header.copyOfRange(8, 12).decodeToString())
        val wrapped = java.nio.ByteBuffer.wrap(header).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        assertEquals(32036, wrapped.getInt(4))
        assertEquals(16000, wrapped.getInt(24))
        assertEquals(32000, wrapped.getInt(40))
    }
    @Test fun commandCarriesRevisionAndExplicitSkip() {
        val command = requestBody(7, "close", "", true)
        assertEquals(7, command.getInt("rev"))
        assertEquals("close", command.getString("action"))
        assertTrue(command.getBoolean("omit"))
    }
    @Test fun reopeningAndNewTripsPreserveOtherSavePointers() {
        val old = "a".repeat(32)
        val newest = A3Save("b".repeat(32), "新旅程")
        val migrated = savedJourneys(null, old)
        val afterNew = rememberJourney(migrated, newest)
        assertEquals(listOf(newest.token, old), afterNew.map { it.token })
        assertEquals(listOf(old, newest.token), rememberJourney(afterNew, migrated.single()).map { it.token })
        assertTrue(savedJourneys("not json", "invalid").isEmpty())
    }
}
