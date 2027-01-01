package com.example.textprocessor

/** Pure Kotlin text operations; no Android or UI dependencies. */
data class TextStats(
    val characters: Int = 0,
    val words: Int = 0,
    val lines: Int = 1,
    val paragraphs: Int = 0
)

object TextProcessor {
    private val spaces = Regex("[ \\t]+")
    private val emptyLines = Regex("\\n[ \\t]*\\n(?:[ \\t]*\\n)+")
    private val paragraphBreak = Regex("\\n[ \\t]*\\n")
    private val words = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*(?:[-'’][\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*)*")
    private val prefixes = Regex("(?m)^[ \\t]*(?:(?:#{1,6}|>|[•▪◦‣*])[ \\t]+)+")
    private val rules = Regex("(?m)^[ \\t]*(?:-{3,}|\\*{3,}|_{3,})[ \\t]*$")
    private val longDashes = Regex("[ \\t]*[\\u2012-\\u2015\\u2E3A\\u2E3B\\uFE31\\uFE32\\uFE58][ \\t]*")
    private val quotationMarks = "«»“”„‟‹›〝〞〟＂「」『』❝❞"
    private val apostrophes = "‘’‚‛"
    private val protectedContent = Regex(
        """(`+)[\s\S]*?\1|\\[*_\-.!#\[\]()`>+]|(?:https?://|ftp://|www\.)[^\s\p{Z}\u200B<>"«»“”„‟‹›〝〞〟＂「」『』❝❞‘’‚‛]+""",
        RegexOption.IGNORE_CASE
    )
    private val markup = listOf("***", "___", "**", "__", "*", "_")

    private val homoglyphs = mapOf(
        'А' to 'A', 'В' to 'B', 'Е' to 'E', 'К' to 'K', 'М' to 'M', 'Н' to 'H',
        'О' to 'O', 'Р' to 'P', 'С' to 'C', 'Т' to 'T', 'У' to 'Y', 'Х' to 'X',
        'а' to 'a', 'е' to 'e', 'о' to 'o', 'р' to 'p', 'с' to 'c', 'у' to 'y', 'х' to 'x',
        'І' to 'I', 'і' to 'i', 'Ј' to 'J', 'ј' to 'j', 'Ѕ' to 'S', 'ѕ' to 's'
    )

    fun replaceWithHomoglyphs(input: String): String = protect(input) { text ->
        buildString(text.length) {
            for (char in text) append(homoglyphs[char] ?: char)
        }
    }

    fun removeHiddenChars(input: String): String = protect(input, ::stripFormatting)
    fun smartNormalize(input: String): String = protect(input, ::normalizeTypography)
    fun denormalizeQuotes(input: String): String = protect(input, ::normalizeQuotes)
    fun denormalizeDashes(input: String): String = protect(input, ::normalizeDashes)

    fun fullClean(input: String): String = protect(input) { text ->
        removeExtraSpaces(normalizeTypography(fixParagraphs(stripFormatting(text))))
    }

    fun removeExtraSpaces(input: String): String = normalizeLines(input).split('\n')
        .joinToString("\n") { spaces.replace(it.trim(), " ") }.trim()

    fun toSingleLine(input: String): String = spaces.replace(normalizeLines(input).replace('\n', ' '), " ").trim()

    fun fixParagraphs(input: String): String = emptyLines.replace(
        normalizeLines(input).split('\n').joinToString("\n") { it.trim() }, "\n\n"
    ).trim()

    fun computeStats(text: String): TextStats {
        if (text.isEmpty()) return TextStats()
        val normalized = normalizeLines(text)
        return TextStats(
            characters = text.codePointCount(0, text.length),
            words = words.findAll(text).count(),
            lines = normalized.count { it == '\n' } + 1,
            paragraphs = paragraphBreak.split(normalized).count { it.isNotBlank() }
        )
    }

    private fun normalizeLines(text: String): String = text.replace("\r\n", "\n")
        .replace('\r', '\n').replace('\u2028', '\n').replace("\u2029", "\n\n")

    private fun stripFormatting(input: String): String {
        // Preserve joiners, emoji, supplementary letters, music and mathematical symbols.
        var result = buildString(input.length) {
            for (c in normalizeLines(input)) when (c) {
                '\uFEFF', '\u2060', '\u00AD' -> Unit
                '\u200B', '\u00A0', '\u202F', in '\u2000'..'\u200A' -> append(' ')
                else -> append(c)
            }
        }
        do {
            val previous = result
            result = rules.replace(result, "")
            result = prefixes.replace(result, "")
            result = stripEmphasis(result)
        } while (result != previous)
        return removeExtraSpaces(fixParagraphs(result))
    }

    private fun normalizeTypography(text: String): String = normalizeDashes(normalizeQuotes(text))
        .replace("…", "...") // ASCII punctuation; do not rewrite runs of existing dots/numbers.

    private fun normalizeQuotes(text: String): String = buildString(text.length) {
        text.forEachIndexed { index, c ->
            when {
                c in quotationMarks -> append('"')
                c in apostrophes -> append(if (wordBefore(text, index) && wordAt(text, index + 1)) '\'' else '"')
                else -> append(c)
            }
        }
    }

    private fun normalizeDashes(text: String): String = longDashes.replace(text, " - ")
        .replace('\u2010', '-').replace('\u2011', '-').replace('\uFE63', '-').replace('\uFF0D', '-')

    private fun wordBefore(text: String, index: Int): Boolean = index > 0 && wordCodePoint(text.codePointBefore(index))
    private fun wordAt(text: String, index: Int): Boolean = index < text.length && wordCodePoint(text.codePointAt(index))
    private fun wordCodePoint(cp: Int): Boolean = Character.isLetterOrDigit(cp) || when (Character.getType(cp)) {
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(),
        Character.ENCLOSING_MARK.toInt(), Character.LETTER_NUMBER.toInt(), Character.OTHER_NUMBER.toInt() -> true
        else -> false
    }

    private fun protect(input: String, transform: (String) -> String): String {
        if (input.isEmpty()) return ""
        // Prefix is absent from input, so neither input text nor another protected span can collide.
        var prefix = "\uE000"
        while (input.contains(prefix)) prefix += '\uE000'
        val values = mutableListOf<String>()
        val masked = protectedContent.replace(input) { match ->
            var value = match.value
            var closing = ""
            if (!value.startsWith('`') && !value.startsWith('\\')) {
                for (marker in markup) {
                    val start = match.range.first - marker.length
                    if (start >= 0 && input.regionMatches(start, marker, 0, marker.length) && value.endsWith(marker)) {
                        value = value.dropLast(marker.length)
                        closing = marker
                        break
                    }
                }
            }
            values += value
            "$prefix${values.lastIndex}\uE001$closing"
        }
        return Regex(Regex.escape(prefix) + "([0-9]+)\uE001").replace(transform(masked)) {
            values[it.groupValues[1].toInt()]
        }
    }

    private data class Opener(val index: Int, val length: Int, val marker: Char)

    /** Linear delimiter pairing, avoiding arithmetic, intraword markers and cross-line matches. */
    private fun stripEmphasis(input: String): String {
        val removed = BooleanArray(input.length)
        val openers = java.util.ArrayDeque<Opener>()
        var i = 0
        while (i < input.length) {
            if (input[i] == '\n' || input[i] == '\r') openers.clear()
            if (input[i] != '*' && input[i] != '_') { i++; continue }
            val start = i
            val marker = input[i]
            while (i < input.length && input[i] == marker) i++
            val length = i - start
            if (length > 3) continue
            var remaining = length
            val canClose = start > 0 && !input[start - 1].isWhitespace() &&
                (i == input.length || (!wordAt(input, i) && input[i] != '_'))
            if (canClose) {
                while (!openers.isEmpty()) {
                    val opener = openers.peekLast() ?: break
                    if (opener.marker != marker || opener.length > remaining) break
                    openers.removeLast()
                    java.util.Arrays.fill(removed, opener.index, opener.index + opener.length, true)
                    java.util.Arrays.fill(removed, start + length - remaining, start + length - remaining + opener.length, true)
                    remaining -= opener.length
                }
            }
            val canOpen = i < input.length && !input[i].isWhitespace() &&
                (start == 0 || (!wordBefore(input, start) && input[start - 1] != '_'))
            if (remaining > 0 && canOpen) openers.addLast(Opener(start + length - remaining, remaining, marker))
        }
        return buildString(input.length) { input.forEachIndexed { index, c -> if (!removed[index]) append(c) } }
    }
}
