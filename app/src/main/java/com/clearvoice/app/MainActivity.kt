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
    private val ioExecutor = Executors.newSingleThreadExecutor()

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
        if (uri != null) {
            cleanUploadedAudio(uri)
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
        voiceRecorder.stop()
        ioExecutor.shutdownNow()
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
        if (voiceRecorder.isRecording()) {
            return
        }
        setRecordingUi(true)
        val outFile = File(cacheDir, "clearvoice_recorded.wav")
        ioExecutor.execute {
            try {
                val result = voiceRecorder.record(outFile)
                runOnUiThread {
                    finishCleaning(
                        beforeRms = AudioCleaner.rms(result.raw),
                        afterRms = AudioCleaner.rms(result.cleaned),
                        outFile = outFile,
                        statusRes = R.string.status_recorded,
                    )
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.statusText.text = getString(R.string.status_record_failed, e.message)
                    setRecordingUi(false)
                }
            }
        }
    }

    private fun cleanUploadedAudio(uri: Uri) {
        binding.statusText.text = getString(R.string.status_processing)
        binding.uploadButton.isEnabled = false
        ioExecutor.execute {
            try {
                val wav = contentResolver.openInputStream(uri)?.use { stream ->
                    WavReader.read(stream)
                } ?: throw IllegalStateException("Could not open audio file")
                val cleaned = cleaner.clean(wav.samples)
                val outFile = File(cacheDir, "clearvoice_uploaded.wav")
                outFile.outputStream().use { stream ->
                    WavWriter.write(stream, cleaned, wav.sampleRate)
                }
                runOnUiThread {
                    finishCleaning(
                        beforeRms = AudioCleaner.rms(wav.samples),
                        afterRms = AudioCleaner.rms(cleaned),
                        outFile = outFile,
                        statusRes = R.string.status_uploaded,
                    )
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.statusText.text = getString(R.string.status_upload_failed, e.message)
                    binding.uploadButton.isEnabled = true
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
        finishCleaning(
            beforeRms = AudioCleaner.rms(noisy),
            afterRms = AudioCleaner.rms(cleaned),
            outFile = outFile,
            statusRes = R.string.status_cleaned,
        )
    }

    private fun finishCleaning(
        beforeRms: Double,
        afterRms: Double,
        outFile: File,
        statusRes: Int,
    ) {
        lastNoiseBefore = beforeRms
        lastNoiseAfter = afterRms
        lastCleanedFile = outFile
        binding.statusText.text = getString(statusRes, beforeRms, afterRms)
        binding.shareButton.isEnabled = true
        setRecordingUi(false)
        binding.uploadButton.isEnabled = true
    }

    private fun setRecordingUi(recording: Boolean) {
        binding.recordButton.text = getString(
            if (recording) R.string.action_stop else R.string.action_record,
        )
        binding.uploadButton.isEnabled = !recording
        binding.cleanButton.isEnabled = !recording
        if (recording) {
            binding.statusText.text = getString(R.string.status_recording)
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
}
