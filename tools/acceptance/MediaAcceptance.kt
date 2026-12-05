package everlogue.trip

import everlogue.contracts.ArrivalCommand as PublicArrivalCommand
import everlogue.contracts.ErrorCode as PublicErrorCode
import everlogue.contracts.Outcome as PublicOutcome
import everlogue.contracts.PhotoResult as PublicPhotoResult
import everlogue.contracts.TaskCommand as PublicTaskCommand
import everlogue.contracts.*
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private class InMemoryMedia : MediaService, MediaAssetReader {
    val registrations = mutableMapOf<String, MediaAsset>()
    val unreadable = mutableSetOf<String>()
    var lookups = 0

    override suspend fun importPhoto(input: PhotoInput) = register(input.tripId, "PHOTO")
    override suspend fun saveRecording(input: RecordingInput) = register(input.tripId, "RECORDING")
    override suspend fun playDialectSample(phraseId: String) = PublicOutcome.Success(Unit)

    override suspend fun setCardConsent(assetId: String, allowed: Boolean): PublicOutcome<Unit> {
        val asset = registrations[assetId] ?: return PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE)
        registrations[assetId] = asset.copy(allowStoryCardUse = allowed)
        return PublicOutcome.Success(Unit)
    }

    override suspend fun findReadableAsset(assetId: String): PublicOutcome<MediaAsset> {
        lookups++
        val asset = registrations[assetId]
        return if (asset != null && assetId !in unreadable) PublicOutcome.Success(asset)
        else PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE)
    }

    private fun register(tripId: String, mediaType: String): PublicOutcome<MediaAsset> {
        val asset = MediaAsset("test-asset-${registrations.size}", tripId, mediaType, false)
        registrations[asset.assetId] = asset
        return PublicOutcome.Success(asset)
    }
}

fun main(args: Array<String>) = runBlocking {
    val dir = File(args.single())
    val scene = File(dir, "scene.json").readText()
    val scripts = listOf("old_friend", "jianghu_letter").associateWith { File(dir, "$it.json").readText() }
    val store = MemoryTripStore()
    val registry = InMemoryMedia()
    val media: MediaService = registry
    val reader: MediaAssetReader = registry
    fun service() = PersistedTripService(
        store, scene, scripts, mediaAssets = reader, stories = ValidatingStoryService(null, scripts),
    )

    val pack = FixtureScenePackRepository(scene).loadScenePack("west_lake", 1).value()
    val start = StartTripCommand("test-trip", "west_lake", 1, "painter_apprentice", "old_friend",
        RoutePlan("liulang_wenying", "qinghefang", pack.stops, 20, 45))
    suspend fun firstStop(trips: TripService, command: StartTripCommand): TripSnapshot {
        trips.startTrip(command).value()
        trips.selectChoice(ChoiceCommand("accept", command.tripId, "opening", "accept")).value()
        return trips.reportArrival(PublicArrivalCommand("first", command.tripId, "stop_willow",
            everlogue.contracts.ArrivalSource.DEMO)).value()
    }
    val legacy = PersistedTripService(store, scene, scripts, FixtureTaskRules { it.startsWith("demo-photo/") }) { id, asset ->
        asset == "demo-photo/$id"
    }
    firstStop(legacy, start.copy(tripId = "legacy"))
    legacy.submitTaskResult(PublicTaskCommand("photo", "legacy", "stop_willow", "photo_01",
        PublicPhotoResult("demo-photo/legacy", "willow"))).value()

    var trips = service()
    check(trips.observeTrip("legacy").first().currentStopId == "stop_hefang")
    check(registry.lookups == 0)
    val tripId = start.tripId
    val arrived = firstStop(trips, start)
    val photo = media.importPhoto(PhotoInput(tripId, "content://test/photo")).value()
    val foreignPhoto = media.importPhoto(PhotoInput("other-trip", "content://test/foreign")).value()
    val recording = media.saveRecording(RecordingInput(tripId, "content://test/recording")).value()
    fun photoTask(assetId: String) = PublicTaskCommand("photo", tripId, "stop_willow", "photo_01",
        PublicPhotoResult(assetId, "willow"))
    registry.unreadable += photo.assetId
    for (assetId in listOf("demo-photo/$tripId", foreignPhoto.assetId, recording.assetId, photo.assetId)) {
        check(trips.submitTaskResult(photoTask(assetId)) == PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE))
        check(trips.observeTrip(tripId).first() == arrived)
    }
    registry.unreadable -= photo.assetId
    check(!photo.allowStoryCardUse)
    val submitted = photoTask(photo.assetId)
    val afterPhoto = trips.submitTaskResult(submitted).value()
    check(afterPhoto.currentStopId == "stop_hefang")
    media.setCardConsent(photo.assetId, true).value()
    check(reader.findReadableAsset(photo.assetId).value().allowStoryCardUse)
    media.setCardConsent(photo.assetId, false).value()
    check(!reader.findReadableAsset(photo.assetId).value().allowStoryCardUse)
    val lookupsAfterPhoto = registry.lookups
    trips = service()
    check(trips.observeTrip(tripId).first() == afterPhoto)
    check(trips.submitTaskResult(submitted).value() == afterPhoto)
    registry.registrations.remove(photo.assetId)
    check(trips.reportArrival(PublicArrivalCommand("second", tripId, "stop_hefang",
        everlogue.contracts.ArrivalSource.DEMO)).value().activeDialogue?.nodeId == "market_willow")
    check(registry.lookups == lookupsAfterPhoto)

    media.playDialectSample("phrase_01").value()
    fun dialectTask(assetId: String?) = PublicTaskCommand("dialect", tripId, "stop_hefang", "dialect_01",
        DialectResult("phrase_01", true, assetId))
    check(trips.submitTaskResult(dialectTask(foreignPhoto.assetId)) == PublicOutcome.Failure(PublicErrorCode.ASSET_UNAVAILABLE))
    val done = trips.submitTaskResult(dialectTask(recording.assetId)).value()
    check(done.tripStatus == TripStatus.COMPLETED)
    registry.registrations.clear()
    val lookupsAfterRecording = registry.lookups
    check(service().observeTrip(tripId).first() == done)
    check(registry.lookups == lookupsAfterRecording)
    check(service().readStoryCardData(tripId).value().photoAssetId == photo.assetId)
    check(registry.lookups == lookupsAfterRecording)

    trips.reportArrival(PublicArrivalCommand("second", "legacy", "stop_hefang",
        everlogue.contracts.ArrivalSource.DEMO)).value()
    trips.submitTaskResult(PublicTaskCommand("dialect", "legacy", "stop_hefang", "dialect_01",
        DialectResult("phrase_01", true))).value()
    val legacyCard = service().readStoryCardData("legacy").value()
    check(legacyCard.photoAssetId == "demo-photo/legacy" && legacyCard.sceneryTagId == "willow")
    check(registry.lookups == lookupsAfterRecording)
    println("PASS: media service wiring, asset ownership/type/readability, consent and legacy replay")
}

private fun <T> PublicOutcome<T>.value(): T = when (this) {
    is PublicOutcome.Success -> value
    is PublicOutcome.Failure -> error("Unexpected $code")
}
