package everlogue.trip.dynamic

import everlogue.trip.requiredText
import org.json.JSONArray
import org.json.JSONObject

data class TripRevision(val planVersion: Long = 1, val stateVersion: Long = 1) {
    init { require(planVersion > 0 && stateVersion >= planVersion) }
}

data class PackIdentity(val scenePackId: String, val scenePackVersion: Int) {
    init { require(scenePackId.isNotBlank() && scenePackVersion > 0) }
}

data class CommandToken(val commandId: String, val expected: TripRevision)
data class PlanChange(val commandId: String, val proposalId: String, val committed: TripRevision,
                      val previousStops: List<String>, val remainingStops: List<String>)

/**
 * Trusted local boundary. Check the complete proposal against the authorized T2 result,
 * current budget, permissions and choice consequences on every call. Return null on failure.
 * Bind task effects from trusted content, never from projectedFactIds.
 */
fun interface RepairVerifier {
    fun verify(proposal: JSONObject, current: DynamicSnapshot): List<DynamicStop>?
}

internal fun JSONObject.revision(): TripRevision {
    fun version(key: String): Long {
        val value = get(key)
        require(value is Int || value is Long)
        return (value as Number).toLong()
    }
    require(requiredText("schemaVersion") == "p0.4-draft")
    return TripRevision(version("planVersion"), version("stateVersion"))
}

// Compare the whole command including preview metadata, ignoring only JSON member order.
internal fun canonical(value: Any): String = when (value) {
    is JSONObject -> value.keys().asSequence().map { it.toString() }.sorted().joinToString(",", "{", "}") {
        JSONObject.quote(it) + ":" + canonical(value.get(it))
    }
    is JSONArray -> (0 until value.length()).joinToString(",", "[", "]") { canonical(value.get(it)) }
    is String -> JSONObject.quote(value)
    else -> value.toString()
}
