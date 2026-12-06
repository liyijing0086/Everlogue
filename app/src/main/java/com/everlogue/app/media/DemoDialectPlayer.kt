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
        if (!BuildConfig.DEBUG || phraseId != "phrase_01") return Outcome.Failure(ErrorCode.INVALID_INPUT)
        return suspendCancellableCoroutine { continuation ->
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
                context.assets.openFd("demo_dialect_tone.wav").use { audio ->
                    next.setDataSource(audio.fileDescriptor, audio.startOffset, audio.length)
                }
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
