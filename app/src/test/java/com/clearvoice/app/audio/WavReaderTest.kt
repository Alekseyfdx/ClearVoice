package com.clearvoice.app.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class WavReaderTest {

    @Test
    fun `round trips mono pcm through writer and reader`() {
        val samples = shortArrayOf(0, 1000, -1000, 32767, -32768)
        val bytes = WavWriter.toBytes(samples, sampleRate = 16_000)
        val wav = WavReader.read(ByteArrayInputStream(bytes))

        assertEquals(16_000, wav.sampleRate)
        assertEquals(1, wav.channels)
        assertArrayEquals(samples, wav.samples)
    }

    @Test
    fun `downmixes stereo to mono`() {
        // Build a tiny stereo PCM wav manually via writer-equivalent mono then
        // craft stereo frames: L=1000, R=3000 → mono average 2000.
        val sampleRate = 8_000
        val frames = shortArrayOf(1000, 3000, -2000, 2000) // L,R,L,R
        val dataSize = frames.size * 2
        val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1)
        header.putShort(2) // stereo
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2 * 16 / 8)
        header.putShort(4)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(dataSize)
        val pcm = java.nio.ByteBuffer.allocate(dataSize).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        frames.forEach { pcm.putShort(it) }
        val bytes = header.array() + pcm.array()

        val wav = WavReader.read(ByteArrayInputStream(bytes))
        assertEquals(1, wav.channels)
        assertEquals(2, wav.samples.size)
        assertEquals(2000.toShort(), wav.samples[0])
        assertEquals(0.toShort(), wav.samples[1])
    }
}
