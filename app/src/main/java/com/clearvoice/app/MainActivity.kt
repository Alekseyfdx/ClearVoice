package com.clearvoice.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.clearvoice.app.audio.AudioCleaner
import com.clearvoice.app.audio.AudioEffectsController
import com.clearvoice.app.audio.AudioFileLoader
import com.clearvoice.app.audio.DemoSignal
import com.clearvoice.app.audio.VoiceRecorder
import com.clearvoice.app.audio.WavWriter
import com.clearvoice.app.databinding.ActivityMainBinding
import java.io.File
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val cleaner = AudioCleaner()
    private val effects = AudioEffectsController()
    private val voiceRecorder = VoiceRecorder(effects = effects)
    private val fileLoader by lazy { AudioFileLoader(contentResolver) }
    private val worker = Executors.newSingleThreadExecutor()
    private var mediaPlayer: MediaPlayer? = null

    // Exposed for headless (Robolectric) verification of the demo cleaning run.
    internal var lastNoiseBefore: Double = 0.0
        private set
    internal var lastNoiseAfter: Double = 0.0
        private set
    internal var lastCleanedFile: File? = null
        private set
    internal var lastSampleRate: Int = DemoSignal.SAMPLE_RATE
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

    private val pickAudio = registerForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            cleanFromUri(uri)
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
        binding.playButton.setOnClickListener { playLastResult() }
        binding.shareButton.setOnClickListener { shareLastResult() }
    }

    override fun onDestroy() {
        mediaPlayer?.release()
        mediaPlayer = null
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
            return
        }

        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            requestPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        setActionsEnabled(recording = true)
        binding.recordButton.text = getString(R.string.action_stop)
        binding.statusText.text = getString(R.string.status_recording)

        val outFile = File(cacheDir, "clearvoice_recorded.wav")
        worker.execute {
            try {
                val result = voiceRecorder.record(outFile)
                runOnUiThread {
                    onRecordingFinished(result, outFile)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    showError(e.message ?: e.toString())
                    resetRecordUi()
                }
            }
        }
    }

    private fun onRecordingFinished(
        result: VoiceRecorder.RecordResult,
        outFile: File,
    ) {
        resetRecordUi()
        finishCleaning(
            original = result.original,
            sampleRate = result.sampleRate,
            outFile = outFile,
            cleaned = result.cleaned,
        )
    }

    private fun resetRecordUi() {
        binding.recordButton.text = getString(R.string.action_record)
        setActionsEnabled(recording = false)
    }

    private fun cleanFromUri(uri: Uri) {
        binding.statusText.text = getString(R.string.status_processing)
        setActionsEnabled(processing = true)
        worker.execute {
            try {
                val loaded = fileLoader.load(uri)
                val cleaned = cleaner.clean(loaded.samples)
                val outFile = File(cacheDir, "clearvoice_uploaded.wav")
                outFile.outputStream().use { stream ->
                    WavWriter.write(stream, cleaned, loaded.sampleRate)
                }
                runOnUiThread {
                    finishCleaning(loaded.samples, loaded.sampleRate, outFile)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    showError(e.message ?: e.toString())
                    setActionsEnabled(processing = false)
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
        finishCleaning(noisy, DemoSignal.SAMPLE_RATE, outFile, cleaned)
    }

    private fun finishCleaning(
        original: ShortArray,
        sampleRate: Int,
        outFile: File,
        cleaned: ShortArray? = null,
    ) {
        val result = cleaned ?: cleaner.clean(original)
        lastNoiseBefore = AudioCleaner.rms(original)
        lastNoiseAfter = AudioCleaner.rms(result)
        lastCleanedFile = outFile
        lastSampleRate = sampleRate

        binding.statusText.text = getString(
            R.string.status_cleaned,
            lastNoiseBefore,
            lastNoiseAfter,
        )
        binding.playButton.isEnabled = true
        binding.shareButton.isEnabled = true
        setActionsEnabled(processing = false)
    }

    private fun playLastResult() {
        val file = lastCleanedFile ?: return
        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnCompletionListener {
                binding.statusText.text = getString(
                    R.string.status_cleaned,
                    lastNoiseBefore,
                    lastNoiseAfter,
                )
            }
            prepare()
            start()
        }
        binding.statusText.text = getString(R.string.status_playing)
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

    private fun setActionsEnabled(
        recording: Boolean = false,
        processing: Boolean = false,
    ) {
        val busy = recording || processing
        binding.uploadButton.isEnabled = !busy
        binding.cleanButton.isEnabled = !busy
        binding.playButton.isEnabled = !busy && lastCleanedFile != null
        binding.shareButton.isEnabled = !busy && lastCleanedFile != null
    }

    private fun showError(message: String) {
        binding.statusText.text = getString(R.string.status_error, message)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
