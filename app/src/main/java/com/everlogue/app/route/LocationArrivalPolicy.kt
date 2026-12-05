package com.everlogue.app.route

import everlogue.contracts.Place
import kotlin.math.*

data class GeoPoint(val latitude: Double, val longitude: Double)

/** Android locations use WGS84. Coordinate conversion belongs at the route boundary. */
object LocationArrivalPolicy {
    fun isAtStop(place: Place, current: GeoPoint): Boolean? {
        val lat = place.latitude ?: return null
        val lon = place.longitude ?: return null
        val radius = place.triggerRadiusMeters ?: return null
        if (place.coordinateSystem != "WGS84" || radius <= 0) return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val earthMeters = 6_371_000.0
        val dLat = Math.toRadians(current.latitude - lat)
        val dLon = Math.toRadians(current.longitude - lon)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat)) * cos(Math.toRadians(current.latitude)) * sin(dLon / 2).pow(2)
        return 2 * earthMeters * asin(min(1.0, sqrt(a))) <= radius
    }
}
