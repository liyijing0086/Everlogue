package com.everlogue.app.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everlogue.app.di.AppGraph
import com.everlogue.app.route.LocationArrivalPolicy
import everlogue.contracts.*
import java.util.UUID
import android.net.Uri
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
    var photoUri by mutableStateOf<Uri?>(null)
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
                    trip = it
                    photoUri = services.photos.uri(it.tripId)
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
                        photoUri = services.photos.uri(result.value.tripId)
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
                when (val pack = services.scenes.loadScenePack("west_lake", 1)) {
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
        val services = graph ?: return
        val current = trip ?: return
        val stop = current.routePlan.stops.firstOrNull { it.stopId == current.currentStopId } ?: return
        if (busy || current.stopStates[stop.stopId] != StopStatus.PENDING) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                val pack = when (val result = services.scenes.loadScenePack(current.scenePackId, current.scenePackVersion)) {
                    is Outcome.Success -> result.value
                    is Outcome.Failure -> { error = "站点资料不可用（${result.code}）"; return@launch }
                }
                val place = pack.places.firstOrNull { it.placeId == stop.placeId }
                if (place == null || place.latitude == null || place.longitude == null ||
                    place.triggerRadiusMeters == null || place.coordinateSystem != "WGS84") {
                    error = "本站尚无已核实的 WGS84 坐标和到站半径，可使用手动或演示到站。"
                    return@launch
                }
                val point = services.location.current()
                if (point == null) {
                    error = "暂时无法取得位置，请检查定位开关后重试。"
                    return@launch
                }
                if (LocationArrivalPolicy.isAtStop(place, point) != true) {
                    error = "当前位置尚未进入 $stop 的到站范围。"
                    return@launch
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                error = "定位权限不可用，可使用手动到站。"
                return@launch
            } catch (_: Exception) {
                error = "获取位置失败，请重试或手动到站。"
                return@launch
            } finally {
                busy = false
            }
            arrive(ArrivalSource.GPS)
        }
    }

    fun locationPermissionDenied() {
        error = "未授予定位权限，可使用手动或演示到站。"
    }

    fun selectPhoto(selected: Uri) {
        val services = graph ?: return
        val id = trip?.tripId ?: return
        if (services.photos.select(id, selected)) {
            photoUri = selected
            error = null
        } else error = "无法读取这张照片，请重选；仍可跳过照片继续。"
    }

    fun decodePhoto(tripId: String) = graph?.photos?.decode(tripId)

    fun submit(result: TaskResult) {
        val current = trip ?: return
        val stop = current.routePlan.stops.singleOrNull { it.stopId == current.currentStopId } ?: return
        val key = when (result) {
            is PhotoResult -> result.sceneryTagId
            is DialectResult -> result.phraseId
        }
        runCommand { it.trips.submitTaskResult(TaskCommand("${stop.stopId}/$key", current.tripId, stop.stopId, stop.taskId, result)) }
    }
}
