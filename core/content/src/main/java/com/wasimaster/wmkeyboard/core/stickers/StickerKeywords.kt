package com.wasimaster.wmkeyboard.core.stickers

/**
 * The keywords field of the sticker editor: [CustomSticker.keywords] shown as
 * one line of text and read back into a list.
 *
 * Commas separate keywords, so a keyword can be a phrase ("good night").
 * Emoji need no separator at all — "😂🤣" is two keywords — and an emoji
 * typed inside a phrase is lifted out as a keyword of its own, since a phrase
 * with an emoji in the middle is something nobody would ever type to find it.
 */
object StickerKeywords {

    /** Most keywords one sticker keeps; the rest of a pasted list is dropped. */
    const val MAX_KEYWORDS = 40

    /** Longest keyword kept. Longer ones could never be typed as a trigger anyway. */
    const val MAX_LENGTH = StickerTriggerIndex.MAX_TRIGGER_LENGTH

    /** [keywords] as the one line the field shows. */
    fun format(keywords: List<String>): String =
        keywords.filter { it.isNotBlank() }.joinToString(", ")

    /**
     * What the user typed, as keywords: split on commas (and the Arabic,
     * full-width and ideographic ones), emoji lifted out one by one, blanks
     * and repeats dropped. Repeats are judged the way typing matches them, so
     * "Cat" and "cat" are one keyword and the first spelling is kept.
     */
    fun parse(text: String): List<String> {
        return emptyList()
    }

    /**
     * What the sticker panel's search box matches: the title and every
     * keyword, as one line, so a query can run across the two.
     */
    fun haystack(sticker: CustomSticker): String =
        (listOf(sticker.name) + sticker.keywords).filter { it.isNotBlank() }.joinToString(" ")

    /**
     * True for text with no letter, digit or combining mark in it: an emoji,
     * or a run of them. Such a keyword needs no word boundary around it to
     * match, and is the only kind the emoji panel offers stickers for. The
     * marks count as word because a vowel sign is half of a Bengali syllable;
     * the emoji's own variation selectors and keycap are marks too, and don't.
     */
    fun isEmoji(text: String): Boolean = text.isNotBlank() && text.all(::isEmojiChar)

    private fun isEmojiChar(c: Char): Boolean = when {
        c.isLetterOrDigit() || c.isWhitespace() -> false
        c.code in MODIFIERS -> true
        else -> !isMark(c.code)
    }

    private fun isMark(cp: Int): Boolean = when (Character.getType(cp).toByte()) {
        Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK -> true
        else -> false
    }

    /**
     * [text] cut into emoji-sized pieces: one per code point, except that a
     * zero-width joiner or non-joiner, a variation selector, a skin tone, a
     * combining mark (a keycap, a vowel sign) or a tag character stays with
     * what it modifies, and regional indicators pair up into flags. Close
     * enough to grapheme clusters for emoji, which is all this is asked about:
     * ordinary letters come out one at a time and are glued back together by
     * the caller.
     */
    internal fun clusters(text: String): List<String> {
        return emptyList()
    }

    private const val ZWJ = 0x200D
    private const val ZWNJ = 0x200C
    private val MODIFIERS = setOf(0xFE0E, 0xFE0F, 0x20E3)
    private val SKIN_TONES = 0x1F3FB..0x1F3FF
    private val TAGS = 0xE0020..0xE007F
    private val REGIONAL_INDICATORS = 0x1F1E6..0x1F1FF
    private val SEPARATORS = Regex("[,，،、;\\n]")
    private val WHITESPACE = Regex("\\s+")
}
