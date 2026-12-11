package com.everlogue.app.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everlogue.app.di.AppGraph
import com.everlogue.app.media.DialectAudioCatalog
import com.everlogue.app.media.DialectPlaybackGate
import com.everlogue.app.media.TripRecorder
import com.everlogue.app.media.PlaybackStatus
import com.everlogue.app.recap.StoryCardContent
import com.everlogue.app.route.LocationFix
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import com.everlogue.app.route.ArrivalCheck
import com.everlogue.app.route.ArrivalStatus
import com.everlogue.app.route.DebugArrivalTargets
import com.everlogue.app.route.LocationArrivalPolicy
import everlogue.contracts.*
import java.util.UUID
import kotlin.math.roundToInt
import android.net.Uri
import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class TripViewModel(private val graph: AppGraph?) : ViewModel() {
    val available = graph != null
    var trip by mutableStateOf<TripSnapshot?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var photoAsset by mutableStateOf<MediaAsset?>(null)
        private set
    var photoRevision by mutableIntStateOf(0)
        private set
    var dialectPhraseId by mutableStateOf<String?>(null)
        private set
    var dialectPhrases by mutableStateOf<List<DialectPhrase>>(emptyList())
        private set
    var recordingAsset by mutableStateOf<MediaAsset?>(null)
        private set
    var recordingActive by mutableStateOf(false)
        private set
    var recordingPlaying by mutableStateOf(false)
        private set
    var recordingFailureArmed by mutableStateOf(false)
        private set
    var cameraPending by mutableStateOf(graph?.photos?.pendingCapture() != null)
        private set
    private var dialectTripId: String? = null
    private var recordingTimer: Job? = null
    private var previewJob: Job? = null
    /** The phrases the bound scene allows at the current stop, with the scene's display metadata. */
    var phraseOptions by mutableStateOf<List<DialectPhrase>>(emptyList())
        private set
    var selectedPhraseId by mutableStateOf<String?>(null)
        private set
    /** The scene Place for the current target stop; may still be PENDING (no coordinates). */
    var currentStopPlace by mutableStateOf<Place?>(null)
        private set
    var playbackStatus by mutableStateOf(PlaybackStatus.IDLE)
        private set
    var recordingAsset by mutableStateOf<MediaAsset?>(null)
        private set
    var recordingActive by mutableStateOf(false)
        private set
    var recordingPlaying by mutableStateOf(false)
        private set
    var recordingMessage by mutableStateOf<String?>(null)
        private set
    var arrivalPlace by mutableStateOf<Place?>(null)
        private set
    var arrivalDistanceMeters by mutableStateOf<Double?>(null)
        private set
    var arrivalRadiusMeters by mutableStateOf<Double?>(null)
        private set
    var arrivalStatus by mutableStateOf<ArrivalStatus?>(null)
        private set
    var arrivalUsingDebugTarget by mutableStateOf(false)
        private set
    var arrivalMessage by mutableStateOf<String?>(null)
        private set
    var locating by mutableStateOf(false)
        private set
    val canConfirmGpsArrival get() = arrivalStatus == ArrivalStatus.ARRIVED && !busy
    private var measuredStopId: String? = null
    var debugFailureArmed by mutableStateOf(false)
        private set
    var pendingStart by mutableStateOf<StartTripCommand?>(null)
        private set
    var pendingRouteNames by mutableStateOf<List<String>>(emptyList())
        private set
    var generating by mutableStateOf(false)
        private set
    var startFailed by mutableStateOf(false)
        private set
    val hasOnlineModel get() = graph?.hasOnlineModel == true
    var routePlaces by mutableStateOf<List<Place>>(emptyList())
        private set
    var currentLocation by mutableStateOf<LocationFix?>(null)
        private set
    var locationMessage by mutableStateOf("尚未启用定位，可手动到站。")
        private set
    var locationEnabled by mutableStateOf(false)
        private set
    private var locationJob: Job? = null
    private var arrivalJob: Job? = null
    private var foreground = false
    private var observedTarget: String? = null
    private var watcher: Job? = null
    private var playbackJob: Job? = null
    private var recordingJob: Job? = null
    private val recorder = TripRecorder()
    private val playbackGate = DialectPlaybackGate()

    init {
        graph?.session?.getString("tripId", null)?.let { watch(it) }
    }

    private fun watch(id: String) {
        val services = graph ?: return
        watcher?.cancel()
        busy = true
        watcher = viewModelScope.launch {
            var initial = true
            try {
                services.trips.observeTrip(id).collect {
                    if (measuredStopId != it.currentStopId) {
                        measuredStopId = it.currentStopId
                        arrivalPlace = null
                        arrivalDistanceMeters = null
                        arrivalRadiusMeters = null
                        arrivalStatus = null
                        arrivalMessage = null
                        arrivalUsingDebugTarget = false
                        locating = false
                    }
                    val playing = playbackGate.current
                    if (playing != null && (playing.tripId != it.tripId || playing.stopId != it.currentStopId ||
                            it.stopStates[playing.stopId] != StopStatus.IN_PROGRESS)) cancelDialectPlayback()
                    // main：录音中切换行程 → 取消本次录音
                    if (recordingActive && trip?.tripId != it.tripId) {
                        recorder.cancel()
                        recordingActive = false
                        recordingMessage = "录音已停止（行程已切换）。"
                    }
                    // B：行程标识 / 当前站点 / 行程状态任一变化 → 暂停媒体
                    if (trip?.tripId != it.tripId || trip?.currentStopId != it.currentStopId ||
                        trip?.tripStatus != it.tripStatus) pauseMedia()
                    trip = it
                    val routePack = services.scenes.loadScenePack(it.scenePackId, it.scenePackVersion)
                    if (routePack is Outcome.Success) routePlaces = routePack.value.places
                    syncLocationObservation()
                    photoAsset = services.photos.selected(it.tripId)
                    // B：routePack 就绪时刷新方言相关状态
                    if (routePack is Outcome.Success) refreshDialect(it, routePack.value)

                    // main：非录音态下同步"当前选中录音"
                    if (!recordingActive) recordingAsset = services.photos.selectedRecording(it.tripId)

                    // main：推导本趟终点站是否正在进行
                    val stop = it.routePlan.stops.lastOrNull()?.takeIf { candidate ->
                        candidate.stopId == it.currentStopId && it.stopStates[candidate.stopId] == StopStatus.IN_PROGRESS
                    }

                    // main：加载本趟绑定的 scene pack
                    val pack = (services.scenes.loadScenePack(it.scenePackId, it.scenePackVersion) as? Outcome.Success)?.value

                    // main：当前站点对应的 place
                    val currentStop = it.routePlan.stops.firstOrNull { candidate -> candidate.stopId == it.currentStopId }
                    currentStopPlace = currentStop?.let { candidate ->
                        pack?.places?.firstOrNull { place -> place.placeId == candidate.placeId }
                    }

                    // main：从终点站任务定义推导允许的短句集合
                    val definition = stop?.let { current ->
                        pack?.taskDefinitions?.singleOrNull { task -> task.taskId == current.taskId }
                    }
                    val allowed = definition?.allowedPhraseIds ?: emptySet()
                    val details = pack?.phraseDetails?.filter { phrase -> phrase.phraseId in allowed } ?: emptyList()
                    val options = if (details.isNotEmpty()) details
                        else allowed.map { id -> DialectPhrase(id, id, null, null, "PENDING", emptyList(), null) }
                    if (options != phraseOptions) phraseOptions = options
                    if (selectedPhraseId == null || selectedPhraseId !in allowed)
                        selectedPhraseId = options.firstOrNull()?.phraseId
                    dialectPhraseId = selectedPhraseId
                    if (initial) { busy = false; initial = false }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                busy = false
                error = "读取行程失败，可重新打开或开始新行程。"
            }
        }
    }

    private fun runCommand(onSuccess: () -> Unit = {}, onFailure: () -> Unit = {},
        onFinished: () -> Unit = {}, action: suspend (AppGraph) -> Outcome<TripSnapshot>) {
        val services = graph ?: return
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            var awaitingSnapshot = false
            try {
                when (val result = action(services)) {
                    is Outcome.Success -> {
                        if (trip?.tripId != result.value.tripId) {
                            services.session.edit().putString("tripId", result.value.tripId).apply()
                            awaitingSnapshot = true
                            watch(result.value.tripId)
                        }
                        trip = result.value
                        syncLocationObservation()
                        val playing = playbackGate.current
                        if (playing != null && (playing.tripId != result.value.tripId ||
                                playing.stopId != result.value.currentStopId)) cancelDialectPlayback()
                        photoAsset = services.photos.selected(result.value.tripId)
                        onSuccess()
                    }
                    is Outcome.Failure -> {
                        error = "操作未完成（${result.code}），请重试。"
                        onFailure()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "操作失败，请重试。"
                onFailure()
            } finally {
                if (!awaitingSnapshot) busy = false
                onFinished()
            }
        }
    }

    fun prepare(theme: String) {
        val services = graph ?: return
        if (busy) return
        busy = true
        error = null
        startFailed = false
        observedTarget = null
        arrivalJob?.cancel(); arrivalJob = null
        locationJob?.cancel(); locationJob = null
        viewModelScope.launch {
            try {
                // B：west_lake 曾硬编码为 loadScenePack("west_lake", 3)；
                // main：改为跟随 services.latestSceneVersion（服务端最新场景包版本）。
                when (val pack = services.scenes.loadScenePack("west_lake", services.latestSceneVersion)) {
                    is Outcome.Failure -> error = "路线资料不可用（${pack.code}），请重试。"
                    is Outcome.Success -> {
                        val stops = pack.value.stops
                        val planned = services.routes.planRoute(RouteRequest(pack.value.scenePackId,
                            pack.value.scenePackVersion, stops.first().placeId, stops.last().placeId))
                        val plan = (planned as? Outcome.Success)?.value ?: run {
                            error = "路线顺序无效，请检查站点配置。"; return@launch
                        }
                        routePlaces = pack.value.places
                        pendingRouteNames = stops.map { stop ->
                            pack.value.places.first { it.placeId == stop.placeId }.displayName
                        }
                        pendingStart = StartTripCommand(UUID.randomUUID().toString(), pack.value.scenePackId,
                            pack.value.scenePackVersion, "painter_apprentice", theme, plan)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "准备路线失败，请重试。"
            } finally {
                busy = false
            }
        }
    }

    fun cancelPreparation() {
        if (busy) return
        pendingStart = null
        pendingRouteNames = emptyList()
        setForeground(true)
        startFailed = false
        error = null
    }

    fun startPrepared(useBuiltIn: Boolean = false) {
        val command = pendingStart ?: return
        if (busy) return
        generating = true
        startFailed = false
        runCommand(action = { services ->
            (if (useBuiltIn) services.fallbackTrips else services.trips).startTrip(command)
        }, onSuccess = {
            pendingStart = null
            pendingRouteNames = emptyList()
            syncLocationObservation()
        }, onFailure = { startFailed = true }, onFinished = { generating = false })
    }

    fun accept() {
        val current = trip ?: return
        val node = current.activeDialogue ?: return
        val choice = node.choices.firstOrNull() ?: return
        runCommand { it.trips.selectChoice(ChoiceCommand("choice/${node.nodeId}/${choice.choiceId}",
            current.tripId, node.nodeId, choice.choiceId)) }
    }

    fun arrive(source: ArrivalSource) {
        val current = trip ?: return
        val stop = current.currentStopId ?: return
        runCommand { it.trips.reportArrival(ArrivalCommand("${source.name.lowercase()}/$stop", current.tripId, stop, source)) }
    }

// ───────────────────── B：路线端点变更 ─────────────────────
fun changeEndpoints(start: String, end: String) {
    val command = pendingStart ?: return
    if (busy) return
    busy = true
    viewModelScope.launch {
        try {
            when (val result = graph!!.routes.planRoute(RouteRequest(command.scenePackId,
                command.scenePackVersion, start, end))) {
                is Outcome.Success -> {
                    pendingStart = command.copy(tripId = UUID.randomUUID().toString(), routePlan = result.value)
                    error = null
                }
                is Outcome.Failure -> error = result.detail ?: "路线不可用，请保留必做站点顺序。"
            }
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { error = "路线服务不可用，保留原路线。" }
        finally { busy = false }
    }
}

// ───────────────────── B：前台状态 ─────────────────────
fun setForeground(active: Boolean) {
    foreground = active
    if (!active) { currentLocation = null; pauseMedia() }
    syncLocationObservation()
}

// ───────────────────── gpsArrive：main 入口 ─────────────────────
/** 当前 UI 入口：测量到站距离（不推进行程）。测量/确认两步流程见 [measureArrival] / [confirmGpsArrival]。 */
fun gpsArrive() {
    measureArrival()
}

// ───────────────────── B：旧自动观察流程（原 gpsArrive，改名保留） ─────────────────────
/** B 的旧入口：开启自动到站观察。满足条件时自动 [arrive]；与 main 的手动两步流程并存。 */
fun startArrivalObservation() {
    locationEnabled = true
    observedTarget = null
    syncLocationObservation()
}

// ───────────────────── main：解析到站位置 ─────────────────────
private suspend fun resolveArrivalPlace(services: AppGraph, current: TripSnapshot, stop: RouteStop): Pair<Place?, Boolean> {
    val pack = (services.scenes.loadScenePack(current.scenePackId, current.scenePackVersion)
        as? Outcome.Success)?.value ?: return null to false
    val place = pack.places.firstOrNull { it.placeId == stop.placeId }
    val verified = place?.takeIf {
        it.latitude != null && it.longitude != null && it.triggerRadiusMeters != null &&
            it.coordinateSystem == "WGS84"
    }
    if (verified != null) return verified to false
    val debug = DebugArrivalTargets.placeFor(stop.placeId)
    return (debug ?: place) to (debug != null)
}

// ───────────────────── main：发布到站信息 ─────────────────────
private fun publishArrival(check: ArrivalCheck, place: Place) {
    arrivalDistanceMeters = check.distanceMeters
    arrivalRadiusMeters = check.radiusMeters
    arrivalStatus = check.status
    val distance = check.distanceMeters?.roundToInt()
    val radius = check.radiusMeters?.roundToInt()
    arrivalMessage = when (check.status) {
        ArrivalStatus.ARRIVED ->
            "已进入${place.displayName}到站范围（约 $distance 米，阈值 $radius 米），可确认到站。"
        ArrivalStatus.TOO_FAR ->
            "距${place.displayName}约 $distance 米，请继续靠近（≤ $radius 米）。"
        ArrivalStatus.NO_LOCATION -> "暂时无法取得位置，请检查定位开关后重试。"
        ArrivalStatus.NO_COORDINATES -> "本站尚无已核实的 WGS84 坐标和到站半径，可使用手动或演示到站。"
    }
}

// ───────────────────── main：测量到站 ─────────────────────
/** Reads the current location and shows the distance without advancing the trip. */
fun measureArrival() {
    val services = graph ?: return
    val current = trip ?: return
    val stop = current.routePlan.stops.firstOrNull { it.stopId == current.currentStopId } ?: return
    if (busy || locating || current.stopStates[stop.stopId] != StopStatus.PENDING) return
    locating = true
    error = null
    arrivalMessage = null
    viewModelScope.launch {
        try {
            val (place, debug) = resolveArrivalPlace(services, current, stop)
            arrivalPlace = place
            arrivalUsingDebugTarget = debug
            if (place == null) {
                arrivalStatus = ArrivalStatus.NO_COORDINATES
                arrivalMessage = "本站尚无已核实的 WGS84 坐标和到站半径，可使用手动或演示到站。"
                return@launch
            }
            val point = services.location.current()
            if (trip?.currentStopId != stop.stopId) return@launch
            publishArrival(LocationArrivalPolicy.check(place, point), place)
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            arrivalStatus = ArrivalStatus.NO_LOCATION
            arrivalMessage = "定位权限不可用，可使用手动或演示到站。"
        } catch (_: Exception) {
            arrivalStatus = ArrivalStatus.NO_LOCATION
            arrivalMessage = "获取位置失败，请重试或手动到站。"
        } finally {
            locating = false
        }
    }
}

// ───────────────────── main：确认到站 ─────────────────────
/** Re-checks the current distance, then reports GPS arrival exactly once. */
fun confirmGpsArrival() {
    val services = graph ?: return
    val current = trip ?: return
    val stop = current.routePlan.stops.firstOrNull { it.stopId == current.currentStopId } ?: return
    if (busy || locating || current.stopStates[stop.stopId] != StopStatus.PENDING) return
    val place = arrivalPlace ?: return
    busy = true
    error = null
    viewModelScope.launch {
        var arrived = false
        try {
            val point = services.location.current()
            if (trip?.currentStopId != stop.stopId) return@launch
            val check = LocationArrivalPolicy.check(place, point)
            publishArrival(check, place)
            arrived = check.canConfirm
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            arrivalStatus = ArrivalStatus.NO_LOCATION
            arrivalMessage = "定位权限不可用，可使用手动或演示到站。"
        } catch (_: Exception) {
            arrivalStatus = ArrivalStatus.NO_LOCATION
            arrivalMessage = "获取位置失败，请重试或手动到站。"
        } finally {
            busy = false
        }
        if (arrived) arrive(ArrivalSource.GPS)
    }
}

// ───────────────────── 合并：定位权限拒绝（两边语句都保留） ─────────────────────
fun locationPermissionDenied() {
    // B：关闭自动观察
    locationEnabled = false
    locationMessage = "未授予定位权限，可使用手动或演示到站。"
    syncLocationObservation()
    // main：同步测量状态
    error = null
    arrivalStatus = ArrivalStatus.NO_LOCATION
    arrivalMessage = "未授予定位权限，可使用手动或演示到站。"
}

// ───────────────────── B：定位观察 ─────────────────────
private fun syncLocationObservation() {
    val current = trip
    val active = foreground && locationEnabled && pendingStart == null && current?.tripStatus == TripStatus.ACTIVE
    val key = if (active) "${current!!.tripId}/${current.currentStopId}/${current.stopStates[current.currentStopId]}/${current.selectedChoiceIds}" else null
    if (key == observedTarget) return
    observedTarget = key
    arrivalJob?.cancel(); arrivalJob = null
    locationJob?.cancel(); locationJob = null
    if (!active) return
    val services = graph ?: return
    locationJob = viewModelScope.launch {
        try {
            coroutineScope {
                val timeout = launch {
                    delay(15_000)
                    locationMessage = "暂未取得可靠位置，可继续使用手动到站。"
                }
                launch {
                    while (true) {
                        delay(2_000)
                        currentLocation?.let { if (android.os.SystemClock.elapsedRealtime() - it.elapsedMillis > 15_000) {
                            currentLocation = null
                            locationMessage = "位置已过期，可重试定位或手动到站。"
                        } }
                    }
                }
                services.location.observe().collect { fix ->
                    val age = android.os.SystemClock.elapsedRealtime() - fix.elapsedMillis
                    val old = currentLocation
                    val seconds = old?.let { (fix.elapsedMillis - it.elapsedMillis) / 1000.0 }
                    val stable = old == null || (seconds != null && seconds > 0 &&
                        com.everlogue.app.route.LocationArrivalPolicy.distance(old.point, fix.point) <=
                            12 * seconds + old.accuracyMeters + fix.accuracyMeters)
                    if (stable && com.everlogue.app.route.LocationArrivalPolicy.valid(fix.point) &&
                        fix.accuracyMeters.isFinite() && fix.accuracyMeters in 0.1..35.0 && age in 0..15_000) {
                        currentLocation = fix
                        locationMessage = "定位已启用；仅观察当前目标站。坐标待核实时请手动到站。"
                        timeout.cancel()
                    }
                }
            }
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { locationMessage = "定位服务不可用，可手动到站。" }
    }
    val stop = current.routePlan.stops.singleOrNull { it.stopId == current.currentStopId } ?: return
    if (current.stopStates[stop.stopId] != StopStatus.PENDING || current.selectedChoiceIds.isEmpty()) return
    arrivalJob = viewModelScope.launch {
        try {
            val pack = services.routes.bind(current.scenePackId, current.scenePackVersion)
            when (pack) {
                is Outcome.Success -> routePlaces = pack.value.places
                is Outcome.Failure -> {
                    locationMessage = "站点资料不可用，可使用手动到站。"
                    return@launch
                }
            }
            services.routes.observeArrivals(stop).collect { candidate ->
                while (busy) delay(100)
                if (foreground && trip?.tripId == current.tripId && trip?.currentStopId == candidate.stopId &&
                    trip?.stopStates?.get(candidate.stopId) == StopStatus.PENDING) arrive(ArrivalSource.GPS)
            }
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { locationMessage = "本站坐标待核实或定位不可用，可使用手动到站。" }
    }
}

// ───────────────────── 合并：选照片（main 签名，兼容 B 的 selectPhoto(uri) 调用） ─────────────────────
/**
 * Registers a staged photo for [owner]. The camera and the document picker both call this;
 * "stale" means the owning trip changed (or the command is busy), "failed" means the asset
 * could not be registered. Callers delete their temporary file for both reasons.
 *
 * B 的旧调用 `selectPhoto(uri)` 走默认参数 owner=trip?.tripId、discard={}，等价于 B 的
 * `if (!busy) importPhotoForTrip(id, selected)`。
 */
fun selectPhoto(selected: Uri, owner: String? = trip?.tripId, discard: (String) -> Unit = {}) {
    val services = graph
    if (owner == null || services == null || busy ||
        services.session.getString("tripId", null) != owner) {
        discard("stale")
        return
    }
    val id = owner
    importPhotoForTrip(id, selected)
}

// ───────────────────── B：拍照流程 ─────────────────────
fun prepareCapture(): Uri? {
    val id = trip?.tripId ?: return null
    if (busy || cameraPending) return null
    return try { graph!!.photos.prepareCapture(id).also { cameraPending = true } }
    catch (_: Exception) { error = "相机暂不可用，可从设备选图。"; null }
}
fun finishCapture(success: Boolean) {
    val store = graph?.photos ?: return
    val pending = store.pendingCapture() ?: return
    if (!success) {
        store.clearCapture(); cameraPending = false
        error = "拍照已取消或未获得相机访问，原照片保留。"
        return
    }
    viewModelScope.launch {
        while (busy) delay(50)
        importPhotoForTrip(pending.first, pending.second) {
            store.clearCapture(); cameraPending = false
        }
    }
}
fun cancelPendingCapture() = finishCapture(false)

// ───────────────────── B：导入照片（开头，后续实现原样保留） ─────────────────────
private fun importPhotoForTrip(id: String, selected: Uri, finished: () -> Unit = {}) {
    val services = graph ?: return
    // ... B 分支 importPhotoForTrip 的其余实现保持不变 ...
}
        busy = true
        error = null
        viewModelScope.launch {
            try {
                when (val imported = services.photos.importPhoto(PhotoInput(id, selected.toString()))) {
                    is Outcome.Success -> {
                        if (trip?.tripId == id) {
                            photoAsset = imported.value
                            photoRevision++
                        }
                    }
                    is Outcome.Failure -> {
                        discard("failed")
                        error = "照片登记失败（${imported.code}），原照片仍可使用。"
                    }
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { discard("failed"); error = "照片登记失败，原照片仍可使用。" }
            finally { busy = false; finished() }
        }
    }

    private fun refreshDialect(snapshot: TripSnapshot, pack: ScenePack) {
        val last = snapshot.routePlan.stops.lastOrNull() ?: return
        val ids = pack.taskDefinitions.singleOrNull { it.taskId == last.taskId }?.allowedPhraseIds.orEmpty()
        dialectPhrases = ids.sorted().map { id -> pack.phraseDetails.singleOrNull { it.phraseId == id }
            ?: DialectPhrase(id, "普通话开发试音", null, null, "PENDING", emptyList(), "旧版开发资源") }
        val committed = (snapshot.taskResults[last.taskId] as? DialectResult)?.phraseId
        val previous = dialectPhraseId.takeIf { dialectTripId == snapshot.tripId }
        dialectTripId = snapshot.tripId
        dialectPhraseId = listOfNotNull(committed, previous, graph?.photos?.selectedPhrase(snapshot.tripId))
            .firstOrNull { it in ids } ?: ids.sorted().firstOrNull()
        recordingAsset = dialectPhraseId?.let { graph?.photos?.recording(snapshot.tripId, it) }
    }

    fun selectDialectPhrase(phraseId: String) {
        val current = trip ?: return
        if (busy || current.tripStatus != TripStatus.ACTIVE || dialectPhrases.none { it.phraseId == phraseId } ||
            phraseId == dialectPhraseId) return
        pauseMedia()
        if (graph?.photos?.selectPhrase(current.tripId, phraseId) != true) {
            error = "短句选择未保存，请重试。"; return
        }
        dialectPhraseId = phraseId
        recordingAsset = graph.photos.recording(current.tripId, phraseId)
        error = null
    }

    fun microphoneDenied() { error = "麦克风未授权，可听完试音后不附录音完成。" }
    fun armRecordingFailure() { recordingFailureArmed = true }
    fun startRecording() {
        val services = graph ?: return
        val current = trip ?: return
        val phrase = dialectPhraseId ?: return
        if (busy || recordingActive || current.stopStates[current.currentStopId] != StopStatus.IN_PROGRESS ||
            current.currentStopId != current.routePlan.stops.lastOrNull()?.stopId) return
        stopPreview()
        if (playbackStatus == PlaybackStatus.PLAYING) cancelDialectPlayback()
        val result = if (recordingFailureArmed) Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE)
            else services.recorder.start(current.tripId, phrase) {
                recordingActive = false
                recordingTimer?.cancel()
                error = "录音中断，旧录音保留，可重录或不录音完成。"
            }
        recordingFailureArmed = false
        recordingActive = result is Outcome.Success
        error = if (recordingActive) null else "录音未开始，可重试或不附录音完成。"
        if (recordingActive) recordingTimer = viewModelScope.launch { delay(60_000); stopRecording() }
    }

    fun stopRecording() {
        val services = graph ?: return
        if (!recordingActive || busy) return
        recordingTimer?.cancel(); recordingTimer = null
        val result = services.recorder.stop()
        recordingActive = false
        if (result !is Outcome.Success) { error = "录音保存失败，旧录音保留，可重录或不录音完成。"; return }
        val draft = result.value
        busy = true
        viewModelScope.launch {
            try {
                when (val saved = services.photos.saveRecording(RecordingInput(draft.tripId, draft.source.toString()))) {
                    is Outcome.Success -> {
                        if (services.photos.bindRecording(draft.tripId, draft.phraseId, saved.value)) {
                            if (trip?.tripId == draft.tripId && dialectPhraseId == draft.phraseId) recordingAsset = saved.value
                            error = null
                        } else error = "录音登记未完成，旧录音保留。"
                    }
                    is Outcome.Failure -> error = "录音无有效音频或登记失败，旧录音保留，可不录音完成。"
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { error = "录音登记失败，旧录音保留。" }
            finally { services.photos.clearInterruptedRecording(); busy = false }
        }
    }

    fun cancelRecording() {
        graph?.recorder?.cancel()
        recordingTimer?.cancel(); recordingTimer = null
        recordingActive = false
    }
    private fun stopPreview() {
        previewJob?.cancel(); previewJob = null; recordingPlaying = false
    }
    fun previewRecording() {
        val current = trip ?: return
        val asset = recordingAsset ?: return
        if (busy || recordingActive) return
        if (recordingPlaying) { stopPreview(); return }
        if (playbackStatus == PlaybackStatus.PLAYING) cancelDialectPlayback()
        recordingPlaying = true
        previewJob = viewModelScope.launch {
            try {
                if (graph?.photos?.previewRecording(asset.assetId, current.tripId) !is Outcome.Success)
                    error = "录音无法试听，可删除后重录或不录音完成。"
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { error = "录音试听失败，请重试。" }
            finally { recordingPlaying = false }
        }
    }
    fun deleteRecording() {
        val current = trip ?: return
        val phrase = dialectPhraseId ?: return
        if (busy || recordingActive) return
        stopPreview()
        when (graph?.photos?.deleteRecording(current.tripId, phrase)) {
            is Outcome.Success -> { recordingAsset = null; error = null }
            else -> error = "录音删除未完成，请重试。"
        }
    }
    fun setRecordingConsent(allowed: Boolean) {
        val asset = recordingAsset ?: return
        if (busy || asset.tripId != trip?.tripId) return
        busy = true
        viewModelScope.launch {
            try {
                when (graph?.photos?.setCardConsent(asset.assetId, allowed)) {
                    is Outcome.Success -> recordingAsset = asset.copy(allowStoryCardUse = allowed)
                    else -> error = "录音用途授权未保存，请重试。"
                }
            } finally { busy = false }
        }
    }
        }
    }
    fun pauseMedia() { cancelDialectPlayback(); cancelRecording(); stopPreview() }

    suspend fun decodeSelectedPhoto(tripId: String): Bitmap? = graph?.photos?.decodeSelected(tripId)

    suspend fun decodeCardPhoto(tripId: String, assetId: String): Bitmap? =
        graph?.photos?.decodeForCard(tripId, assetId)

    /** B owns completed-trip data; A resolves the currently permitted photo for rendering. */
    suspend fun loadStoryCard(tripId: String): Pair<StoryCardContent, Bitmap?>? {
        val services = graph ?: return null
        val data = (services.cards.readStoryCardData(tripId) as? Outcome.Success)?.value ?: return null
        if (data.tripId != tripId) return null
        return StoryCardContent.fromData(data, (trip?.takeIf { it.tripId == tripId }?.scenePackVersion ?: 0) >= 2) to services.photos.decodeForCard(tripId, data.photoAssetId)
    }

    suspend fun legacyPhotoReadable(tripId: String, assetId: String): Boolean =
        graph?.photos?.legacyReadable(tripId, assetId) == true

    fun setCardConsent(allowed: Boolean) {
        val services = graph ?: return
        val asset = photoAsset ?: return
        if (busy || asset.tripId != trip?.tripId) return
        busy = true
        viewModelScope.launch {
            try {
                when (val updated = services.photos.setCardConsent(asset.assetId, allowed)) {
                    is Outcome.Success -> {
                        photoAsset = asset.copy(allowStoryCardUse = allowed)
                        photoRevision++
                        error = null
                    }
                    is Outcome.Failure -> error = "照片用途授权未保存（${updated.code}），请重试。"
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { error = "照片用途授权未保存，请重试。" }
            finally { busy = false }
        }
    }

    fun submitPhoto(tag: String) {
        val current = trip ?: return
        val asset = photoAsset ?: return
        val stop = current.routePlan.stops.singleOrNull { it.stopId == current.currentStopId } ?: return
        if (asset.tripId != current.tripId) return
        runCommand { services ->
            when (val found = services.photos.findReadableAsset(asset.assetId)) {
                is Outcome.Failure -> found
                is Outcome.Success -> services.trips.submitTaskResult(TaskCommand(
                    "${stop.stopId}/$tag/${asset.assetId}", current.tripId, stop.stopId, stop.taskId,
                    PhotoResult(asset.assetId, tag)))
            }
        }
    }

    fun playDialectSample() {
        val services = graph ?: return
        val current = trip ?: return
        val phraseId = selectedPhraseId ?: return
        if (!DialectAudioCatalog.hasAudio(phraseId)) return
        val stop = current.routePlan.stops.lastOrNull() ?: return
        if (busy || current.currentStopId != stop.stopId ||
            current.stopStates[stop.stopId] != StopStatus.IN_PROGRESS || playbackStatus == PlaybackStatus.PLAYING ||
            playbackStatus == PlaybackStatus.READY) return
        if (recordingActive) return
        stopPreview()
        val injectFailure = debugFailureArmed
        cancelDialectPlayback()
        if (injectFailure) services.photos.failNextPlaybackForDebug()
        val request = playbackGate.begin(current.tripId, stop.stopId, phraseId)
        playbackStatus = PlaybackStatus.PLAYING
        debugFailureArmed = false
        playbackJob = viewModelScope.launch {
            try {
                val result = services.photos.playDialectSample(phraseId)
                if (trip?.tripId != request.tripId || trip?.currentStopId != request.stopId ||
                    selectedPhraseId != request.phraseId) return@launch
                when (result) {
                    is Outcome.Success -> if (playbackGate.complete(request)) playbackStatus = PlaybackStatus.READY
                    is Outcome.Failure -> if (playbackGate.fail(request)) playbackStatus = PlaybackStatus.FAILED
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) {
                if (playbackGate.fail(request)) playbackStatus = PlaybackStatus.FAILED
            }
        }
    }

    /** Switching phrases invalidates the previous playback, including any late completion callback. */
    fun selectPhrase(phraseId: String) {
        if (phraseId == selectedPhraseId) return
        if (phraseOptions.none { it.phraseId == phraseId }) return
        cancelDialectPlayback()
        selectedPhraseId = phraseId
        dialectPhraseId = phraseId
        error = null
    }

    fun cancelDialectPlayback() {
        playbackGate.cancel()
        playbackJob?.cancel()
        playbackJob = null
        playbackStatus = PlaybackStatus.IDLE
        debugFailureArmed = false
        graph?.photos?.clearDebugPlaybackFailure()
    }

    fun armDebugPlaybackFailure() {
        if (playbackStatus == PlaybackStatus.PLAYING || playbackStatus == PlaybackStatus.READY) return
        graph?.photos?.failNextPlaybackForDebug()
        debugFailureArmed = true
    }

// ───────────── submitDialect：合并 B 与 main ─────────────
fun submitDialect(includeRecording: Boolean = true) {
    val current = trip ?: return
    val stop = current.routePlan.stops.singleOrNull { it.stopId == current.currentStopId } ?: return
    // main 优先 selectedPhraseId；B 的 UI 通过 selectDialectPhrase 也会同步 selectedPhraseId（见下方说明）
    val phraseId = selectedPhraseId ?: dialectPhraseId ?: return
    // B：录音进行中禁止提交；main：检查 playbackGate
    if (recordingActive || !playbackGate.canSubmit(current.tripId, stop.stopId, phraseId)) return
    // B：includeRecording 控制是否附带；main：带 tripId 校验
    val recording = if (includeRecording)
        recordingAsset?.takeIf { it.tripId == current.tripId }?.assetId else null
    // main 的 key 为基础；B 的"不录音"提交加 /none 后缀以区分
    val key = "${stop.stopId}/$phraseId" + if (!includeRecording) "/none" else ""
    runCommand(onSuccess = { pauseMedia(); cancelDialectPlayback() }) { services ->
        services.trips.submitTaskResult(TaskCommand(key, current.tripId, stop.stopId,
            stop.taskId, DialectResult(phraseId, true, recording)))
    }
}

// ───────────── 录音开始：main 版（当前实现） ─────────────
/** Optional visitor recording; it never replaces the dialect demonstration playback gate. */
fun startRecording() {
    val services = graph ?: return
    val current = trip ?: return
    val stop = current.routePlan.stops.lastOrNull() ?: return
    if (recordingActive || busy) return
    if (current.currentStopId != stop.stopId || current.stopStates[stop.stopId] != StopStatus.IN_PROGRESS) return
    val file = services.photos.newRecordingFile()
    if (!recorder.start(file)) {
        recordingMessage = "无法开始录音，可跳过并继续完成任务。"
        return
    }
    recordingActive = true
    recordingMessage = null
}

// ───────────── 录音开始：B 版（改名保留） ─────────────
/** B 的按 phrase 录音入口；依赖 services.recorder.start(tripId, phrase) 与 60 秒自动停止。 */
fun startPhraseRecording() {
    val services = graph ?: return
    val current = trip ?: return
    val phrase = dialectPhraseId ?: return
    if (busy || recordingActive || current.stopStates[current.currentStopId] != StopStatus.IN_PROGRESS ||
        current.currentStopId != current.routePlan.stops.lastOrNull()?.stopId) return
    stopPreview()
    if (playbackStatus == PlaybackStatus.PLAYING) cancelDialectPlayback()
    val result = if (recordingFailureArmed) Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE)
        else services.recorder.start(current.tripId, phrase) {
            recordingActive = false
            recordingTimer?.cancel()
            error = "录音中断，旧录音保留，可重录或不录音完成。"
        }
    recordingFailureArmed = false
    recordingActive = result is Outcome.Success
    error = if (recordingActive) null else "录音未开始，可重试或不附录音完成。"
    if (recordingActive) recordingTimer = viewModelScope.launch { delay(60_000); stopPhraseRecording() }
}

// ───────────── 录音停止：main 版（当前实现） ─────────────
fun stopRecording() {
    val services = graph ?: return
    if (!recordingActive) return
    recordingActive = false
    val file = recorder.stop()
    if (file == null) {
        recordingMessage = "没有录到有效音频，可重试或跳过。"
        return
    }
    val tripId = trip?.tripId ?: run { file.delete(); return }
    recordingMessage = "正在保存录音…"
    viewModelScope.launch {
        try {
            when (val saved = services.photos.saveRecording(
                RecordingInput(tripId, services.photos.recordingUri(file).toString()))) {
                is Outcome.Success -> {
                    recordingAsset = saved.value
                    recordingMessage = "已保存本趟录音（可选）。"
                }
                is Outcome.Failure -> {
                    file.delete()
                    recordingMessage = "录音保存失败（${saved.code}），可跳过。"
                }
            }
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) {
            file.delete()
            recordingMessage = "录音保存失败，可跳过。"
        }
    }
}

// ───────────── 录音停止：B 版（改名保留） ─────────────
/** B 的录音停止：保存后 bindRecording 绑定到 phrase，并清理中断草稿。 */
fun stopPhraseRecording() {
    val services = graph ?: return
    if (!recordingActive || busy) return
    recordingTimer?.cancel(); recordingTimer = null
    val result = services.recorder.stop()
    recordingActive = false
    if (result !is Outcome.Success) { error = "录音保存失败，旧录音保留，可重录或不录音完成。"; return }
    val draft = result.value
    busy = true
    viewModelScope.launch {
        try {
            when (val saved = services.photos.saveRecording(RecordingInput(draft.tripId, draft.source.toString()))) {
                is Outcome.Success -> {
                    if (services.photos.bindRecording(draft.tripId, draft.phraseId, saved.value)) {
                        if (trip?.tripId == draft.tripId && dialectPhraseId == draft.phraseId) recordingAsset = saved.value
                        error = null
                    } else error = "录音登记未完成，旧录音保留。"
                }
                is Outcome.Failure -> error = "录音无有效音频或登记失败，旧录音保留，可不录音完成。"
            }
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { error = "录音登记失败，旧录音保留。" }
        finally { services.photos.clearInterruptedRecording(); busy = false }
    }
}

// ───────────── 录音取消：main 版 ─────────────
fun cancelRecording() {
    recorder.cancel()
    recordingActive = false
    recordingMessage = "已取消本次录音。"
}

// ───────────── 录音取消：B 版（改名保留） ─────────────
fun cancelPhraseRecording() {
    graph?.recorder?.cancel()
    recordingTimer?.cancel(); recordingTimer = null
    recordingActive = false
}

// ───────────── main：删除本趟录音 ─────────────
fun discardRecording() {
    val current = trip ?: return
    recordingAsset?.let { graph?.photos?.clearSelectedRecording(current.tripId) }
    recordingAsset = null
    recordingMessage = "已删除本趟录音。"
}

// ───────────── main：回听录音 ─────────────
fun playRecording() {
    val services = graph ?: return
    val asset = recordingAsset ?: return
    if (recordingPlaying) return
    recordingPlaying = true
    recordingMessage = null
    recordingJob?.cancel()
    recordingJob = viewModelScope.launch {
        try {
            val result = services.photos.playRecording(asset.assetId)
            if (result is Outcome.Failure) recordingMessage = "回听失败（${result.code}）。"
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) { recordingMessage = "回听失败。" }
          finally { recordingPlaying = false }
    }
}

fun stopRecordingPlayback() {
    graph?.photos?.stopRecordingPlayback()
    recordingJob?.cancel()
    recordingJob = null
    recordingPlaying = false
}

/** Stops the recorder and any playback when the page leaves; saved recordings stay registered. */
fun onPageInactive() {
    cancelDialectPlayback()
    if (recordingActive) {
        recorder.cancel()
        recordingActive = false
        recordingMessage = "录音已停止（未保存）。"
    }
    stopRecordingPlayback()
}
        }
    }
}
