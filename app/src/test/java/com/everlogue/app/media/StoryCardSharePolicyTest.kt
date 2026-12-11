package com.everlogue.app.media

import everlogue.contracts.TripStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryCardSharePolicyTest {
    @Test
    fun onlyCompletedTripsWithACardCanShare() {
        assertTrue(StoryCardSharePolicy.canShare(TripStatus.COMPLETED, hasCard = true))
        assertFalse(StoryCardSharePolicy.canShare(TripStatus.COMPLETED, hasCard = false))
        assertFalse(StoryCardSharePolicy.canShare(TripStatus.ACTIVE, hasCard = true))
    }

    @Test
    fun privateCopyNameIsStablePerTrip() {
        val a1 = StoryCardSharePolicy.shareFileName("trip-a")
        val a2 = StoryCardSharePolicy.shareFileName("trip-a")
        val b = StoryCardSharePolicy.shareFileName("trip-b")
        assertEquals(a1, a2)
        assertFalse(a1 == b)
        assertTrue(a1.endsWith(".png"))
    }
}