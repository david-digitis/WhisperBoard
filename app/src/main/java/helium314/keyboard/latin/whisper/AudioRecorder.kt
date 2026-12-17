package helium314.keyboard.latin.whisper

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log

private const val TAG = "AudioRecorder"
private const val SAMPLE_RATE = 16000

class AudioRecorder {
    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    @Volatile
    private var isRecording = false
    private var samples = ShortArray(SAMPLE_RATE * 30)
    private var sampleCount = 0

    /** Optional callback for streaming mode — receives raw PCM 16-bit chunks as ByteArray */
    var onAudioChunk: ((ByteArray) -> Unit)? = null

    /** Optional callback for local live dictation: float PCM chunks, nothing is accumulated. */
    var onSamples: ((FloatArray) -> Unit)? = null

    val isActive: Boolean get() = isRecording

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (isRecording) return true

        // Force cleanup of any leftover recording resources
        forceCleanup()

        synchronized(this) { sampleCount = 0 }

        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ) * 4

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize")
            recorder.release()
            return false
        }

        audioRecord = recorder
        isRecording = true

        recordingThread = Thread({
            val buffer = ShortArray(bufferSize / 2)
            recorder.startRecording()
            Log.d(TAG, "Recording started")

            while (isRecording) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val chunkCallback = onAudioChunk
                    val samplesCallback = onSamples
                    if (samplesCallback != null) {
                        samplesCallback(shortToFloat(buffer, read))
                    } else if (chunkCallback != null) {
                        // Streaming mode: convert shorts to little-endian bytes and send
                        val byteBuffer = java.nio.ByteBuffer.allocate(read * 2)
                            .order(java.nio.ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until read) {
                            byteBuffer.putShort(buffer[i])
                        }
                        chunkCallback(byteBuffer.array())
                    } else {
                        appendSamples(buffer, read) // local mode: accumulate
                    }
                }
            }

            try {
                recorder.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping AudioRecord", e)
            }
            try {
                recorder.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error releasing AudioRecord", e)
            }
            Log.d(TAG, "Recording stopped, $sampleCount samples collected")
        }, "WhisperAudioRecorder")

        recordingThread?.start()
        return true
    }

    fun stop(): FloatArray {
        isRecording = false
        recordingThread?.join(3000)
        if (recordingThread?.isAlive == true) {
            Log.w(TAG, "Recording thread still alive after join timeout, forcing cleanup")
            forceCleanup()
        }
        recordingThread = null
        audioRecord = null

        val data = synchronized(this) { samples.copyOf(sampleCount).also { sampleCount = 0 } }
        return shortToFloat(data)
    }

    private fun appendSamples(buffer: ShortArray, count: Int) = synchronized(this) {
        if (sampleCount + count > samples.size) {
            samples = samples.copyOf(maxOf(samples.size * 2, sampleCount + count))
        }
        System.arraycopy(buffer, 0, samples, sampleCount, count)
        sampleCount += count
    }

    private fun forceCleanup() {
        // Force-stop any lingering AudioRecord that wasn't properly released
        try {
            audioRecord?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error force-stopping AudioRecord", e)
        }
        try {
            audioRecord?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error force-releasing AudioRecord", e)
        }
        audioRecord = null

        // Interrupt lingering thread
        if (recordingThread?.isAlive == true) {
            Log.w(TAG, "Force-interrupting lingering recording thread")
            recordingThread?.interrupt()
            recordingThread?.join(500)
        }
        recordingThread = null
    }

    private fun shortToFloat(data: ShortArray, count: Int = data.size): FloatArray {
        return FloatArray(count) { i ->
            (data[i] / 32767.0f).coerceIn(-1f, 1f)
        }
    }
}
