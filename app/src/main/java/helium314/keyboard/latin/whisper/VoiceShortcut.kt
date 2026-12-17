// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import android.inputmethodservice.InputMethodService
import android.os.Build
import android.util.Log
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import java.util.Locale

private const val TAG = "VoiceShortcut"
private const val MODE_VOICE = "voice"
private const val MODE_KEYBOARD = "keyboard"

/**
 * WhisperBoard as the voice input of other keyboards.
 *
 * method.xml declares an auxiliary subtype with mode "voice". The mic key of HeliBoard, AOSP and
 * most other keyboards switches to the IME that offers such a subtype (Android's "shortcut IME").
 * When that happens LatinIME starts dictating at once and, once the text is typed, hands the
 * field back to the keyboard the user came from.
 *
 * Order matters: we go back with switchToPreviousInputMethod() *without* touching our own subtype
 * first. Any subtype change of ours is written to the system's IME history and would make
 * "previous" point at ourselves again. The other keyboard's subtype then replaces the stale voice
 * selection, and when the user later picks WhisperBoard again the framework chooses a keyboard
 * subtype by itself. Only when the session ends without a switch (keyboard hidden, nothing to
 * type) do we reset our subtype, so the next field does not start dictating on its own.
 */
object VoiceShortcut {

    fun isVoiceSubtype(subtype: InputMethodSubtype?): Boolean = subtype?.mode == MODE_VOICE

    /** True when the system's current subtype for us is the voice one, i.e. another keyboard sent us here. */
    fun requestedNow(ims: InputMethodService): Boolean =
        isVoiceSubtype(imm(ims).currentInputMethodSubtype)

    /** Dictation done: back to the keyboard that asked for voice input. False if there is none. */
    fun returnToPreviousKeyboard(ims: InputMethodService): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ims.switchToPreviousInputMethod()
        } else {
            val token = ims.window.window?.attributes?.token
            @Suppress("DEPRECATION")
            token != null && imm(ims).switchToLastInputMethod(token)
        }
    } catch (e: Exception) {
        Log.w(TAG, "switch back failed: $e")
        false
    }

    /**
     * Puts our system subtype back on a keyboard one declared in method.xml (the system ignores
     * HeliBoard's custom "additional" subtypes), preferring the language of [locale].
     */
    fun resetSubtype(ims: InputMethodService, locale: Locale) {
        val imm = imm(ims)
        val info = imm.enabledInputMethodList.firstOrNull { it.packageName == ims.packageName } ?: return
        val subtype = keyboardSubtypeFor(info, locale) ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ims.switchInputMethod(info.id, subtype)
            } else {
                val token = ims.window.window?.attributes?.token ?: return
                @Suppress("DEPRECATION")
                imm.setInputMethodAndSubtype(token, info.id, subtype)
            }
        } catch (e: Exception) {
            Log.w(TAG, "resetSubtype failed: $e")
        }
    }

    private fun keyboardSubtypeFor(info: InputMethodInfo, locale: Locale): InputMethodSubtype? {
        val keyboardSubtypes = (0 until info.subtypeCount).map { info.getSubtypeAt(it) }
            .filter { it.mode == MODE_KEYBOARD }
        return keyboardSubtypes.firstOrNull { it.locale.equals(locale.toString(), ignoreCase = true) }
            ?: keyboardSubtypes.firstOrNull { it.locale.substringBefore('_').equals(locale.language, ignoreCase = true) }
            ?: keyboardSubtypes.firstOrNull()
    }

    private fun imm(ims: InputMethodService): InputMethodManager =
        ims.getSystemService(InputMethodService.INPUT_METHOD_SERVICE) as InputMethodManager
}
