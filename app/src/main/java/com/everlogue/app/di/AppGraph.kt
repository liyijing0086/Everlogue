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
    val routes: com.everlogue.app.route.DefaultRouteService, val recorder: com.everlogue.app.media.LocalRecordingController, val fallbackTrips: TripService, val cards: StoryCardDataReader, val hasOnlineModel: Boolean) {
    companion object {
        private var instance: AppGraph? = null
        @Synchronized fun demoTrip(context: Context, model: ScriptModelClient? = null): AppGraph? {
            if (!BuildConfig.DEBUG) return null
            instance?.let { return it }
            val app = context.applicationContext
            // New trips use v3; older packs remain available for restored journeys.
            fun asset(name: String) = app.assets.open("$name.json").bufferedReader().use { it.readText() }
            val scene = asset("scene")
            val scripts = listOf("old_friend", "jianghu_letter").associateWith { asset(it) }
            val store = RoomTripStore(TripDatabase.open(app))
            val photos = TripPhotoStore(app)
            photos.clearInterruptedRecording()
            fun service(client: ScriptModelClient?) = PersistedTripService(
                store, scene, scripts, mediaAssets = photos, stories = ValidatingStoryService(client, scripts))
            val trips = service(model)
            val location = AndroidLocationSource(app)
            val scenes = object : ScenePackRepository {
                override suspend fun loadScenePack(scenePackId: String, scenePackVersion: Int): Outcome<ScenePack> {
                    if (scenePackVersion !in 1..3) return Outcome.Failure(ErrorCode.NOT_FOUND)
                    val json = if (scenePackVersion < 3) app.assets.open("v$scenePackVersion/scene.json").bufferedReader().use { it.readText() } else scene
                    return FixtureScenePackRepository(json).loadScenePack(scenePackId, scenePackVersion)
                }
            }
            val routes = com.everlogue.app.route.DefaultRouteService(scenes, location::observe,
                android.os.SystemClock::elapsedRealtime)
            return AppGraph(trips, scenes,
                app.getSharedPreferences("debug-session", Context.MODE_PRIVATE), location,
                photos, routes, com.everlogue.app.media.LocalRecordingController(app, photos), service(null), trips, model != null)
                .also { instance = it }
        }
    }
}
