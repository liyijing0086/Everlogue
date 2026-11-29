package com.everlogue.app.demo

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

/** A-only, in-memory adapter. Replace at AppGraph when B's TripService lands. */
class DemoTrip(sceneJson: String, scriptJson: String) {
    private val scene = Json.parseToJsonElement(sceneJson).jsonObject
    private val script = Json.parseToJsonElement(scriptJson).jsonObject
    private val nodes = script.array("nodes").associateBy { it.string("nodeId") }
    private val branches = script.array("arrivalBranches")
    private val stops = scene.array("stops").map { it.string("stopId") }
    private val stopNames = scene.array("places").associate { it.string("placeId") to it.string("displayName") }
    private val stopToPlace = scene.array("stops").associate { it.string("stopId") to it.string("placeId") }
    private val allowedTags = scene.array("taskDefinitions").first { it.string("taskId") == "photo_01" }
        .getValue("allowedTagIds").jsonArray.map { it.jsonPrimitive.content }.toSet()

    private val state = MutableStateFlow(DemoSnapshot())
    fun observeTrip(): StateFlow<DemoSnapshot> = state
    fun stopName(stopId: String): String = stopNames.getValue(stopToPlace.getValue(stopId))
    fun openingText(): String = nodeText(script.string("openingNodeId"))
    fun nodeText(nodeId: String): String = nodes.getValue(nodeId).string("text")

    fun startTrip() {
        state.value = DemoSnapshot(tripId = UUID.randomUUID().toString(), phase = DemoPhase.OPENING)
    }

    fun selectChoice(nodeId: String, choiceId: String) {
        val current = state.value
        require(current.phase == DemoPhase.OPENING && nodeId == script.string("openingNodeId"))
        val choice = nodes.getValue(nodeId).array("choices").first { it.string("choiceId") == choiceId }
        require(choice.string("nextNodeId") == branches.first { it.string("stopId") == stops.first() }.string("nodeId"))
        state.value = current.copy(phase = DemoPhase.WAITING_FIRST, currentStopId = stops.first(), selectedChoiceIds = setOf(choiceId))
    }

    /** Arrival only opens the dialogue; it never completes the task. */
    fun reportArrival(stopId: String) {
        val current = state.value
        require(current.currentStopId == stopId)
        val expected = if (stopId == stops.first()) DemoPhase.WAITING_FIRST else DemoPhase.WAITING_SECOND
        require(current.phase == expected)
        val branch = branches.single { branch ->
            branch.string("stopId") == stopId &&
                (stopId == stops.first() || branch.string("sceneryTagId") == current.sceneryTagId)
        }
        state.value = current.copy(
            phase = if (stopId == stops.first()) DemoPhase.FIRST_TASK else DemoPhase.SECOND_TASK,
            activeNodeId = branch.string("nodeId")
        )
    }

    /** Only a confirmed tag is submitted. Picking a preview in the UI does not call this. */
    fun submitPhotoResult(sceneryTagId: String) {
        val current = state.value
        require(current.phase == DemoPhase.FIRST_TASK && sceneryTagId in allowedTags)
        state.value = current.copy(phase = DemoPhase.WAITING_SECOND, currentStopId = stops.last(),
            sceneryTagId = sceneryTagId, activeNodeId = null)
    }

    fun completeDemoPlayback() {
        require(state.value.phase == DemoPhase.SECOND_TASK)
        state.value = state.value.copy(samplePlayed = true)
    }

    fun submitDialectResult(phraseId: String) {
        val current = state.value
        val allowed = scene.array("taskDefinitions").first { it.string("taskId") == "dialect_01" }
            .getValue("allowedPhraseIds").jsonArray.map { it.jsonPrimitive.content }
        require(current.phase == DemoPhase.SECOND_TASK && current.samplePlayed && phraseId in allowed)
        state.value = current.copy(phase = DemoPhase.ENDING, currentStopId = null,
            activeNodeId = script.getValue("endingNodeIds").jsonArray.single().jsonPrimitive.content)
    }

    private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content
    private fun JsonObject.array(key: String): List<JsonObject> = getValue(key).jsonArray.map { it.jsonObject }
}

enum class DemoPhase { HOME, OPENING, WAITING_FIRST, FIRST_TASK, WAITING_SECOND, SECOND_TASK, ENDING }

data class DemoSnapshot(
    val tripId: String? = null,
    val phase: DemoPhase = DemoPhase.HOME,
    val currentStopId: String? = null,
    val activeNodeId: String? = null,
    val selectedChoiceIds: Set<String> = emptySet(),
    val sceneryTagId: String? = null,
    val samplePlayed: Boolean = false
)
