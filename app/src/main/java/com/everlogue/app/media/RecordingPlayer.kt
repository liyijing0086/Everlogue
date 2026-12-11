package com.everlogue.app.media

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import everlogue.contracts.ErrorCode
import everlogue.contracts.Outcome
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Plays back the visitor's own recording; it is not the dialect demonstration tone. */
class RecordingPlayer {
    private var player: MediaPlayer? = null
    private var generation = 0L

    suspend fun play(context: Context, uri: Uri): Outcome<Unit> = suspendCancellableCoroutine { continuation ->
        stop()
        val next = MediaPlayer()
        val request = ++generation
        player = next
        fun finish(result: Outcome<Unit>) {
            if (player !== next || generation != request) return
            stop()
            if (continuation.isActive) continuation.resume(result)
        }
        continuation.invokeOnCancellation { if (player === next) stop() }
        try {
            next.setDataSource(context, uri)
            next.setOnCompletionListener { finish(Outcome.Success(Unit)) }
            next.setOnErrorListener { _, _, _ ->
                finish(Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE)); true
            }
            next.setOnPreparedListener { prepared ->
                if (player === next && generation == request) {
                    try { prepared.start() } catch (_: Exception) {
                        finish(Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE))
                    }
                }
            }
            next.prepareAsync()
        } catch (_: Exception) {
            finish(Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE))
        }
    }

    fun stop() {
        generation++
        player?.let {
            player = null
            runCatching { it.reset() }
            runCatching { it.release() }
        }
    }
}