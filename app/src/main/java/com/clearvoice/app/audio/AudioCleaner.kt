package com.clearvoice.app.audio

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight software cleanup applied on top of the on-device WebRTC audio
 * effects (NoiseSuppressor / AEC / AGC). It works on 16-bit PCM samples and is
 * intentionally implemented in pure Kotlin so the core cleaning behaviour can be
 * exercised on the JVM without an Android device or emulator.
 *
 * The pipeline is:
 *   1. a one-pole high-pass filter that removes DC offset and low-frequency rumble
 *   2. a noise gate that silences samples that stay below [noiseGateThreshold]
 */
class AudioCleaner(
    private val noiseGateThreshold: Short = 500,
    private val highPassAlpha: Float = 0.95f,
) {

    /** Returns a new PCM buffer with the cleaning pipeline applied. */
    fun clean(input: ShortArray): ShortArray {
        val output = ShortArray(input.size)
        var prevInput = 0f
        var prevOutput = 0f
        for (i in input.indices) {
            val x = input[i].toFloat()
            val highPassed = highPassAlpha * (prevOutput + x - prevInput)
            prevInput = x
            prevOutput = highPassed
            val gated = if (abs(highPassed) < noiseGateThreshold) 0f else highPassed
            output[i] = gated
                .coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat())
                .toInt()
                .toShort()
        }
        return output
    }

    companion object {
        /** Root-mean-square level of a PCM buffer, a proxy for perceived loudness. */
        fun rms(samples: ShortArray): Double {
            if (samples.isEmpty()) return 0.0
            var sum = 0.0
            for (s in samples) {
                val v = s.toDouble()
                sum += v * v
            }
            return sqrt(sum / samples.size)
        }
    }
}
