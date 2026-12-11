package com.everlogue.app.route

import everlogue.contracts.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTargetPolicyTest {
    private val verified = Place("liulang_wenying", "柳浪闻莺", 30.241, 120.149, "WGS84", 50.0)

    @Test
    fun verifiedWgs84OpensAnExactTarget() {
        val target = MapTargetPolicy.resolve("柳浪闻莺", verified)
        assertTrue(target.precise)
        assertEquals(30.241, target.latitude!!, 0.0000001)
        assertEquals(120.149, target.longitude!!, 0.0000001)
        assertEquals("在地图中查看", target.actionLabel)
    }

    @Test
    fun pendingOrNonWgs84FallsBackToNameSearch() {
        assertFalse(MapTargetPolicy.resolve("柳浪闻莺", verified.copy(latitude = null)).precise)
        assertFalse(MapTargetPolicy.resolve("柳浪闻莺", verified.copy(longitude = null)).precise)
        assertFalse(MapTargetPolicy.resolve("柳浪闻莺", verified.copy(coordinateSystem = "GCJ02")).precise)
        assertFalse(MapTargetPolicy.resolve("柳浪闻莺", null).precise)
        assertEquals("在地图中搜索站名", MapTargetPolicy.resolve("柳浪闻莺", null).actionLabel)
    }

    @Test
    fun outOfRangeCoordinatesAreNotPrecise() {
        assertFalse(MapTargetPolicy.resolve("x", verified.copy(latitude = 91.0)).precise)
        assertFalse(MapTargetPolicy.resolve("x", verified.copy(longitude = 181.0)).precise)
    }
}