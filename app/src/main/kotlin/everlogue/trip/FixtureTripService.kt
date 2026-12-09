package everlogue.trip

import everlogue.contracts.ArrivalCommand as PublicArrivalCommand
import everlogue.contracts.Choice as PublicChoice
import everlogue.contracts.DialogueNode as PublicDialogueNode
import everlogue.contracts.ErrorCode as PublicErrorCode
import everlogue.contracts.Outcome as PublicOutcome
import everlogue.contracts.PhotoResult as PublicPhotoResult
import everlogue.contracts.TaskCommand as PublicTaskCommand
import everlogue.contracts.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/** Fixture adapters are deliberately local and do not claim durable storage or media playback. */
class FixtureScenePackRepository(private val sceneJson: String) : ScenePackRepository {
    override suspend fun loadScenePack(scenePackId: String, scenePackVersion: Int): PublicOutcome<ScenePack> = try {
        val root = JSONObject(sceneJson)
        if (root.getString("scenePackId") != scenePackId || root.getInt("scenePackVersion") != scenePackVersion)
            PublicOutcome.Failure(PublicErrorCode.NOT_FOUND)
        else {
            require(root.getInt("schemaVersion") == 1)
            val places = root.rows("places").map {
                val verified = it.optString("coordinateStatus") == "VERIFIED"
                val latitude = if (verified) it.getDouble("latitude") else null
                val longitude = if (verified) it.getDouble("longitude") else null
                val radius = if (verified) it.getDouble("triggerRadiusMeters") else null
                val system = if (verified) it.getString("coordinateSystem") else null
                if (verified) require(latitude!! in -90.0..90.0 && longitude!! in -180.0..180.0 &&
                    radius!!.isFinite() && radius > 0 && system in setOf("WGS84", "GCJ02"))
                Place(it.getString("placeId"), it.getString("displayName"), latitude, longitude, system, radius)
            }
            val tasks = root.rows("taskDefinitions").map {
                TaskDefinition(it.getString("taskId"), TaskType.valueOf(it.getString("taskType")),
                    it.idsOrEmpty("allowedTagIds"), it.idsOrEmpty("allowedPhraseIds"))
            }
            val stops = root.rows("stops").map { RouteStop(it.getString("stopId"), it.getString("placeId"), it.getString("taskId")) }
            val npcs = root.rows("npcs").map { it.getString("npcId") }
            val themes = root.rows("storyThemes").map { it.getString("themeId") }
            val phrases = root.rows("dialectPhrases").map { it.getString("phraseId") }
            require(listOf(places.map { it.placeId }, tasks.map { it.taskId }, stops.map { it.stopId }, npcs, themes, phrases)
                .all { ids -> ids.size == ids.toSet().size && ids.all(String::isNotBlank) })
            require(stops.all { stop -> places.any { it.placeId == stop.placeId } && tasks.any { it.taskId == stop.taskId } })
            require(tasks.filter { it.taskType == TaskType.DIALECT }.all { task ->
                task.allowedPhraseIds.isNotEmpty() && phrases.containsAll(task.allowedPhraseIds)
            })
            val details = root.rows("dialectPhrases").map {
                DialectPhrase(it.getString("phraseId"), it.optString("displayName", it.getString("phraseId")),
                    it.opt("mandarinMeaning") as? String, it.opt("dialectText") as? String,
                    it.optString("verificationStatus", "PENDING"),
                    if (it.has("sourceUrls")) it.getJSONArray("sourceUrls").let { a -> List(a.length()) { n -> a.getString(n) } } else emptyList(),
                    it.opt("sourceGap") as? String)
            }
            PublicOutcome.Success(ScenePack(scenePackId, scenePackVersion, 1, places, npcs, tasks, themes, phrases, stops, details))
        }
    } catch (_: Exception) { PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT) }
}

class FixtureStoryService(private val sceneJson: String, private val scriptsByTheme: Map<String, String>) : StoryService {
    override suspend fun generateScript(request: ScriptRequest): PublicOutcome<StoryScript> = try {
        val json = scriptsByTheme[request.themeId] ?: return PublicOutcome.Failure(PublicErrorCode.NOT_FOUND)
        val source = ScriptSource.valueOf(JSONObject(json).getString("scriptSource"))
        PublicOutcome.Success(parseScript(json, request, source))
    } catch (_: Exception) { PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT) }

    override fun getDialogue(script: StoryScript, context: DialogueContext): PublicOutcome<PublicDialogueNode> =
        resolveDialogue(script, context)
}

class FixtureTaskRules(private val ownsAsset: (String) -> Boolean) : TaskRules {
    override suspend fun validateTaskResult(definition: TaskDefinition, result: TaskResult): PublicOutcome<Unit> = when {
        definition.taskType == TaskType.PHOTO && result is PublicPhotoResult &&
            result.sceneryTagId in definition.allowedTagIds && result.assetId.isNotBlank() && ownsAsset(result.assetId) -> PublicOutcome.Success(Unit)
        definition.taskType == TaskType.PHOTO && result is PublicPhotoResult &&
            result.sceneryTagId in definition.allowedTagIds && result.assetId.isNotBlank() -> PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE)
        definition.taskType == TaskType.DIALECT && result is DialectResult && result.phraseId in definition.allowedPhraseIds &&
            result.samplePlayed && (result.recordingAssetId == null ||
                (result.recordingAssetId.isNotBlank() && ownsAsset(result.recordingAssetId))) -> PublicOutcome.Success(Unit)
        else -> PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT)
    }
}

internal class RegisteredMediaTaskRules(
    private val tripId: String,
    private val assets: MediaAssetReader,
) : TaskRules {
    private val inputRules = FixtureTaskRules(String::isNotBlank)

    override suspend fun validateTaskResult(definition: TaskDefinition, result: TaskResult): PublicOutcome<Unit> {
        val input = inputRules.validateTaskResult(definition, result)
        if (input is PublicOutcome.Failure) return input
        return when (result) {
            is PublicPhotoResult -> checkAsset(result.assetId, "PHOTO")
            is DialectResult -> result.recordingAssetId?.let { checkAsset(it, "RECORDING") }
                ?: PublicOutcome.Success(Unit)
        }
    }

    private suspend fun checkAsset(assetId: String, mediaType: String): PublicOutcome<Unit> =
        when (val found = assets.findReadableAsset(assetId)) {
            is PublicOutcome.Failure -> found
            is PublicOutcome.Success -> with(found.value) {
                if (this.assetId == assetId && this.tripId == this@RegisteredMediaTaskRules.tripId &&
                    this.mediaType == mediaType) PublicOutcome.Success(Unit)
                else PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE)
            }
        }
}

/** In-memory implementation for fixture acceptance; one mutex covers command replay and state publication. */
class FixtureTripService(
    private val scenes: ScenePackRepository,
    private val stories: StoryService,
    private val rules: TaskRules,
    private val sceneJson: String,
    private val scriptsByTheme: Map<String, String>,
    private val ownsPhoto: (String, String) -> Boolean,
) : TripService {
    private data class Session(val command: StartTripCommand, val pack: ScenePack, val script: StoryScript,
        val local: LocalPhotoTrip, val state: MutableStateFlow<TripSnapshot>, val commands: MutableMap<String, Any> = mutableMapOf())
    private val mutex = Mutex()
    private val sessions = mutableMapOf<String, Session>()

    override suspend fun startTrip(command: StartTripCommand): PublicOutcome<TripSnapshot> = mutex.withLock {
        sessions[command.tripId]?.let { return@withLock if (it.command == command) PublicOutcome.Success(it.state.value)
            else PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT) }
        if (command.tripId.isBlank() || command.roleId.isBlank() || command.routePlan.stops.size != 2)
            return@withLock PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT)
        val pack = when (val loaded = scenes.loadScenePack(command.scenePackId, command.scenePackVersion)) {
            is PublicOutcome.Failure -> return@withLock loaded
            is PublicOutcome.Success -> loaded.value
        }
        if (command.themeId !in pack.storyThemes || command.routePlan.stops != pack.stops)
            return@withLock PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT)
        val script = when (val generated = stories.generateScript(ScriptRequest(command.roleId, command.themeId, command.routePlan, pack))) {
            is PublicOutcome.Failure -> return@withLock generated
            is PublicOutcome.Success -> generated.value
        }
        if (script.taskIdsByStopId != pack.stops.associate { it.stopId to it.taskId })
            return@withLock PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
        val local = try { LocalPhotoTrip.open(command.tripId, LocalArrivalScript.from(pack, script), ownsPhoto) } catch (_: Exception) {
            return@withLock PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
        }
        val opening = script.nodes.singleOrNull { it.nodeId == script.openingNodeId }
            ?: return@withLock PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
        val snapshot = TripSnapshot(command.tripId, command.roleId, command.themeId, command.scenePackId,
            command.scenePackVersion, command.routePlan, script.scriptId, TripStatus.ACTIVE, pack.stops.first().stopId,
            opening.nodeId, opening, pack.stops.associate { it.stopId to StopStatus.PENDING }, emptyMap(), emptyList(), null)
        sessions[command.tripId] = Session(command, pack, script, local, MutableStateFlow(snapshot))
        PublicOutcome.Success(snapshot)
    }

    override fun observeTrip(tripId: String): Flow<TripSnapshot> =
        sessions[tripId]?.state?.asStateFlow() ?: throw TripNotFoundException(tripId)

    internal suspend fun readStoryCardData(tripId: String): PublicOutcome<StoryCardData> = mutex.withLock {
        val session = sessions.getValue(tripId)
        val trip = session.state.value
        if (trip.tripStatus != TripStatus.COMPLETED) return@withLock PublicOutcome.Failure(PublicErrorCode.INVALID_STATE)

        val stops = trip.routePlan.stops
        val photo = trip.taskResults.getValue(stops.first().taskId) as PublicPhotoResult
        val dialect = trip.taskResults.getValue(stops.last().taskId) as DialectResult
        val ending = checkNotNull(trip.activeDialogue)
        check(ending.nodeId == trip.endingNodeId)
        val phrase = JSONObject(sceneJson).rows("dialectPhrases").single { it.getString("phraseId") == dialect.phraseId }
        PublicOutcome.Success(StoryCardData(
            tripId = trip.tripId,
            themeId = trip.themeId,
            places = stops.map { stop -> session.pack.places.single { it.placeId == stop.placeId } },
            photoAssetId = photo.assetId,
            sceneryTagId = photo.sceneryTagId,
            phraseId = dialect.phraseId,
            phraseDisplayName = (phrase.opt("displayName") as? String)?.takeIf(String::isNotBlank),
            endingNodeId = ending.nodeId,
            endingText = ending.text,
        ))
    }

    override suspend fun reportArrival(command: PublicArrivalCommand): PublicOutcome<TripSnapshot> =
        applyArrival(command, replaying = false)

    // Earlier versions could save a first arrival without an accepted opening choice.
    internal suspend fun replayArrival(command: PublicArrivalCommand): PublicOutcome<TripSnapshot> =
        applyArrival(command, replaying = true)

    private suspend fun applyArrival(command: PublicArrivalCommand, replaying: Boolean): PublicOutcome<TripSnapshot> = mutex.withLock {
        execute(command.tripId, command.commandId, command) { session, current ->
            if (current.stopStates[command.stopId] != StopStatus.PENDING) {
                if (current.stopStates[command.stopId] != null && current.stopStates[command.stopId] != StopStatus.PENDING)
                    return@execute PublicOutcome.Success(current)
                return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_STATE)
            }
            if (command.stopId != current.currentStopId) return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_STATE)
            if (!replaying && command.stopId == session.pack.stops.first().stopId && current.selectedChoiceIds.isEmpty())
                return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_STATE)
            when (val arrived = session.local.reportArrival(everlogue.trip.ArrivalCommand(command.commandId,
                command.tripId, command.stopId, everlogue.trip.ArrivalSource.valueOf(command.arrivalSource.name)))) {
                is Outcome.Failure -> PublicOutcome.Failure(PublicErrorCode.valueOf(arrived.code.name))
                is Outcome.Success -> {
                    val dialogue = arrived.value.activeDialogue?.public() ?: return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
                    val resolved = stories.getDialogue(session.script, DialogueContext(dialogue.nodeId,
                        current.selectedChoiceIds, current.taskResults))
                    if (resolved !is PublicOutcome.Success || resolved.value != dialogue)
                        return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
                    PublicOutcome.Success(current.copy(currentNodeId = dialogue.nodeId, activeDialogue = resolved.value,
                        stopStates = current.stopStates + (command.stopId to StopStatus.IN_PROGRESS)))
                }
            }
        }
    }

    override suspend fun selectChoice(command: ChoiceCommand): PublicOutcome<TripSnapshot> = mutex.withLock {
        execute(command.tripId, command.commandId, command) { session, current ->
            val choice = current.activeDialogue?.takeIf { it.nodeId == command.nodeId }?.choices
                ?.singleOrNull { it.choiceId == command.choiceId }
                ?: return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_STATE)
            if (session.script.nodes.none { it.nodeId == choice.nextNodeId }) return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
            PublicOutcome.Success(current.copy(currentNodeId = choice.nextNodeId, activeDialogue = null,
                selectedChoiceIds = current.selectedChoiceIds + command.choiceId))
        }
    }

    override suspend fun submitTaskResult(command: PublicTaskCommand): PublicOutcome<TripSnapshot> = mutex.withLock {
        execute(command.tripId, command.commandId, command) { session, current ->
            val stop = session.pack.stops.find { it.stopId == command.stopId }
                ?: return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT)
            if (stop.taskId != command.taskId) return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT)
            current.taskResults[command.taskId]?.let { return@execute if (it == command.result) PublicOutcome.Success(current)
                else PublicOutcome.Failure(PublicErrorCode.INVALID_STATE) }
            if (current.tripStatus != TripStatus.ACTIVE || current.currentStopId != command.stopId ||
                current.stopStates[command.stopId] != StopStatus.IN_PROGRESS)
                return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_STATE)
            val definition = session.pack.taskDefinitions.single { it.taskId == command.taskId }
            when (val checked = rules.validateTaskResult(definition, command.result)) {
                is PublicOutcome.Failure -> return@execute checked
                is PublicOutcome.Success -> Unit
            }
            val results = current.taskResults + (command.taskId to command.result)
            val states = current.stopStates + (command.stopId to StopStatus.COMPLETED)
            if (command.result is PublicPhotoResult) {
                when (val localResult = session.local.submitTaskResult(everlogue.trip.TaskCommand(command.commandId,
                    command.tripId, command.stopId, command.taskId,
                    everlogue.trip.PhotoResult(command.result.assetId, command.result.sceneryTagId)))) {
                    is Outcome.Failure -> PublicOutcome.Failure(PublicErrorCode.valueOf(localResult.code.name))
                    is Outcome.Success -> PublicOutcome.Success(current.copy(currentStopId = session.pack.stops.last().stopId,
                        currentNodeId = null, activeDialogue = null, stopStates = states, taskResults = results))
                }
            } else if (command.result is DialectResult && command.stopId == session.pack.stops.last().stopId) {
                val ending = endingNode(session.script, results)
                    ?: return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
                val dialogue = session.script.nodes.singleOrNull { it.nodeId == ending }
                    ?: return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
                val resolved = stories.getDialogue(session.script, DialogueContext(ending,
                    current.selectedChoiceIds, results))
                if (resolved !is PublicOutcome.Success || resolved.value.text.isBlank() ||
                    resolved.value.copy(text = dialogue.text) != dialogue)
                    return@execute PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
                PublicOutcome.Success(current.copy(tripStatus = TripStatus.COMPLETED, currentStopId = null,
                    currentNodeId = ending, activeDialogue = resolved.value, stopStates = states,
                    taskResults = results, endingNodeId = ending))
            } else PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT)
        }
    }

    private suspend fun execute(tripId: String, commandId: String, command: Any,
        action: suspend (Session, TripSnapshot) -> PublicOutcome<TripSnapshot>): PublicOutcome<TripSnapshot> {
        val session = sessions[tripId] ?: return PublicOutcome.Failure(PublicErrorCode.NOT_FOUND)
        if (commandId.isBlank()) return PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT)
        session.commands[commandId]?.let { return if (it == command) PublicOutcome.Success(session.state.value)
            else PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT) }
        return action(session, session.state.value).also { if (it is PublicOutcome.Success) {
            session.commands[commandId] = command
            session.state.value = it.value
        } }
    }
}

class TripNotFoundException(val tripId: String) : NoSuchElementException("NOT_FOUND: $tripId") {
    val code = PublicErrorCode.NOT_FOUND
}

private fun DialogueNode.public() = PublicDialogueNode(nodeId, npcId, text,
    choices.map { PublicChoice(it.choiceId, it.nextNodeId) })
private fun JSONObject.rows(key: String) = getJSONArray(key).let { array ->
    List(array.length()) { array.getJSONObject(it) }
}
private fun JSONObject.idsOrEmpty(key: String): Set<String> = if (!has(key)) emptySet() else
    getJSONArray(key).let { array -> List(array.length()) { array.getString(it) }.toSet() }
