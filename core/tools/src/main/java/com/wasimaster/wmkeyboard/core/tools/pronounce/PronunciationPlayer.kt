package com.wasimaster.wmkeyboard.core.tools.pronounce

import java.util.Locale

/**
 * The speaker button on a definition card, with recordings (#1146): finds the
 * voices a word has and plays the one picked. This build carries no voices and
 * no speech output, so it finds none and plays nothing; it stays so the
 * keyboard's Dictionary tool and the Look up card keep their shape.
 */
class PronunciationPlayer(context: android.content.Context) {

    /**
     * What the settings and the build allow. [enabled] is the recordings
     * setting, [online] whether this build and the user let the keyboard
     * reach the internet, [keep] whether fetched recordings stay for offline
     * use, and [forvoKey] the user's own Forvo key, blank for none.
     */
    data class Options(val enabled: Boolean, val online: Boolean, val keep: Boolean, val forvoKey: String)

    /** The voices of [word] in [language]: none in this build. */
    suspend fun voices(word: String, language: String, options: Options): List<Recording> = emptyList()

    /** Plays [recording]: nothing in this build. */
    suspend fun play(
        recording: Recording,
        word: String,
        locale: Locale,
        options: Options,
        rate: Float = 1f,
        pitch: Float = 1f,
        onDone: (() -> Unit)? = null,
    ) {
        // No speech output in this build.
    }
}
