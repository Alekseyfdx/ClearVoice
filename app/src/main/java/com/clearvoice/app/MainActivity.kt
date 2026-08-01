package com.clearvoice.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.clearvoice.app.audio.AudioCleaner
import com.clearvoice.app.audio.AudioEffectsController
import com.clearvoice.app.audio.DemoSignal
import com.clearvoice.app.audio.WavWriter
import com.clearvoice.app.databinding.ActivityMainBinding
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val cleaner = AudioCleaner()
    private val effects = AudioEffectsController()

    // Exposed for headless (Robolectric) verification of the demo cleaning run.
    internal var lastNoiseBefore: Double = 0.0
        private set
    internal var lastNoiseAfter: Double = 0.0
        private set
    internal var lastCleanedFile: File? = null
        private set

    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        binding.statusText.text = if (granted) {
            getString(R.string.status_mic_ready)
        } else {
            getString(R.string.status_mic_denied)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.effectsText.text = describeEffects()
        binding.statusText.text = getString(R.string.status_idle)

        binding.recordButton.setOnClickListener { ensureMicPermission() }
        binding.cleanButton.setOnClickListener { runDemoClean() }
        binding.shareButton.setOnClickListener { shareLastResult() }
    }

    private fun describeEffects(): String {
        val a = effects.availability()
        return getString(
            R.string.effects_status,
            yesNo(a.noiseSuppression),
            yesNo(a.echoCancellation),
            yesNo(a.automaticGain),
        )
    }

    private fun yesNo(value: Boolean): String =
        getString(if (value) R.string.yes else R.string.no)

    private fun ensureMicPermission() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            binding.statusText.text = getString(R.string.status_mic_ready)
        } else {
            requestPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    /**
     * Runs the cleaning pipeline over a deterministic noisy sample and saves the
     * cleaned WAV. This exercises the app's core functionality without needing a
     * microphone, so it also serves as the end-to-end self test.
     */
    private fun runDemoClean() {
        val noisy = DemoSignal.noisy()
        val cleaned = cleaner.clean(noisy)
        lastNoiseBefore = AudioCleaner.rms(noisy)
        lastNoiseAfter = AudioCleaner.rms(cleaned)

        val outFile = File(cacheDir, "clearvoice_demo.wav")
        outFile.outputStream().use { stream ->
            WavWriter.write(stream, cleaned, DemoSignal.SAMPLE_RATE)
        }
        lastCleanedFile = outFile

        binding.statusText.text = getString(
            R.string.status_cleaned,
            lastNoiseBefore,
            lastNoiseAfter,
        )
        binding.shareButton.isEnabled = true
    }

    private fun shareLastResult() {
        val file = lastCleanedFile ?: return
        val uri: Uri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_title)))
    }
}
