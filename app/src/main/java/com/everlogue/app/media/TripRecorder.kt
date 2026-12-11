package com.everlogue.app.media

import android.media.MediaRecorder
import java.io.File

/**
 * Visitor recording is a separate media path from the dialect demonstration tone. It is optional:
 * a failed or cancelled recording never blocks the dialect task.
 */
class TripRecorder {
    private var recorder: MediaRecorder? = null
    private var output: File? = null

    fun start(file: File): Boolean {
        cancel()
        file.parentFile?.mkdirs()
        val next = MediaRecorder()
        return try {
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setOutputFile(file.absolutePath)
            next.prepare()
            next.start()
            recorder = next
            output = file
            true
        } catch (_: Exception) {
            runCatching { next.release() }
            file.delete()
            false
        }
    }

    /** Returns the written file only when the recorder stopped cleanly and wrote bytes. */
    fun stop(): File? {
        val current = recorder ?: return null
        val file = output
        recorder = null
        output = null
        return try {
            current.stop()
            current.release()
            file?.takeIf { it.isFile && it.length() > 0 }
        } catch (_: Exception) {
            runCatching { current.release() }
            file?.delete()
            null
        }
    }

    fun cancel() {
        val current = recorder ?: return
        val file = output
        recorder = null
        output = null
        runCatching { current.stop() }
        runCatching { current.release() }
        file?.delete()
    }
}