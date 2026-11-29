package everlogue.trip

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** In-memory trip component covering opening, first arrival, photo confirmation and second arrival. */
internal class LocalPhotoTrip private constructor(
    private val tripId: String,
    private val script: LocalArrivalScript,
    private val ownsPhoto: (tripId: String, assetId: String) -> Boolean,
) {
    companion object {
        fun open(tripId: String, script: LocalArrivalScript,
                 ownsPhoto: (String, String) -> Boolean): LocalPhotoTrip {
            require(tripId.isNotBlank())
            return LocalPhotoTrip(tripId, script, ownsPhoto)
        }

        fun open(tripId: String, themeId: String, sceneJson: String, scriptJson: String,
                 ownsPhoto: (String, String) -> Boolean): LocalPhotoTrip {
            require(tripId.isNotBlank())
            return LocalPhotoTrip(tripId, LocalArrivalScript.read(themeId, sceneJson, scriptJson), ownsPhoto)
        }
    }

    private val mutex = Mutex()
    private val arrived = mutableSetOf<String>()
    private val commands = mutableMapOf<String, Any>()
    private val state = MutableStateFlow(ArrivalSnapshot(script.firstStopId, script.opening))
    fun observe(): StateFlow<ArrivalSnapshot> = state.asStateFlow()

    suspend fun reportArrival(command: ArrivalCommand): Outcome<ArrivalSnapshot> = mutex.withLock {
        applyOnce(command.tripId, command.commandId, command) { current ->
            when {
                command.stopId in arrived -> Outcome.Success(current)
                command.stopId != current.currentStopId -> Outcome.Failure(ErrorCode.INVALID_STATE)
                else -> {
                    val dialogue = if (command.stopId == script.firstStopId) script.firstArrival
                    else script.secondArrivalByTag[current.photoResult?.sceneryTagId]
                        ?: return@applyOnce Outcome.Failure(ErrorCode.INVALID_STATE)
                    arrived.add(command.stopId)
                    Outcome.Success(current.copy(activeDialogue = dialogue))
                }
            }
        }
    }

    suspend fun submitTaskResult(command: TaskCommand): Outcome<ArrivalSnapshot> = mutex.withLock {
        applyOnce(command.tripId, command.commandId, command) { current ->
            val result = command.result
            when {
                command.stopId != script.firstStopId || command.taskId != script.photoTaskId ->
                    Outcome.Failure(ErrorCode.INVALID_INPUT)
                current.photoResult == result -> Outcome.Success(current)
                current.photoResult != null || command.stopId !in arrived ->
                    Outcome.Failure(ErrorCode.INVALID_STATE)
                result.sceneryTagId !in script.secondArrivalByTag || result.assetId.isBlank() ->
                    Outcome.Failure(ErrorCode.INVALID_INPUT)
                !ownsPhoto(tripId, result.assetId) -> Outcome.Failure(ErrorCode.ASSET_UNAVAILABLE)
                else -> Outcome.Success(ArrivalSnapshot(script.secondStopId, null, result))
            }
        }
    }

    // Under one mutex: check command identity, evaluate the transition, then publish the snapshot.
    private fun applyOnce(id: String, commandId: String, command: Any,
                          transition: (ArrivalSnapshot) -> Outcome<ArrivalSnapshot>): Outcome<ArrivalSnapshot> {
        if (id != tripId) return Outcome.Failure(ErrorCode.NOT_FOUND)
        if (commandId.isBlank()) return Outcome.Failure(ErrorCode.INVALID_INPUT)
        commands[commandId]?.let { previous ->
            return if (previous == command) Outcome.Success(state.value) else Outcome.Failure(ErrorCode.INVALID_INPUT)
        }
        return transition(state.value).also { result ->
            if (result is Outcome.Success) {
                commands[commandId] = command
                state.value = result.value
            }
        }
    }
}
