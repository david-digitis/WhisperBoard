// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

import helium314.keyboard.latin.whisper.MicPressTracker.Action
import kotlin.test.Test
import kotlin.test.assertEquals

class MicPressTrackerTest {
    private var now = 1_000L
    private val tracker = MicPressTracker(tapThresholdMs = 400) { now }

    @Test fun autoTapStartsAndSecondTapStops() {
        assertEquals(Action.START, tracker.onPress(recording = false))
        now += 100
        assertEquals(Action.NONE, tracker.onRelease(MicButtonMode.AUTO, recording = true))
        now += 3000
        assertEquals(Action.STOP, tracker.onPress(recording = true))
        assertEquals(Action.NONE, tracker.onRelease(MicButtonMode.AUTO, recording = false))
    }

    @Test fun autoLongPressIsPushToTalk() {
        assertEquals(Action.START, tracker.onPress(recording = false))
        now += 1500
        assertEquals(Action.STOP, tracker.onRelease(MicButtonMode.AUTO, recording = true))
    }

    @Test fun holdModeStopsOnEveryRelease() {
        assertEquals(Action.START, tracker.onPress(recording = false))
        now += 50
        assertEquals(Action.STOP, tracker.onRelease(MicButtonMode.HOLD, recording = true))
    }

    @Test fun toggleModeIgnoresRelease() {
        assertEquals(Action.START, tracker.onPress(recording = false))
        now += 5000
        assertEquals(Action.NONE, tracker.onRelease(MicButtonMode.TOGGLE, recording = true))
        assertEquals(Action.STOP, tracker.onPress(recording = true))
    }

    @Test fun releaseWithoutRecordingDoesNothing() {
        assertEquals(Action.NONE, tracker.onRelease(MicButtonMode.HOLD, recording = false))
    }
}

class TranscriptPostProcessorTest {
    private val defaults = PostProcessOptions()
    private fun fr(s: String, o: PostProcessOptions = defaults) = TranscriptPostProcessor.process(s, "fr", o)
    private fun en(s: String, o: PostProcessOptions = defaults) = TranscriptPostProcessor.process(s, "en", o)

    @Test fun frenchSpokenPunctuation() {
        assertEquals("Bonjour à tous ?", fr("bonjour à tous point d'interrogation"))
        assertEquals("C'est fini. Ensuite on verra", fr("c'est fini point Ensuite on verra"))
        assertEquals("C'est fini.", fr("c'est fini point."))
        assertEquals("Oui, bien sûr.", fr("oui virgule bien sûr point"))
    }

    @Test fun frenchAmbiguousWordsAreKept() {
        assertEquals("Le point de vue est clair", fr("le point de vue est clair"))
        assertEquals("3 virgule 5", fr("3 virgule 5"))
    }

    @Test fun lineBreaks() {
        assertEquals("Première ligne\nDeuxième ligne", fr("première ligne à la ligne deuxième ligne"))
        assertEquals("One\n\nTwo", en("one new paragraph two"))
    }

    @Test fun englishCommandsAndFillers() {
        assertEquals("Hello. How are you?", en("hello full stop how are you question mark"))
        assertEquals("I think that works", en("um I think uh that works"))
        assertEquals("Yes.", en("yes period"))
        assertEquals("The period of time", en("the period of time"))
    }

    @Test fun userReplacementsComeFirst() {
        val options = PostProcessOptions(replacements = listOf("digitisse" to "Digitis"))
        assertEquals("Bienvenue chez Digitis.", fr("bienvenue chez digitisse point", options))
    }

    @Test fun typographyPerLanguage() {
        assertEquals("Ça va ?", fr("ça va?"))
        assertEquals("Ok?", en("ok ?"))
        assertEquals("Oui, non", fr("oui ,non"))
    }

    @Test fun noDuplicatePunctuation() {
        assertEquals("C'est fini.", fr("C'est fini. point"))
    }

    @Test fun switchesOff() {
        val off = PostProcessOptions(voiceCommands = false, removeFillers = false)
        assertEquals("Euh bonjour point", fr("euh bonjour point", off))
    }

    @Test fun parsesReplacementRules() {
        val rules = PostProcessOptions.parseReplacements("a => b\n# comment\n c = d \nbad line\n => x")
        assertEquals(listOf("a" to "b", "c" to "d"), rules)
    }
}

class SegmentJoinAndActionTest {
    private val fr = PostProcessOptions()

    @Test fun midSentenceSegmentLosesItsCapital() {
        assertEquals("le nouveau modèle avec", TranscriptPostProcessor.joinSegments("le nouveau modèle", "Avec"))
        assertEquals("C'est fini. Avec", TranscriptPostProcessor.joinSegments("C'est fini.", "Avec"))
        assertEquals("ligne\nAvec", TranscriptPostProcessor.joinSegments("ligne\n", "Avec"))
        assertEquals("Avec", TranscriptPostProcessor.joinSegments("", "Avec"))
    }

    @Test fun capitalizedNamesAndAcronymsAreKept() {
        assertEquals("chez NVIDIA", TranscriptPostProcessor.joinSegments("chez", "NVIDIA"))
        assertEquals("déjà 3 fois", TranscriptPostProcessor.joinSegments("déjà", "3 fois"))
    }

    @Test fun trailingSendIsDetached() {
        val r = TranscriptPostProcessor.processWithAction("bonjour à tous, envoie.", "fr", fr)
        assertEquals("Bonjour à tous", r.text)
        assertEquals(DictationAction.SEND, r.action)
        val en = TranscriptPostProcessor.processWithAction("see you tomorrow send", "en", fr)
        assertEquals("See you tomorrow", en.text)
        assertEquals(DictationAction.SEND, en.action)
    }

    @Test fun cancelAloneOrAtTheEnd() {
        val alone = TranscriptPostProcessor.processWithAction("Annule.", "fr", fr)
        assertEquals("", alone.text)
        assertEquals(DictationAction.CANCEL, alone.action)
        val atEnd = TranscriptPostProcessor.processWithAction("je voulais dire autre chose annule", "fr", fr)
        assertEquals("Je voulais dire autre chose", atEnd.text)
        assertEquals(DictationAction.CANCEL, atEnd.action)
    }

    @Test fun actionWordsInsideTheTextAreLeftAlone() {
        val r = TranscriptPostProcessor.processWithAction("je t'envoie le fichier demain", "fr", fr)
        assertEquals("Je t'envoie le fichier demain", r.text)
        assertEquals(null, r.action)
        val off = TranscriptPostProcessor.processWithAction("bonjour envoie", "fr", PostProcessOptions(voiceCommands = false))
        assertEquals(null, off.action)
    }
}
