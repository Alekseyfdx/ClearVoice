package com.clearvoice.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
    private val voiceRecorder = VoiceRecorder()
    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var loadedSamples: ShortArray? = null
    private var loadedSampleRate: Int = DemoSignal.SAMPLE_RATE
    private var loadedSourceLabel: String? = null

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
            toggleRecording()
        } else {
            binding.statusText.text = getString(R.string.status_mic_denied)
        }
    }

    private val pickAudio = registerForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        worker.execute {
            try {
                val wav = contentResolver.openInputStream(uri)?.use { stream ->
                    WavReader.read(stream)
                } ?: error("Could not open selected file")
                mainHandler.post {
                    loadedSamples = wav.samples
                    loadedSampleRate = wav.sampleRate
                    loadedSourceLabel = getString(R.string.source_uploaded)
                    binding.statusText.text = getString(
                        R.string.status_loaded,
                        durationSeconds(wav.samples.size, wav.sampleRate),
                    )
                    binding.cleanButton.isEnabled = true
                }
            } catch (e: Exception) {
                mainHandler.post {
                    binding.statusText.text = getString(
                        R.string.status_load_failed,
                        e.message ?: "unknown error",
                    )
                }
            }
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
        binding.cleanButton.setOnClickListener { runClean() }
        binding.demoButton.setOnClickListener { runDemoClean() }
        binding.shareButton.setOnClickListener { shareLastResult() }
    }

    override fun onDestroy() {
        voiceRecorder.stop()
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
        if (voiceRecorder.isRecording()) {
            voiceRecorder.stop()
            binding.recordButton.text = getString(R.string.action_record)
            binding.statusText.text = getString(R.string.status_processing)
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            toggleRecording()
        } else {
            requestPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun toggleRecording() {
        if (voiceRecorder.isRecording()) return

        binding.recordButton.text = getString(R.string.action_stop)
        binding.uploadButton.isEnabled = false
        binding.cleanButton.isEnabled = false
        binding.demoButton.isEnabled = false
        binding.statusText.text = getString(R.string.status_recording)

        worker.execute {
            val rawFile = File(cacheDir, "clearvoice_raw.wav")
            val samples = voiceRecorder.record(rawFile)
            mainHandler.post {
                binding.recordButton.text = getString(R.string.action_record)
                binding.uploadButton.isEnabled = true
                binding.cleanButton.isEnabled = true
                binding.demoButton.isEnabled = true

                loadedSamples = samples
                loadedSampleRate = DemoSignal.SAMPLE_RATE
                loadedSourceLabel = getString(R.string.source_recorded)
                binding.statusText.text = getString(
                    R.string.status_recorded,
                    durationSeconds(samples.size, loadedSampleRate),
                )
            }
        }
    }

    private fun runClean() {
        val input = loadedSamples
        if (input == null) {
            binding.statusText.text = getString(R.string.status_no_audio)
            return
        }
        cleanAndSave(input, loadedSampleRate, loadedSourceLabel ?: getString(R.string.source_audio))
    }

    /**
     * Runs the cleaning pipeline over a deterministic noisy sample and saves the
     * cleaned WAV. This exercises the app's core functionality without needing a
     * microphone, so it also serves as the end-to-end self test.
     */
    private fun runDemoClean() {
        val noisy = DemoSignal.noisy()
        loadedSamples = noisy
        loadedSampleRate = DemoSignal.SAMPLE_RATE
        loadedSourceLabel = getString(R.string.source_demo)
        cleanAndSave(noisy, DemoSignal.SAMPLE_RATE, loadedSourceLabel!!)
    }

    private fun cleanAndSave(input: ShortArray, sampleRate: Int, sourceLabel: String) {
        binding.statusText.text = getString(R.string.status_cleaning)
        worker.execute {
            val cleaned = cleaner.clean(input)
            lastNoiseBefore = AudioCleaner.rms(input)
            lastNoiseAfter = AudioCleaner.rms(cleaned)

            val outFile = File(cacheDir, "clearvoice_cleaned.wav")
            outFile.outputStream().use { stream ->
                WavWriter.write(stream, cleaned, sampleRate)
            }
            lastCleanedFile = outFile

            mainHandler.post {
                binding.statusText.text = getString(
                    R.string.status_cleaned,
                    sourceLabel,
                    lastNoiseBefore,
                    lastNoiseAfter,
                )
                binding.shareButton.isEnabled = true
            }
        }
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

    private fun durationSeconds(sampleCount: Int, sampleRate: Int): String {
        val seconds = sampleCount.toDouble() / sampleRate
        return String.format("%.1f", seconds)
    }
}
