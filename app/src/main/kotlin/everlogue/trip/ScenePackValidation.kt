package everlogue.trip

import everlogue.contracts.*
import everlogue.contracts.Outcome as PublicOutcome
import everlogue.contracts.ErrorCode as PublicErrorCode
import org.json.JSONObject

/** Shared by loading, bundle checks and restoring the exact content saved with a trip. */
internal fun parseScenePack(json: String): ScenePack {
    val root = JSONObject(json)
    require(root.positiveInt("schemaVersion") == 1) { "Unsupported scene schema" }
    val packId = root.requiredText("scenePackId")
    val version = root.positiveInt("scenePackVersion")
    val placeRows = root.objectRows("places")
    val npcRows = root.objectRows("npcs")
    val themeRows = root.objectRows("storyThemes")
    val phraseRows = root.objectRows("dialectPhrases")
    val taskRows = root.objectRows("taskDefinitions")
    val stopRows = root.objectRows("stops")
    val placeIds = placeRows.uniqueIds("placeId")
    val npcIds = npcRows.uniqueIds("npcId")
    val themeIds = themeRows.uniqueIds("themeId")
    val phraseIds = phraseRows.uniqueIds("phraseId")
    taskRows.uniqueIds("taskId")
    stopRows.uniqueIds("stopId")

    val places = placeRows.map { row ->
        val status = row.optionalText("coordinateStatus") ?: "PENDING"
        require(status in setOf("PENDING", "VERIFIED"))
        if (row.has("initialTriggerRadiusMeters")) require(row.positiveNumber("initialTriggerRadiusMeters") > 0)
        if (status == "VERIFIED") {
            val latitude = row.number("latitude")
            val longitude = row.number("longitude")
            val system = row.requiredText("coordinateSystem")
            require(latitude in -90.0..90.0 && longitude in -180.0..180.0 && system in setOf("WGS84", "GCJ02"))
            Place(row.requiredText("placeId"), row.requiredText("displayName"), latitude, longitude,
                system, row.positiveNumber("triggerRadiusMeters"))
        } else Place(row.requiredText("placeId"), row.requiredText("displayName"))
    }
    val tasks = taskRows.map { row ->
        val type = TaskType.valueOf(row.requiredText("taskType"))
        val tags = row.optionalIds("allowedTagIds")
        val phrases = row.optionalIds("allowedPhraseIds")
        require(phraseIds.containsAll(phrases))
        require(if (type == TaskType.PHOTO) tags.isNotEmpty() && phrases.isEmpty()
            else phrases.isNotEmpty() && tags.isEmpty())
        TaskDefinition(row.requiredText("taskId"), type, tags.toSet(), phrases.toSet())
    }
    val stops = stopRows.map { RouteStop(it.requiredText("stopId"), it.requiredText("placeId"), it.requiredText("taskId")) }
    require(stops.size == 2 && stops.map { it.taskId }.distinct().size == 2)
    require(stops.all { it.placeId in placeIds && tasks.any { task -> task.taskId == it.taskId } })
    require(stops.map { stop -> tasks.single { it.taskId == stop.taskId }.taskType } == listOf(TaskType.PHOTO, TaskType.DIALECT))

    val details = phraseRows.map { row ->
        val status = row.optionalText("verificationStatus") ?: "PENDING"
        require(status in setOf("PENDING", "VERIFIED"))
        val sources = row.optionalIds("sourceUrls")
        val text = row.optionalText("dialectText")
        val meaning = row.optionalText("mandarinMeaning")
        if (status == "VERIFIED") require(text != null && meaning != null && sources.isNotEmpty())
        DialectPhrase(row.requiredText("phraseId"), row.optionalText("displayName") ?: row.requiredText("phraseId"),
            meaning, text, status, sources, row.optionalText("sourceGap"))
    }
    root.optionalRows("cultureNotes").forEach { note ->
        require(note.requiredText("placeId") in placeIds)
        note.requiredText("summary")
        require(note.requiredText("verificationStatus") in setOf("PENDING", "SOURCE_CHECKED"))
        note.requiredText("sourceUrl")
    }
    return ScenePack(packId, version, 1, places, npcIds, tasks, themeIds, phraseIds, stops, details)
}

/** Validates a complete local release bundle, including every configured theme. */
suspend fun validateSceneBundle(sceneJson: String, scriptsByTheme: Map<String, String>): PublicOutcome<ScenePack> {
    val pack = try { parseScenePack(sceneJson) }
        catch (_: Exception) { return PublicOutcome.Failure(PublicErrorCode.INVALID_INPUT) }
    if (scriptsByTheme.keys != pack.storyThemes.toSet()) return PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
    val route = RoutePlan(pack.stops.first().placeId, pack.stops.last().placeId, pack.stops, 0, 0)
    val scriptIds = mutableSetOf<String>()
    for (theme in pack.storyThemes) {
        val script = try { parseScript(scriptsByTheme.getValue(theme),
            ScriptRequest("painter_apprentice", theme, route, pack), ScriptSource.FALLBACK) }
            catch (_: Exception) { return PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT) }
        if (!scriptIds.add(script.scriptId)) return PublicOutcome.Failure(PublicErrorCode.INVALID_SCRIPT)
    }
    return PublicOutcome.Success(pack)
}

internal fun JSONObject.requiredText(key: String): String =
    (get(key) as? String)?.takeIf(String::isNotBlank) ?: throw IllegalArgumentException("Invalid $key")

private fun JSONObject.optionalText(key: String): String? =
    if (!has(key) || isNull(key)) null else requiredText(key)

internal fun JSONObject.positiveInt(key: String): Int {
    val value = get(key)
    require(value is Number && value.toDouble() == value.toInt().toDouble() && value.toInt() > 0)
    return value.toInt()
}

private fun JSONObject.number(key: String): Double = (get(key) as? Number)?.toDouble()
    ?.takeIf(Double::isFinite) ?: throw IllegalArgumentException("Invalid $key")

private fun JSONObject.positiveNumber(key: String): Double = number(key).also { require(it > 0) }

private fun JSONObject.objectRows(key: String): List<JSONObject> = getJSONArray(key).let { a ->
    List(a.length()) { a.getJSONObject(it) }
}

private fun JSONObject.optionalRows(key: String): List<JSONObject> = if (has(key)) objectRows(key) else emptyList()

private fun List<JSONObject>.uniqueIds(key: String): List<String> = map { it.requiredText(key) }.also {
    require(it.isNotEmpty() && it.distinct().size == it.size)
}

private fun JSONObject.optionalIds(key: String): List<String> = if (!has(key)) emptyList() else getJSONArray(key).let { a ->
    List(a.length()) { (a.get(it) as? String)?.takeIf(String::isNotBlank)
        ?: throw IllegalArgumentException("Invalid $key") }.also { require(it.distinct().size == it.size) }
}
