package com.clearvoice.app.audio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class WavReaderTest {

    @Test
    fun `round trips a wav written by WavWriter`() {
        val original = shortArrayOf(0, 1000, -1000, 32767, -32768)
        val bytes = WavWriter.toBytes(original, sampleRate = 16_000)
        val parsed = WavReader.read(ByteArrayInputStream(bytes))
        assertEquals(16_000, parsed.sampleRate)
        assertEquals(original.size, parsed.samples.size)
        for (i in original.indices) {
            assertEquals("sample $i", original[i], parsed.samples[i])
        }
    }

    @Test
    fun `reads demo signal wav`() {
        val noisy = DemoSignal.noisy(durationMs = 100)
        val bytes = WavWriter.toBytes(noisy, DemoSignal.SAMPLE_RATE)
        val parsed = WavReader.read(ByteArrayInputStream(bytes))
        assertEquals(DemoSignal.SAMPLE_RATE, parsed.sampleRate)
        assertEquals(noisy.size, parsed.samples.size)
    }
}
