package com.clearvoice.app.audio

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Minimal reader for 16-bit PCM mono WAV files. Pure Kotlin/JVM so it can be
 * unit-tested without an Android device.
 */
object WavReader {

    data class WavData(
        val samples: ShortArray,
        val sampleRate: Int,
    )

    /**
     * Parses a standard PCM WAV stream. Supports 16-bit mono files; stereo files
     * are down-mixed by taking the left channel.
     */
    fun read(stream: InputStream): WavData {
        val bytes = stream.readBytes()
        require(bytes.size >= 44) { "WAV file too small" }

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val riff = readAscii(buffer, 4)
        require(riff == "RIFF") { "Not a RIFF file" }
        buffer.int // chunk size
        val wave = readAscii(buffer, 4)
        require(wave == "WAVE") { "Not a WAVE file" }

        var sampleRate = DemoSignal.SAMPLE_RATE
        var channels = 1
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        while (buffer.remaining() >= 8) {
            val chunkId = readAscii(buffer, 4)
            val chunkSize = buffer.int
            when (chunkId) {
                "fmt " -> {
                    val audioFormat = buffer.short.toInt()
                    require(audioFormat == 1) { "Only PCM WAV files are supported" }
                    channels = buffer.short.toInt()
                    sampleRate = buffer.int
                    buffer.int // byte rate
                    buffer.short // block align
                    bitsPerSample = buffer.short.toInt()
                    val remaining = chunkSize - 16
                    if (remaining > 0) {
                        buffer.position(buffer.position() + remaining)
                    }
                }
                "data" -> {
                    dataOffset = buffer.position()
                    dataSize = chunkSize
                    buffer.position(buffer.position() + chunkSize)
                }
                else -> buffer.position(buffer.position() + chunkSize)
            }
        }

        require(dataOffset >= 0) { "WAV data chunk not found" }
        require(bitsPerSample == 16) { "Only 16-bit WAV files are supported" }

        val pcm = ByteBuffer.wrap(bytes, dataOffset, dataSize).order(ByteOrder.LITTLE_ENDIAN)
        val frameCount = dataSize / (bitsPerSample / 8) / channels
        val samples = ShortArray(frameCount)
        for (i in samples.indices) {
            samples[i] = pcm.short
            if (channels > 1) {
                pcm.short // skip additional channels
            }
        }
        return WavData(samples, sampleRate)
    }

    private fun readAscii(buffer: ByteBuffer, length: Int): String {
        val bytes = ByteArray(length)
        buffer.get(bytes)
        return String(bytes, Charsets.US_ASCII)
    }
}
