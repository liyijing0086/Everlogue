package everlogue.trip.dynamic

import everlogue.contracts.*
import everlogue.trip.FixtureTaskRules
import everlogue.trip.RegisteredMediaTaskRules
import everlogue.trip.StoredTrip
import everlogue.trip.TripStore
import everlogue.trip.requiredText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/** Only actual arrivals and committed inputs. Asset IDs do not grant permission to render. */
data class DynamicStoryCardData(
    val tripId: String,
    val pack: PackIdentity,
    val visits: List<CardVisit>,
    val endingId: String
)

data class CardVisit(
    val stopId: String,
    val placeId: String,
    val results: Map<String, TaskResult>,
    val choices: Map<String, String>
)

/** Room owns the acknowledged state. Each transaction operates on an isolated replay. */
class PersistedDynamicTrips(
    private val store: TripStore,
    private val media: MediaAssetReader,
    private val verifier: RepairVerifier = RepairVerifier { _, _ -> null }
) {
    private suspend fun <T> transaction(block: suspend TripStore.() -> Outcome<T>): Outcome<T> =
        try {
            store.transaction(block)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TripReadException) {
            Outcome.Failure(e.code, e.problem.name)
        } catch (_: Exception) {
            Outcome.Failure(ErrorCode.STORAGE_FAILURE)
        }

    suspend fun startTrip(input: DynamicPlan): Outcome<DynamicSnapshot> {
        val plan = try {
            requireNotNull(input.pack)
            input.checkedCopy()
        } catch (_: IllegalArgumentException) {
            return Outcome.Failure(ErrorCode.INVALID_INPUT)
        }
        val scene = encodePlan(plan)
        return transaction {
            val existing = read(plan.tripId)
            if (existing != null) {
                val restored = restore(existing)
                if (existing.sceneJson != scene) Outcome.Failure(ErrorCode.INVALID_INPUT)
                else Outcome.Success(restored.snapshot())
            } else {
                val initial = Session(plan).snapshot()
                write(record(plan.tripId, scene, initial, JSONArray()))
                Outcome.Success(initial)
            }
        }
    }

    suspend fun resumeTrip(tripId: String): Outcome<DynamicSnapshot> = transaction {
        val row = read(tripId) ?: return@transaction Outcome.Failure(ErrorCode.NOT_FOUND)
        Outcome.Success(restore(row).snapshot())
    }

    suspend fun readStoryCardData(tripId: String): Outcome<DynamicStoryCardData> = transaction {
        val row = read(tripId) ?: return@transaction Outcome.Failure(ErrorCode.NOT_FOUND)
        val session = restore(row)
        val snapshot = session.snapshot()
        val ending = snapshot.endingId
        if (snapshot.phase != Phase.COMPLETED || ending == null)
            return@transaction Outcome.Failure(ErrorCode.INVALID_STATE)
        val visits = snapshot.arrivals.keys.map { id ->
            val stop = session.visited.getValue(id)
            val instances = stop.tasks.map { it.taskInstanceId }.toSet()
            CardVisit(id, stop.placeId, snapshot.taskResults.filterKeys { it in instances },
                snapshot.choices.filterKeys { it in instances })
        }
        Outcome.Success(DynamicStoryCardData(tripId, session.pack, visits, ending))
    }

    fun observeTrip(tripId: String): Flow<DynamicSnapshot> = store.observe(tripId).map { row ->
        if (row == null) throw TripReadException(tripId, TripReadProblem.MISSING_CONTENT)
        restore(row).snapshot()
    }.catch { error ->
        if (error is CancellationException || error is TripReadException) throw error
        throw TripReadException(tripId, TripReadProblem.STORAGE_FAILURE)
    }

    suspend fun previewRepair(tripId: String, candidate: String): Outcome<List<String>> = transaction {
        val row = read(tripId) ?: return@transaction Outcome.Failure(ErrorCode.NOT_FOUND)
        restore(row).service.previewRepair(candidate)
    }

    suspend fun confirm(tripId: String, commandId: String, candidate: String): Outcome<DynamicSnapshot> {
        val proposal = try {
            JSONObject(candidate)
        } catch (_: org.json.JSONException) {
            return Outcome.Failure(ErrorCode.INVALID_INPUT)
        }
        return commit(tripId, JSONObject().put("kind", "confirm").put("id", commandId).put("proposal", proposal))
    }

    private fun event(kind: String, token: CommandToken) =
        JSONObject().put("kind", kind).put("id", token.commandId).versions(token.expected)

    suspend fun reportArrival(command: ArrivalCommand, expected: TripRevision) = commit(command.tripId,
        event("arrival", CommandToken(command.commandId, expected)).put("stop", command.stopId)
            .put("source", command.arrivalSource.name))

    suspend fun selectChoice(tripId: String, stopId: String, instanceId: String, choiceId: String,
                             token: CommandToken) = commit(tripId, event("choice", token)
        .put("stop", stopId).put("instance", instanceId).put("choice", choiceId))

    suspend fun submitTaskResult(command: InstanceCommand, token: CommandToken) = commit(command.tripId,
        event("task", token).put("stop", command.stopId).put("instance", command.taskInstanceId)
            .put("task", command.taskId).put("result", command.result.toJson()))

    suspend fun pause(tripId: String, token: CommandToken) = commit(tripId, event("pause", token))
    suspend fun resume(tripId: String, token: CommandToken) = commit(tripId, event("resume", token))
    suspend fun endEarly(tripId: String, token: CommandToken) = commit(tripId, event("end", token))

    private suspend fun commit(tripId: String, event: JSONObject): Outcome<DynamicSnapshot> = transaction {
        val row = read(tripId) ?: return@transaction Outcome.Failure(ErrorCode.NOT_FOUND)
        val session = restore(row)
        val result = try {
            session.execute(event)
        } catch (_: IllegalArgumentException) {
            return@transaction Outcome.Failure(ErrorCode.INVALID_INPUT)
        }
        if (result is Outcome.Success && session.ids.add(event.requiredText("id"))) {
            if (event.getString("kind") == "confirm") event.put("stops", encodeStops(result.value.route))
            session.events.put(event)
            write(record(tripId, row.sceneJson, result.value, session.events))
        }
        result
    }

    private inner class Session(plan: DynamicPlan) {
        val pack = requireNotNull(plan.pack)
        val visited = linkedMapOf<String, DynamicStop>()
        val events = JSONArray()
        val ids = mutableSetOf<String>()
        private val tripId = plan.tripId
        private var historical: JSONObject? = null
        private val inputRules = FixtureTaskRules(String::isNotBlank)
        private val liveRules = RegisteredMediaTaskRules(tripId, media)
        private val rules = object : TaskRules {
            override suspend fun validateTaskResult(definition: TaskDefinition, result: TaskResult) =
                (if (historical == null) liveRules else inputRules).validateTaskResult(definition, result)
        }
        val service = DynamicTripService(plan, rules, RepairVerifier { proposal, snapshot ->
            val saved = historical
            if (saved != null) decodeStops(saved) else verifier.verify(proposal, snapshot)
        })

        suspend fun snapshot() = service.observeTrip().first()

        suspend fun replay(event: JSONObject) {
            require(ids.add(event.requiredText("id")))
            historical = event
            try {
                val result = execute(event)
                require(result is Outcome.Success)
                // Resolve at arrival, before a later confirmation replaces the remaining route.
                if (event.requiredText("kind") == "arrival") {
                    val id = event.requiredText("stop")
                    if (id !in visited) visited[id] = result.value.route.single { it.stopId == id }
                }
                events.put(event)
            } finally {
                historical = null
            }
        }

        suspend fun execute(row: JSONObject): Outcome<DynamicSnapshot> {
            val id = row.requiredText("id")
            val kind = row.requiredText("kind")
            if (kind == "confirm") return service.confirm(id, row.getJSONObject("proposal").toString())
            val token = CommandToken(id, row.savedRevision())
            return when (kind) {
                "arrival" -> service.reportArrival(ArrivalCommand(id, tripId, row.requiredText("stop"),
                    ArrivalSource.valueOf(row.requiredText("source"))), token.expected)
                "choice" -> service.selectChoice(tripId, row.requiredText("stop"), row.requiredText("instance"),
                    row.requiredText("choice"), token)
                "task" -> service.submitTaskResult(InstanceCommand(tripId, row.requiredText("stop"),
                    row.requiredText("instance"), row.requiredText("task"), row.getJSONObject("result").taskResult()), token)
                "pause" -> service.pause(token)
                "resume" -> service.resume(token)
                "end" -> service.endEarly(token)
                else -> throw TripReadException(tripId, TripReadProblem.UNSUPPORTED_FORMAT)
            }
        }
    }

    private suspend fun restore(row: StoredTrip): Session {
        var problem = TripReadProblem.INVALID_CONTENT
        try {
            val header = JSONObject(row.startJson)
            if (header.optString("format") != DYNAMIC_FORMAT || header.get("saveVersion") != SAVE_VERSION)
                throw TripReadException(row.tripId, TripReadProblem.UNSUPPORTED_FORMAT)
            val plan = decodePlan(JSONObject(row.sceneJson))
            require(plan.tripId == row.tripId && encodePlan(plan) == row.sceneJson)
            val session = Session(plan)
            problem = TripReadProblem.INVALID_HISTORY
            val events = JSONArray(row.eventsJson)
            for (i in 0 until events.length()) session.replay(events.getJSONObject(i))
            require(record(row.tripId, row.sceneJson, session.snapshot(), events) == row)
            return session
        } catch (e: CancellationException) {
            throw e
        } catch (e: TripReadException) {
            throw e
        } catch (_: Exception) {
            throw TripReadException(row.tripId, problem)
        }
    }
}
