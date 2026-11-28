package everlogue.trip

internal enum class ArrivalSource { GPS, MANUAL, DEMO }
internal enum class ErrorCode { INVALID_INPUT, INVALID_STATE, ASSET_UNAVAILABLE, NOT_FOUND }

internal sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val code: ErrorCode) : Outcome<Nothing>
}

internal data class ArrivalCommand(
    val commandId: String,
    val tripId: String,
    val stopId: String,
    val arrivalSource: ArrivalSource,
)

internal data class PhotoResult(val assetId: String, val sceneryTagId: String)
internal data class TaskCommand(
    val commandId: String,
    val tripId: String,
    val stopId: String,
    val taskId: String,
    val result: PhotoResult,
)

internal data class Choice(val choiceId: String, val nextNodeId: String)
internal data class DialogueNode(
    val nodeId: String,
    val npcId: String,
    val text: String,
    val choices: List<Choice>,
)

internal data class ArrivalSnapshot(
    val currentStopId: String,
    val activeDialogue: DialogueNode?,
    val photoResult: PhotoResult? = null,
)
