package everlogue.trip

import everlogue.contracts.*
import everlogue.contracts.ArrivalCommand as PublicArrival
import everlogue.contracts.TaskCommand as PublicTask
import everlogue.contracts.PhotoResult as PublicPhoto
import everlogue.contracts.Outcome as PublicOutcome
import everlogue.contracts.ErrorCode as PublicError
import java.io.File
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

private fun <T> PublicOutcome<T>.aiValue(): T = when (this) {
    is PublicOutcome.Success -> value
    is PublicOutcome.Failure -> error("Unexpected $code $detail")
}

fun main(args: Array<String>) = runBlocking {
    val repo = File(args.single())
    val fixtures = File(repo, "west-lake-team-specs-v0.1.1/fixtures/west_lake")
    val scene = File(fixtures, "scene.json").readText()
    val scripts = listOf("old_friend", "jianghu_letter").associateWith { File(fixtures, "$it.json").readText() }
    val pack = validateSceneBundle(scene, scripts).aiValue()
    val route = RoutePlan(pack.stops.first().placeId, pack.stops.last().placeId, pack.stops, 20, 45)
    val document = File(repo, "AI-INTEGRATION.md").readText().replace("\r\n", "\n")
    val example = document.substringAfter("<!-- ai-script-example:start -->", "")
        .substringBefore("<!-- ai-script-example:end -->").substringAfter("```json\n", "").substringBefore("\n```")
    check(example.isNotBlank()) { "Missing complete script example" }
    val documented = JSONObject(example)
    check(documented.getString("themeId") == "old_friend" && documented.getString("scriptSource") == "ONLINE")
    val assets = mutableMapOf<String, MediaAsset>()
    val media = MediaAssetReader { id -> assets[id]?.let { PublicOutcome.Success(it) }
        ?: PublicOutcome.Failure(PublicError.ASSET_UNAVAILABLE) }
    for (theme in pack.storyThemes) {
        val request = ScriptRequest("painter_apprentice", theme, route, pack)
        val response = if (theme == "old_friend") example else JSONObject(scripts.getValue(theme))
            .put("scriptSource", "ONLINE").put("scriptId", "${theme}_ai_test_v3").toString()
        val expected = FixtureStoryService(scene, scripts).generateScript(request).aiValue()
        var calls = 0
        val model = ScriptModelClient { actual ->
            check(actual == request)
            check(actual.scenePack.npcs == listOf("master", "gardener", "merchant"))
            calls++
            PublicOutcome.Success(response)
        }
        val stories: StoryService = ValidatingStoryService(model, scripts)
        val store = MemoryTripStore()
        var restoreCalls = 0
        fun restored() = PersistedTripService(store, "{}", emptyMap(), mediaAssets = media,
            stories = ValidatingStoryService(ScriptModelClient {
                restoreCalls++
                error("Restoration must use the adopted script")
            }, emptyMap()))
        for (tag in listOf("willow", "water")) for (phrase in pack.dialectPhrases) {
            val id = "ai-$theme-$tag-$phrase"
            val start = StartTripCommand(id, pack.scenePackId, pack.scenePackVersion, request.roleId, theme, route)
            val trips = PersistedTripService(store, scene, scripts, mediaAssets = media, stories = stories)
            val before = calls
            val opening = trips.startTrip(start).aiValue()
            check(calls == before + 1 && opening.scriptId == JSONObject(response).getString("scriptId"))
            val bound = JSONObject(checkNotNull(store.read(id)).scriptJson)
            check(bound.getString("scriptSource") == "ONLINE" && bound.getJSONArray("endingBranches").length() == 4)
            trips.selectChoice(ChoiceCommand("accept", id, "opening", "accept")).aiValue()
            trips.reportArrival(PublicArrival("first", id, "stop_willow", everlogue.contracts.ArrivalSource.DEMO)).aiValue()
            val assetId = "photo-$id"
            assets[assetId] = MediaAsset(assetId, id, "PHOTO", false)
            val half = trips.submitTaskResult(PublicTask("photo", id, "stop_willow", "photo_01", PublicPhoto(assetId, tag))).aiValue()
            check(restored().observeTrip(id).first() == half && restored().startTrip(start).aiValue() == half)
            val merchant = restored().reportArrival(PublicArrival("second", id, "stop_hefang", everlogue.contracts.ArrivalSource.DEMO)).aiValue()
            check(merchant.activeDialogue?.text == expected.nodes.single { it.nodeId == "market_$tag" }.text)
            val done = restored().submitTaskResult(PublicTask("dialect", id, "stop_hefang", "dialect_01",
                DialectResult(phrase, true))).aiValue()
            val card = restored().readStoryCardData(id).aiValue()
            check(done.tripStatus == TripStatus.COMPLETED && done.endingNodeId == "ending_${tag}_$phrase")
            check(card.tripId == id && card.themeId == theme && card.sceneryTagId == tag && card.phraseId == phrase)
            check(card.endingText == expected.nodes.single { it.nodeId == done.endingNodeId }.text)
            check(restored().observeTrip(id).first() == done && calls == before + 1 && restoreCalls == 0)
        }
        for (limit in 1..3) {
            var failures = 0
            val fallback = ValidatingStoryService(ScriptModelClient {
                failures++
                PublicOutcome.Failure(PublicError.SERVICE_UNAVAILABLE)
            }, scripts, limit).generateScript(request).aiValue()
            check(failures == limit && fallback == expected && fallback.scriptSource == ScriptSource.FALLBACK)
        }
        var attempts = 0
        check(ValidatingStoryService(ScriptModelClient {
            attempts++
            if (attempts == 1) PublicOutcome.Failure(PublicError.SERVICE_UNAVAILABLE) else PublicOutcome.Success(response)
        }, scripts).generateScript(request).aiValue().scriptSource == ScriptSource.ONLINE && attempts == 2)

        val wrongTheme = JSONObject(response).put("themeId", "unknown").toString()
        val missingBranch = JSONObject(response).apply { getJSONArray("endingBranches").remove(0) }.toString()
        val badResponses = listOf("not json", "```json\n$response\n```", JSONObject().put("script", JSONObject(response)).toString(),
            wrongTheme, missingBranch, scripts.getValue(theme)) // A FALLBACK source is not an ONLINE response.
        for (bad in badResponses) {
            var invalidCalls = 0
            check(ValidatingStoryService(ScriptModelClient {
                invalidCalls++
                PublicOutcome.Success(bad)
            }, scripts).generateScript(request).aiValue() == expected && invalidCalls == 2)
        }
        var timeouts = 0
        check(ValidatingStoryService(ScriptModelClient {
            timeouts++
            throw SocketTimeoutException("Test double, no socket opened")
        }, scripts).generateScript(request).aiValue() == expected && timeouts == 2)
        check(ValidatingStoryService(null, scripts).generateScript(request).aiValue() == expected)
        check(ValidatingStoryService(null, scripts - theme).generateScript(request) == PublicOutcome.Failure(PublicError.NOT_FOUND))
        check(ValidatingStoryService(null, scripts + (theme to "{}")).generateScript(request) == PublicOutcome.Failure(PublicError.INVALID_SCRIPT))

        val cancelledStore = MemoryTripStore()
        var cancelledCalls = 0
        val cancelled = PersistedTripService(cancelledStore, scene, scripts, mediaAssets = media,
            stories = ValidatingStoryService(ScriptModelClient {
                cancelledCalls++
                throw CancellationException("Test cancellation")
            }, scripts))
        val cancelledStart = StartTripCommand("cancel-$theme", pack.scenePackId, pack.scenePackVersion, request.roleId, theme, route)
        check(runCatching { cancelled.startTrip(cancelledStart) }.exceptionOrNull() is CancellationException)
        check(cancelledCalls == 1 && cancelledStore.read(cancelledStart.tripId) == null)
        val pending = PersistedTripService(cancelledStore, scene, scripts, mediaAssets = media,
            stories = ValidatingStoryService(ScriptModelClient { awaitCancellation() }, scripts))
        check(withTimeoutOrNull(50) { pending.startTrip(cancelledStart) } == null)
        check(cancelledStore.read(cancelledStart.tripId) == null)
    }
    for (invalid in listOf(0, 4)) check(runCatching { ValidatingStoryService(null, scripts, invalid) }.isFailure)
    println("PASS: AI preparation document JSON, 8 ONLINE-double routes, source persistence, bounded retries, theme fallback, timeout doubles and cancellation")
}
