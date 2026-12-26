package everlogue.trip.dynamic

import everlogue.contracts.*
import everlogue.trip.StoredTrip
import everlogue.trip.positiveInt
import everlogue.trip.requiredText
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

private fun <T> Iterable<T>.array(encode: (T) -> Any) =
    JSONArray().also { result -> forEach { result.put(encode(it)) } }

internal fun JSONObject.objects(key: String): List<JSONObject> {
    val rows = getJSONArray(key)
    return List(rows.length()) { rows.getJSONObject(it) }
}

private fun JSONArray.ids() = List(length()) { get(it) as String }.toSet()
private fun JSONObject.ids(key: String) = getJSONArray(key).ids()
private fun JSONObject.groups(): List<Set<String>> {
    val groups = getJSONArray("requiresAny")
    return List(groups.length()) { groups.getJSONArray(it).ids() }
}

private fun <T> Map<String, T>.fields(encode: (T) -> Any) =
    JSONObject().also { result -> forEach { (key, value) -> result.put(key, encode(value)) } }

private fun Set<String>.idsJson() = sorted().array { it }

internal fun encodeStops(stops: List<DynamicStop>) = stops.array { stop ->
    JSONObject().put("stopId", stop.stopId).put("placeId", stop.placeId)
        .put("tasks", stop.tasks.array { task ->
            JSONObject().put("instance", task.taskInstanceId).put("template", task.taskId)
                .put("event", task.eventId).put("requiresAny", task.requiresAny.array { it.idsJson() })
                .put("produces", task.produces.idsJson()).put("excludes", task.excludesEventIds.idsJson())
                .put("choices", task.choices.fields { it.idsJson() })
        })
}

internal fun decodeStops(row: JSONObject) = row.objects("stops").map { stop ->
    DynamicStop(stop.requiredText("stopId"), stop.requiredText("placeId"), stop.objects("tasks").map { task ->
        val choices = task.getJSONObject("choices")
        Instance(task.requiredText("instance"), task.requiredText("template"), task.requiredText("event"),
            task.groups(), task.ids("produces"),
            choices.keys().asSequence().map { it.toString() }.associateWith { choices.ids(it) }, task.ids("excludes"))
    })
}

internal fun JSONObject.versions(revision: TripRevision): JSONObject =
    put("planVersion", revision.planVersion).put("stateVersion", revision.stateVersion)

internal fun JSONObject.savedRevision() = TripRevision(getLong("planVersion"), getLong("stateVersion"))

internal fun encodePlan(plan: DynamicPlan): String {
    val pack = requireNotNull(plan.pack)
    return canonical(JSONObject().put("tripId", plan.tripId).versions(plan.revision)
        .put("pack", pack.scenePackId).put("version", pack.scenePackVersion)
        .put("initial", plan.initialFacts.idsJson()).put("stops", encodeStops(plan.stops))
        .put("definitions", plan.definitions.array { definition ->
            JSONObject().put("id", definition.taskId).put("type", definition.taskType.name)
                .put("tags", definition.allowedTagIds.idsJson()).put("phrases", definition.allowedPhraseIds.idsJson())
        })
        .put("ending", plan.ending.endingId)
        .put("requiresAny", plan.ending.requiresAny.array { it.idsJson() })
        .put("confirmations", plan.ending.requiredConfirmations.idsJson()))
}

internal fun decodePlan(row: JSONObject) = DynamicPlan(row.requiredText("tripId"), decodeStops(row),
    row.objects("definitions").map {
        TaskDefinition(it.requiredText("id"), TaskType.valueOf(it.requiredText("type")), it.ids("tags"), it.ids("phrases"))
    }, EndingRule(row.requiredText("ending"), row.groups(), row.ids("confirmations")), row.ids("initial"),
    PackIdentity(row.requiredText("pack"), row.positiveInt("version")), row.savedRevision()).checkedCopy()

internal fun TaskResult.toJson(): JSONObject = when (this) {
    is PhotoResult -> JSONObject().put("photo", assetId).put("tag", sceneryTagId)
    is DialectResult -> JSONObject().put("phrase", phraseId).put("played", samplePlayed)
        .put("recording", recordingAssetId ?: JSONObject.NULL)
}

internal fun JSONObject.taskResult(): TaskResult = if (has("photo")) {
    PhotoResult(requiredText("photo"), requiredText("tag"))
} else {
    DialectResult(requiredText("phrase"), get("played") as Boolean,
        if (get("recording") == JSONObject.NULL) null else requiredText("recording"))
}

// Checkpoint is cross-checked against the replayed event log, never used to grant facts.
internal fun checkpoint(s: DynamicSnapshot): String = canonical(JSONObject().versions(s.revision)
    .put("phase", s.phase.name).put("currentStop", s.currentStopId ?: JSONObject.NULL)
    .put("currentTask", s.currentTaskInstanceId ?: JSONObject.NULL).put("ending", s.endingId ?: JSONObject.NULL)
    .put("stops", encodeStops(s.route)).put("states", s.stopStates.fields { it.name })
    .put("arrivals", s.arrivals.fields { it.name }).put("facts", s.facts.idsJson())
    .put("choices", s.choices.fields { it }).put("results", s.taskResults.fields { it.toJson() })
    .put("changes", s.changes.array { change ->
        JSONObject().put("command", change.commandId).put("proposal", change.proposalId).versions(change.committed)
            .put("before", change.previousStops.array { it }).put("after", change.remainingStops.array { it })
    }))

internal const val DYNAMIC_FORMAT = "dynamic-trip"
internal const val SAVE_VERSION = 1

internal fun record(id: String, scene: String, snapshot: DynamicSnapshot, events: JSONArray): StoredTrip {
    val current = checkpoint(snapshot)
    val log = canonical(events)
    val digest = MessageDigest.getInstance("SHA-256")
    for (field in listOf(id, scene, current, log)) {
        digest.update(field.toByteArray())
        digest.update(0.toByte())
    }
    val header = JSONObject().put("format", DYNAMIC_FORMAT).put("saveVersion", SAVE_VERSION)
        .put("checksum", digest.digest().joinToString("") { "%02x".format(it) })
    return StoredTrip(id, scene, current, canonical(header), log)
}
