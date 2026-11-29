package com.wasimaster.wmkeyboard.core.stickers.dynamic

import com.wasimaster.wmkeyboard.core.stickers.StickerKeywords
import java.util.Locale

/**
 * The text side of dynamic stickers: what a message says once emoji and
 * punctuation are set aside, the emoji it carries (which say how it feels),
 * and the words it is laid out from.
 */
object DynText {

    /**
     * [text] in the form phrases are compared in: lower case, apostrophes
     * dropped ("can't" and "cant" are one phrase), every other punctuation
     * mark and every emoji turned into a space, runs of space folded. Letters
     * and the marks inside words (a Bengali vowel sign) are kept as they are.
     */
    fun normalize(text: String): String {
        return ""
    }

    /** The emoji in [text], in order, each as typed (with its selectors and tone). */
    fun emoji(text: String): List<String> = StickerKeywords.clusters(text).filter(::isPictographic)

    /**
     * [text] as it goes onto a sticker: emoji taken out (they would be drawn
     * in the template's font, which has none), whitespace folded, ends
     * trimmed. Punctuation stays: "Thanks!" keeps its "!".
     */
    fun display(text: String): String {
        return ""
    }

    /** The words of [text] for laying out: [display] split on spaces. */
    fun words(text: String): List<String> = display(text).split(' ').filter { it.isNotEmpty() }

    /** How many words [text] has, emoji and punctuation not counted. */
    fun wordCount(text: String): Int = normalize(text).split(' ').count { it.isNotEmpty() }

    /** [text] cased as [case] asks, in [locale] (Turkish dotted I and the like). */
    fun applyCase(text: String, case: TextCase?, locale: Locale = Locale.getDefault()): String = when (case) {
        null, TextCase.KEEP -> text
        TextCase.UPPER -> text.uppercase(locale)
        TextCase.LOWER -> text.lowercase(locale)
        TextCase.TITLE -> text.split(' ').joinToString(" ") { word ->
            word.lowercase(locale).replaceFirstChar { it.titlecase(locale) }
        }
    }

    /**
     * True for an emoji: a cluster carrying a symbol from the emoji blocks, a
     * regional-indicator flag, or a keycap. Plain punctuation is not one,
     * though [StickerKeywords.isEmoji] counts it, since there it only means
     * "needs no word boundary".
     */
    fun isPictographic(cluster: String): Boolean {
        return false
    }

    /** Letters, digits and the marks that live inside words. */
    private fun isApostrophe(cp: Int): Boolean = cp == '\''.code || cp == RIGHT_QUOTE || cp == MODIFIER_APOSTROPHE

    private const val KEYCAP = 0x20E3
    /** Mahjong tiles through Symbols and Pictographs Extended-A: every emoji block past the BMP. */
    private val EMOJI_BLOCKS = 0x1F000..0x1FAFF
    private const val RIGHT_QUOTE = 0x2019
    private const val MODIFIER_APOSTROPHE = 0x02BC
}
