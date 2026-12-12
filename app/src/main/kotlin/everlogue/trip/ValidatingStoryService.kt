package everlogue.trip

import everlogue.contracts.*
import everlogue.contracts.DialogueNode as ScriptDialogueNode
import everlogue.contracts.Choice as ScriptChoice
import everlogue.contracts.PhotoResult as ScriptPhotoResult
import everlogue.contracts.Outcome as ScriptOutcome
import everlogue.contracts.ErrorCode as ScriptErrorCode
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

/** Implementations own HTTP, credentials and timeouts; the story layer only sees a JSON response. */
fun interface ScriptModelClient {
    suspend fun generate(request: ScriptRequest): ScriptOutcome<String>
}

class ValidatingStoryService(
    private val model: ScriptModelClient?,
    private val fallbackByTheme: Map<String, String>,
    private val maxOnlineAttempts: Int = 2,
) : StoryService {
    init { require(maxOnlineAttempts in 1..3) }

    override suspend fun generateScript(request: ScriptRequest): ScriptOutcome<StoryScript> {
        if (model != null) repeat(maxOnlineAttempts) {
            val response = try { model.generate(request) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { ScriptOutcome.Failure(ScriptErrorCode.SERVICE_UNAVAILABLE) }
            if (response is ScriptOutcome.Success) {
                val online = runCatching { parseScript(response.value, request, ScriptSource.ONLINE) }.getOrNull()
                if (online != null) return ScriptOutcome.Success(online)
            }
        }
        val fallback = fallbackByTheme[request.themeId] ?: return ScriptOutcome.Failure(ScriptErrorCode.NOT_FOUND)
        return try { ScriptOutcome.Success(parseScript(fallback, request, ScriptSource.FALLBACK)) }
            catch (_: Exception) { ScriptOutcome.Failure(ScriptErrorCode.INVALID_SCRIPT) }
    }

    override fun getDialogue(script: StoryScript, context: DialogueContext): ScriptOutcome<ScriptDialogueNode> =
        resolveDialogue(script, context)
}

/** The same arrivalBranches lookup is used by the trip's local arrival adapter. */
internal fun branchNode(script: StoryScript, stopId: String, sceneryTagId: String?): String? =
    script.arrivalBranches.singleOrNull { it.stopId == stopId && it.sceneryTagId == sceneryTagId }?.nodeId

internal fun endingNode(script: StoryScript, results: Map<String, TaskResult>): String? {
    if (script.endingBranches.isEmpty()) return script.endingNodeIds.singleOrNull()
    val first = script.arrivalBranches.singleOrNull { it.sceneryTagId == null } ?: return null
    val second = script.arrivalBranches.firstOrNull { it.sceneryTagId != null } ?: return null
    val photo = results[script.taskIdsByStopId[first.stopId]] as? ScriptPhotoResult ?: return null
    val dialect = results[script.taskIdsByStopId[second.stopId]] as? DialectResult ?: return null
    return script.endingBranches.singleOrNull {
        it.sceneryTagId == photo.sceneryTagId && it.phraseId == dialect.phraseId
    }?.nodeId
}

internal fun resolveDialogue(script: StoryScript, context: DialogueContext): ScriptOutcome<ScriptDialogueNode> {
    fun invalid() = ScriptOutcome.Failure(ScriptErrorCode.INVALID_SCRIPT)
    val nodes = script.nodes.associateBy { it.nodeId }
    if (nodes.size != script.nodes.size || context.taskResults.keys.any(String::isBlank)) return invalid()
    val opening = nodes[script.openingNodeId] ?: return invalid()
    val endings = script.endingNodeIds.toSet()
    if (endings.isEmpty() || endings.size != script.endingNodeIds.size || endings.any { it !in nodes }) return invalid()
    val untagged = script.arrivalBranches.filter { it.sceneryTagId == null }
    if (untagged.size != 1 || script.arrivalBranches.any { it.nodeId !in nodes }) return invalid()
    val first = untagged.single()
    val tagged = script.arrivalBranches.filter { it.sceneryTagId != null }
    if (tagged.isEmpty() || tagged.map { it.stopId }.distinct().size != 1 || tagged.first().stopId == first.stopId)
        return invalid()
    if (tagged.map { it.sceneryTagId }.distinct().size != tagged.size) return invalid()
    val firstTaskId = script.taskIdsByStopId[first.stopId] ?: return invalid()
    val secondTaskId = script.taskIdsByStopId[tagged.first().stopId] ?: return invalid()
    if (firstTaskId.isBlank() || secondTaskId.isBlank() || firstTaskId == secondTaskId ||
        script.taskIdsByStopId.keys != setOf(first.stopId, tagged.first().stopId)) return invalid()
    var selectedNode = opening
    for (choiceId in context.selectedChoiceIds) {
        val choice = selectedNode.choices.singleOrNull { it.choiceId == choiceId } ?: return invalid()
        selectedNode = nodes[choice.nextNodeId] ?: return invalid()
    }
    val photo = context.taskResults[firstTaskId] as? ScriptPhotoResult
    val dialect = context.taskResults[secondTaskId] as? DialectResult
    if (context.taskResults.keys != buildSet {
        if (photo != null) add(firstTaskId)
        if (dialect != null) add(secondTaskId)
    }) return invalid()
    val requested = nodes[context.currentNodeId] ?: return invalid()
    if (photo == null) {
        if (dialect != null) return invalid()
        val openingOrSelected = context.currentNodeId == selectedNode.nodeId &&
            context.currentNodeId != first.nodeId && context.currentNodeId !in endings &&
            tagged.none { it.nodeId == context.currentNodeId }
        val firstArrival = context.currentNodeId == branchNode(script, first.stopId, null) &&
            (context.selectedChoiceIds.isEmpty() || selectedNode.nodeId == first.nodeId)
        return if (openingOrSelected || firstArrival) ScriptOutcome.Success(requested) else invalid()
    }
    if (photo.assetId.isBlank() || photo.sceneryTagId.isBlank()) return invalid()
    if (context.selectedChoiceIds.isNotEmpty() && selectedNode.nodeId != first.nodeId) return invalid()
    val secondNodeId = branchNode(script, tagged.first().stopId, photo.sceneryTagId) ?: return invalid()
    if (dialect == null) return if (context.currentNodeId == secondNodeId)
        ScriptOutcome.Success(requested) else invalid()
    if (!dialect.samplePlayed || dialect.phraseId.isBlank() || context.currentNodeId !in endings) return invalid()
    if (script.endingBranches.isNotEmpty()) {
        return if (context.currentNodeId == endingNode(script, context.taskResults)) ScriptOutcome.Success(requested) else invalid()
    }
    val endingTexts = script.endingTextBySceneryTagId
    if (endingTexts.isEmpty()) return ScriptOutcome.Success(requested)
    val text = endingTexts[photo.sceneryTagId]?.takeIf(String::isNotBlank) ?: return invalid()
    return ScriptOutcome.Success(requested.copy(text = text))
}

internal fun parseScript(json: String, request: ScriptRequest, source: ScriptSource): StoryScript {
    val pack = request.scenePack
    val stops = request.routePlan.stops
    require(pack.schemaVersion == 1 && stops == pack.stops && stops.size == 2)
    val taskIdsByStopId = stops.associate { it.stopId to it.taskId }
    require(taskIdsByStopId.size == stops.size && taskIdsByStopId.values.toSet().size == stops.size)
    require(request.themeId in pack.storyThemes && stops.map { stop ->
        pack.taskDefinitions.single { it.taskId == stop.taskId }.taskType
    } == listOf(TaskType.PHOTO, TaskType.DIALECT))
    val tags = pack.taskDefinitions.single { it.taskId == stops.first().taskId }.allowedTagIds
    require(tags.isNotEmpty())
    val root = JSONObject(json)
    val endingTextBySceneryTagId = if (root.has("endingTextBySceneryTagId")) {
        val texts = root.getJSONObject("endingTextBySceneryTagId")
        require(texts.keys().asSequence().toSet() == tags)
        tags.associateWith { texts.id(it) }
    } else emptyMap()
    if (root.has("taskIdsByStopId")) {
        val supplied = root.getJSONObject("taskIdsByStopId")
        require(supplied.keys().asSequence().map { it as String }.associateWith { supplied.id(it) } == taskIdsByStopId)
    }
    require(root.positiveInt("schemaVersion") == 1 && root.id("themeId") == request.themeId)
    require(root.id("scriptSource") == source.name)
    val scriptId = root.id("scriptId")
    val nodes = root.rows("nodes").map { row ->
        val choices = row.rows("choices").map { ScriptChoice(it.id("choiceId"), it.id("nextNodeId")) }
        require(choices.map { it.choiceId }.distinct().size == choices.size)
        ScriptDialogueNode(row.id("nodeId"), row.id("npcId"), row.id("text"), choices)
    }
    val nodeById = nodes.associateBy { it.nodeId }
    val choiceIds = nodes.flatMap { node -> node.choices.map { it.choiceId } }
    require(choiceIds.distinct().size == choiceIds.size)
    require(nodes.isNotEmpty() && nodeById.size == nodes.size && nodes.all { it.npcId in pack.npcs })
    require(nodes.all { n -> n.choices.all { it.nextNodeId in nodeById } })
    val opening = root.id("openingNodeId")
    val endingIds = root.ids("endingNodeIds")
    require(endingIds.isNotEmpty() && endingIds.distinct().size == endingIds.size &&
        opening in nodeById && endingIds.all { it in nodeById })
    val endingBranches = if (root.has("endingBranches")) root.rows("endingBranches").map {
        EndingBranch(it.id("sceneryTagId"), it.id("phraseId"), it.id("nodeId"))
    } else emptyList()
    if (root.has("endingBranches")) {
        val phrases = pack.taskDefinitions.single { it.taskId == stops.last().taskId }.allowedPhraseIds
        val combinations = tags.flatMap { tag -> phrases.map { phrase -> tag to phrase } }.toSet()
        require(endingBranches.size == combinations.size &&
            endingBranches.map { it.sceneryTagId to it.phraseId }.toSet() == combinations)
        require(endingBranches.map { it.nodeId }.toSet() == endingIds.toSet())
        require(endingTextBySceneryTagId.isEmpty())
    } else require(endingIds.size == 1 &&
        pack.taskDefinitions.single { it.taskId == stops.last().taskId }.allowedPhraseIds.size == 1)
    val branches = root.rows("arrivalBranches").map {
        ArrivalBranch(it.id("stopId"), it.id("nodeId"),
            if (it.has("sceneryTagId")) it.id("sceneryTagId") else null)
    }
    val first = branches.filter { it.stopId == stops.first().stopId }
    val second = branches.filter { it.stopId == stops.last().stopId }
    require(branches.size == 1 + tags.size && first.size == 1 && first.single().sceneryTagId == null)
    require(second.mapNotNull { it.sceneryTagId }.toSet() == tags && second.size == tags.size)
    require(branches.all { it.nodeId in nodeById })
    val firstNode = first.single().nodeId
    val secondNodes = second.map { it.nodeId }.toSet()
    require(opening != firstNode && firstNode !in secondNodes && endingIds.none {
        it == opening || it == firstNode || it in secondNodes
    })
    fun reachable(start: String): Set<String> {
        val seen = mutableSetOf<String>()
        val queue = ArrayDeque<String>()
        queue.add(start)
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (seen.add(id)) nodeById.getValue(id).choices.forEach { queue.add(it.nextNodeId) }
        }
        return seen
    }
    require(firstNode in reachable(opening))
    require(nodeById.getValue(opening).choices.isNotEmpty() && nodeById.getValue(opening).choices.all {
        firstNode in reachable(it.nextNodeId)
    })
    require(secondNodes.none { it in reachable(opening) } && endingIds.none { it in reachable(opening) })
    require(secondNodes.none { it in reachable(firstNode) } && endingIds.none { it in reachable(firstNode) })
    // The photo and dialect submissions supply the two implicit graph edges.
    require(nodeById.getValue(firstNode).choices.isEmpty())
    require(secondNodes.all { nodeById.getValue(it).choices.isEmpty() })
    require(endingIds.all { nodeById.getValue(it).choices.isEmpty() })
    require(nodeById.keys == reachable(opening) + secondNodes + endingIds)
    return StoryScript(scriptId, 1, source, opening, nodes, endingIds, branches,
        taskIdsByStopId, endingTextBySceneryTagId, endingBranches)
}

internal fun scriptJson(script: StoryScript, themeId: String): String = JSONObject()
    .put("schemaVersion", script.schemaVersion).put("scriptId", script.scriptId).put("themeId", themeId)
    .put("scriptSource", script.scriptSource.name).put("openingNodeId", script.openingNodeId)
    .put("taskIdsByStopId", JSONObject(script.taskIdsByStopId))
    .also { root ->
        if (script.endingTextBySceneryTagId.isNotEmpty()) {
            root.put("endingTextBySceneryTagId", JSONObject(script.endingTextBySceneryTagId))
        }
    }
    .put("endingNodeIds", JSONArray(script.endingNodeIds))
    .also { root ->
        if (script.endingBranches.isNotEmpty()) root.put("endingBranches", JSONArray().also { array ->
            script.endingBranches.forEach { array.put(JSONObject().put("sceneryTagId", it.sceneryTagId)
                .put("phraseId", it.phraseId).put("nodeId", it.nodeId)) }
        })
    }
    .put("nodes", JSONArray().also { array -> script.nodes.forEach { node -> array.put(JSONObject()
        .put("nodeId", node.nodeId).put("npcId", node.npcId).put("text", node.text)
        .put("choices", JSONArray().also { a -> node.choices.forEach { a.put(JSONObject()
            .put("choiceId", it.choiceId).put("nextNodeId", it.nextNodeId)) } })) } })
    .put("arrivalBranches", JSONArray().also { array -> script.arrivalBranches.forEach { b -> array.put(JSONObject()
        .put("stopId", b.stopId).put("nodeId", b.nodeId).also { if (b.sceneryTagId != null) it.put("sceneryTagId", b.sceneryTagId) }) } })
    .toString()

private fun JSONObject.id(key: String): String =
    (get(key) as? String)?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Invalid $key")
private fun JSONObject.rows(key: String): List<JSONObject> =
    getJSONArray(key).let { array -> List(array.length()) { array.getJSONObject(it) } }
private fun JSONObject.ids(key: String): List<String> =
    getJSONArray(key).let { array -> List(array.length()) {
        (array.get(it) as? String)?.takeIf(String::isNotBlank)
            ?: throw IllegalArgumentException("Invalid $key")
    } }
