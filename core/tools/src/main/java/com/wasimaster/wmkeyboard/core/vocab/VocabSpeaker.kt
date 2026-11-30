package com.wasimaster.wmkeyboard.core.vocab

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import com.wasimaster.wmkeyboard.core.tools.DictEntry
import com.wasimaster.wmkeyboard.core.tools.yomichan.YomichanDictionaries
import com.wasimaster.wmkeyboard.core.voice.speech.SpeechOut
import java.util.Locale

/**
 * The voice a dictionary entry's word is read in: the language the entry says
 * it is a word of (#1085), else that of the imported dictionary it came from,
 * else American English.
 */
fun DictEntry.spokenLocale(): Locale {
    if (this.language.isNotEmpty()) return Locale.forLanguageTag(this.language)
    val language = origin.takeIf { it.isNotEmpty() }?.let { title ->
        YomichanDictionaries.installed().firstOrNull { it.info.title == title }?.info?.sourceLanguage
    }.orEmpty()
    return if (language.isNotEmpty()) Locale.forLanguageTag(language) else Locale.US
}

/**
 * The speaker button's voice: Wiktionary's recording when one is offered,
 * else a downloaded MMS voice for the language ([SpeechOut], offline), else
 * the platform's speech synthesiser. The synthesisers also step in whenever
 * the recording fails to play, because a speaker button that stays silent
 * reads as a bug.
 *
 * One instance per process side (the keyboard service owns one, a settings
 * screen creates one for its lifetime). The synthesiser is created lazily
 * on the first request that needs it, since its initialisation takes a
 * noticeable moment and most taps never need it; a request that arrives
 * before it is ready waits and plays when it is. [shutdown] releases both.
 */
class VocabSpeaker(context: Context) {

    private val appContext = context.applicationContext
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsFailed = false
    private var pending: (() -> Unit)? = null
    private val offline = lazy { SpeechOut(appContext) }

    /** Counts offline readings, so a stopped one ending late cannot finish the next. */
    @Volatile private var offlineRun = 0

    /**
     * Told when the current utterance or recording ends, or fails. Called on
     * whichever thread the engine uses, so the owner posts to its own.
     */
    @Volatile
    private var onDone: (() -> Unit)? = null

    /**
     * Plays [audioUrl] when given, else speaks [word]. [rate] and [pitch] are
     * the synthesiser's, 1.0 being its default; [locale] its voice. [onDone]
     * fires once the speech ends, for a button that reads Stop meanwhile.
     */
    fun speak(word: String, audioUrl: String?, rate: Float, pitch: Float, locale: Locale, onDone: (() -> Unit)? = null) {
        // Disabled in custom slim build
    }

    /** Says that the phone has no voice for [locale], on the main thread. */
    /** Stops whatever is playing; the panel closing calls this. */
    fun stop() {
        // Disabled in custom slim build
    }

    /** Releases the player and the synthesiser; the owner's teardown calls this. */
    fun shutdown() {
        // Disabled in custom slim build
    }

    private companion object {
        const val UTTERANCE_ID = "vocab"
        const val MIN_RATE = 0.5f
        const val MAX_RATE = 2.0f
    }
}
