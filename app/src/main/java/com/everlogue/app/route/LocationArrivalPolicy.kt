package com.everlogue.app.route

import everlogue.contracts.Place
import kotlin.math.*

data class GeoPoint(val latitude: Double, val longitude: Double)
data class LocationFix(val point: GeoPoint, val accuracyMeters: Double, val elapsedMillis: Long)
data class ArrivalConfig(val defaultRadiusMeters: Double = 50.0, val maxAccuracyMeters: Double = 35.0,
    val maxAgeMillis: Long = 15_000, val maxSpeedMetersPerSecond: Double = 12.0,
    val confirmationMillis: Long = 2_000)

enum class ArrivalStatus { ARRIVED, TOO_FAR, NO_COORDINATES, NO_LOCATION }

data class ArrivalCheck(
    val status: ArrivalStatus,
    val distanceMeters: Double? = null,
    val radiusMeters: Double? = null,
) {
    val canConfirm: Boolean get() = status == ArrivalStatus.ARRIVED
}

/** Distances always use WGS84. Unknown coordinate systems fail closed. */
object LocationArrivalPolicy {
    private const val EARTH_METERS = 6_371_000.0

    // ─────────────── B：目标点解析（place 或 wgs84:lat,lon 字面量） ───────────────
    fun endpoint(value: String, places: Map<String, Place>): GeoPoint? {
        places[value]?.let { return wgs84(it) }
        if (!value.startsWith("wgs84:")) return null
        val parts = value.removePrefix("wgs84:").split(',')
        if (parts.size != 2) return null
        val point = GeoPoint(parts[0].toDoubleOrNull() ?: return null, parts[1].toDoubleOrNull() ?: return null)
        return point.takeIf(::valid)
    }

    fun valid(p: GeoPoint) = p.latitude.isFinite() && p.longitude.isFinite() &&
        p.latitude in -90.0..90.0 && p.longitude in -180.0..180.0

    // ─────────────── B：坐标系统一到 WGS84（GCJ02 迭代反解） ───────────────
    fun wgs84(place: Place): GeoPoint? {
        val p = GeoPoint(place.latitude ?: return null, place.longitude ?: return null)
        if (!valid(p)) return null
        return when (place.coordinateSystem) {
            "WGS84" -> p
            "GCJ02" -> {
                // Iteratively invert the forward transform at the route boundary.
                var guess = p
                repeat(8) {
                    val projected = gcj02(guess)
                    guess = GeoPoint(guess.latitude + p.latitude - projected.latitude,
                        guess.longitude + p.longitude - projected.longitude)
                }
                guess
            }
            else -> null
        }
    }

    fun gcj02(p: GeoPoint): GeoPoint {
        if (p.longitude !in 72.004..137.8347 || p.latitude !in 0.8293..55.8271) return p
        val x = p.longitude - 105; val y = p.latitude - 35
        var lat = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        lat += (20 * sin(6 * x * PI) + 20 * sin(2 * x * PI)) * 2 / 3
        lat += (20 * sin(y * PI) + 40 * sin(y / 3 * PI)) * 2 / 3
        lat += (160 * sin(y / 12 * PI) + 320 * sin(y * PI / 30)) * 2 / 3
        var lon = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        lon += (20 * sin(6 * x * PI) + 20 * sin(2 * x * PI)) * 2 / 3
        lon += (20 * sin(x * PI) + 40 * sin(x / 3 * PI)) * 2 / 3
        lon += (150 * sin(x / 12 * PI) + 300 * sin(x / 30 * PI)) * 2 / 3
        val rad = p.latitude / 180 * PI
        val magic = 1 - 0.00669342162296594323 * sin(rad).pow(2)
        return GeoPoint(p.latitude + lat * 180 / ((6378245.0 * (1 - 0.00669342162296594323)) / (magic * sqrt(magic)) * PI),
            p.longitude + lon * 180 / (6378245.0 / sqrt(magic) * cos(rad) * PI))
    }

    // ─────────────── B：两点 Haversine 距离（米） ───────────────
    fun distance(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    // ─────────────── main：place→current 距离，先做双方坐标校验 ───────────────
    fun distanceMeters(place: Place, current: GeoPoint): Double? {
        val lat = place.latitude ?: return null
        val lon = place.longitude ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        if (current.latitude !in -90.0..90.0 || current.longitude !in -180.0..180.0) return null
        val dLat = Math.toRadians(current.latitude - lat)
        val dLon = Math.toRadians(current.longitude - lon)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(current.latitude)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_METERS * asin(min(1.0, sqrt(a)))
    }

    // ─────────────── B：是否已进入某 place 的触发半径 ───────────────
    fun isAtStop(place: Place, current: GeoPoint): Boolean? {
        val target = wgs84(place) ?: return null
        val radius = place.triggerRadiusMeters ?: return null
        if (!radius.isFinite() || radius <= 0 || !valid(current)) return null
        return distance(target, current) <= radius
    }
}

/** One instance per target subscription; two stable, accurate fixes are required. */
class ArrivalFilter(private val place: Place, private val config: ArrivalConfig = ArrivalConfig()) {
    private var previous: LocationFix? = null
    private var insideSince: Long? = null
    fun accept(fix: LocationFix, nowMillis: Long): Boolean {
        if (!LocationArrivalPolicy.valid(fix.point) || !fix.accuracyMeters.isFinite() ||
            fix.accuracyMeters <= 0 || fix.accuracyMeters > config.maxAccuracyMeters ||
            nowMillis - fix.elapsedMillis !in 0..config.maxAgeMillis) { insideSince = null; return false }
        val old = previous
        if (old != null) {
            val seconds = (fix.elapsedMillis - old.elapsedMillis) / 1000.0
            if (seconds <= 0) return false
            if (LocationArrivalPolicy.distance(old.point, fix.point) >
                config.maxSpeedMetersPerSecond * seconds + old.accuracyMeters + fix.accuracyMeters) {
                insideSince = null; return false
            }
        }
        previous = fix
        val target = LocationArrivalPolicy.wgs84(place) ?: return false
        val radius = place.triggerRadiusMeters ?: config.defaultRadiusMeters
        if (!radius.isFinite() || radius <= 0 ||
            LocationArrivalPolicy.distance(target, fix.point) + fix.accuracyMeters > radius) {
            insideSince = null; return false
        }
        val since = insideSince
        if (since == null) insideSince = fix.elapsedMillis
        return since != null && fix.elapsedMillis - since >= config.confirmationMillis
    }

    fun withinRadius(distanceMeters: Double, radiusMeters: Double): Boolean =
        distanceMeters <= radiusMeters

    /**
     * Contract rule: only a Place with a positive radius and WGS84 coordinates can gate arrival.
     * The scene's `initialTriggerRadiusMeters` is a suggestion and is never used here.
     */
    fun check(place: Place?, current: GeoPoint?): ArrivalCheck {
        if (place == null) return ArrivalCheck(ArrivalStatus.NO_COORDINATES)
        val lat = place.latitude
        val lon = place.longitude
        val radius = place.triggerRadiusMeters
        if (lat == null || lon == null || radius == null || radius <= 0 ||
            place.coordinateSystem != "WGS84" ||
            lat !in -90.0..90.0 || lon !in -180.0..180.0) {
            return ArrivalCheck(ArrivalStatus.NO_COORDINATES)
        }
        if (current == null) return ArrivalCheck(ArrivalStatus.NO_LOCATION, null, radius)
        val distance = distanceMeters(place, current)
            ?: return ArrivalCheck(ArrivalStatus.NO_LOCATION, null, radius)
        val status = if (withinRadius(distance, radius)) ArrivalStatus.ARRIVED else ArrivalStatus.TOO_FAR
        return ArrivalCheck(status, distance, radius)
    }

    fun isAtStop(place: Place, current: GeoPoint): Boolean? {
        val check = check(place, current)
        return when (check.status) {
            ArrivalStatus.ARRIVED -> true
            ArrivalStatus.TOO_FAR -> false
            ArrivalStatus.NO_COORDINATES, ArrivalStatus.NO_LOCATION -> null
        }
    }
}