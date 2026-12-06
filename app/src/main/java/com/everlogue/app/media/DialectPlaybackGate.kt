package com.everlogue.app.media

import java.util.UUID

data class PlaybackRequest(val tripId: String, val stopId: String, val phraseId: String, val requestId: String)
enum class PlaybackStatus { IDLE, PLAYING, READY, FAILED }

/** Keeps a late media callback from confirming another trip, phrase, or playback attempt. */
class DialectPlaybackGate {
    var current: PlaybackRequest? = null
        private set
    var status: PlaybackStatus = PlaybackStatus.IDLE
        private set

    fun begin(tripId: String, stopId: String, phraseId: String): PlaybackRequest {
        val request = PlaybackRequest(tripId, stopId, phraseId, UUID.randomUUID().toString())
        current = request
        status = PlaybackStatus.PLAYING
        return request
    }

    fun complete(request: PlaybackRequest): Boolean {
        if (current != request || status != PlaybackStatus.PLAYING) return false
        status = PlaybackStatus.READY
        return true
    }

    fun fail(request: PlaybackRequest): Boolean {
        if (current != request || status != PlaybackStatus.PLAYING) return false
        status = PlaybackStatus.FAILED
        return true
    }

    fun canSubmit(tripId: String, stopId: String, phraseId: String): Boolean =
        status == PlaybackStatus.READY && current?.let {
            it.tripId == tripId && it.stopId == stopId && it.phraseId == phraseId
        } == true

    fun cancel() {
        current = null
        status = PlaybackStatus.IDLE
    }
}
