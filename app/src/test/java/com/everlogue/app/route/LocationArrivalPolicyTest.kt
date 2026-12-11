package com.everlogue.app.route

import everlogue.contracts.Place
import org.junit.Assert.*
import org.junit.Test

class LocationArrivalPolicyTest {
    @Test fun onlyValidWgs84PointsInsideRadiusCanTrigger() {
        val stop = Place("stop", "站点", 30.25, 120.15, "WGS84", 100.0)
        assertEquals(true, LocationArrivalPolicy.isAtStop(stop, GeoPoint(30.25, 120.15)))
        assertEquals(false, LocationArrivalPolicy.isAtStop(stop, GeoPoint(30.26, 120.15)))
        assertEquals(false, LocationArrivalPolicy.isAtStop(stop.copy(coordinateSystem = "GCJ02"), GeoPoint(30.25, 120.15)))
        assertNull(LocationArrivalPolicy.isAtStop(stop.copy(latitude = null), GeoPoint(30.25, 120.15)))
    }
}
