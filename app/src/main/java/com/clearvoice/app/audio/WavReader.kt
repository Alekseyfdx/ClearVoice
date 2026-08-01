package com.clearvoice.app.audio

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Reads 16-bit PCM WAV data from an [InputStream]. Pure Kotlin/JVM so import
 * behaviour can be unit-tested without an Android device.
 */
object WavReader {

    data class WavAudio(
        val samples: ShortArray,
        val sampleRate: Int,
        val channels: Int,
    )

    /**
     * Parses a WAV container and returns mono PCM samples. Stereo input is
     * downmixed by averaging the left and right channels.
     */
    fun read(stream: InputStream): WavAudio {
        val bytes = stream.readBytes()
        require(bytes.size >= 44) { "File too small to be a WAV" }
        require(String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF") { "Not a RIFF file" }
        require(String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE") { "Not a WAVE file" }

        var offset = 12
        var sampleRate = 0
        var channels = 0
        var dataOffset = -1
        var dataSize = 0

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .int
            val chunkDataStart = offset + 8
            when (chunkId) {
                "fmt " -> {
                    require(chunkSize >= 16) { "Invalid fmt chunk" }
                    val fmt = ByteBuffer.wrap(bytes, chunkDataStart, chunkSize)
                        .order(ByteOrder.LITTLE_ENDIAN)
                    val audioFormat = fmt.short.toInt()
                    require(audioFormat == 1) { "Only PCM WAV is supported (format=$audioFormat)" }
                    channels = fmt.short.toInt()
                    sampleRate = fmt.int
                    fmt.int // byte rate
                    fmt.short // block align
                    val bitsPerSample = fmt.short.toInt()
                    require(bitsPerSample == 16) { "Only 16-bit PCM is supported" }
                }
                "data" -> {
                    dataOffset = chunkDataStart
                    dataSize = chunkSize
                }
            }
            offset = chunkDataStart + chunkSize + (chunkSize and 1) // word-align
            if (dataOffset >= 0 && sampleRate > 0) break
        }

        require(dataOffset >= 0) { "Missing data chunk" }
        require(sampleRate > 0 && channels > 0) { "Missing fmt chunk" }
        require(dataOffset + dataSize <= bytes.size) { "Truncated WAV data" }

        val pcm = ByteBuffer.wrap(bytes, dataOffset, dataSize).order(ByteOrder.LITTLE_ENDIAN)
        val frameCount = dataSize / (2 * channels)
        val samples = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            if (channels == 1) {
                samples[i] = pcm.short
            } else {
                var sum = 0
                repeat(channels) { sum += pcm.short.toInt() }
                samples[i] = (sum / channels).toShort()
            }
        }
        return WavAudio(samples = samples, sampleRate = sampleRate, channels = 1)
    }
}
