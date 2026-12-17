// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.util.Log
import com.k2fsa.sherpa.onnx.Vad
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val TAG = "StreamingTranscriber"
private const val SAMPLE_RATE = 16000
private const val PARTIAL_INTERVAL_MS = 1000L
private const val MIN_PARTIAL_SAMPLES = SAMPLE_RATE * 3 / 2 // 1.5 s of audio before the first live text

/**
 * Local live dictation on top of the offline Parakeet model.
 *
 * The Silero VAD cuts the microphone stream into speech segments. Each finished segment is
 * transcribed at once and appended to the committed text; while the user is still talking, the
 * open segment is transcribed about once a second and shown as a provisional tail. Without a VAD
 * (asset missing or failed to load) everything is transcribed once at the end, as before.
 *
 * [feed] runs on the audio thread, decoding on one dedicated thread so results stay in order,
 * [onPartial] and the [finish] callback are invoked on that decode thread.
 */
class StreamingTranscriber(
    private val sherpa: SherpaClient,
    private val vad: Vad?,
    private val livePartials: Boolean,
    private val onPartial: (String) -> Unit,
) {
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, "WhisperDecode") }
    private val committed = StringBuilder()
    private var pending = FloatArray(SAMPLE_RATE * 20)
    private var pendingCount = 0
    private var segmentsSeen = 0
    private var lastPartialAt = 0L
    @Volatile private var partialRunning = false
    @Volatile private var finished = false

    @Synchronized
    fun feed(samples: FloatArray) {
        if (finished) return
        append(samples)
        val vad = vad ?: return
        vad.acceptWaveform(samples)
        if (drainSegments(vad)) {
            pendingCount = 0 // the closed segment and the silence after it are no longer needed
            return
        }
        maybeDecodePartial(vad)
    }

    /** Queues every segment the VAD has closed. Returns true if there was at least one. */
    private fun drainSegments(vad: Vad): Boolean {
        var any = false
        while (!vad.empty()) {
            val audio = vad.front().samples
            vad.pop()
            segmentsSeen++
            any = true
            executor.execute { commitSegment(audio) }
        }
        return any
    }

    private fun maybeDecodePartial(vad: Vad) {
        if (!livePartials || !vad.isSpeechDetected()) return
        if (pendingCount < MIN_PARTIAL_SAMPLES || partialRunning) return
        val now = System.currentTimeMillis()
        if (now - lastPartialAt < PARTIAL_INTERVAL_MS) return
        lastPartialAt = now
        partialRunning = true
        val audio = pending.copyOf(pendingCount)
        executor.execute {
            try {
                if (finished) return@execute
                val live = sherpa.transcribe(audio)
                if (live.isNotBlank() && !finished) onPartial(join(committedText(), live))
            } catch (e: Exception) {
                Log.w(TAG, "Partial decode failed", e)
            } finally {
                partialRunning = false
            }
        }
    }

    private fun commitSegment(audio: FloatArray) {
        val text = try {
            sherpa.transcribe(audio)
        } catch (e: Exception) {
            Log.w(TAG, "Segment decode failed", e)
            ""
        }
        if (text.isBlank()) return
        synchronized(committed) {
            val joined = TranscriptPostProcessor.joinSegments(committed.toString(), text)
            committed.setLength(0)
            committed.append(joined)
        }
        if (livePartials && !finished) onPartial(committedText())
    }

    /** Call once the recorder has stopped. [onFinal] gets the complete raw transcript. */
    fun finish(onFinal: (String) -> Unit) {
        val tail: FloatArray
        synchronized(this) {
            finished = true
            if (vad != null) {
                vad.flush()
                drainSegments(vad)
                // VAD never fired (very quiet speech?): fall back to the whole buffer
                tail = if (segmentsSeen == 0) pending.copyOf(pendingCount) else FloatArray(0)
                vad.reset()
            } else {
                tail = pending.copyOf(pendingCount)
            }
            pendingCount = 0
        }
        executor.execute {
            if (tail.isNotEmpty()) commitSegment(tail)
            onFinal(committedText())
        }
        executor.shutdown()
    }

    /** Keyboard closed mid-dictation: drop everything, nothing is typed. */
    fun discard() {
        synchronized(this) {
            finished = true
            pendingCount = 0
            vad?.let { it.clear(); it.reset() }
        }
        executor.shutdownNow()
    }

    private fun committedText(): String = synchronized(committed) { committed.toString() }

    private fun append(samples: FloatArray) {
        if (pendingCount + samples.size > pending.size) {
            pending = pending.copyOf(maxOf(pending.size * 2, pendingCount + samples.size))
        }
        System.arraycopy(samples, 0, pending, pendingCount, samples.size)
        pendingCount += samples.size
    }

    private fun join(done: String, live: String): String = TranscriptPostProcessor.joinSegments(done, live)
}
