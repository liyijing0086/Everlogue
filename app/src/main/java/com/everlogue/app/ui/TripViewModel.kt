package com.everlogue.app.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everlogue.app.di.AppGraph
import com.everlogue.app.BuildConfig
import com.everlogue.app.media.DialectAudioCatalog
import com.everlogue.app.media.DialectPlaybackGate
import com.everlogue.app.media.CaptureDisposition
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
    var recordingFailureArmed by mutableStateOf(false)
        private set
    var cameraPending by mutableStateOf(graph?.photos?.pendingCapture() != null)
        private set
    private var dialectTripId: String? = null
    private var recordingTimer: Job? = null
    private var previewJob: Job? = null
    var currentStopPlace by mutableStateOf<Place?>(null)
        private set
    val phraseOptions get() = dialectPhrases
    val selectedPhraseId get() = dialectPhraseId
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
    val canConfirmGpsArrival get() = arrivalStatus == ArrivalStatus.ARRIVED && !busy && !locating && foreground &&
        measuredTripId == trip?.tripId && measuredStopId == trip?.currentStopId
    private var measuredStopId: String? = null
    private var measuredTripId: String? = null
    private var measurementJob: Job? = null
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
                    if (measuredTripId != it.tripId || measuredStopId != it.currentStopId) {
                        measurementJob?.cancel(); measurementJob = null
                        measuredTripId = it.tripId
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
                    if (trip?.tripId != it.tripId || trip?.currentStopId != it.currentStopId ||
                        trip?.tripStatus != it.tripStatus) pauseMedia()
                    trip = it
                    val routePack = services.scenes.loadScenePack(it.scenePackId, it.scenePackVersion)
                    if (routePack is Outcome.Success) routePlaces = routePack.value.places
                    syncLocationObservation()
                    photoAsset = services.photos.selected(it.tripId)
                    if (routePack is Outcome.Success) refreshDialect(it, routePack.value)
                    val currentStop = it.routePlan.stops.firstOrNull { stop -> stop.stopId == it.currentStopId }
                    currentStopPlace = (routePack as? Outcome.Success)?.value?.places?.firstOrNull { place -> place.placeId == currentStop?.placeId }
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
        measurementJob?.cancel(); measurementJob = null
        arrivalStatus = null; locating = false
        observedTarget = null
        arrivalJob?.cancel(); arrivalJob = null
        locationJob?.cancel(); locationJob = null
        viewModelScope.launch {
            try {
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

    fun setForeground(active: Boolean) {
        foreground = active
        if (!active) {
            measurementJob?.cancel(); measurementJob = null
            locating = false
            arrivalStatus = null
            currentLocation = null
            pauseMedia()
        }
        syncLocationObservation()
    }

    private suspend fun resolveArrivalPlace(services: AppGraph, current: TripSnapshot, stop: RouteStop): Pair<Place?, Boolean> {
        val pack = (services.scenes.loadScenePack(current.scenePackId, current.scenePackVersion)
            as? Outcome.Success)?.value ?: return null to false
        val place = pack.places.firstOrNull { it.placeId == stop.placeId }
        if (LocationArrivalPolicy.check(place, null).status != ArrivalStatus.NO_COORDINATES) return place to false
        val debug = if (BuildConfig.DEBUG) DebugArrivalTargets.placeFor(stop.placeId) else null
        return (debug ?: place) to (debug != null)
    }

    private fun publishArrival(check: ArrivalCheck, place: Place?) {
        arrivalDistanceMeters = check.distanceMeters
        arrivalRadiusMeters = check.radiusMeters
        arrivalStatus = check.status
        arrivalMessage = when (check.status) {
            ArrivalStatus.ARRIVED -> "已进入${place?.displayName}到站范围（约 ${check.distanceMeters?.roundToInt()} 米，阈值 ${check.radiusMeters?.roundToInt()} 米），可确认到站。"
            ArrivalStatus.TOO_FAR -> "距${place?.displayName}约 ${check.distanceMeters?.roundToInt()} 米，请继续靠近（≤ ${check.radiusMeters?.roundToInt()} 米）。"
            ArrivalStatus.NO_LOCATION -> "暂未取得可靠位置，请检查定位开关后重试，或手动到站。"
            ArrivalStatus.NO_COORDINATES -> "本站尚无已核实的坐标和到站半径，可使用手动或演示到站。"
        }
    }

    private suspend fun reliableFix(services: AppGraph): LocationFix? = withTimeoutOrNull(15_000) {
        services.location.observe().first { fix ->
            val age = android.os.SystemClock.elapsedRealtime() - fix.elapsedMillis
            LocationArrivalPolicy.valid(fix.point) && fix.accuracyMeters.isFinite() &&
                fix.accuracyMeters in 0.1..35.0 && age in 0..15_000
        }
    }

    /** Distance display and explicit confirmation do not enable continuous automatic arrival. */
    fun measureArrival() = checkMeasuredArrival(confirm = false)
    fun confirmGpsArrival() { if (canConfirmGpsArrival) checkMeasuredArrival(confirm = true) }

    private fun checkMeasuredArrival(confirm: Boolean) {
        val services = graph ?: return
        val current = trip ?: return
        val stop = current.routePlan.stops.singleOrNull { it.stopId == current.currentStopId } ?: return
        if (busy || locating || !foreground || current.tripStatus != TripStatus.ACTIVE ||
            current.selectedChoiceIds.isEmpty() || current.stopStates[stop.stopId] != StopStatus.PENDING) return
        locating = true
        measuredTripId = current.tripId
        measuredStopId = stop.stopId
        arrivalStatus = null
        measurementJob = viewModelScope.launch {
            try {
                val (place, debug) = resolveArrivalPlace(services, current, stop)
                arrivalPlace = place
                arrivalUsingDebugTarget = debug
                val fix = if (LocationArrivalPolicy.check(place, null).status == ArrivalStatus.NO_COORDINATES) null
                    else reliableFix(services)
                if (!foreground || pendingStart != null || trip?.tripId != current.tripId || trip?.currentStopId != stop.stopId ||
                    trip?.stopStates?.get(stop.stopId) != StopStatus.PENDING) return@launch
                currentLocation = fix
                val check = LocationArrivalPolicy.check(place, fix?.point)
                publishArrival(check, place)
                if (confirm && check.canConfirm) arrive(ArrivalSource.GPS)
            } catch (e: CancellationException) { throw e }
              catch (_: SecurityException) { locationPermissionDenied() }
              catch (_: Exception) { publishArrival(ArrivalCheck(ArrivalStatus.NO_LOCATION), arrivalPlace) }
            finally { locating = false }
        }
    }

    fun gpsArrive() {
        locationEnabled = true
        observedTarget = null
        syncLocationObservation()
    }

    fun locationPermissionDenied() {
        locationEnabled = false
        locationMessage = "未授予定位权限，可使用手动或演示到站。"
        arrivalStatus = ArrivalStatus.NO_LOCATION
        arrivalMessage = locationMessage
        syncLocationObservation()
    }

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
                            currentLocation?.let { if (android.os.SystemClock.elapsedRealtime()-it.elapsedMillis > 15_000) {
                                currentLocation = null
                                locationMessage = "位置已过期，可重试定位或手动到站。"
                            } }
                        }
                    }
                    services.location.observe().collect { fix ->
                        val age = android.os.SystemClock.elapsedRealtime() - fix.elapsedMillis
                        val old = currentLocation
                        val seconds = old?.let { (fix.elapsedMillis-it.elapsedMillis)/1000.0 }
                        val stable = old == null || (seconds != null && seconds > 0 &&
                            com.everlogue.app.route.LocationArrivalPolicy.distance(old.point, fix.point) <=
                                12*seconds + old.accuracyMeters + fix.accuracyMeters)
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

    fun selectPhoto(selected: Uri, owner: String? = trip?.tripId, discard: (String) -> Unit = {}) {
        if (owner == null || graph == null || busy || trip?.tripId != owner ||
            graph.session.getString("tripId", null) != owner) {
            discard("stale")
            return
        }
        importPhotoForTrip(owner, selected, discard = discard)
    }

    fun prepareCapture(): Uri? {
        val id = trip?.tripId ?: return null
        if (busy || cameraPending) return null
        return try { graph!!.photos.prepareCapture(id).also { cameraPending = true } }
        catch (_: Exception) { error = "相机暂不可用，可从设备选图。"; null }
    }
    fun finishCapture(success: Boolean) {
        val store = graph?.photos ?: return
        val pending = store.pendingCapture() ?: return
        val disposition = store.captureDisposition(success)
        if (disposition != CaptureDisposition.IMPORT) {
            store.clearCapture(); cameraPending = false
            error = if (disposition == CaptureDisposition.DISCARD_CANCELLED) "已取消拍照，原照片仍在使用。"
                else "相机没有返回照片，请重试或从设备选图。"
            return
        }
        viewModelScope.launch {
            while (busy) delay(50)
            importPhotoForTrip(pending.first, pending.second,
                finished = { store.clearCapture(); cameraPending = false })
        }
    }
    fun cancelPendingCapture() = finishCapture(false)

    private fun importPhotoForTrip(id: String, selected: Uri, finished: () -> Unit = {}, discard: (String) -> Unit = {}) {
        val services = graph ?: return
        if (trip?.tripId != id || services.session.getString("tripId", null) != id ||
            trip?.currentStopId != trip?.routePlan?.stops?.firstOrNull()?.stopId ||
            trip?.stopStates?.get(trip?.currentStopId) != StopStatus.IN_PROGRESS) {
            discard("stale"); finished()
            error = "行程已变化，这张照片已丢弃；原照片仍在使用。"
            return
        }
        busy = true
        error = null
        viewModelScope.launch {
            try {
                when (val imported = services.photos.importPhoto(PhotoInput(id, selected.toString()))) {
                    is Outcome.Success -> if (trip?.tripId == id) { photoAsset = imported.value; photoRevision++ }
                    is Outcome.Failure -> { discard("failed"); error = "照片登记失败（${imported.code}），原照片仍可使用。" }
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
        graph?.photos?.stopRecordingPlayback()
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
    fun selectPhrase(phraseId: String) = selectDialectPhrase(phraseId)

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

    fun submitDialect(includeRecording: Boolean = true) {
        val current = trip ?: return
        val stop = current.routePlan.stops.singleOrNull { it.stopId == current.currentStopId } ?: return
        val phraseId = dialectPhraseId ?: return
        if (recordingActive || !playbackGate.canSubmit(current.tripId, stop.stopId, phraseId)) return
        val recording = if (includeRecording) recordingAsset?.assetId else null
        runCommand(onSuccess = { pauseMedia() }) { services ->
            services.trips.submitTaskResult(TaskCommand("${stop.stopId}/$phraseId/${recording ?: "none"}", current.tripId, stop.stopId,
                stop.taskId, DialectResult(phraseId, true, recording)))
        }
    }
}
