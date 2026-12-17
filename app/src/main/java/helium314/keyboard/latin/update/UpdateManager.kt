// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.update

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "UpdateManager"
private const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
private const val PREF_LAST_CHECK = "update_last_check"

/**
 * Single source of truth for the in-app updater, observed by the settings screens.
 *
 * Flow: [check] -> [State.Available] -> [download] -> [State.Ready] -> [install].
 * Nothing is ever downloaded or installed without a tap from the user.
 */
object UpdateManager {

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data class UpToDate(val checkedAt: Long) : State
        data class Available(val release: ReleaseInfo) : State
        data class Downloading(val release: ReleaseInfo, val progress: Float) : State
        data class Ready(val release: ReleaseInfo, val apk: File) : State
        data class Failed(val release: ReleaseInfo?, val message: String) : State
    }

    var state: State by mutableStateOf(State.Idle)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    /** The release the UI is currently talking about, if any. */
    val currentRelease: ReleaseInfo?
        get() = when (val s = state) {
            is State.Available -> s.release
            is State.Downloading -> s.release
            is State.Ready -> s.release
            is State.Failed -> s.release
            else -> null
        }

    /** Called when settings open: at most one silent check per day, if the user left it enabled. */
    fun autoCheckIfDue(context: Context) {
        val prefs = context.prefs()
        if (!prefs.getBoolean(Settings.PREF_UPDATE_CHECK_AUTO, Defaults.PREF_UPDATE_CHECK_AUTO)) return
        if (state != State.Idle) return
        val elapsed = System.currentTimeMillis() - prefs.getLong(PREF_LAST_CHECK, 0L)
        if (elapsed < CHECK_INTERVAL_MS) return
        check(context)
    }

    fun check(context: Context) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        state = State.Checking
        job = scope.launch {
            state = try {
                val release = withContext(Dispatchers.IO) { UpdateChecker().fetchLatest() }
                val now = System.currentTimeMillis()
                app.prefs().edit { putLong(PREF_LAST_CHECK, now) }
                if (release != null && ReleaseVersion.isNewer(release.version, BuildConfig.VERSION_NAME)) {
                    State.Available(release)
                } else {
                    withContext(Dispatchers.IO) { UpdateDownloader(app).clear() }
                    State.UpToDate(now)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Update check failed: $e")
                State.Failed(null, e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun download(context: Context) {
        val release = currentRelease ?: return
        if (job?.isActive == true) return
        val downloader = UpdateDownloader(context.applicationContext)
        state = State.Downloading(release, 0f)
        job = scope.launch {
            state = try {
                var lastShown = 0f
                val apk = withContext(Dispatchers.IO) {
                    downloader.download(release) { progress ->
                        if (progress - lastShown >= 0.01f || progress >= 1f) {
                            lastShown = progress
                            scope.launch { state = State.Downloading(release, progress) }
                        }
                    }
                }
                State.Ready(release, apk)
            } catch (e: Exception) {
                Log.w(TAG, "Update download failed: $e")
                State.Failed(release, e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** Returns false when Android first needs the "install unknown apps" grant (settings opened). */
    fun install(context: Context): Boolean {
        val ready = state as? State.Ready ?: return false
        if (!ready.apk.exists()) {
            state = State.Available(ready.release)
            return false
        }
        if (!UpdateInstaller.canInstall(context)) {
            UpdateInstaller.requestInstallPermission(context)
            return false
        }
        UpdateInstaller.install(context, ready.apk)
        return true
    }

    fun reset() {
        if (job?.isActive == true) return
        state = State.Idle
    }
}
