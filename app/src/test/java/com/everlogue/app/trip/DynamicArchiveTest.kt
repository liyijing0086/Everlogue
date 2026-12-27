package everlogue.trip.dynamic

import everlogue.contracts.*
import everlogue.trip.StoredTrip
import everlogue.trip.TripStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DynamicArchiveTest {
    private class Memory : TripStore {
        private val mutex = Mutex()
        val committed = MutableStateFlow<StoredTrip?>(null)
        var interrupt = false
        private var staged: StoredTrip? = null
        override suspend fun <T> transaction(block: suspend TripStore.() -> T) = mutex.withLock {
            staged = committed.value
            val result = block(this)
            if (interrupt && staged != committed.value) error("rollback")
            committed.value = staged
            result
        }
        override suspend fun read(tripId: String) = staged?.takeIf { it.tripId == tripId }
        override suspend fun write(record: StoredTrip) { staged = record }
        override fun observe(tripId: String) = committed.map { row -> row?.takeIf { it.tripId == tripId } }
    }

    private val store = Memory()
    private val id = "demo-01"
    private val media = MediaAssetReader { Outcome.Success(MediaAsset(it, id, "PHOTO", false)) }
    private val unavailable = MediaAssetReader { error("offline recovery must not read media") }
    private val rev = TripRevision(1, 1)
    private val start = DynamicStop("bridge", "bridge", listOf(Instance("a", "photo", "look",
        produces = setOf("seen"), choices = mapOf("believe" to setOf("trust")))))
    private val skip = DynamicStop("bank", "bank", listOf(Instance("b", "photo", "bank_event")))
    private val last = DynamicStop("stop_2", "market", listOf(Instance("item_2", "listen", "event_2",
        requiresAny = listOf(setOf("trust")), produces = setOf("heard"))))
    private val plan = DynamicPlan(id, listOf(start, skip, last), listOf(
        TaskDefinition("photo", TaskType.PHOTO, setOf("lake")),
        TaskDefinition("listen", TaskType.DIALECT, allowedPhraseIds = setOf("near"))),
        EndingRule("reunited", listOf(setOf("heard", "trust"))), pack = PackIdentity("fixture_lake", 1))
    private val live = PersistedDynamicTrips(store, media, RepairVerifier { _, _ -> listOf(last) })
    private fun offline() = PersistedDynamicTrips(store, unavailable)
    private val arrival = ArrivalCommand("arrive", id, "bridge", ArrivalSource.MANUAL)
    private val candidate: String get() {
        val name = "backend/tests/fixtures/p04/confirm.json"
        val request = JSONObject(listOf(File(name), File("../$name")).first { it.isFile }.readText())
            .getJSONObject("success").getJSONObject("request").getJSONObject("proposal")
        request.getJSONObject("base").put("stateVersion", 4)
        return request.toString()
    }

    private suspend fun prepare(): DynamicSnapshot {
        check(live.startTrip(plan) is Outcome.Success)
        check(live.reportArrival(arrival, rev) is Outcome.Success)
        check(live.selectChoice(id, "bridge", "a", "believe", CommandToken("choice", TripRevision(1, 2))) is Outcome.Success)
        return (live.submitTaskResult(InstanceCommand(id, "bridge", "a", "photo", PhotoResult("asset", "lake")),
            CommandToken("submit", TripRevision(1, 3))) as Outcome.Success).value
    }

    @Test fun offlineBeforeAndAfterConfirmation() = runBlocking {
        val before = prepare()
        assertTrue(live.previewRepair(id, candidate) is Outcome.Success)
        assertEquals(Outcome.Success(before), offline().resumeTrip(id))
        assertEquals("b", before.currentTaskInstanceId)
        val receipt = live.confirm(id, "apply", candidate)
        val restored = offline()
        assertEquals(receipt, restored.resumeTrip(id))
        val snapshot = restored.observeTrip(id).first()
        assertEquals("item_2", snapshot.currentTaskInstanceId)
        assertEquals(before.facts, snapshot.facts)
        assertEquals(before.taskResults, snapshot.taskResults)
        assertEquals(before.choices, snapshot.choices)
        assertEquals(before.arrivals, snapshot.arrivals)
        assertEquals(TripRevision(2, 5), snapshot.revision)
        assertTrue(restored.reportArrival(arrival.copy(commandId = "next", stopId = "stop_2"),
            snapshot.revision) is Outcome.Success)
        val final = live.submitTaskResult(InstanceCommand(id, "stop_2", "item_2", "listen",
            DialectResult("near", true)), CommandToken("word", TripRevision(2, 6)))
        val saved = store.committed.value
        assertEquals(receipt, offline().confirm(id, "apply", candidate))
        assertEquals(final, offline().resumeTrip(id))
        assertEquals("reunited", offline().observeTrip(id).first().endingId)
        val card = DynamicStoryCardData(id, plan.pack!!, listOf(
            CardVisit("bridge", "bridge", mapOf("a" to PhotoResult("asset", "lake")), mapOf("a" to "believe")),
            CardVisit("stop_2", "market", mapOf("item_2" to DialectResult("near", true)), emptyMap())
        ), "reunited")
        assertEquals(Outcome.Success(card), offline().readStoryCardData(id))
        assertEquals(saved, store.committed.value)
        val conflict = offline().confirm(id, "apply", JSONObject(candidate).put("reason", "changed").toString())
        assertEquals("COMMAND_CONFLICT", (conflict as Outcome.Failure).detail)
    }

    @Test fun noCardWithoutMatchingTripAndEnding() = runBlocking {
        assertEquals(Outcome.Failure(ErrorCode.NOT_FOUND), offline().readStoryCardData("missing"))
        check(live.startTrip(plan.copy(stops = listOf(start))) is Outcome.Success)
        check(live.reportArrival(arrival, rev) is Outcome.Success)
        check(live.selectChoice(id, "bridge", "a", "believe", CommandToken("choice", TripRevision(1, 2))) is Outcome.Success)
        val result = live.submitTaskResult(InstanceCommand(id, "bridge", "a", "photo", PhotoResult("asset", "lake")),
            CommandToken("submit", TripRevision(1, 3)))
        assertEquals(Phase.COMPLETED, (result as Outcome.Success).value.phase)
        assertEquals(Outcome.Failure(ErrorCode.INVALID_STATE), offline().readStoryCardData(id))
    }

    @Test fun rollbackAndRaceAcrossSessions() = runBlocking {
        val before = prepare()
        val row = store.committed.value
        store.interrupt = true
        assertEquals(Outcome.Failure(ErrorCode.STORAGE_FAILURE), live.confirm(id, "confirm", candidate))
        assertEquals(row, store.committed.value)
        assertEquals(before, offline().observeTrip(id).first())
        store.interrupt = false
        val results = (1..6).map { n -> async(Dispatchers.Default) {
            PersistedDynamicTrips(store, media, RepairVerifier { _, _ -> listOf(last) })
                .confirm(id, "c$n", candidate)
        } }.awaitAll()
        assertEquals(1, results.count { it is Outcome.Success })
        assertEquals(1, offline().observeTrip(id).first().changes.size)
    }

    @Test fun unknownCorruptAndLegacyRowsArePreserved() = runBlocking {
        prepare()
        val original = store.committed.value!!
        val future = JSONObject(original.startJson).put("saveVersion", 99).toString()
        for ((row, reason) in listOf(
            original.copy(startJson = future) to "UNSUPPORTED_FORMAT",
            original.copy(sceneJson = "{") to "INVALID_CONTENT",
            original.copy(scriptJson = "{}") to "INVALID_HISTORY",
            original.copy(eventsJson = "[]") to "INVALID_HISTORY",
            original.copy(eventsJson = "[") to "INVALID_HISTORY",
            original.copy(startJson = """{"tripId":"demo-01"}""") to "UNSUPPORTED_FORMAT"
        )) {
            store.committed.value = row
            assertEquals(reason, (offline().resumeTrip(id) as Outcome.Failure).detail)
            assertTrue(live.startTrip(plan) is Outcome.Failure)
            assertTrue(live.reportArrival(arrival, rev) is Outcome.Failure)
            assertEquals(row, store.committed.value)
        }
    }

    @Test fun pauseResumeAndEndSurviveRestart() = runBlocking {
        val initial = live.startTrip(plan)
        assertEquals(initial, offline().startTrip(plan))
        val paused = live.pause(id, CommandToken("pause", rev))
        assertEquals(paused, offline().resumeTrip(id))
        assertTrue(offline().resume(id, CommandToken("resume", TripRevision(1, 2))) is Outcome.Success)
        val ended = live.endEarly(id, CommandToken("stop", TripRevision(1, 3)))
        assertEquals(ended, offline().resumeTrip(id))
        assertEquals(Phase.ENDED_EARLY, offline().observeTrip(id).first().phase)
    }
}
