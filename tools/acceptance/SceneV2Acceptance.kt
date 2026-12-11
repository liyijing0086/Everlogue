package everlogue.trip

import everlogue.contracts.*
import everlogue.contracts.Outcome as PublicOutcome
import everlogue.contracts.ErrorCode as PublicErrorCode
import everlogue.contracts.ArrivalCommand as PublicArrival
import everlogue.contracts.TaskCommand as PublicTask
import everlogue.contracts.PhotoResult as PublicPhoto
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

private fun <T> PublicOutcome<T>.accepted(): T = when (this) {
    is PublicOutcome.Success -> value
    is PublicOutcome.Failure -> error("Unexpected $code")
}

fun main(args: Array<String>) = runBlocking {
    val directory = File(args.single())
    val scene = File(directory, "scene.json").readText()
    val scripts = listOf("old_friend", "jianghu_letter").associateWith { File(directory, "$it.json").readText() }
    val repository = FixtureScenePackRepository(scene)
    val version = JSONObject(scene).getInt("scenePackVersion")
    val pack = repository.loadScenePack("west_lake", version).accepted()
    check(repository.loadScenePack("west_lake", 1) == PublicOutcome.Failure(PublicErrorCode.NOT_FOUND))
    check(pack.places.all { it.latitude == null && it.longitude == null && it.triggerRadiusMeters == null })
    check(pack.phraseDetails.size == 2 && pack.phraseDetails.all { it.verificationStatus == "PENDING" })
    val store = MemoryTripStore()
    val assets = mutableMapOf<String, MediaAsset>()
    val media = MediaAssetReader { id -> assets[id]?.let { PublicOutcome.Success(it) }
        ?: PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE) }
    fun service(availableScene: String = scene, availableScripts: Map<String, String> = scripts) =
        PersistedTripService(store, availableScene, availableScripts, mediaAssets = media)
    val endings = mutableMapOf<String, String>()
    for (theme in scripts.keys) for (tag in listOf("willow", "water")) for (phrase in pack.dialectPhrases) {
        val id = "$theme-$tag-$phrase"
        val photoId = "asset-$id"
        assets[photoId] = MediaAsset(photoId, id, "PHOTO", false)
        assets["foreign"] = MediaAsset("foreign", "another-trip", "PHOTO", true)
        var trips = service()
        val request = StartTripCommand(id, "west_lake", version, "painter_apprentice", theme,
            RoutePlan("liulang_wenying", "qinghefang", pack.stops, 20, 45))
        trips.startTrip(request).accepted()
        trips.selectChoice(ChoiceCommand("accept", id, "opening", "accept")).accepted()
        trips.reportArrival(PublicArrival("first", id, "stop_willow", everlogue.contracts.ArrivalSource.DEMO)).accepted()
        check(trips.submitTaskResult(PublicTask("foreign-photo", id, "stop_willow", "photo_01", PublicPhoto("foreign", tag))) ==
            PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE))
        trips.submitTaskResult(PublicTask("photo", id, "stop_willow", "photo_01", PublicPhoto(photoId, tag))).accepted()
        trips = service("{}", emptyMap())
        check(trips.observeTrip(id).first().scenePackVersion == version)
        val market = trips.reportArrival(PublicArrival("second", id, "stop_hefang", everlogue.contracts.ArrivalSource.DEMO)).accepted()
        check(market.activeDialogue?.nodeId == "market_$tag")
        check(trips.reportArrival(PublicArrival("second-again", id, "stop_hefang", everlogue.contracts.ArrivalSource.DEMO)).accepted() == market)
        val recordingId = if (phrase == "phrase_02") "recording-$id" else null
        if (recordingId != null) assets[recordingId] = MediaAsset(recordingId, id, "RECORDING", false)
        check(trips.submitTaskResult(PublicTask("foreign-recording", id, "stop_hefang", "dialect_01",
            DialectResult(phrase, true, "foreign"))) == PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE))
        val command = PublicTask("dialect", id, "stop_hefang", "dialect_01", DialectResult(phrase, true, recordingId))
        check(trips.submitTaskResult(command.copy(result = DialectResult(phrase, false))) is PublicOutcome.Failure)
        check(trips.submitTaskResult(command.copy(result = DialectResult("unknown", true))) is PublicOutcome.Failure)
        val done = trips.submitTaskResult(command).accepted()
        val expectedId = "ending_${tag}_$phrase"
        check(done.endingNodeId == expectedId && done.tripStatus == TripStatus.COMPLETED)
        val card = trips.readStoryCardData(id).accepted()
        check(card.tripId == id && card.themeId == theme && card.sceneryTagId == tag && card.phraseId == phrase)
        check(card.endingText == done.activeDialogue?.text && card.endingNodeId == expectedId)
        assets[photoId] = assets.getValue(photoId).copy(allowStoryCardUse = true)
        check(trips.readStoryCardData(id).accepted() == card)
        assets[photoId] = assets.getValue(photoId).copy(allowStoryCardUse = false)
        assets.remove(photoId)
        recordingId?.let { assets.remove(it) }
        check(service("{}", emptyMap()).readStoryCardData(id).accepted() == card)
        endings[id] = card.endingText
        check(trips.submitTaskResult(command).accepted() == done)
        check(trips.submitTaskResult(command.copy(commandId = "overwrite", result = DialectResult(
            if (phrase == "phrase_01") "phrase_02" else "phrase_01", true))) == PublicOutcome.Failure(PublicErrorCode.INVALID_STATE))
        check(service("{}", emptyMap()).observeTrip(id).first() == done)
        println("$id -> $expectedId: ${card.endingText}")
    }
    for (theme in scripts.keys) for (tag in listOf("willow", "water")) {
        check(endings["$theme-$tag-phrase_01"] != endings["$theme-$tag-phrase_02"])
        val request = ScriptRequest("painter_apprentice", theme,
            RoutePlan("liulang_wenying", "qinghefang", pack.stops, 20, 45), pack)
        suspend fun assertInvalid(json: JSONObject) {
            check(FixtureStoryService(scene, mapOf(theme to json.toString())).generateScript(request) ==
                PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT))
        }
        assertInvalid(JSONObject(scripts.getValue(theme)).apply { getJSONArray("endingBranches").remove(0) })
        assertInvalid(JSONObject(scripts.getValue(theme)).apply {
            getJSONArray("endingBranches").put(getJSONArray("endingBranches").getJSONObject(0))
        })
        assertInvalid(JSONObject(scripts.getValue(theme)).apply {
            getJSONArray("endingBranches").getJSONObject(0).put("phraseId", "unknown")
        })
        assertInvalid(JSONObject(scripts.getValue(theme)).apply {
            getJSONArray("endingBranches").getJSONObject(0).put("nodeId", "opening")
        })
        val story = FixtureStoryService(scene, scripts)
        val script = story.generateScript(request).accepted()
        val wrongContext = DialogueContext("ending_${tag}_phrase_02", listOf("accept"),
            mapOf("photo_01" to PublicPhoto("asset", tag), "dialect_01" to DialectResult("phrase_01", true)))
        check(story.getDialogue(script, wrongContext) == PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT))
    }
    // A version-1 row must recover against its own single-phrase content after installing the current version.
    val oldScene = File(directory, "v1/scene.json").readText()
    val oldScripts = scripts.keys.associateWith { File(directory, "v1/$it.json").readText() }
    val oldService = service(oldScene, oldScripts)
    val oldPack = FixtureScenePackRepository(oldScene).loadScenePack("west_lake", 1).accepted()
    val oldStart = StartTripCommand("legacy-upgrade", "west_lake", 1, "painter_apprentice", "old_friend",
        RoutePlan("liulang_wenying", "qinghefang", oldPack.stops, 20, 45))
    oldService.startTrip(oldStart).accepted()
    oldService.selectChoice(ChoiceCommand("accept", oldStart.tripId, "opening", "accept")).accepted()
    oldService.reportArrival(PublicArrival("first", oldStart.tripId, "stop_willow", everlogue.contracts.ArrivalSource.DEMO)).accepted()
    assets["old-asset"] = MediaAsset("old-asset", oldStart.tripId, "PHOTO", false)
    val oldTrip = oldService.submitTaskResult(PublicTask("photo", oldStart.tripId, "stop_willow", "photo_01",
        PublicPhoto("old-asset", "willow"))).accepted()
    check(service().observeTrip(oldStart.tripId).first() == oldTrip)
    check(service().startTrip(oldStart).accepted() == oldTrip)
    service().reportArrival(PublicArrival("second", oldStart.tripId, "stop_hefang", everlogue.contracts.ArrivalSource.DEMO)).accepted()
    val oldDone = service().submitTaskResult(PublicTask("dialect", oldStart.tripId, "stop_hefang", "dialect_01",
        DialectResult("phrase_01", true))).accepted()
    check(oldDone.endingNodeId == "ending" && service().observeTrip(oldStart.tripId).first() == oldDone)
    val invalidCoordinates = JSONObject(scene).apply {
        getJSONArray("places").getJSONObject(0).put("coordinateStatus", "VERIFIED")
            .put("latitude", 100).put("longitude", 120).put("coordinateSystem", "WGS84").put("triggerRadiusMeters", 80)
    }
    check(FixtureScenePackRepository(invalidCoordinates.toString()).loadScenePack("west_lake", version) ==
        PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT))
    println("PASS: 8 version-$version combinations, phrase-sensitive endings, validation and version-1 upgrade recovery")
}
