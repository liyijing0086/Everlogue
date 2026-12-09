package com.everlogue.app.trip

import everlogue.contracts.*
import everlogue.trip.FixtureScenePackRepository
import everlogue.trip.FixtureTaskRules
import everlogue.trip.PersistedTripService
import everlogue.trip.ScriptModelClient
import everlogue.trip.StoredTrip
import everlogue.trip.TripStore
import everlogue.trip.ValidatingStoryService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GeneratedScriptJourneyTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResourceAsStream("v1/$name.json")!!
        .bufferedReader().use { it.readText() }

    private class MemoryStore : TripStore {
        private val rows = MutableStateFlow<Map<String, StoredTrip>>(emptyMap())
        override suspend fun <T> transaction(block: suspend TripStore.() -> T): T = block(this)
        override suspend fun read(tripId: String) = rows.value[tripId]
        override suspend fun write(record: StoredTrip) { rows.value = rows.value + (record.tripId to record) }
        override fun observe(tripId: String): Flow<StoredTrip?> = rows.map { it[tripId] }
    }

    private fun <T> Outcome<T>.success(): T = when (this) {
        is Outcome.Success -> value
        is Outcome.Failure -> error("Unexpected $code: $detail")
    }

    @Test fun validatedOnlineScriptDrivesTripAndIsReusedAfterRestart() = runBlocking {
        val scene = fixture("scene")
        val fallback = fixture("old_friend")
        val pack = FixtureScenePackRepository(scene).loadScenePack("west_lake", 1).success()
        val generated = JSONObject(fallback).put("scriptId", "old_friend_generated_test")
            .put("scriptSource", "ONLINE")
        generated.getJSONArray("nodes").getJSONObject(2).put("text", "模型测试：柳影成为重逢的线索。")
        var calls = 0
        val model = ScriptModelClient { calls++; Outcome.Success(generated.toString()) }
        val store = MemoryStore()
        val scripts = mapOf("old_friend" to fallback)
        fun service() = PersistedTripService(store, scene, scripts,
            FixtureTaskRules { true }, ValidatingStoryService(model, scripts)) { _, _ -> true }
        val command = StartTripCommand("generated-journey", "west_lake", 1, "painter_apprentice",
            "old_friend", RoutePlan(pack.stops.first().placeId, pack.stops.last().placeId, pack.stops, 20, 45))
        var trips = service()
        val opening = trips.startTrip(command).success()
        assertEquals("old_friend_generated_test", opening.scriptId)
        assertEquals(1, calls)
        assertEquals("ONLINE", JSONObject(store.read(command.tripId)!!.scriptJson).getString("scriptSource"))
        trips.selectChoice(ChoiceCommand("accept", command.tripId, "opening", "accept")).success()
        trips.reportArrival(ArrivalCommand("willow-arrival", command.tripId, "stop_willow", ArrivalSource.DEMO)).success()
        trips.submitTaskResult(TaskCommand("photo", command.tripId, "stop_willow", "photo_01",
            PhotoResult("asset", "willow"))).success()
        trips = service()
        assertEquals("old_friend_generated_test", trips.observeTrip(command.tripId).first().scriptId)
        val merchant = trips.reportArrival(ArrivalCommand("market-arrival", command.tripId,
            "stop_hefang", ArrivalSource.DEMO)).success()
        assertEquals("模型测试：柳影成为重逢的线索。", merchant.activeDialogue?.text)
        assertEquals(1, calls)
    }
}
