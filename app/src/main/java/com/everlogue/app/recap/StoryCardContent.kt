package com.everlogue.app.recap

import everlogue.contracts.DialectResult
import everlogue.contracts.PhotoResult
import everlogue.contracts.TripSnapshot
import everlogue.contracts.TripStatus

data class StoryCardContent(
    val theme: String,
    val scenery: String,
    val phrase: String,
    val ending: String,
) {
    companion object {
        fun fromTrip(trip: TripSnapshot): StoryCardContent? {
            if (trip.tripStatus != TripStatus.COMPLETED || trip.endingNodeId == null) return null
            val photoTask = trip.routePlan.stops.firstOrNull()?.taskId ?: return null
            val dialectTask = trip.routePlan.stops.lastOrNull()?.taskId ?: return null
            val photo = trip.taskResults[photoTask] as? PhotoResult ?: return null
            val dialect = trip.taskResults[dialectTask] as? DialectResult ?: return null
            val ending = trip.activeDialogue?.text ?: return null
            return StoryCardContent(
                theme = when (trip.themeId) {
                    "old_friend" -> "故人重逢"
                    "jianghu_letter" -> "江湖送信"
                    else -> trip.themeId
                },
                scenery = when (photo.sceneryTagId) {
                    "willow" -> "柳影"
                    "water" -> "湖光"
                    else -> photo.sceneryTagId
                },
                phrase = dialect.phraseId,
                ending = ending,
            )
        }
    }
}
