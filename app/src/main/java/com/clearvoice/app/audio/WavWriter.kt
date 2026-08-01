package com.clearvoice.app.audio

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Minimal writer for 16-bit PCM mono WAV files. Pure Kotlin/JVM so it can be
 * unit-tested without an Android device.
 */
object WavWriter {

    private const val HEADER_SIZE = 44
    private const val BITS_PER_SAMPLE = 16
    private const val CHANNELS = 1

    /** Serialises [samples] as a complete WAV byte array at [sampleRate] Hz. */
    fun toBytes(samples: ShortArray, sampleRate: Int): ByteArray {
        val out = ByteArrayOutputStream(HEADER_SIZE + samples.size * 2)
        write(out, samples, sampleRate)
        return out.toByteArray()
    }

    /** Streams a WAV file (header + data) for [samples] into [stream]. */
    fun write(stream: OutputStream, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        val byteRate = sampleRate * CHANNELS * BITS_PER_SAMPLE / 8

        val header = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1) // audio format = PCM
        header.putShort(CHANNELS.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort((CHANNELS * BITS_PER_SAMPLE / 8).toShort()) // block align
        header.putShort(BITS_PER_SAMPLE.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        stream.write(header.array())

        val pcm = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in samples) {
            pcm.putShort(sample)
        }
        stream.write(pcm.array())
    }
}
