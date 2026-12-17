// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.content.Context
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

/** Read-only view of the dictation preferences, always fresh (no caching). */
class DictationPrefs(context: Context) {
    private val prefs = context.applicationContext.prefs()

    val language: String
        get() = prefs.getString(Settings.PREF_WHISPER_LANGUAGE, Defaults.PREF_WHISPER_LANGUAGE)!!

    val transcriptionMode: TranscriptionMode
        get() = TranscriptionMode.fromPref(prefs.getString(Settings.PREF_TRANSCRIPTION_MODE, Defaults.PREF_TRANSCRIPTION_MODE)!!)

    val deepgramApiKey: String
        get() = prefs.getString(Settings.PREF_DEEPGRAM_API_KEY, "")!!

    val liveText: Boolean
        get() = prefs.getBoolean(Settings.PREF_DICTATION_LIVE_TEXT, Defaults.PREF_DICTATION_LIVE_TEXT)

    val micButtonMode: MicButtonMode
        get() = MicButtonMode.fromPref(prefs.getString(Settings.PREF_MIC_BUTTON_MODE, Defaults.PREF_MIC_BUTTON_MODE))

    val keepModelLoaded: Boolean
        get() = prefs.getBoolean(Settings.PREF_KEEP_MODEL_LOADED, Defaults.PREF_KEEP_MODEL_LOADED)

    /** Set when an update removed the previous model folder: the UI explains the re-download. */
    val modelRedownloadNeeded: Boolean
        get() = prefs.getBoolean(Settings.PREF_MODEL_REDOWNLOAD, Defaults.PREF_MODEL_REDOWNLOAD)

    val postProcessOptions: PostProcessOptions
        get() = PostProcessOptions(
            voiceCommands = prefs.getBoolean(Settings.PREF_DICTATION_VOICE_COMMANDS, Defaults.PREF_DICTATION_VOICE_COMMANDS),
            removeFillers = prefs.getBoolean(Settings.PREF_DICTATION_REMOVE_FILLERS, Defaults.PREF_DICTATION_REMOVE_FILLERS),
            replacements = PostProcessOptions.parseReplacements(prefs.getString(Settings.PREF_DICTATION_REPLACEMENTS, "") ?: ""),
        )
}
