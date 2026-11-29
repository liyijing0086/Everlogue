package everlogue.trip

import everlogue.contracts.ScenePack
import everlogue.contracts.StoryScript
import org.json.JSONException
import org.json.JSONObject

/** Data required for the first two-stop photo-to-dialogue interaction. */
internal class LocalArrivalScript private constructor(
    val firstStopId: String,
    val secondStopId: String,
    val photoTaskId: String,
    val opening: DialogueNode,
    val firstArrival: DialogueNode,
    val secondArrivalByTag: Map<String, DialogueNode>,
) {
    companion object {
        fun from(pack: ScenePack, script: StoryScript): LocalArrivalScript {
            val first = pack.stops.first()
            val second = pack.stops.last()
            val nodes = script.nodes.associateBy { it.nodeId }
            fun node(id: String) = requireNotNull(nodes[id])
            val firstBranch = requireNotNull(branchNode(script, first.stopId, null))
            val byTag = script.arrivalBranches.filter { it.stopId == second.stopId }
                .associate { it.sceneryTagId!! to node(requireNotNull(branchNode(script, second.stopId, it.sceneryTagId))).local() }
            return LocalArrivalScript(first.stopId, second.stopId, first.taskId,
                node(script.openingNodeId).local(), node(firstBranch).local(), byTag)
        }

        fun read(themeId: String, sceneJson: String, scriptJson: String): LocalArrivalScript {
            try {
                return parse(themeId, JSONObject(sceneJson), JSONObject(scriptJson))
            } catch (e: JSONException) {
                throw IllegalArgumentException("Cannot read scene or fallback script", e)
            }
        }

        private fun parse(themeId: String, scene: JSONObject, script: JSONObject): LocalArrivalScript {
            require(scene.getInt("schemaVersion") == 1 && script.getInt("schemaVersion") == 1)
            require(script.id("scriptSource") in setOf("FALLBACK", "ONLINE") && script.id("themeId") == themeId)
            require(themeId in scene.objects("storyThemes").index("themeId"))

            val stops = scene.objects("stops")
            require(stops.size == 2 && stops.index("stopId").size == 2)
            val first = stops.first()
            val second = stops.last()
            val firstId = first.id("stopId")
            val secondId = second.id("stopId")
            val places = scene.objects("places").index("placeId")
            require(stops.all { it.id("placeId") in places })
            val tasks = scene.objects("taskDefinitions").index("taskId")
            val photo = requireNotNull(tasks[first.id("taskId")])
            require(photo.id("taskType") == "PHOTO" && tasks[second.id("taskId")]?.id("taskType") == "DIALECT")
            val tags = photo.ids("allowedTagIds")
            require(tags.isNotEmpty())

            val npcs = scene.objects("npcs").index("npcId")
            val nodes = script.objects("nodes").index("nodeId").mapValues { (id, row) ->
                val npcId = row.id("npcId")
                require(npcId in npcs)
                val choices = row.objects("choices").index("choiceId").map { (choiceId, choice) ->
                    Choice(choiceId, choice.id("nextNodeId"))
                }
                DialogueNode(id, npcId, row.id("text"), choices)
            }
            require(nodes.values.all { node -> node.choices.all { it.nextNodeId in nodes } })
            require(script.ids("endingNodeIds").let { it.isNotEmpty() && nodes.keys.containsAll(it) })

            val arrivals = script.objects("arrivalBranches")
            require(arrivals.all { it.id("stopId") in setOf(firstId, secondId) })
            val firstBranch = requireNotNull(arrivals.singleOrNull { it.id("stopId") == firstId })
            require(!firstBranch.has("sceneryTagId"))
            val byTag = arrivals.filter { it.id("stopId") == secondId }.index("sceneryTagId")
            require(byTag.keys == tags) { "Expected exactly one second-stop branch for every photo tag" }
            fun node(id: String) = requireNotNull(nodes[id]) { "Unknown dialogue node: $id" }
            return LocalArrivalScript(firstId, secondId, first.id("taskId"), node(script.id("openingNodeId")),
                node(firstBranch.id("nodeId")), byTag.mapValues { node(it.value.id("nodeId")) })
        }
    }
}

private fun everlogue.contracts.DialogueNode.local() = DialogueNode(nodeId, npcId, text,
    choices.map { Choice(it.choiceId, it.nextNodeId) })

private fun JSONObject.id(key: String): String =
    (get(key) as? String)?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Invalid $key")

private fun JSONObject.objects(key: String): List<JSONObject> =
    getJSONArray(key).let { a -> List(a.length()) { a.getJSONObject(it) } }

private fun JSONObject.ids(key: String): Set<String> {
    val a = getJSONArray(key)
    val ids = List(a.length()) { i -> (a.get(i) as? String)?.takeIf { it.isNotBlank() } ?: errorId(key) }
    return ids.toSet().also { require(it.size == ids.size) { "Duplicate value in $key" } }
}

private fun errorId(key: String): Nothing = throw IllegalArgumentException("Invalid ID in $key")

private fun List<JSONObject>.index(key: String): Map<String, JSONObject> =
    associateBy { it.id(key) }.also { require(it.size == size) { "Duplicate $key" } }
