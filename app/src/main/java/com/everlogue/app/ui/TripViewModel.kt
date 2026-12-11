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
                    if (recordingActive && trip?.tripId != it.tripId) {
                        recorder.cancel()
                        recordingActive = false
                        recordingMessage = "录音已停止（行程已切换）。"
                    }
                    trip = it
                    photoAsset = services.photos.selected(it.tripId)
                    if (!recordingActive) recordingAsset = services.photos.selectedRecording(it.tripId)
                    val stop = it.routePlan.stops.lastOrNull()?.takeIf { candidate ->
                        candidate.stopId == it.currentStopId && it.stopStates[candidate.stopId] == StopStatus.IN_PROGRESS
                    }
                    val pack = (services.scenes.loadScenePack(it.scenePackId, it.scenePackVersion) as? Outcome.Success)?.value
                    val currentStop = it.routePlan.stops.firstOrNull { candidate -> candidate.stopId == it.currentStopId }
                    currentStopPlace = currentStop?.let { candidate ->
                        pack?.places?.firstOrNull { place -> place.placeId == candidate.placeId }
                    }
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
        viewModelScope.launch {
            try {
                when (val pack = services.scenes.loadScenePack("west_lake", services.latestSceneVersion)) {
                    is Outcome.Failure -> error = "路线资料不可用（${pack.code}），请重试。"
                    is Outcome.Success -> {
                        val stops = pack.value.stops
                        val plan = RoutePlan(stops.first().placeId, stops.last().placeId, stops, 20, 45)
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

    fun gpsArrive() {
        measureArrival()
    }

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

    fun locationPermissionDenied() {
        error = null
        arrivalStatus = ArrivalStatus.NO_LOCATION
        arrivalMessage = "未授予定位权限，可使用手动或演示到站。"
    }

    /**
     * Registers a staged photo for [owner]. The camera and the document picker both call this;
     * "stale" means the owning trip changed (or the command is busy), "failed" means the asset
     * could not be registered. Callers delete their temporary file for both reasons.
     */
    fun selectPhoto(selected: Uri, owner: String? = trip?.tripId, discard: (String) -> Unit = {}) {
        val services = graph
        if (owner == null || services == null || busy ||
            services.session.getString("tripId", null) != owner) {
            discard("stale")
            return
        }
        val id = owner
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
            finally { busy = false }
        }
    }

    suspend fun decodeSelectedPhoto(tripId: String): Bitmap? = graph?.photos?.decodeSelected(tripId)

    suspend fun decodeCardPhoto(tripId: String, assetId: String): Bitmap? =
        graph?.photos?.decodeForCard(tripId, assetId)

    /** B owns completed-trip data; A resolves the currently permitted photo for rendering. */
    suspend fun loadStoryCard(tripId: String): Pair<StoryCardContent, Bitmap?>? {
        val services = graph ?: return null
        val data = (services.cards.readStoryCardData(tripId) as? Outcome.Success)?.value ?: return null
        if (data.tripId != tripId) return null
        return StoryCardContent.fromData(data) to services.photos.decodeForCard(tripId, data.photoAssetId)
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

    fun cancelRecording() {
        recorder.cancel()
        recordingActive = false
        recordingMessage = "已取消本次录音。"
    }

    fun discardRecording() {
        val current = trip ?: return
        recordingAsset?.let { graph?.photos?.clearSelectedRecording(current.tripId) }
        recordingAsset = null
        recordingMessage = "已删除本趟录音。"
    }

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

    fun submitDialect() {
        val current = trip ?: return
        val stop = current.routePlan.stops.singleOrNull { it.stopId == current.currentStopId } ?: return
        val phraseId = selectedPhraseId ?: return
        if (!playbackGate.canSubmit(current.tripId, stop.stopId, phraseId)) return
        val recordingId = recordingAsset?.takeIf { it.tripId == current.tripId }?.assetId
        runCommand(onSuccess = { cancelDialectPlayback() }) {
            it.trips.submitTaskResult(TaskCommand("${stop.stopId}/$phraseId", current.tripId, stop.stopId,
                stop.taskId, DialectResult(phraseId, true, recordingId)))
        }
    }
}
