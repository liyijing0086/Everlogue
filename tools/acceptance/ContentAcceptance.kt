package everlogue.trip

import everlogue.contracts.*
import everlogue.contracts.ArrivalCommand as PublicArrival
import everlogue.contracts.TaskCommand as PublicTask
import everlogue.contracts.PhotoResult as PublicPhoto
import everlogue.contracts.Outcome as PublicOutcome
import everlogue.contracts.ErrorCode as PublicErrorCode
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

private fun <T> PublicOutcome<T>.contentValue(): T = when (this) {
    is PublicOutcome.Success -> value
    is PublicOutcome.Failure -> error("Unexpected $code $detail")
}

fun main(args: Array<String>) = runBlocking {
    val root = File(args.single())
    val westScene = File(root, "west_lake/scene.json").readText()
    val westScripts = listOf("old_friend", "jianghu_letter").associateWith { File(root, "west_lake/$it.json").readText() }
    val devScene = File(root, "dev_workshop/scene.json").readText()
    val devScripts = listOf("collect_postcard", "deliver_note").associateWith { File(root, "dev_workshop/$it.json").readText() }
    check(JSONObject(devScene).getBoolean("isDevelopmentSample"))
    val packs = listOf(westScene to westScripts, devScene to devScripts)
    for ((scene, scripts) in packs) {
        val pack = validateSceneBundle(scene, scripts).contentValue()
        val route = RoutePlan(pack.stops.first().placeId, pack.stops.last().placeId, pack.stops, 20, 45)
        val first = pack.stops.first()
        val second = pack.stops.last()
        val tags = pack.taskDefinitions.single { it.taskId == first.taskId }.allowedTagIds
        val phrases = pack.taskDefinitions.single { it.taskId == second.taskId }.allowedPhraseIds
        val store = MemoryTripStore()
        var generations = 0
        val stories = object : StoryService by FixtureStoryService(scene, scripts) {
            override suspend fun generateScript(request: ScriptRequest): PublicOutcome<StoryScript> {
                generations++
                return FixtureStoryService(scene, scripts).generateScript(request)
            }
        }
        fun service(currentScene: String = scene, currentScripts: Map<String, String> = scripts) =
            PersistedTripService(store, currentScene, currentScripts, FixtureTaskRules { true }, stories) { _, _ -> true }
        for (theme in pack.storyThemes) for (tag in tags) for (phrase in phrases) {
            val tripId = "${pack.scenePackId}-$theme-$tag-$phrase"
            val start = StartTripCommand(tripId, pack.scenePackId, pack.scenePackVersion, "workshop_guest", theme, route)
            var trips = service()
            val opening = trips.startTrip(start).contentValue()
            val dialogue = checkNotNull(opening.activeDialogue)
            trips.selectChoice(ChoiceCommand("accept", tripId, dialogue.nodeId, dialogue.choices.single().choiceId)).contentValue()
            trips.reportArrival(PublicArrival("first", tripId, first.stopId, everlogue.contracts.ArrivalSource.DEMO)).contentValue()
            val photo = PublicTask("photo", tripId, first.stopId, first.taskId, PublicPhoto("asset-$tripId", tag))
            val half = trips.submitTaskResult(photo).contentValue()
            val calls = generations
            trips = service("{}", emptyMap())
            check(trips.observeTrip(tripId).first() == half && trips.startTrip(start).contentValue() == half)
            check(generations == calls)
            trips.reportArrival(PublicArrival("second", tripId, second.stopId, everlogue.contracts.ArrivalSource.DEMO)).contentValue()
            val done = trips.submitTaskResult(PublicTask("dialect", tripId, second.stopId, second.taskId,
                DialectResult(phrase, true))).contentValue()
            val card = trips.readStoryCardData(tripId).contentValue()
            check(card.tripId == tripId && card.themeId == theme && card.sceneryTagId == tag && card.phraseId == phrase)
            check(card.places.map { it.placeId } == pack.stops.map { it.placeId })
            check(done.activeDialogue?.text == card.endingText && service("{}", emptyMap()).observeTrip(tripId).first() == done)
            check(generations == calls)
        }
        for ((array, idKey) in listOf("places" to "placeId", "npcs" to "npcId", "storyThemes" to "themeId",
            "dialectPhrases" to "phraseId", "taskDefinitions" to "taskId", "stops" to "stopId")) {
            val bad = JSONObject(scene).apply { getJSONArray(array).put(getJSONArray(array).getJSONObject(0)) }
            check(validateSceneBundle(bad.toString(), scripts) == PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT)) { array + idKey }
        }
        val mutations: List<(JSONObject) -> Unit> = listOf(
            { it.put("schemaVersion", 99) },
            { it.put("schemaVersion", "1") },
            { it.getJSONArray("places").getJSONObject(0).put("placeId", 42) },
            { it.getJSONArray("stops").getJSONObject(0).put("placeId", "missing") },
            { it.getJSONArray("stops").getJSONObject(0).put("taskId", "missing") },
            { it.getJSONArray("taskDefinitions").getJSONObject(1).put("allowedPhraseIds", JSONArray().put("missing")) },
            { it.getJSONArray("taskDefinitions").getJSONObject(0).getJSONArray("allowedTagIds").put(tags.first()) },
            { it.getJSONArray("taskDefinitions").getJSONObject(0).put("taskType", "UNKNOWN") },
            { it.put("places", JSONArray()) },
            { it.put("cultureNotes", JSONArray().put(JSONObject().put("placeId", "missing")
                .put("summary", "test").put("verificationStatus", "PENDING").put("sourceUrl", "https://example.invalid"))) },
            { it.getJSONArray("dialectPhrases").getJSONObject(0).put("verificationStatus", "UNKNOWN") },
        )
        for (mutate in mutations) {
            val bad = JSONObject(scene).also(mutate)
            check(validateSceneBundle(bad.toString(), scripts) == PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
        }
        check(validateSceneBundle(scene, scripts - pack.storyThemes.first()) == PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT))
        val theme = pack.storyThemes.first()
        for (mutate in listOf<(JSONObject) -> Unit>(
            { it.put("schemaVersion", 99) },
            { it.getJSONArray("nodes").put(it.getJSONArray("nodes").getJSONObject(0)) },
            { it.getJSONArray("nodes").getJSONObject(0).put("npcId", "missing") },
            { it.getJSONArray("nodes").getJSONObject(0).getJSONArray("choices").getJSONObject(0).put("nextNodeId", "missing") },
            { it.getJSONArray("endingBranches").remove(0) },
            { it.getJSONArray("arrivalBranches").remove(0) },
            { it.remove("endingBranches") },
            { it.getJSONArray("nodes").put(JSONObject().put("nodeId", "orphan").put("npcId", pack.npcs.first())
                .put("text", "unreachable").put("choices", JSONArray())) },
            { it.getJSONArray("nodes").getJSONObject(1).getJSONArray("choices").put(
                JSONObject(it.getJSONArray("nodes").getJSONObject(0).getJSONArray("choices").getJSONObject(0).toString())) },
        )) {
            val bad = JSONObject(scripts.getValue(theme)).also(mutate)
            check(validateSceneBundle(scene, scripts + (theme to bad.toString())) == PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT))
        }
        // Use a committed start for error tests, keeping its stored bytes unchanged on every read failure.
        val id = "failure-${pack.scenePackId}"
        val start = StartTripCommand(id, pack.scenePackId, pack.scenePackVersion, "workshop_guest", theme, route)
        val trips = service()
        trips.startTrip(start).contentValue()
        val saved = checkNotNull(store.read(id))
        val failures = listOf(
            saved.copy(sceneJson = "") to TripReadProblem.MISSING_CONTENT,
            saved.copy(scriptJson = JSONObject(saved.scriptJson).put("schemaVersion", 9).toString()) to TripReadProblem.UNSUPPORTED_FORMAT,
            saved.copy(sceneJson = JSONObject(saved.sceneJson).put("scenePackVersion", pack.scenePackVersion + 1).toString()) to TripReadProblem.MISSING_CONTENT,
            saved.copy(scriptJson = "{}") to TripReadProblem.INVALID_CONTENT,
            saved.copy(eventsJson = "invalid") to TripReadProblem.INVALID_HISTORY,
            saved.copy(eventsJson = JSONArray().put(JSONObject().put("kind", "future-event")).toString()) to TripReadProblem.UNSUPPORTED_FORMAT,
            saved.copy(eventsJson = JSONArray().put(JSONObject().put("kind", "choice").put("commandId", "bad")
                .put("tripId", id).put("nodeId", "missing").put("choiceId", "missing")).toString()) to TripReadProblem.INVALID_HISTORY,
        )
        for ((bad, problem) in failures) {
            store.write(bad)
            val reader = service("{}", emptyMap())
            val exception = runCatching { reader.observeTrip(id).first() }.exceptionOrNull()
            check(exception is TripReadException && exception.problem == problem) { "$problem got $exception" }
            check(reader.readStoryCardData(id) == PublicOutcome.Failure(exception.code, problem.name))
            check(reader.startTrip(start) == PublicOutcome.Failure(exception.code, problem.name))
            check(reader.selectChoice(ChoiceCommand("retry", id, "any", "any")) == PublicOutcome.Failure(exception.code, problem.name))
            check(store.read(id) == bad)
        }
        store.write(saved)
        check(service("{}", emptyMap()).observeTrip(id).first().tripId == id)
        for (synchronous in listOf(false, true)) {
            val brokenStore = object : TripStore by store {
                override fun observe(tripId: String): kotlinx.coroutines.flow.Flow<StoredTrip?> {
                    if (synchronous) error("Database unavailable")
                    return kotlinx.coroutines.flow.flow { error("Database unavailable") }
                }
            }
            val broken = PersistedTripService(brokenStore, scene, scripts, FixtureTaskRules { true }) { _, _ -> true }
            val readError = runCatching { broken.observeTrip(id).first() }.exceptionOrNull()
            check(readError is TripReadException && readError.problem == TripReadProblem.STORAGE_FAILURE)
        }
        println("PASS: ${pack.scenePackId}@${pack.scenePackVersion}, 8 reusable routes, invalid bundle rejection and typed recovery errors")
    }
    // Archive v2 remains byte-for-byte available; an installed v3 must not rewrite a trip's adopted text.
    val archivedScene = File(root, "west_lake/v2/scene.json").readText()
    val archivedScripts = westScripts.keys.associateWith { File(root, "west_lake/v2/$it.json").readText() }
    val archivedPack = validateSceneBundle(archivedScene, archivedScripts).contentValue()
    val oldStore = MemoryTripStore()
    val noRegeneration = object : StoryService by FixtureStoryService(westScene, westScripts) {
        override suspend fun generateScript(request: ScriptRequest): PublicOutcome<StoryScript> =
            error("A bound trip must not regenerate its script")
    }
    fun upgraded() = PersistedTripService(oldStore, westScene, westScripts, FixtureTaskRules { true }, noRegeneration) { _, _ -> true }
    for (theme in archivedPack.storyThemes) for (tag in listOf("willow", "water")) for (phrase in archivedPack.dialectPhrases) {
        val id = "archive-v2-$theme-$tag-$phrase"
        val start = StartTripCommand(id, archivedPack.scenePackId, 2, "painter_apprentice", theme,
            RoutePlan(archivedPack.stops.first().placeId, archivedPack.stops.last().placeId, archivedPack.stops, 20, 45))
        val old = PersistedTripService(oldStore, archivedScene, archivedScripts, FixtureTaskRules { true }) { _, _ -> true }
        old.startTrip(start).contentValue()
        old.selectChoice(ChoiceCommand("accept", id, "opening", "accept")).contentValue()
        old.reportArrival(PublicArrival("first", id, "stop_willow", everlogue.contracts.ArrivalSource.DEMO)).contentValue()
        val half = old.submitTaskResult(PublicTask("photo", id, "stop_willow", "photo_01", PublicPhoto("old-$id", tag))).contentValue()
        val stored = checkNotNull(oldStore.read(id))
        check(upgraded().observeTrip(id).first() == half && upgraded().startTrip(start).contentValue() == half)
        check(oldStore.read(id) == stored)
        val market = upgraded().reportArrival(PublicArrival("second", id, "stop_hefang", everlogue.contracts.ArrivalSource.DEMO)).contentValue()
        val expectedMarket = JSONObject(archivedScripts.getValue(theme)).getJSONArray("nodes").let { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.single { it.getString("nodeId") == "market_$tag" }.getString("text")
        }
        check(market.activeDialogue?.text == expectedMarket)
        val done = upgraded().submitTaskResult(PublicTask("dialect", id, "stop_hefang", "dialect_01", DialectResult(phrase, true))).contentValue()
        val card = upgraded().readStoryCardData(id).contentValue()
        check(done.scenePackVersion == 2 && done.endingNodeId == "ending_${tag}_$phrase")
        check(card.endingText == done.activeDialogue?.text && upgraded().observeTrip(id).first() == done)
        check(checkNotNull(oldStore.read(id)).sceneJson == stored.sceneJson && checkNotNull(oldStore.read(id)).scriptJson == stored.scriptJson)
    }
    println("PASS: 8 archived version-2 journeys recover their adopted dialogue and endings under version 3 without regeneration")
}
