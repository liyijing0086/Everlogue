package everlogue.trip.dynamic

import everlogue.contracts.*
import everlogue.trip.RegisteredMediaTaskRules
import everlogue.trip.requiredText
import org.json.JSONObject
import org.json.JSONException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Only a confirmed route and trusted content may supply these bindings. */
data class Instance(
    val taskInstanceId: String,
    val taskId: String,
    val eventId: String,
    val requiresAny: List<Set<String>> = emptyList(),
    val produces: Set<String> = emptySet(),
    val choices: Map<String, Set<String>> = emptyMap(),
    val excludesEventIds: Set<String> = emptySet()
)

data class DynamicStop(val stopId: String, val placeId: String, val tasks: List<Instance>)
data class EndingRule(val endingId: String, val requiresAny: List<Set<String>>,
                      val requiredConfirmations: Set<String> = emptySet())
data class DynamicPlan(
    val tripId: String,
    val stops: List<DynamicStop>,
    val definitions: List<TaskDefinition>,
    val ending: EndingRule,
    val initialFacts: Set<String> = emptySet()
) {
    companion object {
        /** Decode only Route.stops. Event effects come from the trusted binding resolver. */
        fun fromRoute(
            tripId: String, route: JSONObject, definitions: List<TaskDefinition>, ending: EndingRule,
            initialFacts: Set<String> = emptySet(),
            resolve: (stopId: String, placeId: String, instanceId: String) -> Instance?
        ): Outcome<DynamicPlan> {
            return try {
                val rows = route.getJSONArray("stops")
                val stops = List(rows.length()) { i ->
                    val row = rows.getJSONObject(i)
                    val stop = row.requiredText("stopId")
                    val place = row.requiredText("placeId")
                    val tasks = row.getJSONArray("tasks")
                    DynamicStop(stop, place, List(tasks.length()) { j ->
                        val task = tasks.getJSONObject(j)
                        val id = task.requiredText("taskInstanceId")
                        val trusted = requireNotNull(resolve(stop, place, id))
                        require(trusted.taskInstanceId == id && trusted.taskId == task.requiredText("taskId")
                            && trusted.eventId == task.requiredText("eventId"))
                        trusted
                    })
                }
                Outcome.Success(DynamicPlan(tripId, stops, definitions, ending, initialFacts).checkedCopy())
            } catch (_: JSONException) {
                Outcome.Failure(ErrorCode.INVALID_INPUT)
            } catch (_: IllegalArgumentException) {
                Outcome.Failure(ErrorCode.INVALID_INPUT)
            }
        }
    }
}

enum class Phase { ACTIVE, PAUSED, COMPLETED, ENDED_EARLY }

data class DynamicSnapshot(
    val tripId: String,
    val currentStopId: String?,
    val currentTaskInstanceId: String?,
    val stopStates: Map<String, StopStatus>,
    val facts: Set<String>,
    val phase: Phase = Phase.ACTIVE,
    val arrivals: Map<String, ArrivalSource> = emptyMap(),
    val choices: Map<String, String> = emptyMap(),
    val taskResults: Map<String, TaskResult> = emptyMap(),
    val endingId: String? = null
)

data class InstanceCommand(val tripId: String, val stopId: String, val taskInstanceId: String,
                           val taskId: String, val result: TaskResult)

private fun List<Set<String>>.satisfiedBy(facts: Set<String>) =
    isEmpty() || any { facts.containsAll(it) }

private fun List<Set<String>>.checkedGroups() = map { group ->
    require(group.isNotEmpty() && group.none(String::isBlank))
    group.toSet()
}

private fun DynamicPlan.checkedCopy(): DynamicPlan {
    require(tripId.isNotBlank() && stops.isNotEmpty() && ending.endingId.isNotBlank())
    require(initialFacts.none(String::isBlank) && ending.requiredConfirmations.none(String::isBlank))
    val templates = definitions.associateBy { it.taskId }
    require(templates.size == definitions.size)
    val stopIds = mutableSetOf<String>()
    val instanceIds = mutableSetOf<String>()
    val events = mutableSetOf<String>()
    val bound = stops.map { stop ->
        require(stop.stopId.isNotBlank() && stopIds.add(stop.stopId) && stop.placeId.isNotBlank())
        require(stop.tasks.isNotEmpty())
        stop.copy(tasks = stop.tasks.map { task ->
            require(task.taskInstanceId.isNotBlank() && instanceIds.add(task.taskInstanceId))
            require(task.taskId.isNotBlank() && task.taskId in templates && task.eventId.isNotBlank())
            events.add(task.eventId)
            require(task.produces.none(String::isBlank))
            require(task.choices.all { (id, facts) -> id.isNotBlank() && facts.none(String::isBlank) })
            task.copy(requiresAny = task.requiresAny.checkedGroups(), produces = task.produces.toSet(),
                choices = task.choices.mapValues { it.value.toSet() },
                excludesEventIds = task.excludesEventIds.toSet())
        })
    }
    require(bound.all { stop -> stop.tasks.all { it.excludesEventIds.intersect(events).isEmpty() } })
    return copy(stops = bound, initialFacts = initialFacts.toSet(),
        definitions = definitions.map { definition ->
            val photo = definition.taskType == TaskType.PHOTO
            require(definition.taskId.isNotBlank() && definition.allowedTagIds.isNotEmpty() == photo &&
                definition.allowedPhraseIds.isNotEmpty() != photo)
            require((definition.allowedTagIds + definition.allowedPhraseIds).none(String::isBlank))
            definition.copy(allowedTagIds = definition.allowedTagIds.toSet(),
                allowedPhraseIds = definition.allowedPhraseIds.toSet())
        }, ending = ending.copy(requiresAny = ending.requiresAny.checkedGroups(),
            requiredConfirmations = ending.requiredConfirmations.toSet()))
}

/** One session per confirmed trip. Legacy two-stop storage and replay stay in PersistedTripService. */
fun TripService.Companion.startDynamic(plan: DynamicPlan, media: MediaAssetReader): Outcome<DynamicTripService> =
    try {
        Outcome.Success(DynamicTripService(plan.checkedCopy(), RegisteredMediaTaskRules(plan.tripId, media)))
    } catch (_: IllegalArgumentException) {
        Outcome.Failure(ErrorCode.INVALID_INPUT)
    }

class DynamicTripService internal constructor(private val plan: DynamicPlan, private val rules: TaskRules) {
    private val mutex = Mutex()
    private val templates = plan.definitions.associateBy { it.taskId }
    private val stops = plan.stops.associateBy { it.stopId }
    private val tasks = plan.stops.flatMap { it.tasks }.associateBy { it.taskInstanceId }
    private val state = MutableStateFlow(DynamicSnapshot(plan.tripId, plan.stops.first().stopId,
        plan.stops.first().tasks.first().taskInstanceId,
        plan.stops.associate { it.stopId to StopStatus.PENDING }, plan.initialFacts))

    private fun DynamicSnapshot.detached() = copy(stopStates = stopStates.toMap(), facts = facts.toSet(),
        arrivals = arrivals.toMap(), choices = choices.toMap(), taskResults = taskResults.toMap())

    fun observeTrip(): Flow<DynamicSnapshot> = state.map { it.detached() }

    private fun publish(next: DynamicSnapshot): Outcome<DynamicSnapshot> {
        state.value = next
        return Outcome.Success(next.detached())
    }

    private fun invalid() = Outcome.Failure(ErrorCode.INVALID_STATE)

    suspend fun reportArrival(command: ArrivalCommand): Outcome<DynamicSnapshot> = mutex.withLock {
        val s = state.value
        if (command.tripId != s.tripId || command.commandId.isBlank()) return@withLock Outcome.Failure(ErrorCode.INVALID_INPUT)
        if (command.stopId in s.arrivals) return@withLock Outcome.Success(s.detached())
        if (s.phase != Phase.ACTIVE || command.stopId != s.currentStopId) return@withLock invalid()
        publish(s.copy(arrivals = s.arrivals + (command.stopId to command.arrivalSource),
            stopStates = s.stopStates + (command.stopId to StopStatus.IN_PROGRESS)))
    }

    suspend fun selectChoice(tripId: String, stopId: String, taskInstanceId: String, choiceId: String):
        Outcome<DynamicSnapshot> = mutex.withLock {
        val s = state.value
        if (tripId != s.tripId || s.phase != Phase.ACTIVE || stopId != s.currentStopId ||
            stopId !in s.arrivals || taskInstanceId != s.currentTaskInstanceId) return@withLock invalid()
        val task = tasks.getValue(taskInstanceId)
        if (!task.requiresAny.satisfiedBy(s.facts)) return@withLock invalid()
        val effects = task.choices[choiceId] ?: return@withLock Outcome.Failure(ErrorCode.INVALID_INPUT)
        val previous = s.choices[taskInstanceId]
        if (previous != null && previous != choiceId) return@withLock invalid()
        publish(s.copy(choices = s.choices + (taskInstanceId to choiceId), facts = s.facts + effects))
    }

    suspend fun submitTaskResult(command: InstanceCommand): Outcome<DynamicSnapshot> = mutex.withLock {
        val s = state.value
        val id = command.taskInstanceId
        val task = tasks[id] ?: return@withLock Outcome.Failure(ErrorCode.INVALID_INPUT)
        val stop = stops[command.stopId] ?: return@withLock invalid()
        if (command.tripId != s.tripId || command.taskId != task.taskId || task !in stop.tasks)
            return@withLock Outcome.Failure(ErrorCode.INVALID_INPUT)
        s.taskResults[id]?.let {
            return@withLock if (it == command.result) Outcome.Success(s.detached()) else invalid()
        }
        if (s.phase != Phase.ACTIVE || stop.stopId != s.currentStopId || stop.stopId !in s.arrivals ||
            id != s.currentTaskInstanceId || !task.requiresAny.satisfiedBy(s.facts) ||
            (task.choices.isNotEmpty() && id !in s.choices)) return@withLock invalid()
        val validation = rules.validateTaskResult(templates.getValue(task.taskId), command.result)
        if (validation is Outcome.Failure) return@withLock validation

        val facts = s.facts + task.produces
        val results = s.taskResults + (id to command.result)
        val next = stop.tasks.firstOrNull { it.taskInstanceId !in results }
        if (next != null) return@withLock publish(s.copy(currentTaskInstanceId = next.taskInstanceId,
            taskResults = results, facts = facts))
        val following = plan.stops.getOrNull(plan.stops.indexOf(stop) + 1)
        val ending = plan.ending.takeIf { following == null && it.requiredConfirmations.isEmpty() &&
            it.requiresAny.satisfiedBy(facts) }
        publish(s.copy(taskResults = results, facts = facts,
            stopStates = s.stopStates + (stop.stopId to StopStatus.COMPLETED),
            currentStopId = following?.stopId, currentTaskInstanceId = following?.tasks?.first()?.taskInstanceId,
            phase = if (following == null) Phase.COMPLETED else Phase.ACTIVE, endingId = ending?.endingId))
    }

    suspend fun pause() = transition(Phase.ACTIVE, Phase.PAUSED)
    suspend fun resume() = transition(Phase.PAUSED, Phase.ACTIVE)

    private suspend fun transition(from: Phase, to: Phase): Outcome<DynamicSnapshot> = mutex.withLock {
        if (state.value.phase != from) return@withLock invalid()
        publish(state.value.copy(phase = to))
    }

    suspend fun endEarly(): Outcome<DynamicSnapshot> = mutex.withLock {
        val s = state.value
        if (s.phase !in setOf(Phase.ACTIVE, Phase.PAUSED)) return@withLock invalid()
        publish(s.copy(phase = Phase.ENDED_EARLY, currentStopId = null, currentTaskInstanceId = null))
    }
}
