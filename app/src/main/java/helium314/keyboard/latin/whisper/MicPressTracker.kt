// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

/** How the mic button reacts, see [MicPressTracker]. Stored lower-case in prefs. */
enum class MicButtonMode {
    /** Quick tap starts and the next tap stops; a long press is push-to-talk. Default. */
    AUTO,
    /** Recording lasts exactly as long as the finger stays on the button. */
    HOLD,
    /** Every tap toggles; releasing never stops. */
    TOGGLE;

    companion object {
        fun fromPref(value: String?): MicButtonMode =
            entries.find { it.name.equals(value, ignoreCase = true) } ?: AUTO
    }
}

/**
 * Turns raw press/release events of the mic button into start/stop decisions.
 * Pure logic, no Android dependency, so it is unit-tested.
 */
class MicPressTracker(
    private val tapThresholdMs: Long = TAP_THRESHOLD_MS,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    enum class Action { START, STOP, NONE }

    private var pressedAt = 0L
    private var pressStopped = false

    fun onPress(recording: Boolean): Action {
        if (recording) {
            // Second tap while recording (AUTO / TOGGLE, or a toggle started from the keyboard key)
            pressStopped = true
            return Action.STOP
        }
        pressStopped = false
        pressedAt = clock()
        return Action.START
    }

    fun onRelease(mode: MicButtonMode, recording: Boolean): Action {
        if (pressStopped) {
            pressStopped = false
            return Action.NONE
        }
        if (!recording) return Action.NONE
        return when (mode) {
            MicButtonMode.HOLD -> Action.STOP
            MicButtonMode.TOGGLE -> Action.NONE
            MicButtonMode.AUTO -> if (clock() - pressedAt < tapThresholdMs) Action.NONE else Action.STOP
        }
    }

    companion object {
        /** Shorter than this is a tap, longer is a hold (push-to-talk). */
        const val TAP_THRESHOLD_MS = 400L
    }
}
