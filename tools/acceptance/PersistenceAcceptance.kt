package everlogue.trip

import everlogue.contracts.ArrivalCommand as PublicArrivalCommand
import everlogue.contracts.TaskCommand as PublicTaskCommand
import everlogue.contracts.PhotoResult as PublicPhotoResult
import everlogue.contracts.Outcome as PublicOutcome
import everlogue.contracts.*
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal class MemoryTripStore : TripStore {
    private val mutex = Mutex()
    private val rows = MutableStateFlow<Map<String, StoredTrip>>(emptyMap())
    override suspend fun <T> transaction(block: suspend TripStore.() -> T): T = mutex.withLock { block(this) }
    override suspend fun read(tripId: String) = rows.value[tripId]
    override suspend fun write(record: StoredTrip) { rows.value = rows.value + (record.tripId to record) }
    override fun observe(tripId: String): Flow<StoredTrip?> = rows.map { it[tripId] }
}

private fun <T> PublicOutcome<T>.ok(): T = when (this) {
    is PublicOutcome.Success -> value
    is PublicOutcome.Failure -> error("Unexpected $code")
}

fun main(args: Array<String>) = runBlocking {
    val dir = File(args.single())
    val scene = File(dir, "scene.json").readText()
    val scripts = listOf("old_friend", "jianghu_letter").associateWith { File(dir, "$it.json").readText() }
    val pack = FixtureScenePackRepository(scene).loadScenePack("west_lake", 1).ok()
    for (theme in scripts.keys) for (tag in listOf("willow", "water")) for (legacy in listOf(false, true)) {
        val store = MemoryTripStore()
        fun service(availableScripts: Map<String, String> = scripts): TripService = PersistedTripService(store, scene, availableScripts,
            FixtureTaskRules { it == "asset_01" }) { _, asset -> asset == "asset_01" }
        val original = JSONObject(scripts.getValue(theme))
        val nodes = original.getJSONArray("nodes")
        fun node(nodeId: String) = (0 until nodes.length()).map(nodes::getJSONObject)
            .single { it.getString("nodeId") == nodeId }
        if (legacy) {
            original.remove("endingTextBySceneryTagId")
            node("market_$tag").put("text", "旧版 $theme $tag 摊主对白")
            node("ending").put("text", "旧版 $theme 师傅回话")
        }
        val expectedEnding = if (legacy) node("ending").getString("text")
            else original.getJSONObject("endingTextBySceneryTagId").getString(tag)
        val tripId = "trip_demo_01"
        val start = StartTripCommand(tripId, "west_lake", 1, "painter_apprentice", theme,
            RoutePlan("liulang_wenying", "qinghefang", pack.stops, 20, 45))
        var trip = service(scripts + (theme to original.toString()))
        trip.startTrip(start).ok()
        trip.selectChoice(ChoiceCommand("choice", tripId, "opening", "accept")).ok()
        trip.reportArrival(PublicArrivalCommand("first", tripId, "stop_willow", everlogue.contracts.ArrivalSource.DEMO)).ok()
        trip.submitTaskResult(PublicTaskCommand("photo", tripId, "stop_willow", "photo_01",
            PublicPhotoResult("asset_01", tag))).ok()
        val saved = store.read(tripId)!!
        val boundScript = JSONObject(saved.scriptJson)
        check(saved.sceneJson == scene && boundScript.getString("scriptSource") == "FALLBACK")
        check(boundScript.getString("scriptId") == "${theme}_demo")
        check(boundScript.has("endingTextBySceneryTagId") == !legacy)
        // Older snapshots also omitted the task mapping. Their original text must survive the upgrade.
        val boundJson = if (legacy) {
            boundScript.remove("taskIdsByStopId")
            boundScript.toString().also { store.write(saved.copy(scriptJson = it)) }
        } else saved.scriptJson
        trip = if (legacy) service() else service(emptyMap())
        check(trip.observeTrip(tripId).first().currentStopId == "stop_hefang")
        check(trip.startTrip(start).ok().scriptId == "${theme}_demo")
        val arrival = PublicArrivalCommand("second", tripId, "stop_hefang", everlogue.contracts.ArrivalSource.DEMO)
        val second = trip.reportArrival(arrival).ok()
        check(second.activeDialogue?.nodeId == "market_$tag" && second.activeDialogue.text == node("market_$tag").getString("text"))
        check(trip.reportArrival(arrival).ok() == second)
        check(trip.reportArrival(arrival.copy(stopId = "stop_willow")) is PublicOutcome.Failure)
        val task = PublicTaskCommand("dialect", tripId, "stop_hefang", "dialect_01",
            DialectResult("phrase_01", true, null))
        val done = trip.submitTaskResult(task).ok()
        check(done.tripStatus == TripStatus.COMPLETED && done.endingNodeId == "ending")
        check(done.activeDialogue?.text == expectedEnding)
        check(store.read(tripId)?.scriptJson == boundJson)
        trip = service(emptyMap())
        check(trip.observeTrip(tripId).first() == done)
        check(trip.submitTaskResult(task).ok() == done)
        check(trip.submitTaskResult(task.copy(commandId = "second-click")).ok() == done)
        check(trip.submitTaskResult(task.copy(commandId = "overwrite", result = DialectResult("phrase_01", false)))
            is PublicOutcome.Failure)
        check(trip.observeTrip(tripId).first() == done)
    }
    println("PASS: persisted replay of 4 updated routes and 4 legacy routes; bound dialogue and ending preserved")
}
