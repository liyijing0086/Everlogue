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
            if (stage == "archive") {
                val context = object : android.content.ContextWrapper(targetContext) {
                    override fun getSharedPreferences(name: String, mode: Int) =
                        targetContext.getSharedPreferences("p71-archive-test", mode)
                }
                val prefs = context.getSharedPreferences("test", 0)
                val key = "trip:p71"
                val shelf = com.everlogue.app.a3.Shelf(context)
                val card = org.json.JSONObject().put("summary", org.json.JSONObject().put("title", "test"))
                try {
                    check(prefs.edit().putString(key, "broken").commit())
                    check(!shelf.archive("p71", card, durable = true))
                    check(prefs.getString(key, null) == "broken") { "damaged archive overwritten" }
                    check(prefs.edit().remove(key).commit())
                    check(shelf.archive("p71", card, durable = true))
                    val before = prefs.getString(key, null)
                    check(before != null)
                    shelf.archive("p71", card, durable = true)
                    check(before == prefs.getString(key, null))
                } finally {
                    prefs.edit().remove(key).commit()
                }
                finish(Activity.RESULT_OK, Bundle().apply { putString("result", "PASS archive") })
                return
            }
            if (stage == "protocol") {
                val probe = ProtocolProbe()
                probe.run(badPort)
                finish(Activity.RESULT_OK, Bundle().apply { putString("result", "PASS protocol trace=" + probe.trace) })
                return
            }
            runBlocking {
                if (stage == "journeys") verifyJourneys(targetContext) else verify()
            }
            finish(Activity.RESULT_OK, Bundle().apply { putString("result", "PASS $stage pid=" + android.os.Process.myPid()) })
        } catch (error: Throwable) {
            finish(Activity.RESULT_CANCELED, Bundle().apply { putString("failure", error.stackTraceToString()) })
        }
    }

    private suspend fun verify() {
        val file = if (stage.startsWith("fault")) "p53-fault.db" else "p43-room-acceptance.db"
        if (stage == "faultStart") targetContext.deleteDatabase(file)
        if (stage == "prepare") targetContext.deleteDatabase(file)
        val db = Room.databaseBuilder(targetContext, TripDatabase::class.java, file).build()
        try {
            val store = RoomTripStore(db)
            val id = "room-example"
            val old = DynamicStop("s", "p", listOf(Instance("i", "photo", "event")))
            val next = DynamicStop("n", "q", listOf(Instance("j", "photo", "new", produces = setOf("seen"))))
            val plan = DynamicPlan(id, listOf(old), listOf(TaskDefinition("photo", TaskType.PHOTO, setOf("lake"))),
                EndingRule("done", listOf(setOf("seen"))), pack = PackIdentity("sample", 1))
            val media = MediaAssetReader {
                check(stage == "faultSubmit")
                Outcome.Success(MediaAsset(it, id, "PHOTO", false))
            }
            val verifier = RepairVerifier { _, _ -> check(stage != "read"); listOf(next) }
            val trips = PersistedDynamicTrips(store, media, verifier)
            val json = """{"proposalId":"repair","operation":"REPLAN","endingId":"done",
                "base":{"schemaVersion":"p0.4-draft","scenePackId":"sample","scenePackVersion":1,
                "tripId":"room-example","planVersion":1,"stateVersion":1},
                "preview":{"totalMinutes":5,"placeIdsInOrder":["q"]},
                "remainingRoute":{"stops":[{"stopId":"n","placeId":"q","tasks":[
                {"taskInstanceId":"j","taskId":"photo","eventId":"new"}]}]}}"""
            if (stage.startsWith("fault")) {
                val task = InstanceCommand(id, "n", "j", "photo", PhotoResult("sample", "lake"))
                val token = CommandToken("task", TripRevision(2, 3))
                val offline = PersistedDynamicTrips(store, MediaAssetReader { error("offline") })
                fun recovered(result: Outcome<DynamicSnapshot>, revision: TripRevision): DynamicSnapshot {
                    check(result is Outcome.Success && result.value.revision == revision)
                    return result.value
                }
                when (stage) {
                    "faultStart" -> recovered(trips.startTrip(plan), TripRevision())
                    "faultConfirm" -> {
                        val initial = recovered(offline.resumeTrip(id), TripRevision())
                        check(initial.currentStopId == "s" && initial.changes.isEmpty())
                        check(trips.previewRepair(id, json) == Outcome.Success(listOf("q")))
                        recovered(trips.confirm(id, "apply", json), TripRevision(2, 2))
                    }
                    "faultSubmit" -> {
                        val confirmed = recovered(offline.resumeTrip(id), TripRevision(2, 2))
                        check(confirmed.currentStopId == "n" && confirmed.taskResults.isEmpty())
                        check(offline.confirm(id, "apply", json) == Outcome.Success(confirmed))
                        recovered(trips.reportArrival(ArrivalCommand("arr", id, "n", ArrivalSource.DEMO),
                            confirmed.revision), token.expected)
                        recovered(trips.submitTaskResult(task, token), TripRevision(2, 4))
                    }
                    "faultRestore" -> {
                        val final = recovered(offline.resumeTrip(id), TripRevision(2, 4))
                        check(final.endingId == "done" && final.taskResults == mapOf("j" to task.result))
                        check(final.changes.size == 1 && final.facts == setOf("seen"))
                    }
                    else -> error("unknown fault stage")
                }
                val before = store.read(id)
                val snapshot = offline.resumeTrip(id)
                // Isolated loopback peer either closes without a reply or holds the response.
                val loopback = java.net.InetAddress.getLoopbackAddress()
                for (disconnect in listOf(true, false)) {
                    java.net.ServerSocket(0, 1, loopback).use { server ->
                        java.net.Socket(loopback, server.localPort).use { client ->
                            client.soTimeout = 150
                            server.accept().use { peer ->
                                client.getOutputStream().write(1)
                                check(peer.getInputStream().read() == 1)
                                if (disconnect) peer.close()
                                try {
                                    val response = client.getInputStream().bufferedReader().readLine()
                                    check(disconnect && response == null)
                                } catch (_: java.net.SocketTimeoutException) {
                                    check(!disconnect)
                                }
                            }
                        }
                    }
                    check(offline.resumeTrip(id) == snapshot)
                }
                check(trips.previewRepair(id, "{") is Outcome.Failure)
                check(trips.confirm(id, "malformed", "{}") is Outcome.Failure)
                if (stage == "faultStart") {
                    check(trips.startTrip(plan) == snapshot)
                } else {
                    val stale = Outcome.Failure(ErrorCode.INVALID_STATE, "STALE_VERSION")
                    check(trips.previewRepair(id, json) == stale)
                    check(trips.confirm(id, "late", json) == stale)
                    recovered(offline.confirm(id, "apply", json), TripRevision(2, 2))
                    if (stage != "faultConfirm") {
                        check(offline.submitTaskResult(task, token) == snapshot)
                        val changed = task.copy(result = PhotoResult("other", "lake"))
                        check(offline.submitTaskResult(changed, token) ==
                            Outcome.Failure(ErrorCode.INVALID_INPUT, "COMMAND_CONFLICT"))
                    }
                }
                check(offline.resumeTrip(id) == snapshot && store.read(id) == before)
                return
            }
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
