package com.everlogue.app.route

import com.everlogue.app.BuildConfig
import everlogue.contracts.Place

/**
 * Debug-only coordinates for simulator acceptance while the scene pack still marks both stops as
 * PENDING. Never active in Release; the UI labels these targets explicitly.
 */
object DebugArrivalTargets {
    const val TEST_RADIUS_METERS = 50.0

    private data class Target(val latitude: Double, val longitude: Double, val displayName: String)

    private val targets = mapOf(
        "liulang_wenying" to Target(30.241000, 120.149000, "柳浪闻莺"),
        "qinghefang" to Target(30.242500, 120.166000, "清河坊"),
    )

    fun placeFor(placeId: String): Place? {
        if (!BuildConfig.DEBUG) return null
        val target = targets[placeId] ?: return null
        return Place(placeId, target.displayName, target.latitude, target.longitude,
            "WGS84", TEST_RADIUS_METERS)
    }
}