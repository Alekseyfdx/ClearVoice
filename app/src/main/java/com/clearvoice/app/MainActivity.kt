package com.clearvoice.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.clearvoice.app.audio.AudioCleaner
import com.clearvoice.app.audio.AudioEffectsController
import com.clearvoice.app.audio.DemoSignal
import com.clearvoice.app.audio.VoiceRecorder
import com.clearvoice.app.audio.WavReader
import com.clearvoice.app.audio.WavWriter
import com.clearvoice.app.databinding.ActivityMainBinding
import java.io.File
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val cleaner = AudioCleaner()
    private val effects = AudioEffectsController()
    private val recorder = VoiceRecorder(effects = effects)
    private val worker = Executors.newSingleThreadExecutor()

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
        if (granted) {
            binding.statusText.text = getString(R.string.status_mic_ready)
            startRecording()
        } else {
            binding.statusText.text = getString(R.string.status_mic_denied)
        }
    }

    private val pickAudio = registerForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            processUploadedFile(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.effectsText.text = describeEffects()
        binding.statusText.text = getString(R.string.status_idle)

        binding.recordButton.setOnClickListener { onRecordClicked() }
        binding.uploadButton.setOnClickListener { pickAudio.launch("audio/*") }
        binding.cleanButton.setOnClickListener { runDemoClean() }
        binding.shareButton.setOnClickListener { shareLastResult() }
    }

    override fun onDestroy() {
        recorder.stop()
        worker.shutdownNow()
        super.onDestroy()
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

    private fun onRecordClicked() {
        if (recorder.isRecording()) {
            recorder.stop()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startRecording()
        } else {
            requestPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startRecording() {
        setUiEnabled(false)
        binding.recordButton.text = getString(R.string.action_stop_record)
        binding.statusText.text = getString(R.string.status_recording)

        worker.execute {
            try {
                val outFile = File(cacheDir, "clearvoice_recorded.wav")
                val result = recorder.record(outFile)
                runOnUiThread {
                    finishCleaningWithBeforeAfter(result.raw, result.cleaned, outFile)
                    binding.recordButton.text = getString(R.string.action_record)
                    setUiEnabled(true)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    showError(e.message ?: e.javaClass.simpleName)
                    binding.recordButton.text = getString(R.string.action_record)
                    setUiEnabled(true)
                }
            }
        }
    }

    private fun processUploadedFile(uri: Uri) {
        binding.statusText.text = getString(R.string.status_processing)
        setUiEnabled(false)

        worker.execute {
            try {
                val wav = contentResolver.openInputStream(uri)?.use { stream ->
                    WavReader.read(stream)
                } ?: error("Could not open selected file")
                val cleaned = cleaner.clean(wav.samples)
                val outFile = File(cacheDir, "clearvoice_uploaded.wav")
                outFile.outputStream().use { stream ->
                    WavWriter.write(stream, cleaned, wav.sampleRate)
                }
                runOnUiThread {
                    finishCleaningWithBeforeAfter(wav.samples, cleaned, outFile)
                    setUiEnabled(true)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    showError(e.message ?: e.javaClass.simpleName)
                    setUiEnabled(true)
                }
            }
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
        val outFile = File(cacheDir, "clearvoice_demo.wav")
        outFile.outputStream().use { stream ->
            WavWriter.write(stream, cleaned, DemoSignal.SAMPLE_RATE)
        }
        finishCleaningWithBeforeAfter(noisy, cleaned, outFile)
    }

    private fun finishCleaningWithBeforeAfter(before: ShortArray, cleaned: ShortArray, outFile: File) {
        lastNoiseBefore = AudioCleaner.rms(before)
        lastNoiseAfter = AudioCleaner.rms(cleaned)
        lastCleanedFile = outFile
        binding.statusText.text = getString(
            R.string.status_cleaned,
            lastNoiseBefore,
            lastNoiseAfter,
        )
        binding.shareButton.isEnabled = true
    }

    private fun showError(message: String) {
        binding.statusText.text = getString(R.string.status_error, message)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun setUiEnabled(enabled: Boolean) {
        binding.recordButton.isEnabled = enabled || recorder.isRecording()
        binding.uploadButton.isEnabled = enabled
        binding.cleanButton.isEnabled = enabled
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
