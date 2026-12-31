package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wasimaster.wmkeyboard.core.layout.BuiltInLayouts
import com.wasimaster.wmkeyboard.core.script.LanguageRegistry
import com.wasimaster.wmkeyboard.core.script.ScriptId
import com.wasimaster.wmkeyboard.core.script.ScriptRegistry
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.ime.KeyboardUiState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Types on the real Arabic layout and asks whether the keys produce Arabic.
 *
 * The emulator smoke script cannot do this: the keyboard draws its keys on a
 * canvas, so uiautomator's dump has no node for any of them, and `adb shell
 * input text` puts characters in the field without ever going through the
 * keyboard. This test composes the keyboard itself, so the keys are real nodes
 * it can tap, and every character it types goes through the app's own key
 * pipeline - the same `onKey` a finger reaches.
 *
 * What it does not cover: that the system binds the keyboard to a field (the
 * smoke script's install, selection and render steps do), and nothing about
 * switching language on screen.
 */
@RunWith(AndroidJUnit4::class)
class ArabicLayoutTypingTest {

    @get:Rule
    val compose = createComposeRule()

    /** A key whose label is a single Arabic letter, by text or by description. */
    private val arabicKey = SemanticsMatcher("an Arabic letter key") { node ->
        fun single(value: String) = value.length == 1 && value[0] in '\u0621'..'\u064A'
        val texts = node.config.getOrNull(SemanticsProperties.Text)?.map { it.text }.orEmpty()
        val described = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        texts.any(::single) || described.any(::single)
    }

    @Test
    fun theArabicLayoutTypesArabic() {
        val typed = mutableListOf<String>()
        val state = KeyboardUiState(
            settings = KeyboardSettings(enabledLayoutIds = listOf(BuiltInLayouts.ARABIC_ID)),
            layoutId = BuiltInLayouts.ARABIC_ID,
            language = LanguageRegistry.byId("ar"),
            script = ScriptRegistry[ScriptId.ARABIC],
        )
        compose.setContent {
            KeyboardThemeProvider(state.settings) {
                KeyboardScreen(
                    stateFlow = MutableStateFlow(state),
                    onKey = { typed += it.toString() },
                    onSuggestion = {},
                    onEmoji = {},
                    onEmojiQueryTap = {},
                    onPanelChange = {},
                    onClipboardItem = {},
                    onClipboardPin = {},
                    onClipboardDelete = {},
                )
            }
        }

        val keys = compose.onAllNodes(arabicKey)
        val found = runCatching { keys.fetchSemanticsNodes().size }.getOrDefault(0)
        assertTrue(
            "the Arabic layout drew no letter keys the test could see (found $found). " +
                "The keys are drawn on a canvas, or the layout did not open on Arabic.",
            found >= 5,
        )

        repeat(3) { index -> keys[index].performClick() }
        val letters = typed.filter { it.length == 1 && it[0] in '\u0621'..'\u064A' }
        assertTrue(
            "tapping three Arabic keys produced ${typed.size} callbacks and no Arabic letters: $typed",
            letters.size >= 3,
        )
    }
}
