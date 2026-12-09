package everlogue.trip

import com.everlogue.app.recap.StoryCardContent
import everlogue.contracts.ArrivalCommand as PublicArrivalCommand
import everlogue.contracts.ErrorCode as PublicErrorCode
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
import org.json.JSONArray
import org.json.JSONObject

internal class MemoryTripStore : TripStore {
    private val mutex = Mutex()
    private val rows = MutableStateFlow<Map<String, StoredTrip>>(emptyMap())
    var failNextCommit = false

    override suspend fun <T> transaction(block: suspend TripStore.() -> T): T = mutex.withLock {
        var pending = rows.value
        val transaction = object : TripStore by this {
            override suspend fun read(tripId: String) = pending[tripId]
            override suspend fun write(record: StoredTrip) { pending = pending + (record.tripId to record) }
        }
        val result = block(transaction)
        if (failNextCommit && pending != rows.value) {
            failNextCommit = false
            error("Simulated failure before committing staged rows")
        }
        rows.value = pending
        result
    }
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
    val store = MemoryTripStore()
    val expectedCards = mutableMapOf<String, StoryCardData>()
    for (theme in scripts.keys) for (tag in listOf("willow", "water")) for (legacy in listOf(false, true)) {
        val tripId = "$theme-$tag-$legacy"
        val assetId = "asset-$tripId"
        fun service(availableScripts: Map<String, String> = scripts, availableScene: String = scene) =
            PersistedTripService(store, availableScene, availableScripts,
                FixtureTaskRules { it == assetId }) { owner, asset -> owner == tripId && asset == assetId }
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
        val start = StartTripCommand(tripId, "west_lake", 1, "painter_apprentice", theme,
            RoutePlan("liulang_wenying", "qinghefang", pack.stops, 20, 45))
        var trip = service(scripts + (theme to original.toString()))
        suspend fun save(action: suspend () -> PublicOutcome<TripSnapshot>): TripSnapshot {
            if (!legacy) {
                val before = store.read(tripId)
                val snapshot = before?.let { trip.observeTrip(tripId).first() }
                store.failNextCommit = true
                check(action() == PublicOutcome.Failure(PublicErrorCode.STORAGE_FAILURE))
                check(store.read(tripId) == before)
                if (snapshot != null) check(trip.observeTrip(tripId).first() == snapshot)
            }
            return action().ok()
        }
        val accept = ChoiceCommand("choice", tripId, "opening", "accept")
        val first = PublicArrivalCommand("first", tripId, "stop_willow", everlogue.contracts.ArrivalSource.DEMO)
        val arrival = first.copy(commandId = "second", stopId = "stop_hefang")
        val photo = PublicTaskCommand("photo", tripId, "stop_willow", "photo_01", PublicPhotoResult(assetId, tag))
        val task = PublicTaskCommand("dialect", tripId, "stop_hefang", "dialect_01", DialectResult("phrase_01", true, null))
        check(trip.reportArrival(first) == PublicOutcome.Failure(PublicErrorCode.NOT_FOUND))
        check(trip.startTrip(start.copy(routePlan = start.routePlan.copy(stops = pack.stops.reversed()))) ==
            PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        val opening = save { trip.startTrip(start) }
        check(opening.tripStatus == TripStatus.ACTIVE && opening.tripId == tripId && opening.scenePackVersion == 1)
        check(trip.readStoryCardData(tripId) == PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        check(trip.reportArrival(first) == PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        check(trip.reportArrival(arrival) == PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        check(trip.submitTaskResult(photo) == PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        check(trip.startTrip(start.copy(roleId = "different-role")) == PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        val accepted = save { trip.selectChoice(accept) }
        check(accepted.selectedChoiceIds == listOf("accept") && accepted.stopStates["stop_willow"] == StopStatus.PENDING)
        check(trip.selectChoice(accept).ok() == accepted)
        check(trip.selectChoice(accept.copy(choiceId = "other")) == PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        val arrived = save { trip.reportArrival(first) }
        check(arrived.stopStates["stop_willow"] == StopStatus.IN_PROGRESS)
        check(trip.reportArrival(arrival) == PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        val afterPhoto = save { trip.submitTaskResult(photo) }
        val saved = store.read(tripId)!!
        check(trip.submitTaskResult(photo).ok() == afterPhoto && store.read(tripId) == saved)
        val differentPhoto = PublicPhotoResult(assetId, if (tag == "willow") "water" else "willow")
        check(trip.submitTaskResult(photo.copy(result = differentPhoto)) == PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        check(trip.submitTaskResult(photo.copy(commandId = "overwrite-photo", result = differentPhoto)) ==
            PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        val boundScript = JSONObject(saved.scriptJson)
        check(saved.sceneJson == scene && boundScript.getString("scriptSource") == "FALLBACK")
        check(JSONObject(saved.startJson).getInt("scenePackVersion") == 1)
        check(boundScript.getString("scriptId") == "${theme}_demo")
        check(boundScript.has("endingTextBySceneryTagId") == !legacy)
        // Older versions allowed first arrival without a choice and omitted the task mapping.
        val boundJson = if (legacy) {
            boundScript.remove("taskIdsByStopId")
            val events = JSONArray(saved.eventsJson)
            check(events.getJSONObject(0).getString("kind") == "choice")
            events.remove(0)
            boundScript.toString().also { store.write(saved.copy(scriptJson = it, eventsJson = events.toString())) }
        } else saved.scriptJson
        trip = if (legacy) service() else service(emptyMap(), "{}")
        val resumed = trip.observeTrip(tripId).first()
        check(resumed == if (legacy) afterPhoto.copy(selectedChoiceIds = emptyList()) else afterPhoto)
        check(trip.startTrip(start).ok().scriptId == "${theme}_demo")
        check(trip.submitTaskResult(task) == PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        val second = save { trip.reportArrival(arrival) }
        check(second.activeDialogue?.nodeId == "market_$tag" && second.activeDialogue.text == node("market_$tag").getString("text"))
        check(trip.readStoryCardData(tripId) == PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        check(trip.reportArrival(arrival).ok() == second)
        check(trip.reportArrival(arrival.copy(stopId = "stop_willow")) == PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        check(trip.submitTaskResult(task.copy(result = DialectResult("phrase_01", false))) ==
            PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        val done = save { trip.submitTaskResult(task) }
        check(done.tripStatus == TripStatus.COMPLETED && done.endingNodeId == "ending")
        check(done.activeDialogue?.text == expectedEnding)
        val completed = checkNotNull(store.read(tripId))
        check(completed.scriptJson == boundJson)
        val completedEvents = JSONArray(completed.eventsJson)
        check(completedEvents.length() == if (legacy) 4 else 5)
        val finishingEvent = completedEvents.getJSONObject(completedEvents.length() - 1)
        check(finishingEvent.getString("endingNodeId") == done.endingNodeId)
        if (legacy) {
            finishingEvent.remove("endingNodeId")
            store.write(completed.copy(eventsJson = completedEvents.toString()))
        }
        trip = service(emptyMap(), "{}")
        check(trip.observeTrip(tripId).first() == done)
        val beforeDuplicate = store.read(tripId)
        check(trip.submitTaskResult(task).ok() == done && store.read(tripId) == beforeDuplicate)
        val duplicate = task.copy(commandId = "second-click")
        check(trip.submitTaskResult(duplicate).ok() == done)
        val changedDialect = DialectResult("phrase_01", true, "recording")
        check(trip.submitTaskResult(duplicate.copy(result = changedDialect)) == PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        check(trip.submitTaskResult(task.copy(result = DialectResult("phrase_01", true, ""))) ==
            PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        check(trip.submitTaskResult(task.copy(commandId = "overwrite", result = changedDialect)) ==
            PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        check(trip.observeTrip(tripId).first() == done)
        expectedCards[tripId] = StoryCardData(tripId, theme, pack.places, assetId, tag, "phrase_01",
            "联调占位短句", "ending", expectedEnding)
    }
    val cards: StoryCardDataReader = PersistedTripService(store, "{}", emptyMap(), FixtureTaskRules { false }) { _, _ -> false }
    check(cards.readStoryCardData(" ") == PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
    check(cards.readStoryCardData("unknown-trip") == PublicOutcome.Failure(PublicErrorCode.NOT_FOUND))
    for ((tripId, expected) in expectedCards.entries.reversed()) {
        val beforeRead = store.read(tripId)
        val data = cards.readStoryCardData(tripId).ok()
        check(data == expected)
        val content = StoryCardContent.fromData(data)
        check(content.theme == if (expected.themeId == "old_friend") "故人重逢" else "江湖送信")
        check(content.scenery == if (expected.sceneryTagId == "willow") "柳影" else "湖光")
        check(content.places == "柳浪闻莺 → 清河坊")
        check(content.phrase == "开发提示音（非正式方言）" && content.ending == expected.endingText)
        check(store.read(tripId) == beforeRead)
    }
    val wrongTripStore = object : TripStore by store {
        override suspend fun read(tripId: String): StoredTrip? = store.read(expectedCards.keys.first())
    }
    val wrongTripCards: StoryCardDataReader =
        PersistedTripService(wrongTripStore, "{}", emptyMap(), FixtureTaskRules { false }) { _, _ -> false }
    check(wrongTripCards.readStoryCardData(expectedCards.keys.last()) == PublicOutcome.Failure(PublicErrorCode.STORAGE_FAILURE))
    println("PASS: current and legacy replay, commit rollback/retry, and read-only story card data for 8 isolated trips")
}
