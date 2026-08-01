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
     * Parses a standard PCM WAV stream. Supports 16-bit mono files; stereo
     * files are down-mixed by taking the left channel only.
     */
    fun read(stream: InputStream): WavData {
        val bytes = stream.readBytes()
        require(bytes.size >= 44) { "WAV file is too small" }
        require(
            String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF",
        ) { "Not a RIFF file" }
        require(
            String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE",
        ) { "Not a WAVE file" }

        var offset = 12
        var sampleRate = 0
        var channels = 1
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .int
            offset += 8

            when (chunkId) {
                "fmt " -> {
                    channels = ByteBuffer.wrap(bytes, offset + 2, 2)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .short.toInt()
                    sampleRate = ByteBuffer.wrap(bytes, offset + 4, 4)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .int
                    bitsPerSample = ByteBuffer.wrap(bytes, offset + 14, 2)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .short.toInt()
                }
                "data" -> {
                    dataOffset = offset
                    dataSize = chunkSize
                }
            }
            offset += chunkSize + (chunkSize % 2)
        }

        require(dataOffset >= 0) { "WAV data chunk not found" }
        require(bitsPerSample == 16) { "Only 16-bit PCM WAV is supported" }
        require(sampleRate > 0) { "Invalid sample rate" }

        val pcm = ByteBuffer.wrap(bytes, dataOffset, dataSize.coerceAtMost(bytes.size - dataOffset))
            .order(ByteOrder.LITTLE_ENDIAN)
        val frameCount = dataSize / (bitsPerSample / 8) / channels.coerceAtLeast(1)
        val samples = ShortArray(frameCount)
        for (i in samples.indices) {
            samples[i] = pcm.short
            if (channels > 1) {
                pcm.position(pcm.position() + (channels - 1) * 2)
            }
        }
        return WavData(samples, sampleRate)
    }
}
