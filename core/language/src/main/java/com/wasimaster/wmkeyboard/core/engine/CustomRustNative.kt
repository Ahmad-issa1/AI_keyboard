package com.wasimaster.wmkeyboard.core.engine

/**
 * Unified JNI bridge to our 6 Rust-ported native engines inside `libwm_engine_jni`:
 * 1. EmojiSearch
 * 2. EmojiSuggester
 * 3. ClipEntities (OTP / URL / Email / Phone)
 * 4. CalcEngine (Scientific Evaluator & Equation Solver)
 * 5. UrlCleaner (Tracking Parameter Stripper)
 * 6. SnippetMatcher (Trigger Expansion & Fuzzy Search)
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

    // 4. CalcEngine
    external fun nativeCalcEvalDouble(expr: String, useDegrees: Boolean): Double
    external fun nativeCalcEvalFormatted(expr: String, useDegrees: Boolean): String?
    external fun nativeCalcSolve(input: String, useDegrees: Boolean): String?

    // 5. UrlCleaner
    external fun nativeUrlClean(raw: String, extraStrip: Array<String>): String?
    external fun nativeUrlHasTracking(raw: String, extraStrip: Array<String>): Boolean
    external fun nativeUrlCleanInText(text: String, extraStrip: Array<String>): String?

    // 6. SnippetMatcher
    external fun nativeBuildSnippetIndex(
        triggers: Array<String>,
        titles: Array<String>,
        bodies: Array<String>,
    ): Long
    external fun nativeSnippetMatchAtEnd(handle: Long, textBeforeCursor: String): IntArray?
    external fun nativeSnippetSearch(handle: Long, query: String, limit: Int): IntArray?
}
