package com.everlogue.app.di

import android.content.Context
import android.content.SharedPreferences
import com.everlogue.app.BuildConfig
import com.everlogue.app.trip.RoomTripStore
import com.everlogue.app.trip.TripDatabase
import com.everlogue.app.route.AndroidLocationSource
import com.everlogue.app.media.TripPhotoStore
import everlogue.contracts.*
import everlogue.trip.FixtureScenePackRepository
import everlogue.trip.FixtureTaskRules
import everlogue.trip.PersistedTripService

class AppGraph private constructor(val trips: TripService, val scenes: ScenePackRepository,
    val session: SharedPreferences, val location: AndroidLocationSource, val photos: TripPhotoStore) {
    companion object {
        private var instance: AppGraph? = null
        @Synchronized fun demoTrip(context: Context): AppGraph? {
            if (!BuildConfig.DEBUG) return null
            instance?.let { return it }
            val app = context.applicationContext
            fun asset(name: String) = app.assets.open("$name.json").bufferedReader().use { it.readText() }
            val scene = asset("scene")
            val scripts = listOf("old_friend", "jianghu_letter").associateWith { asset(it) }
            val store = RoomTripStore(TripDatabase.open(app))
            val service = PersistedTripService(store, scene, scripts, FixtureTaskRules { it.startsWith("demo-photo/") }) {
                tripId, assetId -> assetId == "demo-photo/$tripId"
            }
            return AppGraph(service, FixtureScenePackRepository(scene),
                app.getSharedPreferences("debug-session", Context.MODE_PRIVATE), AndroidLocationSource(app), TripPhotoStore(app))
                .also { instance = it }
        }
    }
}
