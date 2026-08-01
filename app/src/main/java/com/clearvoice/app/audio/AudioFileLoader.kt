package com.clearvoice.app.audio

import android.content.ContentResolver
import android.net.Uri
import java.io.InputStream

/**
 * Loads 16-bit PCM audio from a content [Uri]. Currently supports WAV files,
 * which is the format the app writes when saving cleaned audio.
 */
class AudioFileLoader(
    private val contentResolver: ContentResolver,
) {

    fun load(uri: Uri): LoadedAudio {
        contentResolver.openInputStream(uri)?.use { stream ->
            return load(stream)
        } ?: error("Could not open audio file")
    }

    fun load(file: java.io.File): LoadedAudio =
        file.inputStream().use { load(it) }

    fun load(stream: InputStream): LoadedAudio {
        val wav = WavReader.read(stream)
        return LoadedAudio(
            samples = wav.samples,
            sampleRate = wav.sampleRate,
        )
    }

    data class LoadedAudio(
        val samples: ShortArray,
        val sampleRate: Int,
    )
}
