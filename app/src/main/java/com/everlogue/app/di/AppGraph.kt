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
    val fallbackTrips: TripService, val cards: StoryCardDataReader, val hasOnlineModel: Boolean,
    val latestSceneVersion: Int) {
    companion object {
        private var instance: AppGraph? = null
        @Synchronized fun demoTrip(context: Context, model: ScriptModelClient? = null): AppGraph? {
            if (!BuildConfig.DEBUG) return null
            instance?.let { return it }
            val app = context.applicationContext
            fun asset(path: String) = app.assets.open(path).bufferedReader().use { it.readText() }
            val themes = listOf("old_friend", "jianghu_letter")
            // New journeys bind the v2 bundle; restored journeys keep their stored v1 bundle.
            val sceneV2 = asset("scene.json")
            val sceneV1 = asset("v1/scene.json")
            val scriptsV2 = themes.associateWith { asset("$it.json") }
            val scriptsV1 = themes.associateWith { asset("v1/$it.json") }
            val store = RoomTripStore(TripDatabase.open(app))
            val photos = TripPhotoStore(app)
            fun service(client: ScriptModelClient?, scene: String, scripts: Map<String, String>) =
                PersistedTripService(store, scene, scripts, mediaAssets = photos,
                    stories = ValidatingStoryService(client, scripts))
            val trips = service(model, sceneV2, scriptsV2)
            val scenes = VersionedScenePackRepository(mapOf(
                1 to FixtureScenePackRepository(sceneV1),
                2 to FixtureScenePackRepository(sceneV2),
            ))
            return AppGraph(trips, scenes,
                app.getSharedPreferences("debug-session", Context.MODE_PRIVATE), AndroidLocationSource(app),
                photos, service(null, sceneV2, scriptsV2), trips, model != null, 2)
                .also { instance = it }
        }
    }
}
