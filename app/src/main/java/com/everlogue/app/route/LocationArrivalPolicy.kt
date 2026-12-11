package com.everlogue.app.route

import everlogue.contracts.Place
import kotlin.math.*

data class GeoPoint(val latitude: Double, val longitude: Double)

enum class ArrivalStatus { ARRIVED, TOO_FAR, NO_COORDINATES, NO_LOCATION }

data class ArrivalCheck(
    val status: ArrivalStatus,
    val distanceMeters: Double? = null,
    val radiusMeters: Double? = null,
) {
    val canConfirm: Boolean get() = status == ArrivalStatus.ARRIVED
}

/** Android locations use WGS84. Coordinate conversion belongs at the route boundary. */
object LocationArrivalPolicy {
    private const val EARTH_METERS = 6_371_000.0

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