package everlogue.trip

import everlogue.contracts.ArrivalCommand as PublicArrivalCommand
import everlogue.contracts.PhotoResult as PublicPhotoResult
import everlogue.contracts.TaskCommand as PublicTaskCommand
import everlogue.contracts.Outcome as PublicOutcome
import everlogue.contracts.*
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

private fun <T> PublicOutcome<T>.success(): T = when (this) {
    is PublicOutcome.Success -> value
    is PublicOutcome.Failure -> error("Unexpected $code")
}

private fun PublicOutcome<*>.invalidScript() {
    check(this is PublicOutcome.Failure && code == everlogue.contracts.ErrorCode.INVALID_SCRIPT) {
        "Expected INVALID_SCRIPT, got $this"
    }
}

fun main(args: Array<String>) = runBlocking {
    val dir = File(args.single())
    val scene = File(dir, "scene.json").readText()
    val scripts = listOf("old_friend", "jianghu_letter").associateWith { File(dir, "$it.json").readText() }
    val pack = FixtureScenePackRepository(scene).loadScenePack("west_lake", 1).success()
    val route = RoutePlan("liulang_wenying", "qinghefang", pack.stops, 20, 45)
    val endings = mutableSetOf<String>()
    for (theme in scripts.keys) {
        val request = ScriptRequest("painter_apprentice", theme, route, pack)
        val fixtureStory: StoryService = FixtureStoryService(scene, scripts)
        val fixtureScript = fixtureStory.generateScript(request).success()
        for (tag in listOf("willow", "water")) {
            val photoResults = mapOf("photo_01" to PublicPhotoResult("asset_01", tag))
            val context = DialogueContext("market_$tag", listOf("accept"), photoResults)
            check(fixtureStory.getDialogue(fixtureScript, context).success().nodeId == "market_$tag")
            fixtureStory.getDialogue(fixtureScript, context.copy(selectedChoiceIds = listOf("wrong"))).invalidScript()
            fixtureStory.getDialogue(fixtureScript, context.copy(currentNodeId =
                "market_${if (tag == "willow") "water" else "willow"}")).invalidScript()
            fixtureStory.getDialogue(fixtureScript, context.copy(taskResults = emptyMap())).invalidScript()
            fixtureStory.getDialogue(fixtureScript, context.copy(taskResults =
                mapOf("photo_01" to PublicPhotoResult("asset_01", "unknown")))).invalidScript()
            fixtureStory.getDialogue(fixtureScript, context.copy(taskResults =
                mapOf("foreign_task" to PublicPhotoResult("asset_01", tag)))).invalidScript()
            fixtureStory.getDialogue(fixtureScript, context.copy(currentNodeId = "ending",
                taskResults = photoResults + ("foreign_task" to DialectResult("phrase_01", true)))).invalidScript()
            check(fixtureStory.getDialogue(fixtureScript, context.copy(currentNodeId = "ending",
                taskResults = photoResults + ("dialect_01" to DialectResult("phrase_01", true)))).success().nodeId == "ending")
        }
        val missingBranch = fixtureScript.copy(arrivalBranches = fixtureScript.arrivalBranches.dropLast(1))
        fixtureStory.getDialogue(missingBranch, DialogueContext("market_water", listOf("accept"),
            mapOf("photo_01" to PublicPhotoResult("asset_01", "water")))).invalidScript()
        val ambiguousBranch = fixtureScript.copy(arrivalBranches = fixtureScript.arrivalBranches + fixtureScript.arrivalBranches.last())
        fixtureStory.getDialogue(ambiguousBranch, DialogueContext("market_water", listOf("accept"),
            mapOf("photo_01" to PublicPhotoResult("asset_01", "water")))).invalidScript()
        val mismatchedTasks = fixtureScript.copy(taskIdsByStopId =
            fixtureScript.taskIdsByStopId + ("stop_willow" to "foreign_task"))
        fixtureStory.getDialogue(mismatchedTasks, DialogueContext("market_water", listOf("accept"),
            mapOf("photo_01" to PublicPhotoResult("asset_01", "water")))).invalidScript()
        val fallback = JSONObject(scripts.getValue(theme))
        for (change in listOf<(JSONObject) -> Unit>(
            { it.remove("willow") },
            { it.put("extra", "unexpected") },
            { it.put("willow", " ") },
            { it.put("willow", 42) },
        )) {
            val invalidEnding = JSONObject(fallback.toString())
            change(invalidEnding.getJSONObject("endingTextBySceneryTagId"))
            FixtureStoryService(scene, mapOf(theme to invalidEnding.toString()))
                .generateScript(request).invalidScript()
        }
        val online = JSONObject(fallback.toString()).put("scriptSource", "ONLINE")
            .put("scriptId", "${theme}_online")
        online.getJSONArray("nodes").getJSONObject(2).put("text", "online $theme willow")
        var attempts = 0
        val model = ScriptModelClient { attempts++; PublicOutcome.Success(online.toString()) }
        val story: StoryService = ValidatingStoryService(model, scripts)
        val valid = story.generateScript(request).success()
        check(valid.scriptSource == ScriptSource.ONLINE && valid.scriptId == "${theme}_online" && attempts == 1)
        if (theme == "old_friend") {
            val received = AtomicReference<String>()
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/script") { exchange ->
                received.set(exchange.requestBody.bufferedReader().use { it.readText() })
                val bytes = online.toString().toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            server.start()
            try {
                val response = HttpScriptModelClient(URL("http://127.0.0.1:${server.address.port}/script"))
                    .generate(request).success()
                check(JSONObject(response).getString("scriptId") == valid.scriptId)
                val sent = JSONObject(received.get())
                check(sent.getString("themeId") == theme && sent.getJSONObject("scenePack").getString("scenePackId") == "west_lake")
                check(!sent.has("tripId") && !sent.has("assetId"))
            } finally { server.stop(0) }
        }
        val store = MemoryTripStore()
        val command = StartTripCommand("trip_story", "west_lake", 1, "painter_apprentice", theme, route)
        val service: TripService = PersistedTripService(store, scene, scripts, FixtureTaskRules { true },
            stories = story, ownsPhoto = { _, _ -> true })
        service.startTrip(command).success()
        val callsAfterStart = attempts
        check(JSONObject(store.read(command.tripId)!!.scriptJson).getString("scriptSource") == "ONLINE")
        service.selectChoice(ChoiceCommand("choice", command.tripId, "opening", "accept")).success()
        service.reportArrival(PublicArrivalCommand("first", command.tripId, "stop_willow", everlogue.contracts.ArrivalSource.DEMO)).success()
        service.submitTaskResult(PublicTaskCommand("photo", command.tripId, "stop_willow", "photo_01",
            PublicPhotoResult("asset_01", "willow"))).success()
        val restored: TripService = PersistedTripService(store, scene, emptyMap(), FixtureTaskRules { true },
            stories = story, ownsPhoto = { _, _ -> true })
        check(restored.startTrip(command).success().scriptId == valid.scriptId && attempts == callsAfterStart)
        val second = restored.reportArrival(PublicArrivalCommand("second", command.tripId, "stop_hefang",
            everlogue.contracts.ArrivalSource.DEMO)).success()
        check(second.activeDialogue?.text == "online $theme willow")
        endings += valid.nodes.single { it.nodeId == "ending" }.text
        check(restored.observeTrip(command.tripId).first() == second)

        val malformed = ValidatingStoryService(ScriptModelClient { attempts++; PublicOutcome.Success("not json") }, scripts)
        check(malformed.generateScript(request).success().scriptSource == ScriptSource.FALLBACK)
        val unknownNpc = JSONObject(online.toString()).also {
            it.getJSONArray("nodes").getJSONObject(1).put("npcId", "unknown_npc")
        }.toString()
        var badCalls = 0
        val invalid = ValidatingStoryService(ScriptModelClient { badCalls++; PublicOutcome.Success(unknownNpc) }, scripts)
        check(invalid.generateScript(request).success().scriptSource == ScriptSource.FALLBACK && badCalls == 2)
        var failures = 0
        val unavailable = ValidatingStoryService(ScriptModelClient {
            failures++; PublicOutcome.Failure(everlogue.contracts.ErrorCode.SERVICE_UNAVAILABLE)
        }, scripts)
        check(unavailable.generateScript(request).success().scriptSource == ScriptSource.FALLBACK && failures == 2)
        val broken = JSONObject(online.toString()).also {
            it.getJSONArray("arrivalBranches").getJSONObject(2).put("nodeId", "missing")
        }.toString()
        check(ValidatingStoryService(ScriptModelClient { PublicOutcome.Success(broken) }, scripts)
            .generateScript(request).success().scriptSource == ScriptSource.FALLBACK)
        val unknownStop = JSONObject(online.toString()).also {
            it.getJSONArray("arrivalBranches").getJSONObject(2).put("stopId", "unknown_stop")
        }.toString()
        check(ValidatingStoryService(ScriptModelClient { PublicOutcome.Success(unknownStop) }, scripts)
            .generateScript(request).success().scriptSource == ScriptSource.FALLBACK)
        val missingTag = JSONObject(online.toString()).also {
            it.getJSONArray("arrivalBranches").getJSONObject(2).put("sceneryTagId", "willow")
        }.toString()
        check(ValidatingStoryService(ScriptModelClient { PublicOutcome.Success(missingTag) }, scripts)
            .generateScript(request).success().scriptSource == ScriptSource.FALLBACK)
        val danglingChoice = JSONObject(online.toString()).also {
            it.getJSONArray("nodes").getJSONObject(0).getJSONArray("choices").getJSONObject(0)
                .put("nextNodeId", "missing")
        }.toString()
        check(ValidatingStoryService(ScriptModelClient { PublicOutcome.Success(danglingChoice) }, scripts)
            .generateScript(request).success().scriptSource == ScriptSource.FALLBACK)
        val missingEnding = JSONObject(online.toString()).put("endingNodeIds", org.json.JSONArray())
        check(ValidatingStoryService(ScriptModelClient { PublicOutcome.Success(missingEnding.toString()) }, scripts)
            .generateScript(request).success().scriptSource == ScriptSource.FALLBACK)
        val wrongTaskBinding = JSONObject(online.toString()).also {
            it.getJSONObject("taskIdsByStopId").put("stop_willow", "foreign_task")
        }.toString()
        check(ValidatingStoryService(ScriptModelClient { PublicOutcome.Success(wrongTaskBinding) }, scripts)
            .generateScript(request).success().scriptSource == ScriptSource.FALLBACK)
        val wrongOrder = request.copy(routePlan = route.copy(stops = route.stops.reversed()))
        check(ValidatingStoryService(null, scripts).generateScript(wrongOrder) is PublicOutcome.Failure)
    }
    check(endings.size == 2)
    println("PASS: online script validation, bounded retry, theme fallback and bound-script recovery")
}
