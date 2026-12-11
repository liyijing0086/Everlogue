package everlogue.trip

import everlogue.contracts.ArrivalCommand as TripArrivalCommand
import everlogue.contracts.TaskCommand as TripTaskCommand
import everlogue.contracts.Outcome as TripOutcome
import everlogue.contracts.ErrorCode as TripErrorCode
import everlogue.contracts.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import org.json.JSONArray
import org.json.JSONObject

/** A complete accepted command and its bound content are saved by one store transaction. */
data class StoredTrip(val tripId: String, val sceneJson: String, val scriptJson: String,
    val startJson: String, val eventsJson: String)

interface TripStore {
    suspend fun <T> transaction(block: suspend TripStore.() -> T): T
    suspend fun read(tripId: String): StoredTrip?
    suspend fun write(record: StoredTrip)
    fun observe(tripId: String): Flow<StoredTrip?>
}

/** The Room-backed store is passed here by Android composition code. */
class PersistedTripService private constructor(
    private val store: TripStore,
    private val sceneJson: String,
    private val scriptsByTheme: Map<String, String>,
    private val rulesForTrip: (String) -> TaskRules,
    private val stories: StoryService,
    private val ownsPhoto: (String, String) -> Boolean,
) : TripService, StoryCardDataReader {
    constructor(
        store: TripStore,
        sceneJson: String,
        scriptsByTheme: Map<String, String>,
        rules: TaskRules,
        stories: StoryService = FixtureStoryService(sceneJson, scriptsByTheme),
        ownsPhoto: (String, String) -> Boolean,
    ) : this(store, sceneJson, scriptsByTheme, { rules }, stories, ownsPhoto)

    constructor(
        store: TripStore,
        sceneJson: String,
        scriptsByTheme: Map<String, String>,
        mediaAssets: MediaAssetReader,
        stories: StoryService = FixtureStoryService(sceneJson, scriptsByTheme),
    ) : this(store, sceneJson, scriptsByTheme, { tripId -> RegisteredMediaTaskRules(tripId, mediaAssets) },
        stories, { _, _ -> true }) // The rules already check registered photo ownership before the local transition.

    override suspend fun startTrip(command: StartTripCommand): TripOutcome<TripSnapshot> {
        if (command.tripId.isBlank() || command.roleId.isBlank()) return TripOutcome.Failure(TripErrorCode.INVALID_INPUT)
        return try {
            val existing = store.transaction { read(command.tripId) }
            if (existing != null) {
                val restored = restore(existing)
                return if (decodeStart(existing.startJson) == command)
                    TripOutcome.Success(restored.observeTrip(command.tripId).first())
                    else TripOutcome.Failure(TripErrorCode.INVALID_INPUT)
            }
            val pack = when (val loaded = FixtureScenePackRepository(sceneJson)
                .loadScenePack(command.scenePackId, command.scenePackVersion)) {
                is TripOutcome.Failure -> return loaded
                is TripOutcome.Success -> loaded.value
            }
            if (command.routePlan.stops != pack.stops || command.themeId !in pack.storyThemes)
                return TripOutcome.Failure(TripErrorCode.INVALID_INPUT)
            // The model call and validation happen before entering the database transaction.
            val adopted = when (val generated = stories.generateScript(
                ScriptRequest(command.roleId, command.themeId, command.routePlan, pack))) {
                is TripOutcome.Failure -> return generated
                is TripOutcome.Success -> generated.value
            }
            val boundJson = scriptJson(adopted, command.themeId)
            store.transaction {
                val old = read(command.tripId)
                if (old != null) {
                    val restored = restore(old)
                    if (decodeStart(old.startJson) != command) TripOutcome.Failure(TripErrorCode.INVALID_INPUT)
                    else TripOutcome.Success(restored.observeTrip(command.tripId).first())
                } else {
                    val service = fresh(command.tripId, sceneJson, boundJson, emptyList())
                    when (val started = service.startTrip(command)) {
                        is TripOutcome.Failure -> started
                        is TripOutcome.Success -> {
                            write(StoredTrip(command.tripId, sceneJson, boundJson, encodeStart(command).toString(), "[]"))
                            started
                        }
                    }
                }
            }
        } catch (e: TripReadException) { TripOutcome.Failure(e.code, e.problem.name) }
          catch (e: kotlinx.coroutines.CancellationException) { throw e }
          catch (_: Exception) { TripOutcome.Failure(TripErrorCode.STORAGE_FAILURE) }
    }

    override fun observeTrip(tripId: String): Flow<TripSnapshot> = flow { emitAll(store.observe(tripId)) }.map { row ->
        restore(row ?: throw TripNotFoundException(tripId)).observeTrip(tripId).first()
    }.catch { error ->
        when (error) {
            is kotlinx.coroutines.CancellationException, is TripReadException, is TripNotFoundException -> throw error
            else -> throw TripReadException(tripId, TripReadProblem.STORAGE_FAILURE)
        }
    }

    override suspend fun readStoryCardData(tripId: String): TripOutcome<StoryCardData> {
        if (tripId.isBlank()) return TripOutcome.Failure(TripErrorCode.INVALID_INPUT)
        return try {
            val row = store.read(tripId) ?: return TripOutcome.Failure(TripErrorCode.NOT_FOUND)
            check(row.tripId == tripId)
            restore(row).readStoryCardData(tripId)
        } catch (e: TripReadException) { TripOutcome.Failure(e.code, e.problem.name) }
          catch (e: kotlinx.coroutines.CancellationException) { throw e }
          catch (_: Exception) { TripOutcome.Failure(TripErrorCode.STORAGE_FAILURE) }
    }

    override suspend fun reportArrival(command: TripArrivalCommand): TripOutcome<TripSnapshot> =
        mutate(command.tripId, command.commandId, encodeArrival(command)) { it.reportArrival(command) }

    override suspend fun selectChoice(command: ChoiceCommand): TripOutcome<TripSnapshot> =
        mutate(command.tripId, command.commandId, encodeChoice(command)) { it.selectChoice(command) }

    override suspend fun submitTaskResult(command: TripTaskCommand): TripOutcome<TripSnapshot> =
        mutate(command.tripId, command.commandId, encodeTask(command)) { it.submitTaskResult(command) }

    private suspend fun mutate(tripId: String, commandId: String, event: JSONObject,
        action: suspend (TripService) -> TripOutcome<TripSnapshot>): TripOutcome<TripSnapshot> = try {
        store.transaction {
            val row = read(tripId) ?: return@transaction TripOutcome.Failure(TripErrorCode.NOT_FOUND)
            if (commandId.isBlank()) return@transaction TripOutcome.Failure(TripErrorCode.INVALID_INPUT)
            val service = restore(row)
            val events = JSONArray(row.eventsJson)
            val matching = (0 until events.length()).map { events.getJSONObject(it) }
                .firstOrNull { it.getString("commandId") == commandId }
            if (matching != null) return@transaction if (sameEvent(matching, event))
                TripOutcome.Success(service.observeTrip(tripId).first())
                else TripOutcome.Failure(TripErrorCode.INVALID_INPUT)
            val previous = service.observeTrip(tripId).first()
            when (val applied = action(service)) {
                is TripOutcome.Failure -> applied
                is TripOutcome.Success -> {
                    if (previous.endingNodeId == null) applied.value.endingNodeId?.let { event.put("endingNodeId", it) }
                    events.put(event)
                    write(row.copy(eventsJson = events.toString()))
                    applied
                }
            }
        }
    } catch (e: TripReadException) { TripOutcome.Failure(e.code, e.problem.name) }
      catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (_: Exception) { TripOutcome.Failure(TripErrorCode.STORAGE_FAILURE) }

    private suspend fun restore(row: StoredTrip): FixtureTripService {
        fun fail(problem: TripReadProblem): Nothing = throw TripReadException(row.tripId, problem)
        if (row.sceneJson.isBlank() || row.scriptJson.isBlank()) fail(TripReadProblem.MISSING_CONTENT)
        val start = try { decodeStart(row.startJson) }
            catch (_: Exception) { fail(TripReadProblem.INVALID_HISTORY) }
        if (start.tripId != row.tripId) fail(TripReadProblem.INVALID_HISTORY)
        for (json in listOf(row.sceneJson, row.scriptJson)) {
            val schema = try { JSONObject(json).positiveInt("schemaVersion") }
                catch (_: Exception) { fail(TripReadProblem.INVALID_CONTENT) }
            if (schema != 1) fail(TripReadProblem.UNSUPPORTED_FORMAT)
        }
        when (val content = FixtureScenePackRepository(row.sceneJson).loadScenePack(start.scenePackId, start.scenePackVersion)) {
            is TripOutcome.Success -> Unit
            is TripOutcome.Failure -> fail(if (content.code == TripErrorCode.NOT_FOUND)
                TripReadProblem.MISSING_CONTENT else TripReadProblem.INVALID_CONTENT)
        }
        val events = try { JSONArray(row.eventsJson).let { a -> List(a.length()) { a.getJSONObject(it) } } }
            catch (_: Exception) { fail(TripReadProblem.INVALID_HISTORY) }
        for (event in events) {
            if (event.optString("kind") !in setOf("arrival", "choice", "task")) fail(TripReadProblem.UNSUPPORTED_FORMAT)
            if (event.optString("kind") == "task" && event.optString("resultType") !in setOf("photo", "dialect"))
                fail(TripReadProblem.UNSUPPORTED_FORMAT)
            try {
                when (event.getString("kind")) {
                    "arrival" -> decodeArrival(event)
                    "choice" -> decodeChoice(event)
                    "task" -> decodeTask(event)
                }
            } catch (_: Exception) { fail(TripReadProblem.INVALID_HISTORY) }
        }
        val service = try { fresh(row.tripId, row.sceneJson, row.scriptJson, events) }
            catch (_: Exception) { fail(TripReadProblem.INVALID_CONTENT) }
        if (service.startTrip(start) !is TripOutcome.Success) fail(TripReadProblem.INVALID_CONTENT)
        for (event in events) {
            val outcome = when (event.getString("kind")) {
                "arrival" -> service.replayArrival(decodeArrival(event))
                "choice" -> service.selectChoice(decodeChoice(event))
                "task" -> service.submitTaskResult(decodeTask(event))
                else -> error("Unknown event kind")
            }
            if (outcome !is TripOutcome.Success) fail(TripReadProblem.INVALID_HISTORY)
            if (event.has("endingNodeId")) {
                if (event.opt("endingNodeId") != outcome.value.endingNodeId) fail(TripReadProblem.INVALID_HISTORY)
            }
        }
        return service
    }

    private fun fresh(tripId: String, scene: String, script: String, history: List<JSONObject>): FixtureTripService {
        val theme = JSONObject(script).getString("themeId")
        val rules = rulesForTrip(tripId)
        val photos = history.filter { it.getString("kind") == "task" && it.getString("resultType") == "photo" }
            .map { it.getString("assetId") }.toSet()
        val results = history.filter { it.getString("kind") == "task" }.map { decodeTask(it).result }.toSet()
        val historicalRules = object : TaskRules {
            override suspend fun validateTaskResult(definition: TaskDefinition, result: TaskResult): TripOutcome<Unit> =
                if (result in results) FixtureTaskRules { true }.validateTaskResult(definition, result)
                else rules.validateTaskResult(definition, result)
        }
        return FixtureTripService(FixtureScenePackRepository(scene), FixtureStoryService(scene, mapOf(theme to script)),
            historicalRules, scene, mapOf(theme to script)) { id, asset ->
            id == tripId && (asset in photos || ownsPhoto(id, asset))
        }
    }
}

private fun encodeStart(c: StartTripCommand) = JSONObject().put("tripId", c.tripId).put("scenePackId", c.scenePackId)
    .put("scenePackVersion", c.scenePackVersion).put("roleId", c.roleId).put("themeId", c.themeId)
    .put("startPoint", c.routePlan.startPoint).put("endPoint", c.routePlan.endPoint)
    .put("walkingDurationMinutes", c.routePlan.walkingDurationMinutes)
    .put("estimatedTotalMinutes", c.routePlan.estimatedTotalMinutes)
    .put("stops", JSONArray().also { a -> c.routePlan.stops.forEach { a.put(JSONObject()
        .put("stopId", it.stopId).put("placeId", it.placeId).put("taskId", it.taskId)) } })

private fun decodeStart(j: String): StartTripCommand = JSONObject(j).let { o ->
    val a = o.getJSONArray("stops")
    val stops = List(a.length()) { a.getJSONObject(it).let { s ->
        RouteStop(s.getString("stopId"), s.getString("placeId"), s.getString("taskId")) } }
    StartTripCommand(o.getString("tripId"), o.getString("scenePackId"), o.getInt("scenePackVersion"),
        o.getString("roleId"), o.getString("themeId"), RoutePlan(o.getString("startPoint"),
            o.getString("endPoint"), stops, o.getInt("walkingDurationMinutes"), o.getInt("estimatedTotalMinutes")))
}

private fun encodeArrival(c: TripArrivalCommand) = JSONObject().put("kind", "arrival").put("commandId", c.commandId)
    .put("tripId", c.tripId).put("stopId", c.stopId).put("arrivalSource", c.arrivalSource.name)
private fun decodeArrival(o: JSONObject) = TripArrivalCommand(o.getString("commandId"), o.getString("tripId"),
    o.getString("stopId"), everlogue.contracts.ArrivalSource.valueOf(o.getString("arrivalSource")))
private fun encodeChoice(c: ChoiceCommand) = JSONObject().put("kind", "choice").put("commandId", c.commandId)
    .put("tripId", c.tripId).put("nodeId", c.nodeId).put("choiceId", c.choiceId)
private fun decodeChoice(o: JSONObject) = ChoiceCommand(o.getString("commandId"), o.getString("tripId"),
    o.getString("nodeId"), o.getString("choiceId"))
private fun encodeTask(c: TripTaskCommand): JSONObject = JSONObject().put("kind", "task")
    .put("commandId", c.commandId).put("tripId", c.tripId).put("stopId", c.stopId).put("taskId", c.taskId).also { o ->
        when (val r = c.result) {
            is everlogue.contracts.PhotoResult -> o.put("resultType", "photo").put("assetId", r.assetId)
                .put("sceneryTagId", r.sceneryTagId)
            is DialectResult -> o.put("resultType", "dialect").put("phraseId", r.phraseId)
                .put("samplePlayed", r.samplePlayed).put("recordingAssetId", r.recordingAssetId)
        }
    }
private fun decodeTask(o: JSONObject): TripTaskCommand {
    val result = when (o.getString("resultType")) {
        "photo" -> everlogue.contracts.PhotoResult(o.getString("assetId"), o.getString("sceneryTagId"))
        "dialect" -> DialectResult(o.getString("phraseId"), o.getBoolean("samplePlayed"),
            if (o.isNull("recordingAssetId")) null else o.getString("recordingAssetId"))
        else -> error("Unknown task result")
    }
    return TripTaskCommand(o.getString("commandId"), o.getString("tripId"), o.getString("stopId"),
        o.getString("taskId"), result)
}

private fun sameEvent(first: JSONObject, second: JSONObject): Boolean =
    when (first.getString("kind")) {
        "arrival" -> second.optString("kind") == "arrival" && decodeArrival(first) == decodeArrival(second)
        "choice" -> second.optString("kind") == "choice" && decodeChoice(first) == decodeChoice(second)
        "task" -> second.optString("kind") == "task" && decodeTask(first) == decodeTask(second)
        else -> false
    }
