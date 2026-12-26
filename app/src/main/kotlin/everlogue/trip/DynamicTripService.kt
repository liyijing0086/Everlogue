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
    val initialFacts: Set<String> = emptySet(),
    val pack: PackIdentity? = null,
    val revision: TripRevision = TripRevision()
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
    val endingId: String? = null,
    val revision: TripRevision = TripRevision(),
    val changes: List<PlanChange> = emptyList(),
    val route: List<DynamicStop> = emptyList()
)

data class InstanceCommand(val tripId: String, val stopId: String, val taskInstanceId: String,
                           val taskId: String, val result: TaskResult)

private fun List<Set<String>>.satisfiedBy(facts: Set<String>) =
    isEmpty() || any { facts.containsAll(it) }

private fun List<Set<String>>.checkedGroups() = map { group ->
    require(group.isNotEmpty() && group.none(String::isBlank))
    group.toSet()
}

internal fun DynamicPlan.checkedCopy(): DynamicPlan {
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
fun TripService.Companion.startDynamic(plan: DynamicPlan, media: MediaAssetReader,
                                       verifier: RepairVerifier = RepairVerifier { _, _ -> null }): Outcome<DynamicTripService> =
    try {
        Outcome.Success(DynamicTripService(plan.checkedCopy(), RegisteredMediaTaskRules(plan.tripId, media), verifier))
    } catch (_: IllegalArgumentException) {
        Outcome.Failure(ErrorCode.INVALID_INPUT)
    }

class DynamicTripService internal constructor(private var plan: DynamicPlan, private val rules: TaskRules,
                                              private val verifier: RepairVerifier) {
    private val mutex = Mutex()
    private val templates = plan.definitions.associateBy { it.taskId }
    private val stops get() = plan.stops.associateBy { it.stopId }
    private val tasks get() = plan.stops.flatMap { it.tasks }.associateBy { it.taskInstanceId }
    private val state = MutableStateFlow(DynamicSnapshot(plan.tripId, plan.stops.first().stopId,
        plan.stops.first().tasks.first().taskInstanceId,
        plan.stops.associate { it.stopId to StopStatus.PENDING }, plan.initialFacts, revision = plan.revision, route = plan.stops))

    private fun DynamicSnapshot.detached() = copy(stopStates = stopStates.toMap(), facts = facts.toSet(),
        route = plan.copy(stops = route).checkedCopy().stops,
        changes = changes.map { it.copy(previousStops = it.previousStops.toList(), remainingStops = it.remainingStops.toList()) },
        arrivals = arrivals.toMap(), choices = choices.toMap(), taskResults = taskResults.toMap())

    fun observeTrip(): Flow<DynamicSnapshot> = state.map { it.detached() }

    private fun publish(update: DynamicSnapshot): Outcome<DynamicSnapshot> {
        if (update == state.value) return Outcome.Success(update.detached())
        val next = update.copy(revision = update.revision.copy(stateVersion = update.revision.stateVersion + 1))
        state.value = next
        return Outcome.Success(next.detached())
    }

    private data class Receipt(val payload: Any, val result: DynamicSnapshot)
    private val receipts = mutableMapOf<String, Receipt>()
    private val completedEvents = mutableSetOf<String>()
    private val excludedEvents = mutableSetOf<String>()

    private fun conflict(reason: String) = Outcome.Failure(ErrorCode.INVALID_INPUT, reason)
    private fun stale() = Outcome.Failure(ErrorCode.INVALID_STATE, "STALE_VERSION")

    private suspend fun mutate(token: CommandToken?, payload: Any,
                               apply: suspend () -> Outcome<DynamicSnapshot>): Outcome<DynamicSnapshot> =
        mutex.withLock {
            if (token == null) {
                // P4.1 callers have no revision. After replacement every callback must be stamped.
                if (plan.pack != null || state.value.changes.isNotEmpty()) return@withLock stale()
            } else {
                if (token.commandId.isBlank()) return@withLock conflict("EMPTY_COMMAND_ID")
                val prior = receipts[token.commandId]
                if (prior != null) {
                    return@withLock if (prior.payload == (token to payload))
                        Outcome.Success(prior.result.detached()) else conflict("COMMAND_CONFLICT")
                }
                if (token.expected != state.value.revision) return@withLock stale()
            }
            val result = apply()
            if (token != null && result is Outcome.Success)
                receipts[token.commandId] = Receipt(token to payload, result.value.detached())
            result
        }

    private fun checkRepair(proposal: JSONObject): List<DynamicStop> {
        val current = state.value
        val base = proposal.getJSONObject("base")
        val pack = requireNotNull(plan.pack)
        require(current.phase == Phase.ACTIVE && proposal.requiredText("operation") == "REPLAN")
        require(base.requiredText("tripId") == current.tripId && base.requiredText("scenePackId") == pack.scenePackId)
        require(base.get("scenePackVersion") == pack.scenePackVersion)
        require(proposal.requiredText("endingId") == plan.ending.endingId)
        val id = proposal.requiredText("proposalId")
        require(current.changes.none { it.proposalId == id })
        val minutes = proposal.getJSONObject("preview").get("totalMinutes")
        require(minutes is Int && minutes >= 0)
        val approved = requireNotNull(verifier.verify(JSONObject(proposal.toString()), current.detached()))
        val route = plan.copy(stops = approved).checkedCopy().stops
        val rows = proposal.getJSONObject("remainingRoute").getJSONArray("stops")
        val preview = proposal.getJSONObject("preview").getJSONArray("placeIdsInOrder")
        require(rows.length() == route.size && preview.length() == route.size)
        val facts = current.facts.toMutableSet()
        for ((index, stop) in route.withIndex()) {
            val row = rows.getJSONObject(index)
            require(row.requiredText("stopId") == stop.stopId && row.requiredText("placeId") == stop.placeId)
            require(preview.get(index) == stop.placeId)
            require(stop.stopId !in current.arrivals)
            stops[stop.stopId]?.let { require(it.placeId == stop.placeId) }
            val instances = row.getJSONArray("tasks")
            require(instances.length() == stop.tasks.size)
            for ((j, task) in stop.tasks.withIndex()) {
                val item = instances.getJSONObject(j)
                require(item.requiredText("taskInstanceId") == task.taskInstanceId &&
                    item.requiredText("taskId") == task.taskId && item.requiredText("eventId") == task.eventId)
                require(task.taskInstanceId !in current.taskResults)
                tasks[task.taskInstanceId]?.let { old ->
                    require(old == task && stops[stop.stopId]?.tasks?.contains(old) == true)
                }
                require(task.eventId !in excludedEvents && task.excludesEventIds.intersect(completedEvents).isEmpty())
                require(task.requiresAny.satisfiedBy(facts))
                val selected = current.choices[task.taskInstanceId]
                if (selected != null) require(selected in task.choices)
                facts.addAll(task.produces)
            }
        }
        require(plan.ending.requiresAny.satisfiedBy(facts))
        val pending = plan.stops.mapNotNull { stop ->
            val left = stop.tasks.filterNot { it.taskInstanceId in current.taskResults }
            if (left.isEmpty()) null else stop.copy(tasks = left)
        }
        require(route != pending)
        return route
    }

    /** Preview is read only. The caller rejects by dropping the candidate. */
    suspend fun previewRepair(candidate: String): Outcome<List<String>> = mutex.withLock {
        try {
            val proposal = JSONObject(candidate)
            if (proposal.getJSONObject("base").revision() != state.value.revision) return@withLock stale()
            Outcome.Success(checkRepair(proposal).map { it.placeId })
        } catch (_: JSONException) {
            conflict("INVALID_PROPOSAL")
        } catch (_: IllegalArgumentException) {
            conflict("INVALID_PROPOSAL")
        }
    }

    /** Pass the candidate object from /replan. Discarding a preview requires no write. */
    suspend fun confirm(commandId: String, candidate: String): Outcome<DynamicSnapshot> {
        return try {
            val proposal = JSONObject(candidate)
            val base = proposal.getJSONObject("base")
            if (base.requiredText("tripId") != plan.tripId) return conflict("WRONG_TRIP")
            val token = CommandToken(commandId, base.revision())
            mutate(token, canonical(proposal)) {
                val route = checkRepair(proposal)
                val s = state.value
                val revision = TripRevision(s.revision.planVersion + 1, s.revision.stateVersion + 1)
                val change = PlanChange(commandId, proposal.requiredText("proposalId"), revision,
                    plan.stops.map { it.stopId }, route.map { it.stopId })
                val retained = s.stopStates.filterKeys { it in s.arrivals }
                val updated = s.copy(route = route, revision = revision, changes = s.changes + change,
                    currentStopId = route.first().stopId,
                    currentTaskInstanceId = route.first().tasks.first().taskInstanceId,
                    stopStates = retained + route.associate { it.stopId to StopStatus.PENDING })
                plan = plan.copy(stops = route)
                state.value = updated
                Outcome.Success(updated.detached())
            }
        } catch (_: JSONException) {
            conflict("INVALID_PROPOSAL")
        } catch (_: IllegalArgumentException) {
            conflict("INVALID_PROPOSAL")
        }
    }

    private fun invalid() = Outcome.Failure(ErrorCode.INVALID_STATE)

    suspend fun reportArrival(command: ArrivalCommand, expected: TripRevision? = null): Outcome<DynamicSnapshot> =
        mutate(expected?.let { CommandToken(command.commandId, it) }, command) {
        val s = state.value
        if (command.tripId != s.tripId || command.commandId.isBlank()) return@mutate Outcome.Failure(ErrorCode.INVALID_INPUT)
        if (command.stopId in s.arrivals) return@mutate Outcome.Success(s.detached())
        if (s.phase != Phase.ACTIVE || command.stopId != s.currentStopId) return@mutate invalid()
        publish(s.copy(arrivals = s.arrivals + (command.stopId to command.arrivalSource),
            stopStates = s.stopStates + (command.stopId to StopStatus.IN_PROGRESS)))
    }

    suspend fun selectChoice(tripId: String, stopId: String, taskInstanceId: String, choiceId: String,
                             token: CommandToken? = null): Outcome<DynamicSnapshot> =
        mutate(token, listOf("choice", tripId, stopId, taskInstanceId, choiceId)) {
        val s = state.value
        if (tripId != s.tripId || s.phase != Phase.ACTIVE || stopId != s.currentStopId ||
            stopId !in s.arrivals || taskInstanceId != s.currentTaskInstanceId) return@mutate invalid()
        val task = tasks.getValue(taskInstanceId)
        if (!task.requiresAny.satisfiedBy(s.facts)) return@mutate invalid()
        val effects = task.choices[choiceId] ?: return@mutate Outcome.Failure(ErrorCode.INVALID_INPUT)
        val previous = s.choices[taskInstanceId]
        if (previous != null && previous != choiceId) return@mutate invalid()
        publish(s.copy(choices = s.choices + (taskInstanceId to choiceId), facts = s.facts + effects))
    }

    suspend fun submitTaskResult(command: InstanceCommand, token: CommandToken? = null): Outcome<DynamicSnapshot> =
        mutate(token, command) {
        val s = state.value
        val id = command.taskInstanceId
        val task = tasks[id] ?: return@mutate Outcome.Failure(ErrorCode.INVALID_INPUT)
        val stop = stops[command.stopId] ?: return@mutate invalid()
        if (command.tripId != s.tripId || command.taskId != task.taskId || task !in stop.tasks)
            return@mutate Outcome.Failure(ErrorCode.INVALID_INPUT)
        s.taskResults[id]?.let {
            return@mutate if (it == command.result) Outcome.Success(s.detached()) else invalid()
        }
        if (s.phase != Phase.ACTIVE || stop.stopId != s.currentStopId || stop.stopId !in s.arrivals ||
            id != s.currentTaskInstanceId || !task.requiresAny.satisfiedBy(s.facts) ||
            (task.choices.isNotEmpty() && id !in s.choices)) return@mutate invalid()
        val validation = rules.validateTaskResult(templates.getValue(task.taskId), command.result)
        if (validation is Outcome.Failure) return@mutate validation

        completedEvents.add(task.eventId)
        excludedEvents.addAll(task.excludesEventIds)
        val facts = s.facts + task.produces
        val results = s.taskResults + (id to command.result)
        val next = stop.tasks.firstOrNull { it.taskInstanceId !in results }
        if (next != null) return@mutate publish(s.copy(currentTaskInstanceId = next.taskInstanceId,
            taskResults = results, facts = facts))
        val following = plan.stops.getOrNull(plan.stops.indexOf(stop) + 1)
        val ending = plan.ending.takeIf { following == null && it.requiredConfirmations.isEmpty() &&
            it.requiresAny.satisfiedBy(facts) }
        publish(s.copy(taskResults = results, facts = facts,
            stopStates = s.stopStates + (stop.stopId to StopStatus.COMPLETED),
            currentStopId = following?.stopId, currentTaskInstanceId = following?.tasks?.first()?.taskInstanceId,
            phase = if (following == null) Phase.COMPLETED else Phase.ACTIVE, endingId = ending?.endingId))
    }

    suspend fun pause(token: CommandToken? = null) = transition(Phase.ACTIVE, Phase.PAUSED, token)
    suspend fun resume(token: CommandToken? = null) = transition(Phase.PAUSED, Phase.ACTIVE, token)

    private suspend fun transition(from: Phase, to: Phase, token: CommandToken?): Outcome<DynamicSnapshot> = mutate(token, to) {
        if (state.value.phase != from) return@mutate invalid()
        publish(state.value.copy(phase = to))
    }

    suspend fun endEarly(token: CommandToken? = null): Outcome<DynamicSnapshot> = mutate(token, Phase.ENDED_EARLY) {
        val s = state.value
        if (s.phase !in setOf(Phase.ACTIVE, Phase.PAUSED)) return@mutate invalid()
        publish(s.copy(phase = Phase.ENDED_EARLY, currentStopId = null, currentTaskInstanceId = null))
    }
}
