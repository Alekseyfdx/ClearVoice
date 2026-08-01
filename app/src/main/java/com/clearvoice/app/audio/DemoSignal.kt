package com.clearvoice.app.audio

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Deterministic synthetic audio used for the in-app "self test" demo and for
 * headless verification. Produces a buffer that is mostly low-level noise, so a
 * working cleaning pipeline is expected to noticeably reduce its RMS level.
 */
object DemoSignal {

    const val SAMPLE_RATE = 16_000

    /**
     * Builds [durationMs] of quiet background noise with a faint tone, using a
     * fixed [seed] so results are reproducible across runs and test invocations.
     */
    fun noisy(durationMs: Int = 500, seed: Long = 42L): ShortArray {
        val count = SAMPLE_RATE * durationMs / 1000
        val random = Random(seed)
        val samples = ShortArray(count)
        for (i in samples.indices) {
            val noise = random.nextInt(-300, 300)
            val tone = 120.0 * sin(2.0 * PI * 220.0 * i / SAMPLE_RATE)
            samples[i] = (noise + tone).toInt().toShort()
        }
        return samples
    }
}
