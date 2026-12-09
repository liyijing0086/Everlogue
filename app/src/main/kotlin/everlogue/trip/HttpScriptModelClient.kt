package everlogue.trip

import everlogue.contracts.ErrorCode
import everlogue.contracts.Outcome
import everlogue.contracts.ScriptRequest
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** The configured gateway accepts ScriptRequest JSON and returns a raw StoryScript JSON object. */
class HttpScriptModelClient(
    private val endpoint: URL,
    private val bearerToken: () -> String? = { null },
) : ScriptModelClient {
    override suspend fun generate(request: ScriptRequest): Outcome<String> = withContext(Dispatchers.IO) {
        val token = bearerToken()
        if (token != null && endpoint.protocol != "https") return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT)
        val connection = try {
            (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                if (token != null) setRequestProperty("Authorization", "Bearer $token")
            }
        } catch (_: Exception) { return@withContext Outcome.Failure(ErrorCode.INVALID_INPUT) }
        try {
            connection.outputStream.use { it.write(requestJson(request).toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE)
            else connection.inputStream.bufferedReader(Charsets.UTF_8).use { Outcome.Success(it.readText()) }
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE) }
          finally { connection.disconnect() }
    }
}

private fun requestJson(request: ScriptRequest): String = JSONObject()
    .put("roleId", request.roleId).put("themeId", request.themeId)
    .put("routePlan", JSONObject()
        .put("startPoint", request.routePlan.startPoint).put("endPoint", request.routePlan.endPoint)
        .put("walkingDurationMinutes", request.routePlan.walkingDurationMinutes)
        .put("estimatedTotalMinutes", request.routePlan.estimatedTotalMinutes)
        .put("stops", JSONArray().also { array -> request.routePlan.stops.forEach { stop -> array.put(JSONObject()
            .put("stopId", stop.stopId).put("placeId", stop.placeId).put("taskId", stop.taskId)) } }))
    .put("scenePack", JSONObject()
        .put("scenePackId", request.scenePack.scenePackId)
        .put("scenePackVersion", request.scenePack.scenePackVersion)
        .put("schemaVersion", request.scenePack.schemaVersion)
        .put("places", JSONArray().also { array -> request.scenePack.places.forEach { place -> array.put(JSONObject()
            .put("placeId", place.placeId).put("displayName", place.displayName)
            .put("latitude", place.latitude).put("longitude", place.longitude)
            .put("coordinateSystem", place.coordinateSystem)
            .put("triggerRadiusMeters", place.triggerRadiusMeters)) } })
        .put("npcs", JSONArray(request.scenePack.npcs))
        .put("storyThemes", JSONArray(request.scenePack.storyThemes))
        .put("dialectPhrases", JSONArray(request.scenePack.dialectPhrases))
        .put("phraseDetails", JSONArray().also { array -> request.scenePack.phraseDetails.forEach { phrase ->
            array.put(JSONObject().put("phraseId", phrase.phraseId).put("displayName", phrase.displayName)
                .put("mandarinMeaning", phrase.mandarinMeaning).put("dialectText", phrase.dialectText)
                .put("verificationStatus", phrase.verificationStatus).put("sourceUrls", JSONArray(phrase.sourceUrls))
                .put("sourceGap", phrase.sourceGap))
        } })
        .put("taskDefinitions", JSONArray().also { array -> request.scenePack.taskDefinitions.forEach { task ->
            array.put(JSONObject().put("taskId", task.taskId).put("taskType", task.taskType.name)
                .put("allowedTagIds", JSONArray(task.allowedTagIds.toList()))
                .put("allowedPhraseIds", JSONArray(task.allowedPhraseIds.toList()))) } }))
    .toString()
