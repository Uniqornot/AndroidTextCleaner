package com.example.textprocessor

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class TextProcessorTest(private val input: String, private val expected: String) {
    @Test fun fullClean_preservesContentAndIsIdempotent() {
        val result = TextProcessor.fullClean(input)
        assertEquals(expected, result)
        assertEquals(result, TextProcessor.fullClean(result))
    }

    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{index}: {0}")
        fun samples(): List<Array<String>> = listOf(
            arrayOf("", ""), arrayOf(" \t\r\n\n ", ""),
            arrayOf("«текст»", "\"текст\""), arrayOf("„текст“", "\"текст\""),
            arrayOf("‟текст”", "\"текст\""), arrayOf("‹текст›", "\"текст\""),
            arrayOf("〝текст〟", "\"текст\""), arrayOf("＂текст＂", "\"текст\""),
            arrayOf("「текст」", "\"текст\""), arrayOf("『текст』", "\"текст\""),
            arrayOf("❝текст❞", "\"текст\""), arrayOf("‘текст’", "\"текст\""),
            arrayOf("don't l’amour O’Neill", "don't l'amour O'Neill"),
            arrayOf("e\u0301’amour 𐐀’𐐨", "e\u0301'amour 𐐀'𐐨"),
            arrayOf("текст…", "текст..."), arrayOf("1.2.3 10...20", "1.2.3 10...20"),
            arrayOf("— начало", "- начало"), arrayOf("- начало", "- начало"),
            arrayOf("well-known --help --output=file −2", "well-known --help --output=file −2"),
            arrayOf("2 * 3 * 4 = 24", "2 * 3 * 4 = 24"), arrayOf("x**2 + y**2", "x**2 + y**2"),
            arrayOf("Цена: 100.25\n\nВведение: текст.", "Цена: 100.25\n\nВведение: текст."),
            arrayOf("1. Первый\n2) Второй\n\n2026. Год", "1. Первый\n2) Второй\n\n2026. Год"),
            arrayOf("𝄞 𝒜 𠀀 😀 © ™ ± ∞ ≠ ☀ ➕ 👩‍💻 می‌روم", "𝄞 𝒜 𠀀 😀 © ™ ± ∞ ≠ ☀ ➕ 👩‍💻 می‌روم"),
            arrayOf("\uFEFFсло\u00ADво\u2060", "слово"),
            arrayOf("первый\r\rвторой", "первый\n\nвторой"),
            arrayOf("первый\u2029второй", "первый\n\nвторой"),
            arrayOf("> ## Заголовок", "Заголовок"), arrayOf("***важно***", "важно"),
            arrayOf("**важно *курсив***", "важно курсив"), arrayOf("\\*буквально\\*", "\\*буквально\\*"),
            arrayOf("**https://example.org/a_b**", "https://example.org/a_b"),
            arrayOf("__https://example.org/a_b__", "https://example.org/a_b"),
            arrayOf("HTTPS://example.org/a...b/—x?q=100", "HTTPS://example.org/a...b/—x?q=100"),
            arrayOf("https://example.org\u00A0— конец", "https://example.org - конец"),
            arrayOf("https://example.org\u202F— конец", "https://example.org - конец"),
            arrayOf("https://example.org\u200B— конец", "https://example.org - конец"),
            arrayOf("`--help «a» — x…`", "`--help «a» — x…`"),
            arrayOf("> **«Цена:** 100 ⸺ 200»\r\n\r\nИсточник: https://example.org/a_b", "\"Цена: 100 - 200\"\n\nИсточник: https://example.org/a_b"),
            arrayOf("важная роль, таким образом, в заключение", "важная роль, таким образом, в заключение")
        ) + listOf('\u2012','\u2013','\u2014','\u2015','\u2E3A','\u2E3B','\uFE31','\uFE32','\uFE58').map {
            arrayOf("один${it}два\n${it}\nтри", "один - два\n-\nтри")
        }
    }
}

class TextProcessorEdgeTest {
    @Test fun homoglyphs_preserveCaseAndUnmappedCharacters() {
        val source = "АВЕКМНОРСТУХ аеорсух ІіЈјЅѕ\r\nЁж 42 😀 abc"
        val expected = "ABEKMHOPCTYX aeopcyx IiJjSs\r\nЁж 42 😀 abc"
        assertEquals(expected, TextProcessor.replaceWithHomoglyphs(source))
        assertEquals(expected, TextProcessor.replaceWithHomoglyphs(expected))
        assertEquals("", TextProcessor.replaceWithHomoglyphs(""))
    }

    @Test fun homoglyphs_preserveLinksAndCode() {
        val source = "**https://пример.рф/сосна** `Сосна` Сосна"
        assertEquals(
            "**https://пример.рф/сосна** `Сосна` Cocнa",
            TextProcessor.replaceWithHomoglyphs(source)
        )
        assertEquals("Сосна", TextProcessor.fullClean("Сосна"))
    }

    @Test fun individualActions_protectLinksAndCode() {
        val url = "HTTPS://example.org/a...b/—x?q=1"
        for (action in listOf(TextProcessor::removeHiddenChars, TextProcessor::smartNormalize,
            TextProcessor::denormalizeQuotes, TextProcessor::denormalizeDashes)) assertEquals(url, action(url))
        assertEquals("a - b\n - \nc", TextProcessor.smartNormalize("a—b\n—\nc"))
        assertEquals("a...b", TextProcessor.smartNormalize("a…b"))
    }
    @Test fun allQuotationMarks_areAscii() {
        for (quote in "«»“”„‟‹›〝〞〟＂「」『』❝❞") {
            assertEquals("\"слово\"", TextProcessor.smartNormalize("${quote}слово${quote}"))
        }
    }
    @Test fun statistics_supportUnicodeAndLineEndings() {
        assertEquals(TextStats(1,0,1,1), TextProcessor.computeStats("😀"))
        assertEquals(3, TextProcessor.computeStats("don't l’amour 𐐀’𐐨").words)
        assertEquals(2, TextProcessor.computeStats("a\r\rb").paragraphs)
        assertEquals(3, TextProcessor.computeStats("a\r\rb").lines)
        assertEquals(0, TextProcessor.computeStats(" \n\n ").paragraphs)
    }
    @Test fun whitespaceActions_doNotJoinLines() {
        assertEquals("one\ntwo\nthree", TextProcessor.removeExtraSpaces("  one\r\n two \rthree  "))
        assertEquals("one two three", TextProcessor.toSingleLine("one\r\ntwo\rthree"))
    }
    @Test fun privateUseTokens_doNotCollide() {
        val text = "\uE0000\uE001 \uE000\uE0001\uE001 https://example.org/a_b"
        assertEquals(text, TextProcessor.fullClean(text))
    }
    @Test fun longUnpairedMarkers_arePreserved() {
        val input = "*word ".repeat(30000)
        assertEquals(input.trimEnd(), TextProcessor.fullClean(input))
    }
    @Test fun manyUrls_arePreserved() {
        val text = (0 until 5000).joinToString("\n") { "https://example.org/a_b/$it...x" }
        assertEquals(text, TextProcessor.fullClean(text))
    }
    @Test fun mixedCorpus_isIdempotent() {
        val random = java.util.Random(42)
        val samples = listOf("**текст**","***важно***","- строка","— строка","> ## Тема",
            "https://example.org/a_b","__https://example.org/x__","2 * 3 * 4","x**2 + y**2",
            "\\*буквально\\*","`--help a...b`","𠀀 𝄞 −2","«цитата»","Цена: 100")
        repeat(300) {
            val text = (0..4).joinToString("\n\n") { samples[random.nextInt(samples.size)] }
            val once = TextProcessor.fullClean(text)
            assertEquals(once, TextProcessor.fullClean(once))
        }
    }
}
