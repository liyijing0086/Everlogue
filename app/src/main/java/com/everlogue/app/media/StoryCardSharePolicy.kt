package com.everlogue.app.media

import everlogue.contracts.TripStatus

/** Sharing reuses the exported content URI when possible, otherwise one stable private copy per trip. */
object StoryCardSharePolicy {
    fun canShare(status: TripStatus, hasCard: Boolean): Boolean =
        status == TripStatus.COMPLETED && hasCard

    fun shareFileName(tripId: String): String = "share-$tripId.png"

    /**
     * A previously exported URI may be reused only while the photo consent it was exported under
     * still matches the current consent. After withdrawal the share must use a freshly rendered
     * private copy; the user's old exported file is left untouched.
     */
    fun shouldReuseExport(exportedReadable: Boolean, exportedConsent: Boolean?, currentConsent: Boolean): Boolean =
        exportedReadable && exportedConsent == currentConsent
}