package com.clearvoice.app.audio

import java.io.File

/** Outcome of a capture or import pass through the cleaning pipeline. */
data class CleaningResult(
    val raw: ShortArray,
    val cleaned: ShortArray,
    val sampleRate: Int,
    val outputFile: File,
) {
    val noiseBefore: Double get() = AudioCleaner.rms(raw)
    val noiseAfter: Double get() = AudioCleaner.rms(cleaned)
}
