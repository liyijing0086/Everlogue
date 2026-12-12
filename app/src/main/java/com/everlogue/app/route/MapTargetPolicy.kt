package com.everlogue.app.route

import everlogue.contracts.Place

/** Resolves what the external map should show for the current stop. */
data class MapTarget(
    val placeName: String,
    val latitude: Double?,
    val longitude: Double?,
    val precise: Boolean,
) {
    val actionLabel: String get() = if (precise) "在地图中查看" else "在地图中搜索站名"
}

object MapTargetPolicy {
    /**
     * Only a VERIFIED WGS84 point may open as an exact map target. PENDING or non-WGS84 places fall
     * back to a place-name search ("杭州 + 站名") so no fabricated coordinate is shown.
     */
    fun resolve(placeName: String, place: Place?): MapTarget {
        val latitude = place?.latitude
        val longitude = place?.longitude
        val precise = latitude != null && longitude != null &&
            place.coordinateSystem == "WGS84" &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
        return if (precise) MapTarget(placeName, latitude, longitude, true)
        else MapTarget(placeName, null, null, false)
    }
}