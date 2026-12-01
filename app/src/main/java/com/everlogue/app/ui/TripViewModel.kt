package com.everlogue.app.ui

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everlogue.app.di.AppGraph
import everlogue.contracts.*
import java.util.UUID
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

    private fun runCommand(action: suspend (AppGraph) -> Outcome<TripSnapshot>) {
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
                    }
                    is Outcome.Failure -> error = "操作未完成（${result.code}），请重试。"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "操作失败，请重试。"
            } finally {
                if (!awaitingSnapshot) busy = false
            }
        }
    }

    fun start(theme: String) = runCommand { services ->
        when (val pack = services.scenes.loadScenePack("west_lake", 1)) {
            is Outcome.Failure -> pack
            is Outcome.Success -> {
                val stops = pack.value.stops
                val plan = RoutePlan(stops.first().placeId, stops.last().placeId, stops, 20, 45)
                services.trips.startTrip(StartTripCommand(UUID.randomUUID().toString(), pack.value.scenePackId,
                    pack.value.scenePackVersion, "painter_apprentice", theme, plan))
            }
        }
    }

    fun accept() {
        val current = trip ?: return
        val node = current.activeDialogue ?: return
        val choice = node.choices.firstOrNull() ?: return
        runCommand { it.trips.selectChoice(ChoiceCommand("choice/${node.nodeId}/${choice.choiceId}",
            current.tripId, node.nodeId, choice.choiceId)) }
    }

    fun arrive() {
        val current = trip ?: return
        val stop = current.currentStopId ?: return
        runCommand { it.trips.reportArrival(ArrivalCommand("demo/$stop", current.tripId, stop, ArrivalSource.DEMO)) }
    }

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
