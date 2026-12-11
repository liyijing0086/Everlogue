package com.everlogue.app.media

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import everlogue.contracts.*
import java.io.File

data class RecordingDraft(val tripId: String, val phraseId: String, val file: File, val source: Uri)

/** Unfinished recordings never enter the asset registry. Pause/switch cancels the draft. */
class LocalRecordingController(private val context: Context, private val store: TripPhotoStore) {
    private var recorder: MediaRecorder? = null
    private var active: RecordingDraft? = null
    @Suppress("DEPRECATION")
    fun start(tripId: String, phraseId: String, onError: () -> Unit): Outcome<Unit> {
        cancel()
        return try {
            val draft = store.newRecordingDraft(tripId, phraseId)
            active = draft
            val next = if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
            recorder = next
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setAudioSamplingRate(44100)
            next.setAudioEncodingBitRate(96000)
            next.setOutputFile(draft.file.absolutePath)
            next.setOnErrorListener { _, _, _ -> cancel(); onError() }
            next.prepare()
            next.start()
            Outcome.Success(Unit)
        } catch (_: SecurityException) { cancel(); Outcome.Failure(ErrorCode.PERMISSION_DENIED) }
          catch (_: Exception) { cancel(); Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE) }
    }
    fun stop(): Outcome<RecordingDraft> {
        val draft = active ?: return Outcome.Failure(ErrorCode.INVALID_STATE)
        return try {
            recorder?.stop() ?: error("Recorder missing")
            release()
            active = null
            Outcome.Success(draft)
        } catch (_: Exception) { cancel(); Outcome.Failure(ErrorCode.SERVICE_UNAVAILABLE) }
    }
    fun cancel() {
        val hadDraft = active != null
        release()
        active = null
        if (hadDraft) store.clearInterruptedRecording()
    }
    private fun release() {
        recorder?.let { recorder = null; runCatching { it.reset() }; runCatching { it.release() } }
    }
}
