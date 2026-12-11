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

    val routes: com.everlogue.app.route.DefaultRouteService, 
    val recorder: com.everlogue.app.media.LocalRecordingController, 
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

// 新版 journeys 绑定当前 bundle；restored journeys 保留各自存储的旧 bundle。
val scene = asset("scene.json")            // 当前 scene.json（B 视为 v3，main 视为 v2）
val sceneV2 = scene
val sceneV1 = asset("v1/scene.json")

val scripts = themes.associateWith { asset("$it.json") }
val scriptsV2 = scripts
val scriptsV1 = themes.associateWith { asset("v1/$it.json") }

val store = RoomTripStore(TripDatabase.open(app))
val photos = TripPhotoStore(app)
photos.clearInterruptedRecording()

fun service(
    client: ScriptModelClient?,
    sceneJson: String = sceneV2,
    scriptsJson: Map<String, String> = scriptsV2,
) = PersistedTripService(store, sceneJson, scriptsJson, mediaAssets = photos,
        stories = ValidatingStoryService(client, scriptsJson))

val trips = service(model)

val location = AndroidLocationSource(app)
val scenes = VersionedScenePackRepository(mapOf(
    1 to FixtureScenePackRepository(sceneV1),   // v1/scene.json
    2 to FixtureScenePackRepository(sceneV2),   // scene.json
    3 to FixtureScenePackRepository(scene),     // scene.json（B 的 v3 = 当前）
))
val routes = com.everlogue.app.route.DefaultRouteService(
    scenes, location::observe, android.os.SystemClock::elapsedRealtime)

return AppGraph(
    trips = trips,
    scenes = scenes,
    sessionPrefs = app.getSharedPreferences("debug-session", Context.MODE_PRIVATE),
    location = location,
    photos = photos,
    routes = routes,
    recordingController = com.everlogue.app.media.LocalRecordingController(app, photos),
    fallbackService = service(null, sceneV2, scriptsV2),
    tripsForRoutes = trips,                    // B 侧第 9 个位置参数
    modelEnabled = model != null,
    schemaVersion = 2,                         // main 侧独有的末尾版本号
)
                .also { instance = it }
        }
    }
}
