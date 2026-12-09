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
import everlogue.trip.PersistedTripService
import everlogue.trip.ScriptModelClient
import everlogue.trip.ValidatingStoryService

class AppGraph private constructor(val trips: TripService, val scenes: ScenePackRepository,
    val session: SharedPreferences, val location: AndroidLocationSource, val photos: TripPhotoStore,
    val fallbackTrips: TripService, val cards: StoryCardDataReader, val hasOnlineModel: Boolean) {
    companion object {
        private var instance: AppGraph? = null
        @Synchronized fun demoTrip(context: Context, model: ScriptModelClient? = null): AppGraph? {
            if (!BuildConfig.DEBUG) return null
            instance?.let { return it }
            val app = context.applicationContext
            // The current page/player supports one phrase. A switches this bundle after adding the two-option UI.
            fun asset(name: String) = app.assets.open("v1/$name.json").bufferedReader().use { it.readText() }
            val scene = asset("scene")
            val scripts = listOf("old_friend", "jianghu_letter").associateWith { asset(it) }
            val store = RoomTripStore(TripDatabase.open(app))
            val photos = TripPhotoStore(app)
            fun service(client: ScriptModelClient?) = PersistedTripService(
                store, scene, scripts, mediaAssets = photos, stories = ValidatingStoryService(client, scripts))
            val trips = service(model)
            return AppGraph(trips, FixtureScenePackRepository(scene),
                app.getSharedPreferences("debug-session", Context.MODE_PRIVATE), AndroidLocationSource(app),
                photos, service(null), trips, model != null)
                .also { instance = it }
        }
    }
}
