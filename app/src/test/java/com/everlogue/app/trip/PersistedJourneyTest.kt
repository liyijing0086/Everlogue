package com.everlogue.app.trip

import com.everlogue.app.recap.StoryCardContent
import everlogue.contracts.*
import everlogue.trip.FixtureScenePackRepository
import everlogue.trip.FixtureTaskRules
import everlogue.trip.PersistedTripService
import everlogue.trip.StoredTrip
import everlogue.trip.TripStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Uses the same persisted service and fixture scripts that AppGraph wires into Debug. */
class PersistedJourneyTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResourceAsStream("v1/$name.json")!!
        .bufferedReader().use { it.readText() }

    private class MemoryStore : TripStore {
        private val rows = MutableStateFlow<Map<String, StoredTrip>>(emptyMap())
        override suspend fun <T> transaction(block: suspend TripStore.() -> T): T = block(this)
        override suspend fun read(tripId: String): StoredTrip? = rows.value[tripId]
        override suspend fun write(record: StoredTrip) { rows.value = rows.value + (record.tripId to record) }
        override fun observe(tripId: String): Flow<StoredTrip?> = rows.map { it[tripId] }
    }

    private fun <T> Outcome<T>.success(): T = when (this) {
        is Outcome.Success -> value
        is Outcome.Failure -> error("Unexpected $code: $detail")
    }

    @Test fun bothTagsSurviveRestartAndProduceDifferentMerchantReplies() = runBlocking {
        val scene = fixture("scene")
        val scripts = mapOf("old_friend" to fixture("old_friend"), "jianghu_letter" to fixture("jianghu_letter"))
        val pack = FixtureScenePackRepository(scene).loadScenePack("west_lake", 1).success()
        val replies = mutableMapOf<String, String>()
        val cards = mutableMapOf<String, StoryCardContent>()
        for (tag in listOf("willow", "water")) {
            val store = MemoryStore()
            fun service() = PersistedTripService(store, scene, scripts,
                FixtureTaskRules { it.startsWith("demo-photo/") }) { tripId, assetId -> assetId == "demo-photo/$tripId" }
            val id = "test-$tag"
            val start = StartTripCommand(id, "west_lake", 1, "painter_apprentice", "old_friend",
                RoutePlan(pack.stops.first().placeId, pack.stops.last().placeId, pack.stops, 20, 45))
            var trips = service()
            assertEquals("opening", trips.startTrip(start).success().activeDialogue?.nodeId)
            trips.selectChoice(ChoiceCommand("accept", id, "opening", "accept")).success()
            trips.reportArrival(ArrivalCommand("first", id, "stop_willow", ArrivalSource.DEMO)).success()
            assertTrue(trips.submitTaskResult(TaskCommand("empty", id, "stop_willow", "photo_01",
                PhotoResult("demo-photo/$id", ""))) is Outcome.Failure)
            assertEquals(StopStatus.IN_PROGRESS, trips.observeTrip(id).first().stopStates["stop_willow"])
            trips.submitTaskResult(TaskCommand("photo", id, "stop_willow", "photo_01",
                PhotoResult("demo-photo/$id", tag))).success()
            trips = service() // A new service instance replays the saved record.
            assertEquals("stop_hefang", trips.observeTrip(id).first().currentStopId)
            val market = trips.reportArrival(ArrivalCommand("second", id, "stop_hefang", ArrivalSource.DEMO)).success()
            assertEquals("market_$tag", market.activeDialogue?.nodeId)
            replies[tag] = market.activeDialogue!!.text
            val ending = trips.submitTaskResult(TaskCommand("dialect", id, "stop_hefang", "dialect_01",
                DialectResult("phrase_01", true))).success()
            assertEquals(TripStatus.COMPLETED, ending.tripStatus)
            assertEquals("ending", ending.endingNodeId)
            val cardData = trips.readStoryCardData(id).success()
            assertEquals("demo-photo/$id", cardData.photoAssetId)
            assertEquals(tag, cardData.sceneryTagId)
            assertEquals("phrase_01", cardData.phraseId)
            assertEquals(ending.activeDialogue?.text, cardData.endingText)
            cards[tag] = StoryCardContent.fromData(cardData)
            assertEquals("柳浪闻莺 → 清河坊", cards[tag]?.places)
            assertEquals("开发提示音（非正式方言）", cards[tag]?.phrase)
            assertEquals(ending, service().observeTrip(id).first())

            val newId = "new-$tag"
            val fresh = service().startTrip(start.copy(tripId = newId)).success()
            assertTrue(fresh.taskResults.isEmpty())
            assertEquals("stop_willow", fresh.currentStopId)
        }
        assertNotEquals(replies["willow"], replies["water"])
        assertEquals("柳影", cards["willow"]?.scenery)
        assertEquals("湖光", cards["water"]?.scenery)
        assertNotEquals(cards["willow"], cards["water"])
    }

    @Test fun registeredPhotoMustBeReadableAndBelongToCurrentTrip() = runBlocking {
        val scene = fixture("scene")
        val scripts = mapOf("old_friend" to fixture("old_friend"), "jianghu_letter" to fixture("jianghu_letter"))
        val pack = FixtureScenePackRepository(scene).loadScenePack("west_lake", 1).success()
        val store = MemoryStore()
        val assets = mutableMapOf<String, MediaAsset>()
        val reader = MediaAssetReader { id ->
            assets[id]?.let { Outcome.Success(it) } ?: Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
        }
        fun service() = PersistedTripService(store, scene, scripts, mediaAssets = reader)
        val id = "registered-trip"
        val start = StartTripCommand(id, "west_lake", 1, "painter_apprentice", "old_friend",
            RoutePlan(pack.stops.first().placeId, pack.stops.last().placeId, pack.stops, 20, 45))
        val trips = service()
        trips.startTrip(start).success()
        trips.selectChoice(ChoiceCommand("accept", id, "opening", "accept")).success()
        trips.reportArrival(ArrivalCommand("arrival", id, "stop_willow", ArrivalSource.DEMO)).success()
        suspend fun submit(assetId: String) = trips.submitTaskResult(TaskCommand("photo/$assetId", id,
            "stop_willow", "photo_01", PhotoResult(assetId, "willow")))
        assets["foreign"] = MediaAsset("foreign", "another-trip", "PHOTO", true)
        assets["recording"] = MediaAsset("recording", id, "RECORDING", true)
        for (assetId in listOf("demo-photo/$id", "foreign", "recording", "missing")) {
            assertEquals(Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE), submit(assetId))
            assertEquals(StopStatus.IN_PROGRESS, trips.observeTrip(id).first().stopStates["stop_willow"])
        }
        assets["real-photo"] = MediaAsset("real-photo", id, "PHOTO", false)
        assertEquals("stop_hefang", submit("real-photo").success().currentStopId)
        assets.clear() // A completed task must replay even if its source later disappears.
        assertEquals("stop_hefang", service().observeTrip(id).first().currentStopId)
    }
}
