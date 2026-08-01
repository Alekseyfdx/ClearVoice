package com.clearvoice.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioCleanerTest {

    private val cleaner = AudioCleaner()

    @Test
    fun `empty input produces empty output`() {
        assertEquals(0, cleaner.clean(ShortArray(0)).size)
    }

    @Test
    fun `rms computes root mean square`() {
        val value = AudioCleaner.rms(shortArrayOf(3, 4))
        assertEquals(3.5355, value, 1e-3)
    }

    @Test
    fun `low level noise is gated to silence`() {
        val quiet = ShortArray(2000) { 100 }
        val cleaned = cleaner.clean(quiet)
        assertTrue("all quiet samples should be gated", cleaned.all { it.toInt() == 0 })
    }

    @Test
    fun `loud signal is preserved`() {
        val loud = ShortArray(2000) { if (it % 2 == 0) 8000 else -8000 }
        val cleaned = cleaner.clean(loud)
        assertTrue("loud signal should not be silenced", cleaned.any { it.toInt() != 0 })
    }

    @Test
    fun `cleaning reduces the noise level of a noisy sample`() {
        val noisy = DemoSignal.noisy()
        val cleaned = cleaner.clean(noisy)
        val before = AudioCleaner.rms(noisy)
        val after = AudioCleaner.rms(cleaned)
        assertTrue("expected noise reduction, before=$before after=$after", after < before)
    }
}
