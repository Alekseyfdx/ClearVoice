package com.clearvoice.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.clearvoice.app.audio.AudioCleaner
import com.clearvoice.app.audio.AudioEffectsController
import com.clearvoice.app.audio.CleaningResult
import com.clearvoice.app.audio.DemoSignal
import com.clearvoice.app.audio.VoiceRecorder
import com.clearvoice.app.audio.WavReader
import com.clearvoice.app.audio.WavWriter
import com.clearvoice.app.ui.ClearVoiceScreen
import com.clearvoice.app.ui.ClearVoiceUiState
import com.clearvoice.app.ui.theme.ClearVoiceTheme
import java.io.File
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private val cleaner = AudioCleaner()
    private val effects = AudioEffectsController()
    private val recorder = VoiceRecorder(cleaner = cleaner, effects = effects)
    private val io = Executors.newSingleThreadExecutor()

    // Exposed for headless (Robolectric) verification of the demo cleaning run.
    internal var lastNoiseBefore: Double = 0.0
        private set
    internal var lastNoiseAfter: Double = 0.0
        private set
    internal var lastCleanedFile: File? = null
        private set

    private var uiState by mutableStateOf(
        ClearVoiceUiState(
            status = "",
            effectsLabel = "",
        ),
    )

    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startRecording()
        } else {
            uiState = uiState.copy(status = getString(R.string.status_mic_denied))
        }
    }

    private val pickAudio = registerForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            importAndClean(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        uiState = ClearVoiceUiState(
            status = getString(R.string.status_idle),
            effectsLabel = describeEffects(),
        )
        setContent {
            ClearVoiceTheme {
                ClearVoiceScreen(
                    state = uiState,
                    onRecordClick = { toggleRecording() },
                    onImportClick = { pickAudio.launch("audio/*") },
                    onCleanSampleClick = { runDemoClean() },
                    onShareClick = { shareLastResult() },
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        recorder.stop()
        io.shutdownNow()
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

    private fun toggleRecording() {
        if (recorder.isRecording()) {
            uiState = uiState.copy(status = getString(R.string.status_processing))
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
        uiState = uiState.copy(
            isRecording = true,
            isBusy = true,
            status = getString(R.string.status_recording),
        )
        val outFile = File(cacheDir, "clearvoice_recording.wav")
        io.execute {
            try {
                val result = recorder.record(outFile)
                runOnUiThread { applyResult(result, getString(R.string.status_record_done)) }
            } catch (error: Exception) {
                runOnUiThread {
                    uiState = uiState.copy(
                        isRecording = false,
                        isBusy = false,
                        status = getString(R.string.status_record_failed, error.message ?: "error"),
                    )
                }
            }
        }
    }

    /**
     * Runs the cleaning pipeline over a deterministic noisy sample and saves the
     * cleaned WAV. This exercises the app's core functionality without needing a
     * microphone, so it also serves as the end-to-end self test.
     */
    internal fun runDemoClean() {
        val noisy = DemoSignal.noisy()
        val cleaned = cleaner.clean(noisy)
        val outFile = File(cacheDir, "clearvoice_demo.wav")
        outFile.outputStream().use { stream ->
            WavWriter.write(stream, cleaned, DemoSignal.SAMPLE_RATE)
        }
        applyResult(
            CleaningResult(
                raw = noisy,
                cleaned = cleaned,
                sampleRate = DemoSignal.SAMPLE_RATE,
                outputFile = outFile,
            ),
            status = null,
        )
    }

    private fun importAndClean(uri: Uri) {
        uiState = uiState.copy(isBusy = true, status = getString(R.string.status_importing))
        io.execute {
            try {
                val wav = contentResolver.openInputStream(uri)?.use { WavReader.read(it) }
                    ?: error("Unable to open audio")
                val cleaned = cleaner.clean(wav.samples)
                val outFile = File(cacheDir, "clearvoice_import.wav")
                outFile.outputStream().use { stream ->
                    WavWriter.write(stream, cleaned, wav.sampleRate)
                }
                val result = CleaningResult(
                    raw = wav.samples,
                    cleaned = cleaned,
                    sampleRate = wav.sampleRate,
                    outputFile = outFile,
                )
                runOnUiThread {
                    applyResult(result, getString(R.string.status_import_done))
                }
            } catch (error: Exception) {
                runOnUiThread {
                    uiState = uiState.copy(
                        isBusy = false,
                        status = getString(R.string.status_import_failed, error.message ?: "error"),
                    )
                }
            }
        }
    }

    private fun applyResult(result: CleaningResult, status: String?) {
        lastNoiseBefore = result.noiseBefore
        lastNoiseAfter = result.noiseAfter
        lastCleanedFile = result.outputFile
        uiState = uiState.copy(
            isRecording = false,
            isBusy = false,
            canShare = true,
            noiseBefore = result.noiseBefore,
            noiseAfter = result.noiseAfter,
            status = status ?: getString(
                R.string.status_cleaned,
                result.noiseBefore,
                result.noiseAfter,
            ),
            effectsLabel = describeEffects(),
        )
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
