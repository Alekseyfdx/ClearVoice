package com.clearvoice.app.audio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class WavReaderTest {

    @Test
    fun `round-trips mono wav written by WavWriter`() {
        val samples = shortArrayOf(0, 1000, -1000, 500, -500)
        val bytes = WavWriter.toBytes(samples, DemoSignal.SAMPLE_RATE)
        val read = WavReader.read(ByteArrayInputStream(bytes))
        assertEquals(DemoSignal.SAMPLE_RATE, read.sampleRate)
        assertEquals(samples.size, read.samples.size)
        for (i in samples.indices) {
            assertEquals("sample $i", samples[i], read.samples[i])
        }
    }

    @Test
    fun `down-mixes stereo wav to mono`() {
        val stereo = ByteArrayInputStream(buildStereoWav())
        val read = WavReader.read(stereo)
        assertEquals(2, read.samples.size)
        assertEquals(500, read.samples[0].toInt())
        assertEquals(-250, read.samples[1].toInt())
    }

    private fun buildStereoWav(): ByteArray {
        val samples = shortArrayOf(1000, 0, -500, 0)
        val dataSize = samples.size * 2
        val header = java.nio.ByteBuffer.allocate(44)
            .order(java.nio.ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1)
        header.putShort(2) // stereo
        header.putInt(DemoSignal.SAMPLE_RATE)
        header.putInt(DemoSignal.SAMPLE_RATE * 4)
        header.putShort(4)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(dataSize)
        val pcm = java.nio.ByteBuffer.allocate(dataSize)
            .order(java.nio.ByteOrder.LITTLE_ENDIAN)
        for (s in samples) pcm.putShort(s)
        return header.array() + pcm.array()
    }
}
