package com.everlogue.app.media

import everlogue.contracts.TripStatus

/** Sharing reuses the exported content URI when possible, otherwise one stable private copy per trip. */
object StoryCardSharePolicy {
    fun canShare(status: TripStatus, hasCard: Boolean): Boolean =
        status == TripStatus.COMPLETED && hasCard

    fun shareFileName(tripId: String): String = "share-$tripId.png"
}