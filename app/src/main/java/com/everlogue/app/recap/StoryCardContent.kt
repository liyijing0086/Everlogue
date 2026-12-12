package com.everlogue.app.recap

import everlogue.contracts.DialectResult
import everlogue.contracts.PhotoResult
import everlogue.contracts.TripSnapshot
import everlogue.contracts.TripStatus
import everlogue.contracts.StoryCardData

data class StoryCardContent(
    val theme: String,
    val places: String,
    val scenery: String,
    val phrase: String,
    val ending: String,
) {
    companion object {
        fun fromData(data: StoryCardData, candidateAudio: Boolean = false): StoryCardContent = StoryCardContent(
            theme = themeName(data.themeId),
            places = data.places.joinToString(" → ") { it.displayName },
            scenery = sceneryName(data.sceneryTagId),
            phrase = if (candidateAudio) "${data.phraseDisplayName ?: data.phraseId} · 普通话试音（非正式方言）"
                else if (data.phraseId == "phrase_01") "开发提示音（非正式方言）"
                else data.phraseDisplayName?.takeIf(String::isNotBlank) ?: data.phraseId,
            ending = data.endingText,
        )

        private fun themeName(id: String) = when (id) {
            "old_friend" -> "故人重逢"
            "jianghu_letter" -> "江湖送信"
            else -> id
        }

        private fun sceneryName(id: String) = when (id) {
            "willow" -> "柳影"
            "water" -> "湖光"
            else -> id
        }

        fun fromTrip(trip: TripSnapshot): StoryCardContent? {
            if (trip.tripStatus != TripStatus.COMPLETED || trip.endingNodeId == null) return null
            val photoTask = trip.routePlan.stops.firstOrNull()?.taskId ?: return null
            val dialectTask = trip.routePlan.stops.lastOrNull()?.taskId ?: return null
            val photo = trip.taskResults[photoTask] as? PhotoResult ?: return null
            val dialect = trip.taskResults[dialectTask] as? DialectResult ?: return null
            val ending = trip.activeDialogue?.text ?: return null
            return StoryCardContent(
                theme = themeName(trip.themeId),
                places = trip.routePlan.stops.joinToString(" → ") { it.placeId },
                scenery = sceneryName(photo.sceneryTagId),
                phrase = if (dialect.phraseId == "phrase_01") "开发提示音（非正式方言）" else dialect.phraseId,
                ending = ending,
            )
        }
    }
}
