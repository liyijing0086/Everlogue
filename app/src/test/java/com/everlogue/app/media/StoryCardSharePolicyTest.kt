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

    @Test
    fun exportIsReusedOnlyWhileConsentIsUnchanged() {
        assertTrue(StoryCardSharePolicy.shouldReuseExport(true, true, true))
        assertTrue(StoryCardSharePolicy.shouldReuseExport(true, false, false))
        assertFalse(StoryCardSharePolicy.shouldReuseExport(true, true, false))
        assertFalse(StoryCardSharePolicy.shouldReuseExport(true, false, true))
        assertFalse(StoryCardSharePolicy.shouldReuseExport(false, true, true))
        assertFalse(StoryCardSharePolicy.shouldReuseExport(true, null, true))
    }
}