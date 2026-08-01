package com.clearvoice.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File

/**
 * Captures microphone audio through the VOICE_COMMUNICATION source (which routes
 * through the platform WebRTC pipeline), attaches the supported audio effects,
 * applies the software [AudioCleaner], and writes the result to a WAV file.
 *
 * Requires the RECORD_AUDIO runtime permission before [record] is called.
 */
class VoiceRecorder(
    private val sampleRate: Int = DemoSignal.SAMPLE_RATE,
    private val cleaner: AudioCleaner = AudioCleaner(),
    private val effects: AudioEffectsController = AudioEffectsController(),
) {

    @Volatile
    private var recording = false

    fun isRecording(): Boolean = recording

    fun stop() {
        recording = false
    }

    data class RecordResult(
        val original: ShortArray,
        val cleaned: ShortArray,
        val sampleRate: Int,
    )

    /**
     * Records until [stop] is called (or [maxDurationMs] elapses), cleans the
     * captured audio, and saves it to [outputFile].
     */
    @SuppressLint("MissingPermission")
    fun record(outputFile: File, maxDurationMs: Int = 30_000): RecordResult {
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

        val original = captured.toShortArray()
        val cleaned = cleaner.clean(original)
        outputFile.outputStream().use { stream ->
            WavWriter.write(stream, cleaned, sampleRate)
        }
        return RecordResult(original, cleaned, sampleRate)
    }
}
