package com.everlogue.app.trip

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import androidx.room.Room
import everlogue.contracts.*
import everlogue.trip.FixtureScenePackRepository
import everlogue.trip.FixtureTaskRules
import everlogue.trip.PersistedTripService
import kotlinx.coroutines.flow.first
import everlogue.trip.TripStore
import everlogue.trip.dynamic.*
import kotlinx.coroutines.runBlocking

/** Run with adb shell am instrument -w -e stage prepare, write, read, in separate processes. */
class DynamicRoomAcceptance : Instrumentation() {
    private lateinit var stage: String
    private var badPort = 0
    override fun onCreate(arguments: Bundle) {
        super.onCreate(arguments)
        badPort = arguments.getString("badPort")?.toIntOrNull() ?: 0
        stage = arguments.getString("stage").orEmpty()
        start()
    }

    override fun onStart() {
        try {
            if (stage == "protocol") {
                val probe = ProtocolProbe()
                probe.run(badPort)
                finish(Activity.RESULT_OK, Bundle().apply { putString("result", "PASS protocol trace=" + probe.trace) })
                return
            }
            runBlocking { verify() }
            finish(Activity.RESULT_OK, Bundle().apply { putString("result", "PASS $stage pid=" + android.os.Process.myPid()) })
        } catch (error: Throwable) {
            finish(Activity.RESULT_CANCELED, Bundle().apply { putString("failure", error.stackTraceToString()) })
        }
    }

    private suspend fun verify() {
        val file = "p43-room-acceptance.db"
        if (stage == "prepare") targetContext.deleteDatabase(file)
        val db = Room.databaseBuilder(targetContext, TripDatabase::class.java, file).build()
        try {
            val store = RoomTripStore(db)
            val id = "room-example"
            val old = DynamicStop("s", "p", listOf(Instance("i", "photo", "event")))
            val next = DynamicStop("n", "q", listOf(Instance("j", "photo", "new", produces = setOf("seen"))))
            val plan = DynamicPlan(id, listOf(old), listOf(TaskDefinition("photo", TaskType.PHOTO, setOf("lake"))),
                EndingRule("done", listOf(setOf("seen"))), pack = PackIdentity("sample", 1))
            val media = MediaAssetReader { error("historical media lookup") }
            val verifier = RepairVerifier { _, _ -> check(stage != "read"); listOf(next) }
            val trips = PersistedDynamicTrips(store, media, verifier)
            val json = """{"proposalId":"repair","operation":"REPLAN","endingId":"done",
                "base":{"schemaVersion":"p0.4-draft","scenePackId":"sample","scenePackVersion":1,
                "tripId":"room-example","planVersion":1,"stateVersion":1},
                "preview":{"totalMinutes":5,"placeIdsInOrder":["q"]},
                "remainingRoute":{"stops":[{"stopId":"n","placeId":"q","tasks":[
                {"taskInstanceId":"j","taskId":"photo","eventId":"new"}]}]}}"""
            when (stage) {
                "prepare" -> {
                    fun fixture(name: String) = targetContext.assets.open("v1/$name.json").bufferedReader().use { it.readText() }
                    val scene = fixture("scene")
                    val scripts = listOf("old_friend", "jianghu_letter").associateWith { fixture(it) }
                    val pack = (FixtureScenePackRepository(scene).loadScenePack("west_lake", 1) as Outcome.Success).value
                    val legacy = PersistedTripService(store, scene, scripts, FixtureTaskRules { true }) { _, _ -> true }
                    val start = StartTripCommand("old", "west_lake", 1, "painter_apprentice", "old_friend",
                        RoutePlan(pack.stops.first().placeId, pack.stops.last().placeId, pack.stops, 20, 45))
                    check(legacy.startTrip(start) is Outcome.Success)
                    check(legacy.selectChoice(ChoiceCommand("accept", "old", "opening", "accept")) is Outcome.Success)
                    check(trips.startTrip(plan) is Outcome.Success)
                    check(trips.previewRepair(id, json) is Outcome.Success)
                }
                "write" -> {
                    val unchanged = (trips.resumeTrip(id) as Outcome.Success).value
                    check(unchanged.currentTaskInstanceId == "i" && unchanged.changes.isEmpty())
                    check(unchanged.revision == TripRevision())
                    val before = store.read(id)
                    val interrupted = object : TripStore by store {
                        override suspend fun <T> transaction(block: suspend TripStore.() -> T): T =
                            store.transaction {
                                val value = block(this)
                                if (read(id) != before) error("interrupt before commit")
                                value
                            }
                    }
                    val failed = PersistedDynamicTrips(interrupted, media, verifier).confirm(id, "apply", json)
                    check(failed == Outcome.Failure(ErrorCode.STORAGE_FAILURE))
                    check(store.read(id) == before)
                    check(trips.confirm(id, "apply", json) is Outcome.Success)
                }
                "read" -> {
                    val oldRow = requireNotNull(store.read("old"))
                    check(trips.resumeTrip("old") == Outcome.Failure(ErrorCode.INVALID_INPUT, "UNSUPPORTED_FORMAT"))
                    check(store.read("old") == oldRow)
                    val legacy = PersistedTripService(store, oldRow.sceneJson, emptyMap(), FixtureTaskRules { true }) { _, _ -> true }
                    check(legacy.observeTrip("old").first().selectedChoiceIds == listOf("accept"))
                    val restored = (trips.resumeTrip(id) as Outcome.Success).value
                    check(restored.currentTaskInstanceId == "j" && restored.route == listOf(next))
                    check(restored.revision == TripRevision(2, 2) && restored.changes.size == 1)
                    val before = store.read(id)
                    check(trips.confirm(id, "apply", json) == Outcome.Success(restored))
                    check(store.read(id) == before)
                    check(trips.reportArrival(ArrivalCommand("arr", id, "n", ArrivalSource.DEMO),
                        restored.revision) is Outcome.Success)
                }
                else -> error("use write or read")
            }
        } finally {
            db.close()
        }
    }
}
