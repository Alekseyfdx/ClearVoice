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
     * Parses a WAV stream into PCM samples. Supports standard 16-bit PCM mono
     * files; stereo files are down-mixed to mono by averaging channels.
     */
    fun read(stream: InputStream): WavData {
        val bytes = stream.readBytes()
        require(bytes.size >= 44) { "WAV file is too short" }

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val riff = readAscii(buffer, 4)
        require(riff == "RIFF") { "Not a RIFF file" }
        buffer.int // chunk size
        val wave = readAscii(buffer, 4)
        require(wave == "WAVE") { "Not a WAVE file" }

        var audioFormat = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataSize = 0

        while (buffer.remaining() >= 8) {
            val chunkId = readAscii(buffer, 4)
            val chunkSize = buffer.int
            when (chunkId) {
                "fmt " -> {
                    audioFormat = buffer.short.toInt() and 0xFFFF
                    channels = buffer.short.toInt() and 0xFFFF
                    sampleRate = buffer.int
                    buffer.int // byte rate
                    buffer.short // block align
                    bitsPerSample = buffer.short.toInt() and 0xFFFF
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

        require(audioFormat == 1) { "Only PCM WAV files are supported" }
        require(bitsPerSample == 16) { "Only 16-bit WAV files are supported" }
        require(dataOffset >= 0) { "WAV file has no data chunk" }

        val pcm = ByteBuffer.wrap(bytes, dataOffset, dataSize).order(ByteOrder.LITTLE_ENDIAN)
        val frameCount = dataSize / (bitsPerSample / 8) / channels
        val samples = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            if (channels == 1) {
                samples[i] = pcm.short
            } else {
                var sum = 0
                repeat(channels) {
                    sum += pcm.short.toInt()
                }
                samples[i] = (sum / channels).toShort()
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
