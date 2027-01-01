package com.example.textprocessor

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextProcessorScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun cleanup_rotationAndClipboard() {
        val source = "«Цена:» 100 — 200\n\nИсточник: https://example.org/a_b"
        val expected = "\"Цена:\" 100 - 200\n\nИсточник: https://example.org/a_b"
        compose.onNode(hasSetTextAction()).performTextInput(source)
        compose.onNodeWithText("Полная очистка текста").performScrollTo().performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(expected).assertExists()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText(expected).assertExists()
        compose.waitUntil(15000) {
            var focused = false
            compose.activityRule.scenario.onActivity { focused = it.hasWindowFocus() }
            focused
        }
        compose.onNodeWithContentDescription("Копировать результат").performClick()
        compose.activityRule.scenario.onActivity { current ->
            val clipboard = current.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            assertEquals(expected, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        }
    }

    @Test fun homoglyphs_showConvertedText() {
        compose.onNode(hasSetTextAction()).performTextInput("Сосна")
        compose.onNodeWithText("Гомоглифы").performScrollTo().performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithText("Cocнa").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Cocнa").assertExists()
    }

    @Test fun pureLogic_matchesAndroidRuntimeUnicodeBehavior() {
        val text = "𝄞 𠀀 😀 👩‍💻 می‌روم −2 --help 2 * 3 * 4"
        assertEquals(text, TextProcessor.fullClean(text))
        assertEquals("\"текст\" - пример...", TextProcessor.fullClean("> **«текст»** ⸺ пример…"))
        assertEquals(1, TextProcessor.computeStats("😀").characters)
        assertEquals("https://example.org - конец", TextProcessor.fullClean("https://example.org\u00A0— конец"))
    }
}
