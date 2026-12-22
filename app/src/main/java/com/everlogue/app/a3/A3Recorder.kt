package com.everlogue.app.a3

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Bounded 16 kHz mono PCM. The file is finalized before showing consent. */
internal class A3Recorder(private val output: File) {
    @Volatile private var running = false
    @Volatile var valid = false
        private set
    private var worker: Thread? = null

    @SuppressLint("MissingPermission")
    fun start() {
        val rate = 16_000
        val minimum = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT)
        require(minimum > 0) { "设备不支持录音格式。" }
        val mic = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, minimum * 2)
        try {
            require(mic.state == AudioRecord.STATE_INITIALIZED) { "无法初始化麦克风。" }
            mic.startRecording()
            require(mic.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "无法启动录音。" }
        } catch (error: Exception) {
            mic.release()
            throw error
        }
        running = true
        worker = Thread {
            try {
                RandomAccessFile(output, "rw").use { f ->
                    f.setLength(0)
                    f.write(ByteArray(44))
                    var size = 0
                    val pcm = ByteArray(minimum.coerceAtLeast(640))
                    while (running && size < rate * 2 * 30) {
                        val count = mic.read(pcm, 0, pcm.size)
                        if (count <= 0) break
                        f.write(pcm, 0, count)
                        size += count
                    }
                    f.seek(0)
                    f.write(wavHeader(rate, size))
                    valid = size >= rate / 2
                }
            } catch (_: Exception) {
                valid = false
            } finally {
                runCatching { mic.stop() }
                mic.release()
                running = false
            }
        }.apply { start() }
    }
    fun stop() { running = false }
    fun await() { worker?.join(2500) }
}
internal fun wavHeader(rate: Int, dataSize: Int) =
    ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray()).putInt(36 + dataSize).put("WAVEfmt ".toByteArray())
        .putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2)
        .putShort(2).putShort(16).put("data".toByteArray()).putInt(dataSize).array()
