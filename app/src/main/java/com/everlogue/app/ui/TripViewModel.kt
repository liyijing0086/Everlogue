package com.everlogue.app.ui

import androidx.lifecycle.ViewModel
import com.everlogue.app.demo.DemoPhase
import com.everlogue.app.demo.DemoSnapshot
import com.everlogue.app.demo.DemoTrip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class TripViewModel(private val trip: DemoTrip?) : ViewModel() {
    val snapshot: StateFlow<DemoSnapshot> = trip?.observeTrip() ?: MutableStateFlow(DemoSnapshot())
    private val _pendingTag = MutableStateFlow<String?>(null)
    val pendingTag: StateFlow<String?> = _pendingTag
    val available = trip != null

    fun openingText() = trip?.openingText().orEmpty()
    fun activeText(nodeId: String?) = nodeId?.let { trip?.nodeText(it) }.orEmpty()
    fun stopName(stopId: String?) = stopId?.let { trip?.stopName(it) }.orEmpty()
    fun startTrip() { _pendingTag.value = null; trip?.startTrip() }
    fun accept() = trip?.selectChoice("opening", "accept")
    fun reportArrival(stopId: String?) { if (stopId != null) trip?.reportArrival(stopId) }
    fun selectTag(tagId: String) { if (snapshot.value.phase == DemoPhase.FIRST_TASK) _pendingTag.value = tagId }
    fun confirmPhoto() { _pendingTag.value?.let { trip?.submitPhotoResult(it); _pendingTag.value = null } }
    fun completeDemoPlayback() = trip?.completeDemoPlayback()
    fun confirmDialect() = trip?.submitDialectResult("phrase_01")
}
