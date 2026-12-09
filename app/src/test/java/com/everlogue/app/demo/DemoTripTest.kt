package com.everlogue.app.demo

import org.junit.Assert.*
import org.junit.Test

class DemoTripTest {
    private fun trip(): DemoTrip {
        val scene = javaClass.classLoader!!.getResourceAsStream("v1/scene.json")!!.bufferedReader().use { it.readText() }
        val script = javaClass.classLoader!!.getResourceAsStream("v1/old_friend.json")!!.bufferedReader().use { it.readText() }
        return DemoTrip(scene, script)
    }

    @Test fun firstStationTagChangesMerchantDialogue() {
        val replies = listOf("willow", "water").map { tag ->
            val demo = trip()
            demo.startTrip()
            demo.selectChoice("opening", "accept")
            demo.reportArrival("stop_willow")
            assertEquals(DemoPhase.FIRST_TASK, demo.observeTrip().value.phase)
            assertEquals(null, demo.observeTrip().value.sceneryTagId)
            try {
                demo.submitPhotoResult("")
                fail("A missing tag must not complete the task")
            } catch (_: IllegalArgumentException) {
                assertEquals(DemoPhase.FIRST_TASK, demo.observeTrip().value.phase)
            }
            demo.submitPhotoResult(tag)
            demo.reportArrival("stop_hefang")
            val node = demo.observeTrip().value.activeNodeId!!
            node to demo.nodeText(node)
        }
        assertEquals("market_willow", replies[0].first)
        assertEquals("market_water", replies[1].first)
        assertNotEquals(replies[0].second, replies[1].second)
    }

    @Test fun restartClearsChoiceAndRequiresNewArrival() {
        val demo = trip()
        demo.startTrip()
        demo.selectChoice("opening", "accept")
        demo.reportArrival("stop_willow")
        demo.submitPhotoResult("willow")
        demo.reportArrival("stop_hefang")
        demo.completeDemoPlayback()
        demo.submitDialectResult("phrase_01")
        assertEquals(DemoPhase.ENDING, demo.observeTrip().value.phase)
        val oldId = demo.observeTrip().value.tripId
        demo.startTrip()
        assertNotEquals(oldId, demo.observeTrip().value.tripId)
        assertNull(demo.observeTrip().value.sceneryTagId)
        assertEquals(DemoPhase.OPENING, demo.observeTrip().value.phase)
    }
}
