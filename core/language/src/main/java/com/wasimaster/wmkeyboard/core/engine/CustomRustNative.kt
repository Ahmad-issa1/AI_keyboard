package com.wasimaster.wmkeyboard.core.engine

/**
 * Unified JNI bridge to our 3 Rust-ported native engines inside `libwm_engine_jni`:
 * 1. EmojiSearch
 * 2. EmojiSuggester
 * 3. ClipEntities (OTP / URL / Email / Phone)
 */
object CustomRustNative {
    init {
        NativeEngine.requireLoaded()
    }

    // 1. EmojiSearch
    external fun nativeBuildEmojiSearch(keywordsPerEntry: Array<String>): Long
    external fun nativeSearchEmoji(
        handle: Long,
        normalizedCode: String,
        limit: Int,
        enableStem: Boolean,
        langTag: String,
        bonusIndices: IntArray,
        bonusScores: IntArray,
    ): IntArray
    external fun nativeEmojiCompletions(
        handle: Long,
        typed: String,
        context: Array<String>,
        extraShortcodes: Array<String>,
        limit: Int,
    ): Array<String>

    // 2. EmojiSuggester
    external fun nativeBuildEmojiSuggester(
        emojis: Array<String>,
        keywordsPerEntry: Array<String>,
    ): Long
    external fun nativeSuggestEmoji(
        handle: Long,
        word: String,
        phraseHit: String,
        extraExact: Array<String>,
        extraSingular: Array<String>,
        limit: Int,
    ): Array<String>

    // 3. ClipEntities
    external fun nativeClipFindFirstEmail(text: String): String?
    external fun nativeClipSetUserOtpKeywords(words: Array<String>)
    external fun nativeClipParseOtpKeywords(raw: String): Array<String>
    external fun nativeClipIsDeniedOtpKeyword(text: String, startUtf16: Int): Boolean
    external fun nativeClipTrimUrlTail(raw: String): String
    external fun nativeClipScanText(text: String): Array<String>
}
