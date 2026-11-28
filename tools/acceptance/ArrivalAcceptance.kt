package everlogue.trip

import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

private const val tripId = "trip_demo_01"
private const val firstStop = "stop_willow"
private const val secondStop = "stop_hefang"

private fun <T> Outcome<T>.success(): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> error("Unexpected failure: $code")
}

private fun Outcome<*>.expectFailure(expected: ErrorCode? = null) {
    check(this is Outcome.Failure) { "Expected failure, received $this" }
    if (expected != null) check(code == expected) { "Expected $expected, received $code" }
}

private fun arrival(id: String, stop: String) =
    ArrivalCommand(id, tripId, stop, ArrivalSource.DEMO)

private fun photo(id: String, tag: String, asset: String = "asset_01") =
    TaskCommand(id, tripId, firstStop, "photo_01", PhotoResult(asset, tag))

private fun openTrip(theme: String, scene: String, script: String) =
    LocalPhotoTrip.open(tripId, theme, scene, script) { owner, asset ->
        owner == tripId && asset == "asset_01"
    }

private fun expectedText(script: String, nodeId: String): String {
    val nodes = JSONObject(script).getJSONArray("nodes")
    return (0 until nodes.length()).map(nodes::getJSONObject)
        .single { it.getString("nodeId") == nodeId }.getString("text")
}

private suspend fun checkRoute(theme: String, tag: String, scene: String, script: String): String {
    val trip = openTrip(theme, scene, script)
    val start = trip.observe().value
    check(start.currentStopId == firstStop)
    trip.reportArrival(arrival("early", secondStop)).expectFailure(ErrorCode.INVALID_STATE)
    check(trip.observe().value == start)

    val atWillow = arrival("arrival-1", firstStop)
    val first = trip.reportArrival(atWillow).success()
    check(first.activeDialogue?.npcId == "gardener")
    check(trip.reportArrival(atWillow).success() == first)
    trip.reportArrival(arrival("arrival-1", secondStop)).expectFailure(ErrorCode.INVALID_INPUT)
    trip.submitTaskResult(photo("wrong-asset", tag, "foreign-asset")).expectFailure()
    trip.submitTaskResult(photo("wrong-tag", "unknown")).expectFailure()
    check(trip.observe().value == first)

    val submitted = photo("submit", tag)
    val waiting = trip.submitTaskResult(submitted).success()
    check(waiting.currentStopId == secondStop && waiting.photoResult == submitted.result)
    check(waiting.activeDialogue?.npcId != "merchant")
    check(trip.submitTaskResult(submitted).success() == waiting)
    check(trip.submitTaskResult(photo("second-click", tag)).success() == waiting)
    val otherTag = if (tag == "willow") "water" else "willow"
    trip.submitTaskResult(photo("overwrite", otherTag)).expectFailure(ErrorCode.INVALID_STATE)
    check(trip.observe().value == waiting)

    val atMarket = arrival("arrival-2", secondStop)
    val arrived = trip.reportArrival(atMarket).success()
    val dialogue = checkNotNull(arrived.activeDialogue)
    val node = if (tag == "willow") "market_willow" else "market_water"
    check(dialogue.nodeId == node && dialogue.npcId == "merchant")
    check(dialogue.text == expectedText(script, node))
    check(trip.observe().value == arrived)
    check(trip.reportArrival(atMarket).success() == arrived)
    check(trip.reportArrival(arrival("again", secondStop)).success() == arrived)
    check(trip.reportArrival(atWillow).success() == arrived)
    println("$theme / $tag -> $node: ${dialogue.text}")
    return dialogue.text
}

fun main(args: Array<String>) = runBlocking {
    val fixtures = File(args.single())
    val scene = File(fixtures, "scene.json").readText()
    val lines = mutableSetOf<String>()
    for (theme in listOf("old_friend", "jianghu_letter")) {
        val script = File(fixtures, "$theme.json").readText()
        for (tag in listOf("willow", "water")) {
            lines += checkRoute(theme, tag, scene, script)
        }
        val ambiguous = JSONObject(script)
        val branches = ambiguous.getJSONArray("arrivalBranches")
        branches.put(JSONObject(branches.getJSONObject(1).toString()))
        val error = runCatching { openTrip(theme, scene, ambiguous.toString()) }.exceptionOrNull()
        check(error is IllegalArgumentException) { "Ambiguous branch accepted for $theme" }
    }
    check(lines.size == 4) { "The four fixture responses should differ" }
    println("PASS: 4 fixture routes, arrival and task guards, replay, and ambiguous branches")
}
