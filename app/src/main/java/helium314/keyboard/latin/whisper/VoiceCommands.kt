// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

/**
 * A spoken word that stands for a symbol.
 *
 * [ambiguous] words are also ordinary words ("point", "period", "Punkt"): they are only replaced
 * when the model itself marked a pause there (end of text, punctuation right after, or the next
 * word starts with a capital). Commas are not guarded that way (the next word stays lower-case),
 * only [notAfterDigit] protects "3 virgule 5" style numbers.
 */
data class VoiceCommand(
    val phrase: String,
    val symbol: String,
    val ambiguous: Boolean = false,
    val notAfterDigit: Boolean = false,
)

/** A word said last that is an order, not text: "annule" / "envoie". */
enum class DictationAction { CANCEL, SEND }

object VoiceCommands {

    const val NEW_LINE = "\n"
    const val NEW_PARAGRAPH = "\n\n"

    private val FR = listOf(
        VoiceCommand("point d'interrogation", "?"),
        VoiceCommand("point d'exclamation", "!"),
        VoiceCommand("points de suspension", "…"),
        VoiceCommand("point virgule", ";"),
        VoiceCommand("deux points", ":"),
        VoiceCommand("virgule", ",", notAfterDigit = true),
        VoiceCommand("point", ".", ambiguous = true, notAfterDigit = true),
        VoiceCommand("retour à la ligne", NEW_LINE),
        VoiceCommand("à la ligne", NEW_LINE),
        VoiceCommand("nouvelle ligne", NEW_LINE),
        VoiceCommand("nouveau paragraphe", NEW_PARAGRAPH),
        VoiceCommand("ouvrez la parenthèse", "("),
        VoiceCommand("ouvre la parenthèse", "("),
        VoiceCommand("fermez la parenthèse", ")"),
        VoiceCommand("ferme la parenthèse", ")"),
    )

    private val EN = listOf(
        VoiceCommand("question mark", "?"),
        VoiceCommand("exclamation mark", "!"),
        VoiceCommand("exclamation point", "!"),
        VoiceCommand("dot dot dot", "…"),
        VoiceCommand("ellipsis", "…"),
        VoiceCommand("semicolon", ";"),
        VoiceCommand("semi colon", ";"),
        VoiceCommand("full stop", "."),
        VoiceCommand("period", ".", ambiguous = true),
        VoiceCommand("comma", ",", notAfterDigit = true),
        VoiceCommand("colon", ":", ambiguous = true),
        VoiceCommand("new line", NEW_LINE),
        VoiceCommand("newline", NEW_LINE),
        VoiceCommand("new paragraph", NEW_PARAGRAPH),
        VoiceCommand("open bracket", "("),
        VoiceCommand("close bracket", ")"),
        VoiceCommand("open parenthesis", "("),
        VoiceCommand("close parenthesis", ")"),
    )

    private val NL = listOf(
        VoiceCommand("vraagteken", "?"),
        VoiceCommand("uitroepteken", "!"),
        VoiceCommand("puntkomma", ";"),
        VoiceCommand("dubbele punt", ":"),
        VoiceCommand("komma", ",", notAfterDigit = true),
        VoiceCommand("punt", ".", ambiguous = true, notAfterDigit = true),
        VoiceCommand("nieuwe regel", NEW_LINE),
        VoiceCommand("nieuwe alinea", NEW_PARAGRAPH),
        VoiceCommand("haakje openen", "("),
        VoiceCommand("haakje sluiten", ")"),
    )

    private val DE = listOf(
        VoiceCommand("Fragezeichen", "?"),
        VoiceCommand("Ausrufezeichen", "!"),
        VoiceCommand("Semikolon", ";"),
        VoiceCommand("Strichpunkt", ";"),
        VoiceCommand("Doppelpunkt", ":"),
        VoiceCommand("Komma", ",", notAfterDigit = true),
        VoiceCommand("Punkt", ".", ambiguous = true, notAfterDigit = true),
        VoiceCommand("neue Zeile", NEW_LINE),
        VoiceCommand("neuer Absatz", NEW_PARAGRAPH),
        VoiceCommand("Klammer auf", "("),
        VoiceCommand("Klammer zu", ")"),
    )

    private val FILLERS = mapOf(
        "fr" to listOf("euh", "heu", "hum", "hmm", "mmh"),
        "en" to listOf("um", "uh", "uhm", "erm", "hmm", "mhm"),
        "nl" to listOf("eh", "ehm", "uhm", "hmm"),
        "de" to listOf("äh", "ähm", "hm", "hmm", "mh"),
    )

    private val ACTIONS = mapOf(
        "fr" to mapOf(
            "annule" to DictationAction.CANCEL, "annuler" to DictationAction.CANCEL, "annulé" to DictationAction.CANCEL,
            "envoie" to DictationAction.SEND, "envoyer" to DictationAction.SEND, "envoyé" to DictationAction.SEND,
        ),
        "en" to mapOf(
            "cancel" to DictationAction.CANCEL, "undo" to DictationAction.CANCEL,
            "send" to DictationAction.SEND,
        ),
        "nl" to mapOf(
            "annuleer" to DictationAction.CANCEL, "annuleren" to DictationAction.CANCEL,
            "verstuur" to DictationAction.SEND, "versturen" to DictationAction.SEND,
            "verzend" to DictationAction.SEND, "verzenden" to DictationAction.SEND,
        ),
        "de" to mapOf(
            "abbrechen" to DictationAction.CANCEL, "rückgängig" to DictationAction.CANCEL,
            "senden" to DictationAction.SEND, "abschicken" to DictationAction.SEND,
        ),
    )

    /** Lower-case last words that trigger an action, for one language or all of them. */
    fun actions(language: String): Map<String, DictationAction> =
        ACTIONS[language.lowercase()] ?: ACTIONS.values.fold(emptyMap()) { acc, m -> acc + m }

    /** Longest phrases first, so "point virgule" wins over "point". */
    fun forLanguage(language: String): List<VoiceCommand> = when (language.lowercase()) {
        "fr" -> FR
        "en" -> EN
        "nl" -> NL
        "de" -> DE
        else -> FR + EN + NL + DE
    }.sortedByDescending { it.phrase.length }

    fun fillers(language: String): List<String> =
        FILLERS[language.lowercase()] ?: FILLERS.values.flatten().distinct()
}
