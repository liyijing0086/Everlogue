package com.everlogue.app.media

import android.content.Context
import android.media.MediaPlayer
import com.everlogue.app.BuildConfig
import everlogue.contracts.ErrorCode
import everlogue.contracts.Outcome
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Debug sample playback. Success means the media completion listener actually fired. */
class DemoDialectPlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var generation = 0L

    suspend fun play(phraseId: String): Outcome<Unit> {
        val asset = when (phraseId) {
            "phrase_01" -> "mandarin_greeting.wav"
            "phrase_02" -> "mandarin_farewell.wav"
            else -> return Outcome.Failure(ErrorCode.INVALID_INPUT)
        }
        if (!BuildConfig.DEBUG) return Outcome.Failure(ErrorCode.INVALID_INPUT)
        return playSource { next -> context.assets.openFd(asset).use { audio ->
            next.setDataSource(audio.fileDescriptor, audio.startOffset, audio.length)
        } }
    }

    suspend fun playUri(uri: android.net.Uri): Outcome<Unit> = playSource { it.setDataSource(context, uri) }

    private suspend fun playSource(source: (MediaPlayer) -> Unit): Outcome<Unit> =
        suspendCancellableCoroutine { continuation ->
            stop()
            val next = MediaPlayer()
            val request = ++generation
            player = next
            fun finish(result: Outcome<Unit>) {
                if (player !== next || generation != request) return
                stop()
                if (continuation.isActive) continuation.resume(result)
            }
            continuation.invokeOnCancellation {
                if (player === next && generation == request) stop()
            }
            try {
                source(next)
                next.setOnCompletionListener { finish(Outcome.Success(Unit)) }
                next.setOnErrorListener { _, _, _ ->
                    finish(Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE))
                    true
                }
                next.setOnPreparedListener {
                    if (player === next && generation == request) {
                        try { it.start() }
                        catch (_: Exception) { finish(Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE)) }
                    }
                }
                next.prepareAsync()
            } catch (_: Exception) { finish(Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE)) }
        }

    fun stop() {
        generation++
        player?.let {
            player = null
            try { it.reset() } catch (_: Exception) { }
            it.release()
        }
    }
}
