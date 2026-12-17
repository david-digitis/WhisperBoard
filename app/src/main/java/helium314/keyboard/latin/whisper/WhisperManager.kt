package helium314.keyboard.latin.whisper

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import com.k2fsa.sherpa.onnx.Vad
import kotlinx.coroutines.*

private const val TAG = "WhisperManager"
/** A forgotten toggle recording stops by itself and gets transcribed. */
private const val MAX_RECORDING_MS = 3 * 60 * 1000L

enum class TranscriptionMode {
    LOCAL,  // Parakeet on-device via sherpa-onnx (private, no internet)
    CLOUD,  // Deepgram streaming (fast, requires internet)
    AUTO;   // Cloud if available, fallback to local

    companion object {
        fun fromPref(value: String): TranscriptionMode =
            entries.find { it.name.lowercase() == value.lowercase() } ?: AUTO
    }
}

class WhisperManager(private val context: Context) {
    private var sessionCount = 0
    private var sherpaClient: SherpaClient? = null
    private var vad: Vad? = null
    private var streaming: StreamingTranscriber? = null
    private val sherpaModelManager = SherpaModelManager(context)
    private val recorder = AudioRecorder()
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    init { FileLogger.init(context); scope.launch(Dispatchers.IO) { sherpaModelManager.deleteObsoleteModels() } }
    private var transcriptionJob: Job? = null
    private var isTranscribing = false
    private var deepgramClient: DeepgramClient? = null
    private var cloudTimeoutJob: Job? = null
    private val micPress = MicPressTracker()
    private var maxDurationJob: Job? = null
    private val finalSegments = mutableListOf<String>()

    val isRecording: Boolean get() = recorder.isActive

    var onTranscriptionResult: ((String) -> Unit)? = null
    var onPartialResult: ((String) -> Unit)? = null
    /** Session dropped (keyboard hidden, engine error): the provisional text must be cleared. */
    var onCancelled: (() -> Unit)? = null
    var onStateChanged: ((RecordingState) -> Unit)? = null

    enum class RecordingState { IDLE, RECORDING, TRANSCRIBING }

    private val prefs get() = context.prefs()

    private val language: String
        get() = prefs.getString(Settings.PREF_WHISPER_LANGUAGE, Defaults.PREF_WHISPER_LANGUAGE)!!

    private val transcriptionMode: TranscriptionMode
        get() = TranscriptionMode.fromPref(
            prefs.getString(Settings.PREF_TRANSCRIPTION_MODE, Defaults.PREF_TRANSCRIPTION_MODE)!!
        )

    private val deepgramApiKey: String
        get() = prefs.getString(Settings.PREF_DEEPGRAM_API_KEY, "")!!

    private val liveText: Boolean
        get() = prefs.getBoolean(Settings.PREF_DICTATION_LIVE_TEXT, Defaults.PREF_DICTATION_LIVE_TEXT)

    private val micButtonMode: MicButtonMode
        get() = MicButtonMode.fromPref(prefs.getString(Settings.PREF_MIC_BUTTON_MODE, Defaults.PREF_MIC_BUTTON_MODE))

    private val postProcessOptions: PostProcessOptions
        get() = PostProcessOptions(
            voiceCommands = prefs.getBoolean(Settings.PREF_DICTATION_VOICE_COMMANDS, Defaults.PREF_DICTATION_VOICE_COMMANDS),
            removeFillers = prefs.getBoolean(Settings.PREF_DICTATION_REMOVE_FILLERS, Defaults.PREF_DICTATION_REMOVE_FILLERS),
            replacements = PostProcessOptions.parseReplacements(
                prefs.getString(Settings.PREF_DICTATION_REPLACEMENTS, "") ?: ""
            ),
        )

    /** Keyboard VOICE_INPUT key: always a plain toggle, whatever the mic button mode. */
    fun toggleRecording() {
        if (recorder.isActive) stopRecording() else startSession()
    }

    /** Keyboard hidden or field left while recording: drop the audio, nothing is transcribed or typed. */
    fun cancelRecording() {
        if (!recorder.isActive) return
        FileLogger.log(TAG, "cancelRecording")
        maxDurationJob?.cancel()
        maxDurationJob = null
        cloudTimeoutJob?.cancel()
        cloudTimeoutJob = null
        recorder.onAudioChunk = null
        recorder.onSamples = null
        recorder.stop()
        streaming?.discard()
        streaming = null
        deepgramClient?.forceClose()
        deepgramClient = null
        synchronized(finalSegments) { finalSegments.clear() }
        onCancelled?.invoke()
        onStateChanged?.invoke(RecordingState.IDLE)
    }

    /** Mic button ACTION_DOWN. Tap, hold or toggle semantics come from [MicPressTracker]. */
    fun pressRecord() {
        when (micPress.onPress(recorder.isActive)) {
            MicPressTracker.Action.START -> startSession()
            MicPressTracker.Action.STOP -> stopRecording()
            MicPressTracker.Action.NONE -> Unit
        }
    }

    /** Mic button ACTION_UP/CANCEL. */
    fun releaseRecord() {
        if (micPress.onRelease(micButtonMode, recorder.isActive) == MicPressTracker.Action.STOP) stopRecording()
    }

    private fun startSession() {
        sessionCount++
        FileLogger.log(TAG, "--- startSession #$sessionCount (isTranscribing=$isTranscribing, deepgramClient=${deepgramClient != null})")
        if (isTranscribing) {
            FileLogger.log(TAG, "BLOCKED: previous transcription still running")
            Toast.makeText(context, "Transcription in progress...", Toast.LENGTH_SHORT).show()
            return
        }
        // Cancel any pending timeout from previous session
        cloudTimeoutJob?.cancel()
        cloudTimeoutJob = null
        // Clean up any leftover Deepgram client from previous session
        if (deepgramClient != null) {
            FileLogger.log(TAG, "WARNING: cleaning up leftover Deepgram client — hard kill")
            deepgramClient?.hardClose()
            deepgramClient = null
        }
        startRecording()
    }

    private fun shouldUseCloud(): Boolean {
        val mode = transcriptionMode
        if (mode == TranscriptionMode.LOCAL) return false
        if (deepgramApiKey.isBlank()) return false
        if (mode == TranscriptionMode.CLOUD) return true
        // AUTO: check network
        return NetworkUtils.isAvailable(context)
    }

    fun preloadModel() {
        if (sherpaClient != null) return
        if (!sherpaModelManager.isInstalled()) {
            Log.w(TAG, "Parakeet model not installed — skipping preload")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                if (loadSherpaInternal()) Log.d(TAG, "Parakeet preloaded")
                else Log.w(TAG, "Parakeet preload failed")
            } catch (e: Exception) {
                Log.e(TAG, "Parakeet preload failed", e)
            }
        }
    }

    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "RECORD_AUDIO permission not granted")
            Toast.makeText(context, "Microphone permission required", Toast.LENGTH_SHORT).show()
            return
        }

        if (shouldUseCloud()) {
            startCloudRecording()
        } else {
            startLocalRecording()
        }
    }

    private fun startCloudRecording() {
        FileLogger.log(TAG, "startCloudRecording — creating DeepgramClient")
        finalSegments.clear()

        lateinit var client: DeepgramClient
        client = DeepgramClient(
            apiKey = deepgramApiKey,
            language = language,
            onPartialResult = { text ->
                val shown = synchronized(finalSegments) { (finalSegments + text).joinToString(" ") }
                scope.launch {
                    // ignore anything arriving after this session was committed or dropped
                    if (deepgramClient === client) onPartialResult?.invoke(postProcess(shown))
                }
            },
            onFinalResult = { text ->
                FileLogger.log(TAG, "onFinalResult: ${text.length} chars")
                // added on the WebSocket thread: stopCloudRecording() may commit right after this
                val shown = synchronized(finalSegments) { finalSegments.add(text); finalSegments.joinToString(" ") }
                scope.launch {
                    if (deepgramClient === client) onPartialResult?.invoke(postProcess(shown))
                }
            },
            onError = { error ->
                FileLogger.log(TAG, "onError: $error")
                scope.launch {
                    Toast.makeText(context, "Cloud STT error: $error", Toast.LENGTH_SHORT).show()
                    if (deepgramClient === client) cancelRecording()
                }
            },
            onStreamClosed = {
                FileLogger.log(TAG, "onStreamClosed")
                scope.launch { commitCloudResults() }
            }
        )
        deepgramClient = client
        client.connect()

        // Stream audio chunks to Deepgram
        recorder.onAudioChunk = { bytes -> client.sendAudio(bytes) }
        if (!recorder.start()) {
            Log.e(TAG, "Failed to start audio recording")
            Toast.makeText(context, "Microphone unavailable", Toast.LENGTH_SHORT).show()
            client.forceClose()
            deepgramClient = null
            onStateChanged?.invoke(RecordingState.IDLE)
            return
        }
        Haptics.vibrate(context, 50)
        onStateChanged?.invoke(RecordingState.RECORDING)
        armMaxDuration()
    }

    private fun startLocalRecording() {
        Log.d(TAG, "Starting local recording (Parakeet)")
        if (sherpaClient == null) {
            if (!sherpaModelManager.isInstalled()) {
                Toast.makeText(context, "Parakeet model not downloaded — open Whisper settings.", Toast.LENGTH_LONG).show()
                return
            }
            onStateChanged?.invoke(RecordingState.TRANSCRIBING)
            Log.d(TAG, "Loading Parakeet on first use...")
            if (!loadSherpaSync()) {
                onStateChanged?.invoke(RecordingState.IDLE)
                Toast.makeText(context, "Failed to load Parakeet model.", Toast.LENGTH_LONG).show()
                return
            }
        }

        val client = sherpaClient ?: return
        lateinit var transcriber: StreamingTranscriber
        transcriber = StreamingTranscriber(client, vad, liveText) { text ->
            // bound to its own session: a late partial must never land in a later dictation
            scope.launch { if (streaming === transcriber) onPartialResult?.invoke(postProcess(text)) }
        }
        streaming = transcriber
        recorder.onAudioChunk = null
        recorder.onSamples = { samples -> transcriber.feed(samples) }
        if (!recorder.start()) {
            Log.e(TAG, "Failed to start audio recording")
            Toast.makeText(context, "Microphone unavailable", Toast.LENGTH_SHORT).show()
            onStateChanged?.invoke(RecordingState.IDLE)
            return
        }
        Haptics.vibrate(context, 50)
        onStateChanged?.invoke(RecordingState.RECORDING)
        armMaxDuration()
    }

    private fun armMaxDuration() {
        maxDurationJob?.cancel()
        maxDurationJob = scope.launch {
            delay(MAX_RECORDING_MS)
            if (recorder.isActive) {
                Toast.makeText(context, R.string.dictation_max_duration_reached, Toast.LENGTH_SHORT).show()
                stopRecording()
            }
        }
    }

    /** Every engine result goes through the post-processor before being typed. */
    private fun emitResult(rawText: String) {
        val text = postProcess(rawText)
        FileLogger.log(TAG, "emitResult: ${rawText.length} -> ${text.length} chars")
        // Always delivered, even empty: an empty commit clears provisional (composing) text
        onTranscriptionResult?.invoke(text)
    }

    private fun stopRecording() {
        maxDurationJob?.cancel()
        maxDurationJob = null
        Haptics.vibrate(context, 100)
        if (deepgramClient != null) {
            stopCloudRecording()
        } else {
            stopLocalRecording()
        }
    }

    private fun stopCloudRecording() {
        FileLogger.log(TAG, "stopCloudRecording — hasPendingFinal=${deepgramClient?.hasPendingFinal}")
        recorder.onAudioChunk = null
        recorder.stop()
        onStateChanged?.invoke(RecordingState.TRANSCRIBING)

        val client = deepgramClient
        if (client != null && !client.hasPendingFinal) {
            // All final results already received — commit immediately
            FileLogger.log(TAG, "No pending results — committing immediately")
            commitCloudResults()
            return
        }

        client?.closeGracefully()

        // Failsafe: reduced to 2s since we only wait when there's actually pending audio
        cloudTimeoutJob = scope.launch {
            delay(2000)
            if (deepgramClient != null) {
                FileLogger.log(TAG, "TIMEOUT 2s — forcing commit")
                commitCloudResults()
            }
        }
    }

    private fun commitCloudResults() {
        val client = deepgramClient ?: return // already committed
        cloudTimeoutJob?.cancel()
        cloudTimeoutJob = null
        val (fullText, segments) = synchronized(finalSegments) { finalSegments.joinToString(" ").trim() to finalSegments.size }
        FileLogger.log(TAG, "commitCloudResults: ${fullText.length} chars ($segments segments)")
        emitResult(fullText)
        client.forceClose()
        deepgramClient = null
        onStateChanged?.invoke(RecordingState.IDLE)
    }

    private fun stopLocalRecording() {
        recorder.onSamples = null
        recorder.stop()
        val transcriber = streaming
        streaming = null
        if (transcriber == null) {
            onStateChanged?.invoke(RecordingState.IDLE)
            return
        }
        onStateChanged?.invoke(RecordingState.TRANSCRIBING)
        isTranscribing = true
        transcriber.finish { finalText ->
            scope.launch {
                try {
                    emitResult(finalText)
                } finally {
                    isTranscribing = false
                    onStateChanged?.invoke(RecordingState.IDLE)
                }
            }
        }
    }

    private fun postProcess(rawText: String): String =
        TranscriptPostProcessor.process(rawText, language, postProcessOptions)

    @Synchronized
    private fun loadSherpaSync(): Boolean = loadSherpaInternal()

    private fun loadSherpaInternal(): Boolean {
        if (sherpaClient != null) return true
        return try {
            val dir = sherpaModelManager.getModelDir()
            sherpaClient = SherpaClient(dir)
            if (vad == null) vad = SherpaClient.createVad(context.assets)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to init SherpaClient", e)
            false
        }
    }

    fun release() {
        transcriptionJob?.cancel()
        deepgramClient?.forceClose()
        deepgramClient = null
        recorder.onAudioChunk = null
        recorder.onSamples = null
        streaming?.discard()
        streaming = null
        scope.cancel()
        runBlocking(Dispatchers.IO) {
            sherpaClient?.release()
            sherpaClient = null
            vad?.release()
            vad = null
        }
    }
}
