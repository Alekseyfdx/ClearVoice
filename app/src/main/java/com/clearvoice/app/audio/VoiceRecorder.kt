package com.clearvoice.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File

/**
 * Captures microphone audio through the VOICE_COMMUNICATION source (which routes
 * through the platform WebRTC pipeline) and attaches the supported hardware audio
 * effects. Returns raw PCM samples; software cleaning is applied separately.
 *
 * Requires the RECORD_AUDIO runtime permission before [record] is called.
 */
class VoiceRecorder(
    private val sampleRate: Int = DemoSignal.SAMPLE_RATE,
    private val effects: AudioEffectsController = AudioEffectsController(),
) {

    @Volatile
    private var recording = false

    fun isRecording(): Boolean = recording

    fun stop() {
        recording = false
    }

    /**
     * Records until [stop] is called (or [maxDurationMs] elapses) and saves the
     * raw capture to [outputFile]. Returns the raw PCM samples.
     */
    @SuppressLint("MissingPermission")
    fun record(outputFile: File, maxDurationMs: Int = 30_000): ShortArray {
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = if (minBuffer > 0) minBuffer * 2 else sampleRate

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        effects.enableFor(recorder.audioSessionId)

        val captured = ArrayList<Short>()
        val chunk = ShortArray(bufferSize)
        val maxSamples = sampleRate.toLong() * maxDurationMs / 1000
        try {
            recorder.startRecording()
            recording = true
            while (recording && captured.size < maxSamples) {
                val read = recorder.read(chunk, 0, chunk.size)
                for (i in 0 until read) {
                    captured.add(chunk[i])
                }
            }
        } finally {
            recording = false
            recorder.stop()
            recorder.release()
            effects.release()
        }

        val raw = captured.toShortArray()
        outputFile.outputStream().use { stream ->
            WavWriter.write(stream, raw, sampleRate)
        }
        return raw
    }
}
