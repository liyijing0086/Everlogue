package everlogue.trip

import com.everlogue.app.recap.StoryCardContent
import everlogue.contracts.*
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

private fun <T> everlogue.contracts.Outcome<T>.value(): T = when (this) {
    is everlogue.contracts.Outcome.Success -> value
    is everlogue.contracts.Outcome.Failure -> error("Unexpected $code")
}

fun main(args: Array<String>) = runBlocking {
    val fixture = File(args.single())
    val scene = File(fixture, "scene.json").readText()
    val scripts = listOf("old_friend", "jianghu_letter").associateWith { File(fixture, "$it.json").readText() }
    val repository: ScenePackRepository = FixtureScenePackRepository(scene)
    val pack = repository.loadScenePack("west_lake", 1).value()
    check(repository.loadScenePack("west_lake", 2) is everlogue.contracts.Outcome.Failure)
    val endingTexts = mutableSetOf<String>()
    for (theme in scripts.keys) for (tag in listOf("willow", "water")) {
        val script = JSONObject(scripts.getValue(theme))
        val nodes = script.getJSONArray("nodes")
        fun text(nodeId: String) = (0 until nodes.length()).map(nodes::getJSONObject)
            .single { it.getString("nodeId") == nodeId }.getString("text")
        val story: StoryService = FixtureStoryService(scene, scripts)
        val rules: TaskRules = FixtureTaskRules { it == "asset_01" }
        val service: TripService = FixtureTripService(repository, story, rules, scene, scripts) { trip, asset ->
            trip == "trip_demo_01" && asset == "asset_01"
        }
        val route = RoutePlan("liulang_wenying", "qinghefang", pack.stops, 20, 45)
        val command = StartTripCommand("trip_demo_01", "west_lake", 1, "painter_apprentice", theme, route)
        val dialect = everlogue.contracts.TaskCommand("dialect", command.tripId, "stop_hefang", "dialect_01", DialectResult("phrase_01", true))
        val start = service.startTrip(command).value()
        check(start.scriptId == script.getString("scriptId"))
        check(start.activeDialogue?.nodeId == "opening" && start.activeDialogue.text == text("opening"))
        check(StoryCardContent.fromTrip(start) == null)
        check(service.startTrip(command).value() == start)
        check(service.reportArrival(everlogue.contracts.ArrivalCommand("early", command.tripId, "stop_hefang", everlogue.contracts.ArrivalSource.DEMO))
            is everlogue.contracts.Outcome.Failure)
        val atFirst = everlogue.contracts.ArrivalCommand("arrival1", command.tripId, "stop_willow",
            everlogue.contracts.ArrivalSource.DEMO)
        check(service.reportArrival(atFirst) == everlogue.contracts.Outcome.Failure(everlogue.contracts.ErrorCode.INVALID_STATE))
        check(service.submitTaskResult(dialect) is everlogue.contracts.Outcome.Failure)
        check(service.observeTrip(command.tripId).first() == start)
        service.selectChoice(ChoiceCommand("choice", command.tripId, "opening", "accept")).value()
        val first = service.reportArrival(atFirst).value()
        check(first.activeDialogue?.npcId == "gardener" && first.activeDialogue.text == text("willow_task"))
        val photo = everlogue.contracts.TaskCommand("photo", command.tripId, "stop_willow", "photo_01", everlogue.contracts.PhotoResult("asset_01", tag))
        check(service.submitTaskResult(photo.copy(commandId = "missing-asset", result = everlogue.contracts.PhotoResult("missing", tag)))
            is everlogue.contracts.Outcome.Failure)
        val afterPhoto = service.submitTaskResult(photo).value()
        check(afterPhoto.currentStopId == "stop_hefang")
        check(service.submitTaskResult(dialect) is everlogue.contracts.Outcome.Failure)
        check(service.observeTrip(command.tripId).first() == afterPhoto)
        check(service.submitTaskResult(photo).value().taskResults.size == 1)
        check(service.submitTaskResult(photo.copy(result = everlogue.contracts.PhotoResult("asset_01", "unknown")))
            is everlogue.contracts.Outcome.Failure)
        val second = service.reportArrival(everlogue.contracts.ArrivalCommand("arrival2", command.tripId, "stop_hefang", everlogue.contracts.ArrivalSource.DEMO)).value()
        check(second.activeDialogue?.nodeId == "market_$tag" && second.activeDialogue.text == text("market_$tag"))
        check(second.endingNodeId == null && StoryCardContent.fromTrip(second) == null)
        for (invalid in listOf(
            dialect.copy(commandId = "not-played", result = DialectResult("phrase_01", false)),
            dialect.copy(commandId = "wrong-phrase", result = DialectResult("unknown", true)),
            dialect.copy(commandId = "wrong-type", result = everlogue.contracts.PhotoResult("asset_01", tag)),
        )) {
            check(service.submitTaskResult(invalid) is everlogue.contracts.Outcome.Failure)
            check(service.observeTrip(command.tripId).first() == second)
        }
        val done = service.submitTaskResult(dialect).value()
        check(done.tripStatus == TripStatus.COMPLETED && done.endingNodeId == "ending" && done.currentStopId == null)
        check(done.activeDialogue?.nodeId == "ending")
        val endingText = script.getJSONObject("endingTextBySceneryTagId").getString(tag)
        check(done.activeDialogue.text == endingText)
        check(endingTexts.add(endingText))
        val card = checkNotNull(StoryCardContent.fromTrip(done))
        check(card.theme == if (theme == "old_friend") "故人重逢" else "江湖送信")
        check(card.scenery == if (tag == "willow") "柳影" else "湖光")
        check(card.phrase == "开发提示音（非正式方言）" && card.ending == endingText)
        check(done.taskResults["dialect_01"] == DialectResult("phrase_01", true, null))
        check(done.stopStates["stop_hefang"] == StopStatus.COMPLETED)
        check(service.observeTrip(command.tripId).first() == done)
        check(service.submitTaskResult(dialect).value() == done)
        check(service.submitTaskResult(dialect.copy(commandId = "second-click")).value() == done)
        check(service.submitTaskResult(dialect.copy(commandId = "overwrite", result = DialectResult("phrase_01", false)))
            is everlogue.contracts.Outcome.Failure)
        check(service.submitTaskResult(dialect.copy(result = DialectResult("unknown", true)))
            is everlogue.contracts.Outcome.Failure)
        check(service.observeTrip(command.tripId).first() == done)
        check(done.taskResults.size == 2 && done.stopStates.values.all { it == StopStatus.COMPLETED })
        check(runCatching { service.observeTrip("missing") }.exceptionOrNull() is TripNotFoundException)
    }
    println("PASS: 4 full story routes, tag-specific endings and story cards, dialect validation and replay")
}
