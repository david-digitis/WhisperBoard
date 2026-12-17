// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.whisper

data class PostProcessOptions(
    val voiceCommands: Boolean = true,
    val removeFillers: Boolean = true,
    /** User rules, applied first: heard word -> wanted word (case-insensitive, whole words). */
    val replacements: List<Pair<String, String>> = emptyList(),
) {
    companion object {
        /** One rule per line, "heard => wanted" (also accepts "heard = wanted"). */
        fun parseReplacements(pref: String): List<Pair<String, String>> =
            pref.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val sep = if ("=>" in line) "=>" else "="
                    val parts = line.split(sep, limit = 2)
                    if (parts.size != 2) return@mapNotNull null
                    val from = parts[0].trim()
                    val to = parts[1].trim()
                    if (from.isEmpty()) null else from to to
                }
                .toList()
    }
}

/**
 * Cleans what the speech model returns before it is typed: user replacements, filler words,
 * spoken punctuation ("point d'interrogation", "new line"), spacing and sentence capitals.
 * Pure text processing, unit-tested, shared by the local and the cloud engines.
 */
object TranscriptPostProcessor {

    private const val NOT_IN_WORD_BEFORE = """(?<![\p{L}\p{N}])"""
    private const val NOT_IN_WORD_AFTER = """(?![\p{L}\p{N}])"""
    private val MULTI_SPACE = Regex("[ \\t\\u00A0]+")
    private val SPACE_AROUND_NEWLINE = Regex(" *\n *")
    private val SPACE_BEFORE_PUNCT = Regex("""\s+([.,;:!?…)])""")
    private val SPACE_AFTER_OPEN = Regex("""\(\s+""")
    private val MISSING_SPACE_AFTER = Regex("""([,;!?])(?=\p{L})|(\.)(?=\p{Lu})""")
    private val FR_HIGH_PUNCT = Regex("""(?<=\p{L})([?!;])|(?<=\p{L})(:)(?=\s|$)""")
    private val SENTENCE_START = Regex("""(^|[.!?…]\s+|\n\s*)(\p{Ll})""")
    private val SENTENCE_END = Regex("""[.!?…:\n]\s*$""")
    private val TRAILING_WORD = Regex("""(?:^|\s)(\p{L}+)[\s.!?,;:…]*$""")

    /** What a dictation becomes once typed: the text, and an order said as the last word, if any. */
    data class Result(val text: String, val action: DictationAction?)

    /** [process], then detaches a trailing "annule" / "envoie" when voice commands are on. */
    fun processWithAction(raw: String, language: String, options: PostProcessOptions): Result {
        val text = process(raw, language, options)
        if (!options.voiceCommands) return Result(text, null)
        val (stripped, action) = splitTrailingAction(text, language)
        return Result(stripped, action)
    }

    /**
     * Glues two decoded segments. The model capitalizes the first word of every segment, which is
     * wrong when the previous segment stopped mid-sentence (a breath, a short pause). Names and
     * acronyms spelled in capitals are left alone.
     */
    fun joinSegments(done: String, next: String): String {
        if (done.isBlank()) return next
        if (next.isEmpty()) return done
        val glued = if (SENTENCE_END.containsMatchIn(done)) next else lowercaseFirstWord(next)
        return if (done.endsWith('\n')) done + glued else "$done $glued"
    }

    private fun lowercaseFirstWord(text: String): String {
        val first = text.first()
        val second = text.getOrNull(1)
        if (!first.isUpperCase() || second == null || !second.isLowerCase()) return text
        return first.lowercaseChar() + text.substring(1)
    }

    internal fun splitTrailingAction(text: String, language: String): Pair<String, DictationAction?> {
        val match = TRAILING_WORD.find(text) ?: return text to null
        val action = VoiceCommands.actions(language)[match.groupValues[1].lowercase()] ?: return text to null
        val rest = text.substring(0, match.range.first).trimEnd(' ', ',', ';', ':')
        return rest to action
    }

    fun process(raw: String, language: String, options: PostProcessOptions): String {
        var text = raw.replace(MULTI_SPACE, " ").trim()
        if (text.isEmpty()) return text
        text = applyReplacements(text, options.replacements)
        if (options.removeFillers) text = removeFillers(text, language)
        if (options.voiceCommands) text = applyVoiceCommands(text, language)
        text = fixSpacing(text, language)
        text = capitalizeSentences(text)
        return text.replace(MULTI_SPACE, " ").replace(SPACE_AROUND_NEWLINE, "\n").trim()
    }

    internal fun applyReplacements(text: String, rules: List<Pair<String, String>>): String {
        var out = text
        for ((from, to) in rules) {
            val regex = Regex("(?iu)$NOT_IN_WORD_BEFORE${Regex.escape(from)}$NOT_IN_WORD_AFTER")
            out = out.replace(regex) { to }
        }
        return out
    }

    internal fun removeFillers(text: String, language: String): String {
        val words = VoiceCommands.fillers(language)
        if (words.isEmpty()) return text
        val alternatives = words.joinToString("|") { Regex.escape(it) }
        // A filler keeps the punctuation that follows it ("pense euh." -> "pense."), drops a comma.
        val regex = Regex("""(?iu)\s*(?<![\p{L}\p{N}'’-])(?:$alternatives)(?![\p{L}\p{N}'’-]),?""")
        return text.replace(regex, "")
    }

    internal fun applyVoiceCommands(text: String, language: String): String {
        var out = text
        for (command in VoiceCommands.forLanguage(language)) {
            out = applyCommand(out, command)
        }
        return out
    }

    private fun applyCommand(text: String, command: VoiceCommand): String {
        val phrase = Regex.escape(command.phrase)
            .replace(" ", """\E[\s-]+\Q""")
            .replace("'", """\E['’]\Q""")
        // Leading/trailing whitespace is part of the match so spacing can be rebuilt cleanly.
        val regex = Regex("""(?iu)\s*$NOT_IN_WORD_BEFORE$phrase$NOT_IN_WORD_AFTER\s*([.,;:!?…])?\s*""")
        return regex.replace(text) { match ->
            val before = text.substring(0, match.range.first)
            val after = text.substring(match.range.last + 1)
            val modelPunctuation = match.groupValues[1].isNotEmpty()
            val atEnd = after.isEmpty()
            val pauseConfirmed = atEnd || modelPunctuation || after.first().isUpperCase() || after.first() == '\n'
            when {
                command.ambiguous && !pauseConfirmed -> match.value
                command.notAfterDigit && before.trimEnd().lastOrNull()?.isDigit() == true -> match.value
                before.trimEnd().endsWith(command.symbol) && command.symbol.length == 1 -> " "
                else -> render(command.symbol, atEnd)
            }
        }
    }

    private fun render(symbol: String, atEnd: Boolean): String = when (symbol) {
        VoiceCommands.NEW_LINE, VoiceCommands.NEW_PARAGRAPH -> symbol
        "(" -> " ("
        else -> if (atEnd) symbol else "$symbol "
    }

    internal fun fixSpacing(text: String, language: String): String {
        var out = text.replace(SPACE_BEFORE_PUNCT, "$1").replace(SPACE_AFTER_OPEN, "(")
        out = out.replace(MISSING_SPACE_AFTER) { m -> (m.groupValues[1] + m.groupValues[2]) + " " }
        if (language.equals("fr", ignoreCase = true)) {
            out = out.replace(FR_HIGH_PUNCT) { m -> " " + m.groupValues[1] + m.groupValues[2] }
        }
        return out
    }

    internal fun capitalizeSentences(text: String): String =
        text.replace(SENTENCE_START) { m -> m.groupValues[1] + m.groupValues[2].uppercase() }
}
