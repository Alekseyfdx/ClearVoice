package com.clearvoice.app.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class WavReaderTest {

    @Test
    fun `round-trip with WavWriter`() {
        val original = DemoSignal.noisy(durationMs = 100)
        val wavBytes = WavWriter.toBytes(original, DemoSignal.SAMPLE_RATE)
        val parsed = WavReader.read(ByteArrayInputStream(wavBytes))
        assertEquals(DemoSignal.SAMPLE_RATE, parsed.sampleRate)
        assertArrayEquals(original, parsed.samples)
    }
}
