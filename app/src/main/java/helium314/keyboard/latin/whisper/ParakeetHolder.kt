// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.content.Context
import android.util.Log

private const val TAG = "ParakeetHolder"

/**
 * The one loaded Parakeet model of this process. It outlives the keyboard service so that, with
 * "keep the model loaded" on, dictation is instant even after the system unbound the keyboard
 * (typically after using another keyboard, see [ModelKeepAliveService]).
 */
object ParakeetHolder {
    @Volatile private var client: SherpaClient? = null

    /** The model if it is already in memory, without loading it. */
    fun peek(): SherpaClient? = client

    /** Loads the model on first call (seconds, call off the main thread). Null when not installed or broken. */
    @Synchronized
    fun get(context: Context): SherpaClient? {
        client?.let { return it }
        val manager = SherpaModelManager(context.applicationContext)
        if (!manager.isInstalled()) return null
        return try {
            SherpaClient(manager.getModelDir()).also { client = it }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load Parakeet", e)
            null
        }
    }

    @Synchronized
    fun release() {
        client?.release()
        client = null
    }
}
