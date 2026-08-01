package com.clearvoice.app.audio

import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor

/**
 * Attaches the platform WebRTC-backed audio effects to a capture session:
 *  - [NoiseSuppressor] removes stationary background noise
 *  - [AcousticEchoCanceler] (AEC) cancels echo picked up from the speaker
 *  - [AutomaticGainControl] (AGC) normalises the capture level
 *
 * Each effect is only enabled when the current device reports support for it.
 */
class AudioEffectsController {

    private var noiseSuppressor: NoiseSuppressor? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var gainControl: AutomaticGainControl? = null

    data class Availability(
        val noiseSuppression: Boolean,
        val echoCancellation: Boolean,
        val automaticGain: Boolean,
    )

    /** Reports which effects the running device supports. */
    fun availability(): Availability = Availability(
        noiseSuppression = NoiseSuppressor.isAvailable(),
        echoCancellation = AcousticEchoCanceler.isAvailable(),
        automaticGain = AutomaticGainControl.isAvailable(),
    )

    /** Enables every supported effect for the given [audioSessionId]. */
    fun enableFor(audioSessionId: Int): Availability {
        if (NoiseSuppressor.isAvailable()) {
            noiseSuppressor = NoiseSuppressor.create(audioSessionId)?.apply { enabled = true }
        }
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = AcousticEchoCanceler.create(audioSessionId)?.apply { enabled = true }
        }
        if (AutomaticGainControl.isAvailable()) {
            gainControl = AutomaticGainControl.create(audioSessionId)?.apply { enabled = true }
        }
        return availability()
    }

    /** Releases all native effect handles. Safe to call multiple times. */
    fun release() {
        noiseSuppressor?.release()
        echoCanceler?.release()
        gainControl?.release()
        noiseSuppressor = null
        echoCanceler = null
        gainControl = null
    }
}
