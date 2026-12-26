package everlogue.contracts

import kotlinx.coroutines.flow.Flow

enum class ErrorCode { INVALID_INPUT, INVALID_STATE, NOT_FOUND, PERMISSION_DENIED, SERVICE_UNAVAILABLE, INVALID_SCRIPT, ASSET_UNAVAILABLE, STORAGE_FAILURE }
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val code: ErrorCode, val detail: String? = null) : Outcome<Nothing>
}

enum class TripReadProblem { MISSING_CONTENT, UNSUPPORTED_FORMAT, INVALID_CONTENT, INVALID_HISTORY, STORAGE_FAILURE }

class TripReadException(val tripId: String, val problem: TripReadProblem) : RuntimeException(problem.name) {
    val code: ErrorCode get() = when (problem) {
        TripReadProblem.MISSING_CONTENT -> ErrorCode.NOT_FOUND
        TripReadProblem.UNSUPPORTED_FORMAT -> ErrorCode.INVALID_INPUT
        TripReadProblem.INVALID_CONTENT -> ErrorCode.INVALID_SCRIPT
        TripReadProblem.INVALID_HISTORY -> ErrorCode.INVALID_STATE
        TripReadProblem.STORAGE_FAILURE -> ErrorCode.STORAGE_FAILURE
    }
}

data class Place(val placeId: String, val displayName: String, val latitude: Double? = null, val longitude: Double? = null, val coordinateSystem: String? = null, val triggerRadiusMeters: Double? = null)
data class RouteStop(val stopId: String, val placeId: String, val taskId: String)
data class TaskDefinition(val taskId: String, val taskType: TaskType, val allowedTagIds: Set<String> = emptySet(), val allowedPhraseIds: Set<String> = emptySet())
enum class TaskType { PHOTO, DIALECT }
data class ScenePack(val scenePackId: String, val scenePackVersion: Int, val schemaVersion: Int, val places: List<Place>, val npcs: List<String>, val taskDefinitions: List<TaskDefinition>, val storyThemes: List<String>, val dialectPhrases: List<String>, val stops: List<RouteStop>, val phraseDetails: List<DialectPhrase> = emptyList())
data class DialectPhrase(val phraseId: String, val displayName: String, val mandarinMeaning: String?, val dialectText: String?, val verificationStatus: String, val sourceUrls: List<String>, val sourceGap: String?)
data class RouteRequest(val scenePackId: String, val scenePackVersion: Int, val startPoint: String, val endPoint: String)
interface RouteService {
    suspend fun planRoute(request: RouteRequest): Outcome<RoutePlan>
    fun observeArrivals(target: RouteStop): Flow<ArrivalCandidate>
}

data class RoutePlan(val startPoint: String, val endPoint: String, val stops: List<RouteStop>, val walkingDurationMinutes: Int, val estimatedTotalMinutes: Int)
data class StartTripCommand(val tripId: String, val scenePackId: String, val scenePackVersion: Int, val roleId: String, val themeId: String, val routePlan: RoutePlan)
data class ScriptRequest(val roleId: String, val themeId: String, val routePlan: RoutePlan, val scenePack: ScenePack)
enum class ScriptSource { ONLINE, FALLBACK }
data class Choice(val choiceId: String, val nextNodeId: String)
data class DialogueNode(val nodeId: String, val npcId: String, val text: String, val choices: List<Choice>)
data class StoryScript(
    val scriptId: String,
    val schemaVersion: Int,
    val scriptSource: ScriptSource,
    val openingNodeId: String,
    val nodes: List<DialogueNode>,
    val endingNodeIds: List<String>,
    val arrivalBranches: List<ArrivalBranch>,
    val taskIdsByStopId: Map<String, String> = emptyMap(),
    val endingTextBySceneryTagId: Map<String, String> = emptyMap(),
    val endingBranches: List<EndingBranch> = emptyList(),
)
data class EndingBranch(val sceneryTagId: String, val phraseId: String, val nodeId: String)
data class ArrivalBranch(val stopId: String, val nodeId: String, val sceneryTagId: String? = null)
data class DialogueContext(val currentNodeId: String, val selectedChoiceIds: List<String>, val taskResults: Map<String, TaskResult>)
enum class ArrivalSource { GPS, MANUAL, DEMO }
data class ArrivalCandidate(val stopId: String)
data class ArrivalCommand(val commandId: String, val tripId: String, val stopId: String, val arrivalSource: ArrivalSource)
data class ChoiceCommand(val commandId: String, val tripId: String, val nodeId: String, val choiceId: String)
sealed interface TaskResult
data class PhotoResult(val assetId: String, val sceneryTagId: String) : TaskResult
data class DialectResult(val phraseId: String, val samplePlayed: Boolean, val recordingAssetId: String? = null) : TaskResult
data class TaskCommand(val commandId: String, val tripId: String, val stopId: String, val taskId: String, val result: TaskResult)
enum class TripStatus { PREPARING, ACTIVE, COMPLETED }
enum class StopStatus { PENDING, IN_PROGRESS, COMPLETED }
data class TripSnapshot(val tripId: String, val roleId: String, val themeId: String, val scenePackId: String, val scenePackVersion: Int, val routePlan: RoutePlan, val scriptId: String?, val tripStatus: TripStatus, val currentStopId: String?, val currentNodeId: String?, val activeDialogue: DialogueNode?, val stopStates: Map<String, StopStatus>, val taskResults: Map<String, TaskResult>, val selectedChoiceIds: List<String>, val endingNodeId: String?)

data class StoryCardData(
    val tripId: String,
    val themeId: String,
    val places: List<Place>,
    val photoAssetId: String,
    val sceneryTagId: String,
    val phraseId: String,
    val phraseDisplayName: String?,
    val endingNodeId: String,
    val endingText: String,
)

/** Reads the completed trip and its bound content. The photo ID is a historical reference. */
fun interface StoryCardDataReader {
    suspend fun readStoryCardData(tripId: String): Outcome<StoryCardData>
}

data class MediaAsset(val assetId: String, val tripId: String, val mediaType: String, val allowStoryCardUse: Boolean)
data class PhotoInput(val tripId: String, val sourceRef: String)
data class RecordingInput(val tripId: String, val sourceRef: String)

interface MediaService {
    suspend fun importPhoto(input: PhotoInput): Outcome<MediaAsset>
    suspend fun playDialectSample(phraseId: String): Outcome<Unit>
    suspend fun saveRecording(input: RecordingInput): Outcome<MediaAsset>
    suspend fun setCardConsent(assetId: String, allowed: Boolean): Outcome<Unit>
}

/** Returns the registration only if its media can currently be read. */
fun interface MediaAssetReader {
    suspend fun findReadableAsset(assetId: String): Outcome<MediaAsset>
}

interface ScenePackRepository { suspend fun loadScenePack(scenePackId: String, scenePackVersion: Int): Outcome<ScenePack> }
interface StoryService {
    suspend fun generateScript(request: ScriptRequest): Outcome<StoryScript>
    fun getDialogue(script: StoryScript, context: DialogueContext): Outcome<DialogueNode>
}
interface TaskRules { suspend fun validateTaskResult(definition: TaskDefinition, result: TaskResult): Outcome<Unit> }
interface TripService {
    companion object {}
    suspend fun startTrip(command: StartTripCommand): Outcome<TripSnapshot>
    fun observeTrip(tripId: String): Flow<TripSnapshot>
    suspend fun reportArrival(command: ArrivalCommand): Outcome<TripSnapshot>
    suspend fun selectChoice(command: ChoiceCommand): Outcome<TripSnapshot>
    suspend fun submitTaskResult(command: TaskCommand): Outcome<TripSnapshot>
}
