package com.everlogue.app.route

import everlogue.contracts.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationArrivalPolicyTest {
class LocationArrivalPolicyTest {

    // ───────────── main：类级夹具（半径 50 米，供 main 的四个测试使用） ─────────────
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

    // ───────────── main：只有合法 WGS84 place 才能作为到站门控 ─────────────
    @Test
    fun onlyValidWgs84PlacesCanGateArrival() {
        assertEquals(ArrivalStatus.NO_COORDINATES,
            LocationArrivalPolicy.check(stop.copy(coordinateSystem = "GCJ02"), here).status)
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

    // ───────────── B：100 米半径内的合法 WGS84 点才可触发（原样保留） ─────────────
    @Test fun onlyValidWgs84PointsInsideRadiusCanTrigger() {
        // 注：此处的局部 `stop` 遮蔽了类级字段（半径 100m），是 B 原语句，故意保留。
        val stop = Place("stop", "站点", 30.25, 120.15, "WGS84", 100.0)
        assertEquals(true, LocationArrivalPolicy.isAtStop(stop, GeoPoint(30.25, 120.15)))
        assertEquals(false, LocationArrivalPolicy.isAtStop(stop, GeoPoint(30.26, 120.15)))
        assertEquals(false, LocationArrivalPolicy.isAtStop(stop.copy(coordinateSystem = "GCJ02"), GeoPoint(30.25, 120.15)))
        assertNull(LocationArrivalPolicy.isAtStop(stop.copy(latitude = null), GeoPoint(30.25, 120.15)))
    }
}