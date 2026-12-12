package com.everlogue.app.route

import everlogue.contracts.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationArrivalPolicyTest {
    private val stop = Place("stop", "站点", 30.25, 120.15, "WGS84", 50.0)
    private val here = GeoPoint(30.25, 120.15)

    // ───────────── main：distanceMeters 以米为单位 ─────────────
    @Test
    fun distanceUsesMetres() {
        val distance = LocationArrivalPolicy.distanceMeters(stop, GeoPoint(30.251, 120.15))!!
        assertEquals(111.2, distance, 2.0)
    }

    // ───────────── main：50 米边界含端点 ─────────────
    @Test
    fun fiftyMetreBoundaryIsInclusive() {
        // 0.000448 latitude ≈ 49.9 m; 0.000451 ≈ 50.2 m.
        val inside = GeoPoint(30.250448, 120.15)
        val outside = GeoPoint(30.250451, 120.15)
        val insideCheck = LocationArrivalPolicy.check(stop, inside)
        val outsideCheck = LocationArrivalPolicy.check(stop, outside)
        assertEquals(ArrivalStatus.ARRIVED, insideCheck.status)
        assertTrue(insideCheck.distanceMeters!! <= 50.0)
        assertEquals(ArrivalStatus.TOO_FAR, outsideCheck.status)
        assertTrue(outsideCheck.distanceMeters!! > 50.0)
        assertEquals(true, LocationArrivalPolicy.isAtStop(stop, inside))
        assertEquals(false, LocationArrivalPolicy.isAtStop(stop, outside))
    }

    // ───────────── main：恰好 50 米边界判定确定 ─────────────
    @Test
    fun exactFiftyMetreBoundaryIsDeterministic() {
        assertTrue(LocationArrivalPolicy.withinRadius(50.0, 50.0))
        assertTrue(LocationArrivalPolicy.withinRadius(49.999, 50.0))
        assertTrue(!LocationArrivalPolicy.withinRadius(50.001, 50.0))
    }

    // Known coordinate systems are normalized before checking arrival.
    @Test
    fun knownCoordinateSystemsAreNormalizedAndMissingDataCannotGateArrival() {
        val gcj = LocationArrivalPolicy.gcj02(here)
        val converted = stop.copy(latitude = gcj.latitude, longitude = gcj.longitude, coordinateSystem = "GCJ02")
        assertEquals(ArrivalStatus.ARRIVED, LocationArrivalPolicy.check(converted, here).status)
        assertEquals(ArrivalStatus.NO_COORDINATES,
            LocationArrivalPolicy.check(stop.copy(coordinateSystem = "UNKNOWN"), here).status)
        assertEquals(ArrivalStatus.NO_COORDINATES,
            LocationArrivalPolicy.check(stop.copy(latitude = null), here).status)
        assertEquals(ArrivalStatus.NO_COORDINATES,
            LocationArrivalPolicy.check(stop.copy(triggerRadiusMeters = null), here).status)
        assertEquals(ArrivalStatus.NO_COORDINATES,
            LocationArrivalPolicy.check(stop.copy(triggerRadiusMeters = 0.0), here).status)
        assertEquals(ArrivalStatus.NO_COORDINATES, LocationArrivalPolicy.check(null, here).status)
        assertNull(LocationArrivalPolicy.isAtStop(stop.copy(latitude = null), here))
    }

    // ───────────── main：缺位置单独报告 NO_LOCATION ─────────────
    @Test
    fun missingLocationIsReportedSeparately() {
        val check = LocationArrivalPolicy.check(stop, null)
        assertEquals(ArrivalStatus.NO_LOCATION, check.status)
        assertNull(LocationArrivalPolicy.isAtStop(stop, GeoPoint(Double.NaN, 120.15)))
        assertEquals(ArrivalStatus.NO_LOCATION,
            LocationArrivalPolicy.check(stop, GeoPoint(Double.NaN, 120.15)).status)
    }

    @Test
    fun legacyPointChecksAndInvalidRadiiRemainSafe() {
        val wide = stop.copy(triggerRadiusMeters = 100.0)
        assertEquals(true, LocationArrivalPolicy.isAtStop(wide, here))
        assertEquals(false, LocationArrivalPolicy.isAtStop(wide, GeoPoint(30.26, 120.15)))
        assertEquals(false, LocationArrivalPolicy.isAtStop(wide.copy(coordinateSystem = "GCJ02"), here))
        assertNull(LocationArrivalPolicy.isAtStop(wide.copy(latitude = null), here))
        assertEquals(ArrivalStatus.NO_COORDINATES,
            LocationArrivalPolicy.check(wide.copy(triggerRadiusMeters = Double.NaN), here).status)
        assertEquals(ArrivalStatus.NO_COORDINATES,
            LocationArrivalPolicy.check(wide.copy(triggerRadiusMeters = Double.POSITIVE_INFINITY), here).status)
    }
}
