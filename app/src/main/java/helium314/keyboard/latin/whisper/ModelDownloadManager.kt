// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Download state of the local model, shared by every screen that shows it (settings home card,
 * Whisper screen, welcome wizard) so a download started in one place is visible in the others.
 */
object ModelDownloadManager {

    sealed interface State {
        data object Missing : State
        data class Downloading(val progress: Float) : State
        data object Failed : State
        data object Installed : State
    }

    var state: State by mutableStateOf(State.Missing)
        private set

    /** True after an update removed the previous model: the UI says why a download is needed again. */
    var redownloadNeeded: Boolean by mutableStateOf(false)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun sizeMB(context: Context): Long = SherpaModelManager(context).totalDownloadSizeBytes() / 1_000_000

    fun refresh(context: Context) {
        val app = context.applicationContext
        if (state !is State.Downloading) {
            state = if (SherpaModelManager(app).isInstalled()) State.Installed else State.Missing
        }
        redownloadNeeded = DictationPrefs(app).modelRedownloadNeeded
    }

    fun download(context: Context) {
        if (state is State.Downloading) return
        val app = context.applicationContext
        state = State.Downloading(0f)
        scope.launch {
            val ok = SherpaModelManager(app).downloadModel { progress -> state = State.Downloading(progress) }
            state = if (ok) State.Installed else State.Failed
            if (ok) {
                app.prefs().edit { putBoolean(Settings.PREF_MODEL_REDOWNLOAD, false) }
                redownloadNeeded = false
                ModelKeepAliveService.sync(app)
            }
        }
    }

    fun delete(context: Context) {
        val app = context.applicationContext
        SherpaModelManager(app).deleteModel()
        ParakeetHolder.release()
        state = State.Missing
        ModelKeepAliveService.sync(app)
    }
}
