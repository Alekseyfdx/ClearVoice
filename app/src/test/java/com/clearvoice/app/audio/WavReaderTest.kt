package com.clearvoice.app.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream

class WavReaderTest {

    @Test
    fun `round trip with WavWriter`() {
        val original = shortArrayOf(100, -200, 300, -400, 500)
        val bytes = WavWriter.toBytes(original, 16_000)
        val parsed = WavReader.read(ByteArrayInputStream(bytes))
        assertEquals(16_000, parsed.sampleRate)
        assertArrayEquals(original, parsed.samples)
    }
}
